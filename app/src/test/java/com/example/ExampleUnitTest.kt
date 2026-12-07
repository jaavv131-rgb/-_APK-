package com.example

import com.example.domain.model.AiModelTier
import com.example.domain.model.AiModelsPlatformConfig
import com.example.domain.model.CodeLanguage
import com.example.domain.model.DAY_IN_MILLIS
import com.example.domain.model.GeoRegion
import com.example.domain.model.PaymentGatewayConfig
import com.example.domain.model.PaymentMethodType
import com.example.domain.model.PaymentRequestStatus
import com.example.domain.model.PlatformTrialConfig
import com.example.domain.model.SearchCategory
import com.example.domain.model.SubscriptionAccessEvaluator
import com.example.domain.model.SubscriptionPlan
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.THAWRA_BROWSER_HOME_URL
import com.example.domain.model.TicketStatus
import com.example.domain.model.UserSubscription
import com.example.repository.AuthInputValidator
import com.example.repository.SupportRepository
import com.example.ui.viewmodel.BrowserViewModel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ExampleUnitTest {

    @Test
    fun geoRegionResolvesSyrianGovernoratesAccurately() {
        // Bosra al-Sham (Daraa)
        assertEquals(GeoRegion.DARAA, GeoRegion.resolveFromCoordinates(32.5175, 36.4816))
        // Damascus
        assertEquals(GeoRegion.DAMASCUS, GeoRegion.resolveFromCoordinates(33.5138, 36.2765))
        // Aleppo Citadel
        assertEquals(GeoRegion.ALEPPO, GeoRegion.resolveFromCoordinates(36.1992, 37.1627))
        // Hama Norias
        assertEquals(GeoRegion.HAMA, GeoRegion.resolveFromCoordinates(35.1318, 36.7578))
        // Latakia Coast
        assertEquals(GeoRegion.LATAKIA, GeoRegion.resolveFromCoordinates(35.5317, 35.7901))
        // Outside Syria (e.g., Berlin / Amman / Paris)
        assertEquals(GeoRegion.OUTSIDE_SYRIA, GeoRegion.resolveFromCoordinates(48.8566, 2.3522))
        assertEquals(GeoRegion.OUTSIDE_SYRIA, GeoRegion.resolveFromCoordinates(31.9539, 35.9106))
    }

    @Test
    fun codeLanguagePreviewSupportMatchesRealCapabilities() {
        assertTrue(CodeLanguage.HTML.supportsLiveHtmlPreview)
        assertTrue(CodeLanguage.CSS.supportsLiveHtmlPreview)
        assertTrue(CodeLanguage.JAVASCRIPT.supportsLiveHtmlPreview)
        assertFalse(CodeLanguage.PYTHON.supportsLiveHtmlPreview)
        assertFalse(CodeLanguage.KOTLIN.supportsLiveHtmlPreview)
    }

    @Test
    fun supportTicketNumberHasExpectedFormatAndSafeStatus() {
        val code = SupportRepository.generateTicketNumber()
        assertTrue(code.startsWith("THW-TKT-"))
        assertEquals(14, code.length)
        assertEquals(TicketStatus.OPEN, TicketStatus.safeParse("UNKNOWN"))
        assertEquals(TicketStatus.RESOLVED, TicketStatus.safeParse("RESOLVED"))
        assertEquals(SearchCategory.ALL, SearchCategory.safeParse("INVALID"))
        assertEquals(SearchCategory.NEWS, SearchCategory.safeParse("NEWS"))
    }

    @Test
    fun browserUrlNormalizationHandlesUrlsAndQueries() {
        assertEquals(THAWRA_BROWSER_HOME_URL, BrowserViewModel.normalizeUrlOrSearchQuery(""))
        assertEquals("https://ar.wikipedia.org", BrowserViewModel.normalizeUrlOrSearchQuery("https://ar.wikipedia.org"))
        val queryUrl = BrowserViewModel.normalizeUrlOrSearchQuery("مدرج بصرى الشام")
        assertTrue(queryUrl.startsWith("https://duckduckgo.com/?q="))
    }

    @Test
    fun globalTrialUnlocksAllThreeModelsDuring30DaysAndLocksPaidAfterExpiry() {
        val startMs = 1_800_000_000_000L
        val endMs = startMs + 30L * DAY_IN_MILLIS
        val trialConfig = PlatformTrialConfig(
            trialEnabled = true,
            trialDurationDays = 30,
            trialStartAt = Timestamp(Date(startMs)),
            trialEndAt = Timestamp(Date(endMs))
        )
        val aiConfig = AiModelsPlatformConfig()

        // Day 5 of global trial: all 3 unlocked
        val duringTrial = SubscriptionAccessEvaluator.evaluate(
            serverNowMillis = startMs + 5L * DAY_IN_MILLIS,
            isDeveloper = false,
            trialConfig = trialConfig,
            subscription = null,
            serverTimeSynced = true
        )
        assertTrue(duringTrial.isInGlobalTrial)
        assertEquals(25, duringTrial.trialDaysRemaining)
        assertTrue(duringTrial.canUseTier(AiModelTier.THAWRA_FREE, aiConfig))
        assertTrue(duringTrial.canUseTier(AiModelTier.THAWRA_PRO, aiConfig))
        assertTrue(duringTrial.canUseTier(AiModelTier.THAWRA_PLUS, aiConfig))

        // Day 31 (after trial expired): THAWRA remains free forever, PRO & PLUS locked
        val afterTrial = SubscriptionAccessEvaluator.evaluate(
            serverNowMillis = endMs + 1_000L,
            isDeveloper = false,
            trialConfig = trialConfig,
            subscription = null,
            serverTimeSynced = true
        )
        assertFalse(afterTrial.isInGlobalTrial)
        assertFalse(afterTrial.hasPaidModelsAccess)
        assertTrue(afterTrial.canUseTier(AiModelTier.THAWRA_FREE, aiConfig))
        assertFalse(afterTrial.canUseTier(AiModelTier.THAWRA_PRO, aiConfig))
        assertFalse(afterTrial.canUseTier(AiModelTier.THAWRA_PLUS, aiConfig))
    }

    @Test
    fun subscriptionPlansExpiryExtensionAndMaintenanceToggleWorkAccurately() {
        val paymentDefaults = PaymentGatewayConfig()
        assertEquals(100L, paymentDefaults.priceFor(SubscriptionPlan.WEEKLY))
        assertEquals(500L, paymentDefaults.priceFor(SubscriptionPlan.MONTHLY))
        assertEquals(2000L, paymentDefaults.priceFor(SubscriptionPlan.YEARLY))
        assertEquals(PaymentMethodType.SHAM_CASH, PaymentMethodType.safeParse("SHAM_CASH"))
        assertEquals(PaymentRequestStatus.PENDING, PaymentRequestStatus.safeParse("UNKNOWN"))

        val baseMs = 1_850_000_000_000L
        val weeklyEnd = SubscriptionAccessEvaluator.computeSubscriptionEndMillis(baseMs, SubscriptionPlan.WEEKLY)
        assertEquals(baseMs + 7L * DAY_IN_MILLIS, weeklyEnd)
        // Extending an active subscription adds on top of existing end
        val extendedYearlyEnd = SubscriptionAccessEvaluator.computeSubscriptionEndMillis(
            startMillis = baseMs + 2L * DAY_IN_MILLIS,
            plan = SubscriptionPlan.YEARLY,
            existingActiveEndMillis = weeklyEnd
        )
        assertEquals(weeklyEnd + 365L * DAY_IN_MILLIS, extendedYearlyEnd)

        val closedTrial = PlatformTrialConfig(
            trialEnabled = false,
            trialStartAt = Timestamp(Date(baseMs - 60L * DAY_IN_MILLIS)),
            trialEndAt = Timestamp(Date(baseMs - 30L * DAY_IN_MILLIS))
        )
        val activeSub = UserSubscription(
            userId = "u1",
            planType = SubscriptionPlan.MONTHLY.name,
            status = SubscriptionStatus.ACTIVE.name,
            startAt = Timestamp(Date(baseMs)),
            endAt = Timestamp(Date(baseMs + 30L * DAY_IN_MILLIS))
        )

        val aiConfigWithProDisabled = AiModelsPlatformConfig(proEnabled = false)
        val resolvedActive = SubscriptionAccessEvaluator.evaluate(
            serverNowMillis = baseMs + 10L * DAY_IN_MILLIS,
            isDeveloper = false,
            trialConfig = closedTrial,
            subscription = activeSub,
            serverTimeSynced = true
        )
        assertTrue(resolvedActive.hasActivePaidSubscription)
        assertEquals(20, resolvedActive.subscriptionDaysRemaining)
        assertTrue(resolvedActive.canUseTier(AiModelTier.THAWRA_FREE, aiConfigWithProDisabled))
        assertFalse(resolvedActive.canUseTier(AiModelTier.THAWRA_PRO, aiConfigWithProDisabled)) // Maintenance disabled
        assertTrue(resolvedActive.canUseTier(AiModelTier.THAWRA_PLUS, aiConfigWithProDisabled))

        // After monthly expiration -> locked again
        val resolvedExpired = SubscriptionAccessEvaluator.evaluate(
            serverNowMillis = baseMs + 31L * DAY_IN_MILLIS,
            isDeveloper = false,
            trialConfig = closedTrial,
            subscription = activeSub,
            serverTimeSynced = true
        )
        assertFalse(resolvedExpired.hasActivePaidSubscription)
        assertTrue(resolvedExpired.subscriptionExpired)
        assertTrue(resolvedExpired.canUseTier(AiModelTier.THAWRA_FREE, AiModelsPlatformConfig()))
        assertFalse(resolvedExpired.canUseTier(AiModelTier.THAWRA_PLUS, AiModelsPlatformConfig()))
    }

    @Test
    fun authInputValidatorNormalizesPhonesAndValidatesRegistration() {
        assertEquals("+963912345678", AuthInputValidator.normalizePhoneNumber("+963", "0912-345-678"))
        assertEquals("+962791234567", AuthInputValidator.normalizePhoneNumber("962", "0791234567"))
        assertTrue(AuthInputValidator.isValidE164Phone("+963912345678"))
        assertFalse(AuthInputValidator.isValidE164Phone("+96312"))
        assertTrue(AuthInputValidator.isValidEmail("user@example.com"))
        assertFalse(AuthInputValidator.isValidEmail("invalid-email"))

        // Valid input returns null
        assertEquals(
            null,
            AuthInputValidator.validateRegistration(
                fullName = "أحمد السوري",
                email = "ahmad@example.com",
                dialCode = "+963",
                rawPhoneDigits = "0912345678",
                password = "secret123",
                confirmPassword = "secret123",
                termsAccepted = true,
                isArabic = true
            )
        )

        // Password mismatch returns Arabic error
        assertTrue(
            AuthInputValidator.validateRegistration(
                fullName = "أحمد السوري",
                email = "ahmad@example.com",
                dialCode = "+963",
                rawPhoneDigits = "0912345678",
                password = "secret123",
                confirmPassword = "other",
                termsAccepted = true,
                isArabic = true
            )!!.contains("غير متطابقتين")
        )
    }
}

