package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val DEVELOPER_ADMIN_EMAIL = "smadya005@gmail.com"
const val DAY_IN_MILLIS = 24L * 60L * 60L * 1000L

// Fixed canonical launch baseline (2026-12-06T00:00:00Z) used only until Developer saves app_config/platform_settings
const val DEFAULT_LAUNCH_TRIAL_START_MS = 1796515200000L
const val DEFAULT_LAUNCH_TRIAL_DAYS = 30

enum class AiModelTier(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val badgeAr: String,
    val badgeEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val defaultModelId: String,
    val requiresPaidOrTrial: Boolean
) {
    THAWRA_FREE(
        id = "THAWRA_FREE",
        titleAr = "THAWRA",
        titleEn = "THAWRA",
        badgeAr = "مجاني دائمًا",
        badgeEn = "Always Free",
        subtitleAr = "فهم العربية واللهجة السورية، الأسئلة العامة، الترجمة، التلخيص، الدراسة، الرياضيات والبرمجة الأساسية.",
        subtitleEn = "Arabic & Syrian dialect, general Q&A, translation, summarization, study help, math & basic coding.",
        defaultModelId = "gemini-3.5-flash-lite",
        requiresPaidOrTrial = false
    ),
    THAWRA_PRO(
        id = "THAWRA_PRO",
        titleAr = "THAWRA PRO",
        titleEn = "THAWRA PRO",
        badgeAr = "يتطلب اشتراكًا",
        badgeEn = "Subscription",
        subtitleAr = "استدلال وتحليل متقدم، تصحيح الأكواد المعقدة، تحليل الملفات والصور، البحث الحي بالإنترنت والمقارنة.",
        subtitleEn = "Advanced reasoning, complex coding/debugging, file & image analysis, live web search & comparison.",
        defaultModelId = "gemini-4-hydrogen",
        requiresPaidOrTrial = true
    ),
    THAWRA_PLUS(
        id = "THAWRA_PLUS",
        titleAr = "THAWRA PLUS",
        titleEn = "THAWRA PLUS",
        badgeAr = "اشتراك مميز",
        badgeEn = "Flagship",
        subtitleAr = "أعلى مستوى ذكاء + تنفيذ المهام المعقدة خطوة بخطوة + توليد الصور وتعديلها + إنشاء ملفات PDF و Word و HTML ومشاريع الكود.",
        subtitleEn = "Peak intelligence + step-by-step agentic execution + AI image creation/editing + PDF, Word, HTML & CodeLab files.",
        defaultModelId = "gemini-4-argon",
        requiresPaidOrTrial = true
    );

    companion object {
        fun safeParse(raw: String?): AiModelTier =
            entries.firstOrNull { it.name == raw || it.id == raw } ?: THAWRA_FREE
    }
}

enum class SubscriptionPlan(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val durationDays: Int,
    val defaultPriceSyp: Long
) {
    WEEKLY("WEEKLY", "اشتراك أسبوعي", "Weekly Plan", 7, 100L),
    MONTHLY("MONTHLY", "اشتراك شهري", "Monthly Plan", 30, 500L),
    YEARLY("YEARLY", "اشتراك سنوي", "Yearly Plan", 365, 2000L);

    companion object {
        fun safeParse(raw: String?): SubscriptionPlan? =
            entries.firstOrNull { it.name == raw || it.id == raw }
    }
}

enum class PaymentMethodType(
    val id: String,
    val titleAr: String,
    val titleEn: String
) {
    SHAM_CASH("SHAM_CASH", "شام كاش", "Sham Cash"),
    SYRIATEL_CASH("SYRIATEL_CASH", "سيريتل كاش", "Syriatel Cash"),
    MTN_CASH("MTN_CASH", "MTN كاش", "MTN Cash");

    companion object {
        fun safeParse(raw: String?): PaymentMethodType =
            entries.firstOrNull { it.name == raw || it.id == raw } ?: SHAM_CASH
    }
}

enum class PaymentRequestStatus(val labelAr: String, val labelEn: String) {
    PENDING("قيد المراجعة", "Pending Review"),
    APPROVED("مقبول", "Approved"),
    REJECTED("مرفوض", "Rejected"),
    EXPIRED("منتهي الصلاحية", "Expired");

    companion object {
        fun safeParse(raw: String?): PaymentRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class SubscriptionStatus(val labelAr: String, val labelEn: String) {
    ACTIVE("فعّال", "Active"),
    EXPIRED("منتهي الصلاحية", "Expired"),
    REVOKED("موقوف", "Revoked"),
    NONE("غير مشترك", "Free Tier");

    companion object {
        fun safeParse(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class PlatformTrialConfig(
    val trialEnabled: Boolean = true,
    val trialDurationDays: Int = DEFAULT_LAUNCH_TRIAL_DAYS,
    val trialStartAt: Timestamp? = null,
    val trialEndAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentGatewayConfig(
    val weeklyPriceSyp: Long = 100L,
    val monthlyPriceSyp: Long = 500L,
    val yearlyPriceSyp: Long = 2000L,
    val shamCashEnabled: Boolean = true,
    val shamCashNumber: String = "",
    val shamCashInstructions: String = "حوّل المبلغ بالليرة السورية الجديدة إلى حساب شام كاش الموضح أدناه، ثم أدخل رقم عملية التحويل وأرفق صورة الإيصال.",
    val syriatelCashEnabled: Boolean = true,
    val syriatelCashNumber: String = "",
    val syriatelCashInstructions: String = "حوّل المبلغ بالليرة السورية الجديدة عبر سيريتل كاش إلى الرقم الموضح أدناه، ثم أدخل رقم عملية التحويل وأرفق صورة الإيصال.",
    val mtnCashEnabled: Boolean = true,
    val mtnCashNumber: String = "",
    val mtnCashInstructions: String = "حوّل المبلغ بالليرة السورية الجديدة عبر MTN Cash إلى الرقم الموضح أدناه، ثم أدخل رقم عملية التحويل وأرفق صورة الإيصال.",
    val updatedAt: Timestamp? = null
) {
    fun priceFor(plan: SubscriptionPlan): Long = when (plan) {
        SubscriptionPlan.WEEKLY -> weeklyPriceSyp.coerceAtLeast(1L)
        SubscriptionPlan.MONTHLY -> monthlyPriceSyp.coerceAtLeast(1L)
        SubscriptionPlan.YEARLY -> yearlyPriceSyp.coerceAtLeast(1L)
    }

    fun isEnabled(method: PaymentMethodType): Boolean = when (method) {
        PaymentMethodType.SHAM_CASH -> shamCashEnabled
        PaymentMethodType.SYRIATEL_CASH -> syriatelCashEnabled
        PaymentMethodType.MTN_CASH -> mtnCashEnabled
    }

    fun accountNumber(method: PaymentMethodType): String = when (method) {
        PaymentMethodType.SHAM_CASH -> shamCashNumber.trim()
        PaymentMethodType.SYRIATEL_CASH -> syriatelCashNumber.trim()
        PaymentMethodType.MTN_CASH -> mtnCashNumber.trim()
    }

    fun instructions(method: PaymentMethodType): String = when (method) {
        PaymentMethodType.SHAM_CASH -> shamCashInstructions
        PaymentMethodType.SYRIATEL_CASH -> syriatelCashInstructions
        PaymentMethodType.MTN_CASH -> mtnCashInstructions
    }
}

@Keep
@IgnoreExtraProperties
data class AiModelsPlatformConfig(
    val freeModelId: String = "gemini-3.5-flash-lite",
    val proModelId: String = "gemini-4-hydrogen",
    val plusModelId: String = "gemini-4-argon",
    val freeEnabled: Boolean = true,
    val proEnabled: Boolean = true,
    val plusEnabled: Boolean = true,
    val dailyFreeLimit: Int = 50,
    val dailyProLimit: Int = 120,
    val dailyPlusLimit: Int = 200,
    val updatedAt: Timestamp? = null
) {
    fun modelIdFor(tier: AiModelTier): String = when (tier) {
        AiModelTier.THAWRA_FREE -> freeModelId.ifBlank { tier.defaultModelId }
        AiModelTier.THAWRA_PRO -> proModelId.ifBlank { tier.defaultModelId }
        AiModelTier.THAWRA_PLUS -> plusModelId.ifBlank { tier.defaultModelId }
    }

    fun isTierEnabled(tier: AiModelTier): Boolean = when (tier) {
        AiModelTier.THAWRA_FREE -> freeEnabled
        AiModelTier.THAWRA_PRO -> proEnabled
        AiModelTier.THAWRA_PLUS -> plusEnabled
    }

    fun dailyLimitFor(tier: AiModelTier): Int = when (tier) {
        AiModelTier.THAWRA_FREE -> dailyFreeLimit.coerceAtLeast(1)
        AiModelTier.THAWRA_PRO -> dailyProLimit.coerceAtLeast(1)
        AiModelTier.THAWRA_PLUS -> dailyPlusLimit.coerceAtLeast(1)
    }
}

@Keep
@IgnoreExtraProperties
data class UserSubscription(
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val planType: String = "FREE",
    val status: String = "NONE",
    val sourceRequestId: String = "",
    val grantedBy: String = "",
    val startAt: Timestamp? = null,
    val endAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRequest(
    val id: String = "",
    val requestCode: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val paymentMethod: String = PaymentMethodType.SHAM_CASH.name,
    val planDuration: String = SubscriptionPlan.MONTHLY.name,
    val amountSyp: Long = 500L,
    val transactionRef: String = "",
    val proofImageBase64: String = "",
    val status: String = PaymentRequestStatus.PENDING.name,
    val reviewNote: String = "",
    val reviewedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionHistoryEntry(
    val id: String = "",
    val userId: String = "",
    val planDuration: String = "",
    val amountSyp: Long = 0L,
    val paymentMethod: String = "",
    val status: String = "",
    val note: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeveloperNotification(
    val id: String = "",
    val type: String = "NEW_PAYMENT",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val paymentMethod: String = "",
    val amountSyp: Long = 0L,
    val planDuration: String = "",
    val requestCode: String = "",
    val message: String = "",
    val read: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    val id: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    val id: String = "",
    val targetUserId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "INFO",
    val createdBy: String = "",
    val createdAt: Timestamp? = null
)

data class AccessResolution(
    val hasPaidModelsAccess: Boolean = false,
    val isInGlobalTrial: Boolean = false,
    val hasActivePaidSubscription: Boolean = false,
    val activePlan: SubscriptionPlan? = null,
    val subscriptionExpired: Boolean = false,
    val trialDaysRemaining: Int = 0,
    val subscriptionDaysRemaining: Int = 0,
    val expiresAtMillis: Long? = null,
    val isDeveloper: Boolean = false,
    val serverTimeSynced: Boolean = false
) {
    fun canUseTier(tier: AiModelTier, aiConfig: AiModelsPlatformConfig): Boolean {
        if (!aiConfig.isTierEnabled(tier)) return false
        if (!tier.requiresPaidOrTrial) return true
        return isDeveloper || hasPaidModelsAccess
    }

    fun formattedExpiryDate(): String {
        val ms = expiresAtMillis ?: return "-"
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
    }
}

object SubscriptionAccessEvaluator {

    fun computeSubscriptionEndMillis(
        startMillis: Long,
        plan: SubscriptionPlan,
        existingActiveEndMillis: Long? = null
    ): Long {
        val baseStart = if (existingActiveEndMillis != null && existingActiveEndMillis > startMillis) {
            existingActiveEndMillis
        } else {
            startMillis
        }
        return baseStart + (plan.durationDays.toLong() * DAY_IN_MILLIS)
    }

    fun evaluate(
        serverNowMillis: Long,
        isDeveloper: Boolean,
        trialConfig: PlatformTrialConfig,
        subscription: UserSubscription?,
        serverTimeSynced: Boolean
    ): AccessResolution {
        val trialEndMs = when {
            trialConfig.trialEndAt != null -> trialConfig.trialEndAt.toDate().time
            trialConfig.trialStartAt != null ->
                trialConfig.trialStartAt.toDate().time + trialConfig.trialDurationDays.coerceAtLeast(1) * DAY_IN_MILLIS
            else -> DEFAULT_LAUNCH_TRIAL_START_MS + (trialConfig.trialDurationDays.coerceAtLeast(1) * DAY_IN_MILLIS)
        }
        val trialStartMs = trialConfig.trialStartAt?.toDate()?.time ?: DEFAULT_LAUNCH_TRIAL_START_MS
        val inTrial = trialConfig.trialEnabled && serverNowMillis in trialStartMs until trialEndMs
        val trialDaysRem = if (inTrial) {
            (((trialEndMs - serverNowMillis) + DAY_IN_MILLIS - 1) / DAY_IN_MILLIS).toInt().coerceAtLeast(1)
        } else 0

        val parsedStatus = SubscriptionStatus.safeParse(subscription?.status)
        val parsedPlan = SubscriptionPlan.safeParse(subscription?.planType)
        val subEndMs = subscription?.endAt?.toDate()?.time

        val hasActiveSub = parsedStatus == SubscriptionStatus.ACTIVE &&
            parsedPlan != null &&
            subEndMs != null &&
            subEndMs > serverNowMillis

        val subExpired = (parsedStatus == SubscriptionStatus.EXPIRED) ||
            (parsedStatus == SubscriptionStatus.ACTIVE && subEndMs != null && subEndMs <= serverNowMillis)

        val subDaysRem = if (hasActiveSub && subEndMs != null) {
            (((subEndMs - serverNowMillis) + DAY_IN_MILLIS - 1) / DAY_IN_MILLIS).toInt().coerceAtLeast(1)
        } else 0

        val hasPaid = isDeveloper || hasActiveSub || inTrial
        val relevantExpiry = when {
            hasActiveSub -> subEndMs
            inTrial -> trialEndMs
            else -> subEndMs
        }

        return AccessResolution(
            hasPaidModelsAccess = hasPaid,
            isInGlobalTrial = inTrial,
            hasActivePaidSubscription = hasActiveSub,
            activePlan = if (hasActiveSub) parsedPlan else null,
            subscriptionExpired = subExpired && !hasActiveSub,
            trialDaysRemaining = trialDaysRem,
            subscriptionDaysRemaining = subDaysRem,
            expiresAtMillis = relevantExpiry,
            isDeveloper = isDeveloper,
            serverTimeSynced = serverTimeSynced
        )
    }
}
