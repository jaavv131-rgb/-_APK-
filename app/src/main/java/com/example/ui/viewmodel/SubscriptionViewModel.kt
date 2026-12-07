package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NotificationHelper
import com.example.domain.model.AccessResolution
import com.example.domain.model.AdminAuditLog
import com.example.domain.model.AiModelsPlatformConfig
import com.example.domain.model.DeveloperNotification
import com.example.domain.model.PaymentGatewayConfig
import com.example.domain.model.PaymentMethodType
import com.example.domain.model.PlatformTrialConfig
import com.example.domain.model.SubscriptionAccessEvaluator
import com.example.domain.model.SubscriptionHistoryEntry
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionRequest
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.UserAccount
import com.example.domain.model.UserNotification
import com.example.domain.model.UserSubscription
import com.example.repository.SubscriptionRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class SubscriptionUiFeedback(
    val isSubmitting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val proofPreviewBase64: String = ""
)

class SubscriptionViewModel(
    application: Application,
    private val repository: SubscriptionRepository,
    private val currentUserId: String,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AndroidViewModel(application) {

    val isDeveloper: Boolean = repository.isDeveloperUser(auth.currentUser)

    private val _serverNowMillis = MutableStateFlow(repository.currentServerNowMillis())
    private val _serverTimeSynced = MutableStateFlow(repository.isServerTimeSynced())

    val trialConfig: StateFlow<PlatformTrialConfig> = repository.observeTrialConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlatformTrialConfig())

    val paymentConfig: StateFlow<PaymentGatewayConfig> = repository.observePaymentConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PaymentGatewayConfig())

    val aiModelsConfig: StateFlow<AiModelsPlatformConfig> = repository.observeAiModelsConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiModelsPlatformConfig())

    val userSubscription: StateFlow<UserSubscription?> = repository.observeUserSubscription(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val userRequests: StateFlow<List<SubscriptionRequest>> = repository.observeUserPaymentRequests(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val userHistory: StateFlow<List<SubscriptionHistoryEntry>> = repository.observeUserHistory(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val userNotifications: StateFlow<List<UserNotification>> = repository.observeUserNotifications(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val accessResolution: StateFlow<AccessResolution> = combine(
        _serverNowMillis,
        _serverTimeSynced,
        trialConfig,
        userSubscription
    ) { nowMs, synced, trial, sub ->
        SubscriptionAccessEvaluator.evaluate(
            serverNowMillis = nowMs,
            isDeveloper = isDeveloper,
            trialConfig = trial,
            subscription = sub,
            serverTimeSynced = synced
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SubscriptionAccessEvaluator.evaluate(
            serverNowMillis = repository.currentServerNowMillis(),
            isDeveloper = isDeveloper,
            trialConfig = PlatformTrialConfig(),
            subscription = null,
            serverTimeSynced = false
        )
    )

    // Developer-only StateFlows
    val allUsers: StateFlow<List<UserAccount>> = repository.observeAllUsersForDeveloper()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allSubscriptions: StateFlow<List<UserSubscription>> = repository.observeAllSubscriptionsForDeveloper()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allPaymentRequests: StateFlow<List<SubscriptionRequest>> = repository.observeAllPaymentRequestsForDeveloper()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val developerNotifications: StateFlow<List<DeveloperNotification>> = repository.observeDeveloperNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val auditLogs: StateFlow<List<AdminAuditLog>> = repository.observeAuditLogsForDeveloper()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _feedback = MutableStateFlow(SubscriptionUiFeedback())
    val feedback: StateFlow<SubscriptionUiFeedback> = _feedback.asStateFlow()

    private var lastNotifiedSubState: String? = null
    private var lastAlertedDevNotifId: String? = null
    private var lastAlertedUserNotifId: String? = null

    init {
        refreshServerTime()
        if (isDeveloper) {
            viewModelScope.launch {
                repository.ensureDefaultConfigsIfDeveloper()
            }
            viewModelScope.launch {
                developerNotifications.collect { list ->
                    val newestUnread = list.firstOrNull { !it.read }
                    if (newestUnread != null && newestUnread.id != lastAlertedDevNotifId) {
                        lastAlertedDevNotifId = newestUnread.id
                        NotificationHelper.showDeveloperAlertNotification(
                            context = getApplication(),
                            title = newestUnread.userName.ifBlank { "تنبيه جديد" },
                            body = newestUnread.message,
                            notificationId = newestUnread.id.hashCode()
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            userSubscription.collect { sub ->
                if (sub != null) {
                    val sig = "${sub.status}_${sub.planType}_${sub.updatedAt?.seconds}"
                    if (lastNotifiedSubState != null && lastNotifiedSubState != sig) {
                        val st = SubscriptionStatus.safeParse(sub.status)
                        val plan = SubscriptionPlan.safeParse(sub.planType)
                        if (st == SubscriptionStatus.ACTIVE && plan != null) {
                            NotificationHelper.showSubscriptionStatusNotification(
                                context = getApplication(),
                                title = "تم تفعيل اشتراكك في تورة AI",
                                body = "أصبح ${plan.titleAr} نشطًا الآن ويمكنك استخدام THAWRA PRO و THAWRA PLUS."
                            )
                        } else if (st == SubscriptionStatus.EXPIRED || st == SubscriptionStatus.REVOKED) {
                            NotificationHelper.showSubscriptionStatusNotification(
                                context = getApplication(),
                                title = "تحديث حالة الاشتراك",
                                body = "انتهت صلاحية اشتراكك المدفوع. سيبقى نموذج THAWRA متاحًا مجانًا دائمًا."
                            )
                        }
                    }
                    lastNotifiedSubState = sig
                }
            }
        }
        viewModelScope.launch {
            userNotifications.collect { list ->
                val newest = list.firstOrNull()
                if (newest != null && newest.id.isNotBlank() && newest.id != lastAlertedUserNotifId) {
                    val isInitialBatch = lastAlertedUserNotifId == null
                    lastAlertedUserNotifId = newest.id
                    if (!isInitialBatch && newest.title.isNotBlank()) {
                        NotificationHelper.showSubscriptionStatusNotification(
                            context = getApplication(),
                            title = newest.title,
                            body = newest.message
                        )
                    }
                }
            }
        }
    }

    fun refreshServerTime() {
        viewModelScope.launch {
            val serverNow = repository.syncServerTimeMillis(currentUserId)
            _serverNowMillis.value = serverNow
            _serverTimeSynced.value = repository.isServerTimeSynced()
        }
    }

    fun attachProofImage(uri: Uri) {
        viewModelScope.launch {
            val encoded = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: return@runCatching ""
                    val scaled = if (raw.width > 960 || raw.height > 960) {
                        val ratio = minOf(960f / raw.width, 960f / raw.height)
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * ratio).toInt().coerceAtLeast(1),
                            (raw.height * ratio).toInt().coerceAtLeast(1),
                            true
                        )
                    } else raw
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
                    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }.getOrDefault("")
            }
            if (encoded.isNotBlank() && encoded.length <= 340_000) {
                _feedback.value = _feedback.value.copy(proofPreviewBase64 = encoded, errorMessage = null)
            } else {
                _feedback.value = _feedback.value.copy(errorMessage = "حجم الصورة كبير جدًا أو غير صالح.")
            }
        }
    }

    fun clearProofImage() {
        _feedback.value = _feedback.value.copy(proofPreviewBase64 = "")
    }

    fun submitPaymentRequest(
        userName: String,
        userEmail: String,
        method: PaymentMethodType,
        plan: SubscriptionPlan,
        transactionRef: String
    ) {
        val currentConfig = paymentConfig.value
        if (!currentConfig.isEnabled(method)) {
            _feedback.value = _feedback.value.copy(errorMessage = "وسيلة الدفع المختارة غير مفعّلة حاليًا.")
            return
        }
        val amount = currentConfig.priceFor(plan)
        val proof = _feedback.value.proofPreviewBase64
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null, statusMessage = null)

        viewModelScope.launch {
            val res = repository.submitPaymentRequest(
                userName = userName,
                userEmail = userEmail,
                method = method,
                plan = plan,
                amountSyp = amount,
                transactionRef = transactionRef,
                proofImageBase64 = proof
            )
            res.onSuccess { code ->
                _feedback.value = SubscriptionUiFeedback(
                    isSubmitting = false,
                    statusMessage = "تم إرسال طلب الاشتراك بنجاح ($code). حالة الطلب: قيد المراجعة حتى تحقق المطوّر."
                )
            }.onFailure { e ->
                _feedback.value = _feedback.value.copy(
                    isSubmitting = false,
                    errorMessage = e.localizedMessage ?: "تعذر إرسال طلب الدفع."
                )
            }
        }
    }

    // Developer actions
    fun approveRequest(request: SubscriptionRequest, note: String = "") {
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val res = repository.approvePaymentRequest(request, note)
            _feedback.value = if (res.isSuccess) {
                _feedback.value.copy(isSubmitting = false, statusMessage = "تم قبول الطلب وتفعيل اشتراك ${request.userName}.")
            } else {
                _feedback.value.copy(isSubmitting = false, errorMessage = res.exceptionOrNull()?.localizedMessage ?: "فشل القبول")
            }
        }
    }

    fun rejectRequest(request: SubscriptionRequest, reason: String) {
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val res = repository.rejectPaymentRequest(request, reason)
            _feedback.value = if (res.isSuccess) {
                _feedback.value.copy(isSubmitting = false, statusMessage = "تم رفض الطلب ${request.requestCode}.")
            } else {
                _feedback.value.copy(isSubmitting = false, errorMessage = res.exceptionOrNull()?.localizedMessage ?: "فشل الرفض")
            }
        }
    }

    fun grantSubscription(user: UserAccount, plan: SubscriptionPlan, customDays: Int? = null) {
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val res = repository.grantOrExtendSubscription(user, plan, customDays)
            _feedback.value = if (res.isSuccess) {
                _feedback.value.copy(isSubmitting = false, statusMessage = "تم تفعيل ${plan.titleAr} للمستخدم ${user.displayName}.")
            } else {
                _feedback.value.copy(isSubmitting = false, errorMessage = res.exceptionOrNull()?.localizedMessage ?: "فشل التفعيل")
            }
        }
    }

    fun revokeSubscription(user: UserAccount) {
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val res = repository.revokeSubscription(user)
            _feedback.value = if (res.isSuccess) {
                _feedback.value.copy(isSubmitting = false, statusMessage = "تم إيقاف اشتراك ${user.displayName}.")
            } else {
                _feedback.value.copy(isSubmitting = false, errorMessage = res.exceptionOrNull()?.localizedMessage ?: "فشل الإيقاف")
            }
        }
    }

    fun savePaymentConfig(config: PaymentGatewayConfig) {
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val res = repository.updatePaymentConfig(config)
            _feedback.value = if (res.isSuccess) {
                _feedback.value.copy(isSubmitting = false, statusMessage = "تم حفظ الأسعار ووسائل الدفع بنجاح.")
            } else {
                _feedback.value.copy(isSubmitting = false, errorMessage = res.exceptionOrNull()?.localizedMessage ?: "فشل الحفظ")
            }
        }
    }

    fun saveTrialConfig(enabled: Boolean, days: Int, resetFromNow: Boolean) {
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val res = repository.updateTrialConfig(enabled, days, resetFromNow)
            refreshServerTime()
            _feedback.value = if (res.isSuccess) {
                _feedback.value.copy(isSubmitting = false, statusMessage = "تم تحديث إعدادات التجربة المجانية العامة.")
            } else {
                _feedback.value.copy(isSubmitting = false, errorMessage = res.exceptionOrNull()?.localizedMessage ?: "فشل الحفظ")
            }
        }
    }

    fun saveAiModelsConfig(config: AiModelsPlatformConfig) {
        _feedback.value = _feedback.value.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val res = repository.updateAiModelsConfig(config)
            _feedback.value = if (res.isSuccess) {
                _feedback.value.copy(isSubmitting = false, statusMessage = "تم تحديث إعدادات نماذج الذكاء الاصطناعي.")
            } else {
                _feedback.value.copy(isSubmitting = false, errorMessage = res.exceptionOrNull()?.localizedMessage ?: "فشل الحفظ")
            }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { repository.markNotificationRead(notifId) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead(developerNotifications.value) }
    }

    fun clearFeedbackMessages() {
        _feedback.value = _feedback.value.copy(statusMessage = null, errorMessage = null)
    }
}
