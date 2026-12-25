package com.example

import com.example.core.billing.BillingActionResult
import com.example.core.billing.DevPreviewBillingProvider
import com.example.core.config.AiModelConfig
import com.example.core.localization.AppLocale
import com.example.core.localization.stringsFor
import com.example.core.model.SocialPlatform
import com.example.core.model.SubscriptionTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1UnitTest {
    @Test
    fun localeResolutionAndRtlFlagAreCorrect() {
        assertEquals(AppLocale.EN, AppLocale.fromCode("unknown"))
        assertEquals(AppLocale.FR, AppLocale.fromCode("FR"))
        assertEquals(AppLocale.ES, AppLocale.fromCode("es"))
        assertEquals(AppLocale.AR, AppLocale.fromCode("ar"))
        assertTrue(AppLocale.AR.isRtl)
        assertFalse(AppLocale.EN.isRtl)
        assertFalse(AppLocale.FR.isRtl)
        assertFalse(AppLocale.ES.isRtl)
        // Ensure every locale has non-empty core labels
        AppLocale.entries.forEach { locale ->
            val s = stringsFor(locale)
            assertTrue(s.signInWithGoogle.isNotBlank())
            assertTrue(s.brandsTitle.isNotBlank())
            assertTrue(s.onboardingTitle.isNotBlank())
        }
    }

    @Test
    fun subscriptionTiersAndBillingContractNeverSimulateUpgrades() {
        val provider = DevPreviewBillingProvider()
        assertFalse(provider.isProductionBillingEnabled)
        assertEquals(4, provider.availablePlans().size)
        val result = provider.requestPlanChange(SubscriptionTier.CREATOR)
        assertTrue(result is BillingActionResult.RequiresProductionBackend)
        assertEquals(SubscriptionTier.FREE, SubscriptionTier.fromKey("invalid"))
        assertEquals(10, SubscriptionTier.FREE.monthlyQuota)
        assertEquals(1, SubscriptionTier.FREE.brandLimit)
    }

    @Test
    fun aiModelConfigAndPlatformsAreConfigured() {
        assertEquals("gemini-4-hydrogen", AiModelConfig.PRIMARY_GENERAL.modelName)
        assertEquals("gemini-3.5-flash-lite", AiModelConfig.FALLBACK_FAST.modelName)
        assertTrue(AiModelConfig.PRIMARY_GENERAL.timeoutMs < 60_000L)
        assertEquals(SocialPlatform.INSTAGRAM, SocialPlatform.fromKey("instagram"))
        assertEquals(6, SocialPlatform.entries.size)
    }
}
