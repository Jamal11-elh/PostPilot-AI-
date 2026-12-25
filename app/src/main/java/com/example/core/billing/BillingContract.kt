package com.example.core.billing

import com.example.core.model.SubscriptionTier

/**
 * Clean billing abstraction so Stripe / Google Play Billing webhooks backed by
 * trusted Cloud Functions can plug in later without modifying UI components.
 *
 * Never simulate real payments or client-side subscription upgrades.
 */
sealed interface BillingActionResult {
    data class RequiresProductionBackend(val targetTier: SubscriptionTier) : BillingActionResult
}

interface BillingProvider {
    val isProductionBillingEnabled: Boolean
    fun availablePlans(): List<SubscriptionTier>
    fun requestPlanChange(tier: SubscriptionTier): BillingActionResult
}

class DevPreviewBillingProvider : BillingProvider {
    override val isProductionBillingEnabled: Boolean = false

    override fun availablePlans(): List<SubscriptionTier> = SubscriptionTier.entries

    override fun requestPlanChange(tier: SubscriptionTier): BillingActionResult =
        BillingActionResult.RequiresProductionBackend(tier)
}
