package com.example.repository

import android.os.SystemClock
import android.util.Log
import com.example.domain.model.AdminAuditLog
import com.example.domain.model.AiModelsPlatformConfig
import com.example.domain.model.DAY_IN_MILLIS
import com.example.domain.model.DEFAULT_LAUNCH_TRIAL_DAYS
import com.example.domain.model.DEVELOPER_ADMIN_EMAIL
import com.example.domain.model.DeveloperNotification
import com.example.domain.model.PaymentGatewayConfig
import com.example.domain.model.PaymentMethodType
import com.example.domain.model.PaymentRequestStatus
import com.example.domain.model.PlatformTrialConfig
import com.example.domain.model.SubscriptionAccessEvaluator
import com.example.domain.model.SubscriptionHistoryEntry
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionRequest
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.UserAccount
import com.example.domain.model.UserNotification
import com.example.domain.model.UserSubscription
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

private const val SUB_TAG = "SubscriptionRepository"

class SubscriptionRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore
) {
    @Volatile
    private var syncedServerBaseMs: Long? = null

    @Volatile
    private var syncedElapsedRealtimeMs: Long = 0L

    fun isDeveloperUser(user: FirebaseUser?): Boolean {
        if (user == null) return false
        return user.email?.equals(DEVELOPER_ADMIN_EMAIL, ignoreCase = true) == true &&
            user.isEmailVerified
    }

    fun currentServerNowMillis(): Long {
        val base = syncedServerBaseMs
        return if (base != null) {
            base + (SystemClock.elapsedRealtime() - syncedElapsedRealtimeMs).coerceAtLeast(0L)
        } else {
            System.currentTimeMillis()
        }
    }

    fun isServerTimeSynced(): Boolean = syncedServerBaseMs != null

    /**
     * Fetches the authoritative server timestamp via Firestore FieldValue.serverTimestamp()
     * and anchors it to monotonic SystemClock.elapsedRealtime() so changing the device wall clock
     * cannot extend trial or subscription periods.
     */
    suspend fun syncServerTimeMillis(uid: String): Long {
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (snap.exists()) {
                userRef.update("updatedAt", FieldValue.serverTimestamp()).await()
                val refreshed = userRef.get().await()
                val ts = refreshed.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.NONE)
                if (ts != null) {
                    val serverMs = ts.toDate().time
                    syncedServerBaseMs = serverMs
                    syncedElapsedRealtimeMs = SystemClock.elapsedRealtime()
                    return serverMs
                }
            }
            currentServerNowMillis()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(SUB_TAG, "Server timestamp sync fallback: ${e.message}")
            currentServerNowMillis()
        }
    }

    fun observeTrialConfig(): Flow<PlatformTrialConfig> = flow {
        emitAll(
            db.collection("app_config").document("platform_settings")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) PlatformTrialConfig()
                    else snap.toObject(PlatformTrialConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformTrialConfig()
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Error observing platform_settings: ${e.message}")
                    emit(PlatformTrialConfig())
                }
        )
    }

    fun observePaymentConfig(): Flow<PaymentGatewayConfig> = flow {
        emitAll(
            db.collection("app_config").document("payment_settings")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) PaymentGatewayConfig()
                    else snap.toObject(PaymentGatewayConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PaymentGatewayConfig()
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Error observing payment_settings: ${e.message}")
                    emit(PaymentGatewayConfig())
                }
        )
    }

    fun observeAiModelsConfig(): Flow<AiModelsPlatformConfig> = flow {
        emitAll(
            db.collection("app_config").document("ai_models")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) AiModelsPlatformConfig()
                    else snap.toObject(AiModelsPlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AiModelsPlatformConfig()
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Error observing ai_models: ${e.message}")
                    emit(AiModelsPlatformConfig())
                }
        )
    }

    fun observeUserSubscription(userId: String): Flow<UserSubscription?> = flow {
        emitAll(
            db.collection("subscriptions").document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Error observing subscription: ${e.message}")
                    emit(null)
                }
        )
    }

    fun observeUserPaymentRequests(userId: String): Flow<List<SubscriptionRequest>> = flow {
        emitAll(
            db.collection("subscription_requests")
                .whereEqualTo("userId", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Error observing user payment requests: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeUserHistory(userId: String): Flow<List<SubscriptionHistoryEntry>> = flow {
        emitAll(
            db.collection("subscription_history")
                .whereEqualTo("userId", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(SubscriptionHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Error observing subscription history: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeUserNotifications(userId: String): Flow<List<UserNotification>> = flow {
        emitAll(
            db.collection("user_notifications")
                .whereIn("targetUserId", listOf(userId, "ALL"))
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Error observing user_notifications: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    suspend fun submitPaymentRequest(
        userName: String,
        userEmail: String,
        method: PaymentMethodType,
        plan: SubscriptionPlan,
        amountSyp: Long,
        transactionRef: String,
        proofImageBase64: String
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً"))
        val cleanRef = transactionRef.trim()
        if (cleanRef.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رقم عملية التحويل الصحيح (3 أحرف على الأقل)"))
        }
        return try {
            val requestId = "req_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val requestCode = "THW-PAY-${(100000..999999).random()}"
            val safeName = userName.trim().ifBlank { "مستخدم تورة AI" }.take(80)
            val safeEmail = userEmail.trim().take(120)

            val payload = hashMapOf<String, Any>(
                "requestCode" to requestCode,
                "userId" to user.uid,
                "userName" to safeName,
                "userEmail" to safeEmail,
                "paymentMethod" to method.name,
                "planDuration" to plan.name,
                "amountSyp" to amountSyp,
                "transactionRef" to cleanRef.take(100),
                "status" to PaymentRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (proofImageBase64.isNotBlank()) {
                payload["proofImageBase64"] = proofImageBase64.take(340_000)
            }

            db.collection("subscription_requests").document(requestId).set(payload).await()

            // Dispatch developer alert (scoped cleanly to caller's uid & allowed event type in firestore.rules)
            emitDeveloperNotification(
                type = "NEW_PAYMENT",
                userId = user.uid,
                userName = safeName,
                userEmail = safeEmail,
                paymentMethod = method.name,
                amountSyp = amountSyp,
                planDuration = plan.name,
                requestCode = requestCode,
                message = "طلب اشتراك جديد ($requestCode): $safeName دفع $amountSyp ل.س عبر ${method.titleAr} (${plan.titleAr}) - مرجع: $cleanRef"
            )
            Result.success(requestCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SUB_TAG, "Failed to submit payment request", e)
            Result.failure(e)
        }
    }

    suspend fun emitDeveloperNotification(
        type: String,
        userId: String,
        userName: String,
        userEmail: String,
        paymentMethod: String = "",
        amountSyp: Long = 0L,
        planDuration: String = "",
        requestCode: String = "",
        message: String
    ) {
        runCatching {
            val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val doc = hashMapOf<String, Any>(
                "type" to type,
                "userId" to userId,
                "userName" to userName.trim().ifBlank { "مستخدم" }.take(80),
                "userEmail" to userEmail.trim().take(120),
                "message" to message.trim().take(1000),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (paymentMethod.isNotBlank()) doc["paymentMethod"] = paymentMethod.take(40)
            if (amountSyp > 0L) doc["amountSyp"] = amountSyp
            if (planDuration.isNotBlank()) doc["planDuration"] = planDuration.take(40)
            if (requestCode.isNotBlank()) doc["requestCode"] = requestCode.take(40)

            db.collection("developer_notifications").document(notifId).set(doc).await()
        }.onFailure {
            Log.w(SUB_TAG, "Non-fatal developer notification write failed: ${it.message}")
        }
    }

    // =====================================================================
    // Developer-Only Observations & Administrative Operations
    // =====================================================================

    fun observeAllUsersForDeveloper(): Flow<List<UserAccount>> = flow {
        if (!isDeveloperUser(auth.currentUser)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Dev observeAllUsers error: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeAllSubscriptionsForDeveloper(): Flow<List<UserSubscription>> = flow {
        if (!isDeveloperUser(auth.currentUser)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("subscriptions")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(UserSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Dev observeAllSubscriptions error: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeAllPaymentRequestsForDeveloper(): Flow<List<SubscriptionRequest>> = flow {
        if (!isDeveloperUser(auth.currentUser)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("subscription_requests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Dev observeAllPaymentRequests error: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeDeveloperNotifications(): Flow<List<DeveloperNotification>> = flow {
        if (!isDeveloperUser(auth.currentUser)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("developer_notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(DeveloperNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Dev observeNotifications error: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    fun observeAuditLogsForDeveloper(): Flow<List<AdminAuditLog>> = flow {
        if (!isDeveloperUser(auth.currentUser)) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("admin_audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(SUB_TAG, "Dev observeAuditLogs error: ${e.message}")
                    emit(emptyList())
                }
        )
    }

    suspend fun ensureDefaultConfigsIfDeveloper() {
        val dev = auth.currentUser ?: return
        if (!isDeveloperUser(dev)) return
        runCatching {
            val platformRef = db.collection("app_config").document("platform_settings")
            if (!platformRef.get().await().exists()) {
                val nowMs = System.currentTimeMillis()
                val endMs = nowMs + (DEFAULT_LAUNCH_TRIAL_DAYS.toLong() * DAY_IN_MILLIS)
                platformRef.set(
                    mapOf(
                        "trialEnabled" to true,
                        "trialDurationDays" to DEFAULT_LAUNCH_TRIAL_DAYS,
                        "trialStartAt" to FieldValue.serverTimestamp(),
                        "trialEndAt" to Timestamp(Date(endMs)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val payRef = db.collection("app_config").document("payment_settings")
            if (!payRef.get().await().exists()) {
                val defaults = PaymentGatewayConfig()
                payRef.set(
                    mapOf(
                        "weeklyPriceSyp" to defaults.weeklyPriceSyp,
                        "monthlyPriceSyp" to defaults.monthlyPriceSyp,
                        "yearlyPriceSyp" to defaults.yearlyPriceSyp,
                        "shamCashEnabled" to defaults.shamCashEnabled,
                        "shamCashNumber" to defaults.shamCashNumber,
                        "shamCashInstructions" to defaults.shamCashInstructions,
                        "syriatelCashEnabled" to defaults.syriatelCashEnabled,
                        "syriatelCashNumber" to defaults.syriatelCashNumber,
                        "syriatelCashInstructions" to defaults.syriatelCashInstructions,
                        "mtnCashEnabled" to defaults.mtnCashEnabled,
                        "mtnCashNumber" to defaults.mtnCashNumber,
                        "mtnCashInstructions" to defaults.mtnCashInstructions,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val aiRef = db.collection("app_config").document("ai_models")
            if (!aiRef.get().await().exists()) {
                val defaults = AiModelsPlatformConfig()
                aiRef.set(
                    mapOf(
                        "freeModelId" to defaults.freeModelId,
                        "proModelId" to defaults.proModelId,
                        "plusModelId" to defaults.plusModelId,
                        "freeEnabled" to defaults.freeEnabled,
                        "proEnabled" to defaults.proEnabled,
                        "plusEnabled" to defaults.plusEnabled,
                        "dailyFreeLimit" to defaults.dailyFreeLimit,
                        "dailyProLimit" to defaults.dailyProLimit,
                        "dailyPlusLimit" to defaults.dailyPlusLimit,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun approvePaymentRequest(request: SubscriptionRequest, note: String = ""): Result<Unit> {
        val dev = auth.currentUser
        if (!isDeveloperUser(dev)) {
            return Result.failure(SecurityException("صلاحية المطوّر مطلوبة"))
        }
        val devEmail = dev?.email ?: DEVELOPER_ADMIN_EMAIL
        val plan = SubscriptionPlan.safeParse(request.planDuration) ?: SubscriptionPlan.MONTHLY

        return try {
            val serverNow = syncServerTimeMillis(dev!!.uid)
            val existingSubSnap = db.collection("subscriptions").document(request.userId).get().await()
            val existingEndMs = existingSubSnap.getTimestamp("endAt")?.toDate()?.time
            val newEndMs = SubscriptionAccessEvaluator.computeSubscriptionEndMillis(
                startMillis = serverNow,
                plan = plan,
                existingActiveEndMillis = existingEndMs
            )

            val batch = db.batch()
            val reqRef = db.collection("subscription_requests").document(request.id)
            batch.update(
                reqRef,
                mapOf(
                    "status" to PaymentRequestStatus.APPROVED.name,
                    "reviewNote" to note.trim().take(500),
                    "reviewedBy" to devEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val subRef = db.collection("subscriptions").document(request.userId)
            batch.set(
                subRef,
                mapOf(
                    "userId" to request.userId,
                    "userName" to request.userName.take(80),
                    "userEmail" to request.userEmail.take(120),
                    "planType" to plan.name,
                    "status" to SubscriptionStatus.ACTIVE.name,
                    "sourceRequestId" to request.id,
                    "grantedBy" to devEmail,
                    "startAt" to FieldValue.serverTimestamp(),
                    "endAt" to Timestamp(Date(newEndMs)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val historyId = "hist_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                db.collection("subscription_history").document(historyId),
                mapOf(
                    "userId" to request.userId,
                    "planDuration" to plan.name,
                    "amountSyp" to request.amountSyp,
                    "paymentMethod" to request.paymentMethod,
                    "status" to PaymentRequestStatus.APPROVED.name,
                    "note" to "تفعيل اشتراك ${plan.titleAr} (${request.requestCode})",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            emitDeveloperNotification(
                type = "SUBSCRIPTION_ACTIVATED",
                userId = request.userId,
                userName = request.userName,
                userEmail = request.userEmail,
                paymentMethod = request.paymentMethod,
                amountSyp = request.amountSyp,
                planDuration = plan.name,
                requestCode = request.requestCode,
                message = "تم تفعيل اشتراك ${plan.titleAr} للمستخدم ${request.userName} (${request.requestCode})"
            )
            writeAuditLog(
                actorEmail = devEmail,
                action = "APPROVE_PAYMENT_REQUEST",
                targetId = request.userId,
                details = "Approved ${request.requestCode} (${plan.name}, ${request.amountSyp} SYP via ${request.paymentMethod})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SUB_TAG, "Failed to approve request", e)
            Result.failure(e)
        }
    }

    suspend fun rejectPaymentRequest(request: SubscriptionRequest, reason: String): Result<Unit> {
        val dev = auth.currentUser
        if (!isDeveloperUser(dev)) {
            return Result.failure(SecurityException("صلاحية المطوّر مطلوبة"))
        }
        val devEmail = dev?.email ?: DEVELOPER_ADMIN_EMAIL
        val cleanReason = reason.trim().ifBlank { "تعذر التحقق من الحوالة، يرجى مراجعة البيانات والمحاولة مجددًا." }
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("subscription_requests").document(request.id),
                mapOf(
                    "status" to PaymentRequestStatus.REJECTED.name,
                    "reviewNote" to cleanReason.take(500),
                    "reviewedBy" to devEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val historyId = "hist_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            batch.set(
                db.collection("subscription_history").document(historyId),
                mapOf(
                    "userId" to request.userId,
                    "planDuration" to request.planDuration,
                    "amountSyp" to request.amountSyp,
                    "paymentMethod" to request.paymentMethod,
                    "status" to PaymentRequestStatus.REJECTED.name,
                    "note" to cleanReason.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            emitDeveloperNotification(
                type = "PAYMENT_REJECTED",
                userId = request.userId,
                userName = request.userName,
                userEmail = request.userEmail,
                paymentMethod = request.paymentMethod,
                amountSyp = request.amountSyp,
                planDuration = request.planDuration,
                requestCode = request.requestCode,
                message = "تم رفض طلب الدفع ${request.requestCode} للمستخدم ${request.userName}: $cleanReason"
            )
            writeAuditLog(
                actorEmail = devEmail,
                action = "REJECT_PAYMENT_REQUEST",
                targetId = request.userId,
                details = "Rejected ${request.requestCode}: $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun grantOrExtendSubscription(
        user: UserAccount,
        plan: SubscriptionPlan,
        customDaysOverride: Int? = null
    ): Result<Unit> {
        val dev = auth.currentUser
        if (!isDeveloperUser(dev)) {
            return Result.failure(SecurityException("صلاحية المطوّر مطلوبة"))
        }
        val devEmail = dev?.email ?: DEVELOPER_ADMIN_EMAIL
        val days = (customDaysOverride ?: plan.durationDays).coerceIn(1, 1095)
        return try {
            val serverNow = syncServerTimeMillis(dev!!.uid)
            val endMs = serverNow + (days.toLong() * DAY_IN_MILLIS)
            db.collection("subscriptions").document(user.userId).set(
                mapOf(
                    "userId" to user.userId,
                    "userName" to user.displayName.take(80),
                    "userEmail" to user.email.take(120),
                    "planType" to plan.name,
                    "status" to SubscriptionStatus.ACTIVE.name,
                    "sourceRequestId" to "ADMIN_GRANT",
                    "grantedBy" to devEmail,
                    "startAt" to FieldValue.serverTimestamp(),
                    "endAt" to Timestamp(Date(endMs)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val historyId = "hist_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("subscription_history").document(historyId).set(
                mapOf(
                    "userId" to user.userId,
                    "planDuration" to plan.name,
                    "amountSyp" to 0L,
                    "paymentMethod" to "ADMIN_GRANT",
                    "status" to PaymentRequestStatus.APPROVED.name,
                    "note" to "تفعيل مباشر من المطوّر لمدة $days يوم",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            writeAuditLog(
                actorEmail = devEmail,
                action = "GRANT_SUBSCRIPTION",
                targetId = user.userId,
                details = "Granted ${plan.name} ($days days) to ${user.displayName}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun revokeSubscription(user: UserAccount): Result<Unit> {
        val dev = auth.currentUser
        if (!isDeveloperUser(dev)) {
            return Result.failure(SecurityException("صلاحية المطوّر مطلوبة"))
        }
        val devEmail = dev?.email ?: DEVELOPER_ADMIN_EMAIL
        return try {
            val serverNow = syncServerTimeMillis(dev!!.uid)
            db.collection("subscriptions").document(user.userId).set(
                mapOf(
                    "userId" to user.userId,
                    "userName" to user.displayName.take(80),
                    "userEmail" to user.email.take(120),
                    "planType" to "FREE",
                    "status" to SubscriptionStatus.REVOKED.name,
                    "sourceRequestId" to "ADMIN_REVOKE",
                    "grantedBy" to devEmail,
                    "startAt" to Timestamp(Date(serverNow)),
                    "endAt" to Timestamp(Date(serverNow)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val historyId = "hist_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("subscription_history").document(historyId).set(
                mapOf(
                    "userId" to user.userId,
                    "planDuration" to "FREE",
                    "amountSyp" to 0L,
                    "paymentMethod" to "ADMIN_REVOKE",
                    "status" to "REVOKED",
                    "note" to "إلغاء الاشتراك من المطوّر وإرجاع الحساب إلى باقة THAWRA المجانية",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            writeAuditLog(
                actorEmail = devEmail,
                action = "REVOKE_SUBSCRIPTION",
                targetId = user.userId,
                details = "Revoked subscription for ${user.displayName}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePaymentConfig(config: PaymentGatewayConfig): Result<Unit> {
        val dev = auth.currentUser
        if (!isDeveloperUser(dev)) {
            return Result.failure(SecurityException("صلاحية المطوّر مطلوبة"))
        }
        val devEmail = dev?.email ?: DEVELOPER_ADMIN_EMAIL
        return try {
            db.collection("app_config").document("payment_settings").set(
                mapOf(
                    "weeklyPriceSyp" to config.weeklyPriceSyp.coerceAtLeast(1L),
                    "monthlyPriceSyp" to config.monthlyPriceSyp.coerceAtLeast(1L),
                    "yearlyPriceSyp" to config.yearlyPriceSyp.coerceAtLeast(1L),
                    "shamCashEnabled" to config.shamCashEnabled,
                    "shamCashNumber" to config.shamCashNumber.trim(),
                    "shamCashInstructions" to config.shamCashInstructions.trim(),
                    "syriatelCashEnabled" to config.syriatelCashEnabled,
                    "syriatelCashNumber" to config.syriatelCashNumber.trim(),
                    "syriatelCashInstructions" to config.syriatelCashInstructions.trim(),
                    "mtnCashEnabled" to config.mtnCashEnabled,
                    "mtnCashNumber" to config.mtnCashNumber.trim(),
                    "mtnCashInstructions" to config.mtnCashInstructions.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actorEmail = devEmail,
                action = "UPDATE_PAYMENT_CONFIG",
                targetId = "payment_settings",
                details = "Prices=${config.weeklyPriceSyp}/${config.monthlyPriceSyp}/${config.yearlyPriceSyp} SYP; Sham=${config.shamCashEnabled}, Syriatel=${config.syriatelCashEnabled}, MTN=${config.mtnCashEnabled}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTrialConfig(trialEnabled: Boolean, durationDays: Int, resetFromNow: Boolean): Result<Unit> {
        val dev = auth.currentUser
        if (!isDeveloperUser(dev)) {
            return Result.failure(SecurityException("صلاحية المطوّر مطلوبة"))
        }
        val devEmail = dev?.email ?: DEVELOPER_ADMIN_EMAIL
        val safeDays = durationDays.coerceIn(1, 365)
        return try {
            val serverNow = syncServerTimeMillis(dev!!.uid)
            val existing = db.collection("app_config").document("platform_settings").get().await()
            val startMs = if (resetFromNow || !existing.exists()) {
                serverNow
            } else {
                existing.getTimestamp("trialStartAt")?.toDate()?.time ?: serverNow
            }
            val endMs = startMs + (safeDays.toLong() * DAY_IN_MILLIS)

            db.collection("app_config").document("platform_settings").set(
                mapOf(
                    "trialEnabled" to trialEnabled,
                    "trialDurationDays" to safeDays,
                    "trialStartAt" to Timestamp(Date(startMs)),
                    "trialEndAt" to Timestamp(Date(endMs)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actorEmail = devEmail,
                action = "UPDATE_TRIAL_CONFIG",
                targetId = "platform_settings",
                details = "trialEnabled=$trialEnabled, days=$safeDays, resetFromNow=$resetFromNow"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAiModelsConfig(config: AiModelsPlatformConfig): Result<Unit> {
        val dev = auth.currentUser
        if (!isDeveloperUser(dev)) {
            return Result.failure(SecurityException("صلاحية المطوّر مطلوبة"))
        }
        val devEmail = dev?.email ?: DEVELOPER_ADMIN_EMAIL
        return try {
            db.collection("app_config").document("ai_models").set(
                mapOf(
                    "freeModelId" to config.freeModelId.trim(),
                    "proModelId" to config.proModelId.trim(),
                    "plusModelId" to config.plusModelId.trim(),
                    "freeEnabled" to config.freeEnabled,
                    "proEnabled" to config.proEnabled,
                    "plusEnabled" to config.plusEnabled,
                    "dailyFreeLimit" to config.dailyFreeLimit.coerceIn(1, 10000),
                    "dailyProLimit" to config.dailyProLimit.coerceIn(1, 10000),
                    "dailyPlusLimit" to config.dailyPlusLimit.coerceIn(1, 10000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actorEmail = devEmail,
                action = "UPDATE_AI_MODELS_CONFIG",
                targetId = "ai_models",
                details = "Models: ${config.freeModelId}/${config.proModelId}/${config.plusModelId}, enabled=${config.freeEnabled}/${config.proEnabled}/${config.plusEnabled}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String) {
        if (!isDeveloperUser(auth.currentUser)) return
        runCatching {
            db.collection("developer_notifications").document(notifId).update("read", true).await()
        }
    }

    suspend fun markAllNotificationsRead(notifs: List<DeveloperNotification>) {
        if (!isDeveloperUser(auth.currentUser)) return
        val unread = notifs.filter { !it.read && it.id.isNotBlank() }
        if (unread.isEmpty()) return
        runCatching {
            val batch = db.batch()
            unread.take(100).forEach { n ->
                batch.update(db.collection("developer_notifications").document(n.id), "read", true)
            }
            batch.commit().await()
        }
    }

    private suspend fun writeAuditLog(
        actorEmail: String,
        action: String,
        targetId: String,
        details: String
    ) {
        runCatching {
            val logId = "audit_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            db.collection("admin_audit_logs").document(logId).set(
                mapOf(
                    "actorEmail" to actorEmail,
                    "action" to action,
                    "targetId" to targetId,
                    "details" to details,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }.onFailure {
            if (it is FirebaseFirestoreException) {
                Log.w(SUB_TAG, "Audit log failed: ${it.message}")
            }
        }
    }
}
