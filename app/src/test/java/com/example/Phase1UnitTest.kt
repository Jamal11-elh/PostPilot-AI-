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

    @Test
    fun midnightIndigoPalette_matchesSpecAndMeetsWcagContrast() {
        val dark = com.example.ui.theme.DarkPostPilotPalette
        val light = com.example.ui.theme.LightPostPilotPalette

        assertEquals(0xFF0B1020L, dark.background.value.toLong() ushr 32)
        assertEquals(0xFF141C2FL, dark.surface.value.toLong() ushr 32)
        assertEquals(0xFF7667F8L, dark.primary.value.toLong() ushr 32)
        assertEquals(0xFF36C8F0L, dark.secondary.value.toLong() ushr 32)

        assertEquals(0xFFF7F8FCL, light.background.value.toLong() ushr 32)
        assertEquals(0xFF6855E8L, light.primary.value.toLong() ushr 32)

        fun luminance(color: androidx.compose.ui.graphics.Color): Double {
            fun ch(v: Float): Double {
                val d = v.toDouble()
                return if (d <= 0.03928) d / 12.92 else Math.pow((d + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * ch(color.red) + 0.7152 * ch(color.green) + 0.0722 * ch(color.blue)
        }

        fun contrast(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Double {
            val l1 = luminance(a)
            val l2 = luminance(b)
            return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
        }

        // Dark WCAG AA checks
        assertTrue(contrast(dark.textPrimary, dark.background) >= 4.5)
        assertTrue(contrast(dark.textPrimary, dark.surface) >= 4.5)
        assertTrue(contrast(dark.textSecondary, dark.surface) >= 4.5)
        assertTrue(contrast(dark.textMuted, dark.surface) >= 4.5)
        assertTrue(contrast(dark.onPrimary, dark.primary) >= 4.5)
        assertTrue(contrast(dark.secondary, dark.surface) >= 4.5)
        assertTrue(contrast(dark.borderStrong, dark.surface) >= 3.0)

        // Light WCAG AA checks
        assertTrue(contrast(light.textPrimary, light.background) >= 4.5)
        assertTrue(contrast(light.textPrimary, light.surface) >= 4.5)
        assertTrue(contrast(light.textSecondary, light.surface) >= 4.5)
        assertTrue(contrast(light.textMuted, light.surface) >= 4.5)
        assertTrue(contrast(light.onPrimary, light.primary) >= 4.5)
        assertTrue(contrast(light.primary, light.background) >= 4.5)
        assertTrue(contrast(light.primary, light.primarySoft) >= 4.5)
        assertTrue(contrast(light.secondary, light.surface) >= 4.5)
        assertTrue(contrast(light.borderStrong, light.surface) >= 3.0)
    }
}
