package com.example.core.ai

import com.example.core.model.BrandProfile
import com.example.core.model.CampaignRequest
import com.example.core.model.ContentRequest
import com.example.core.model.GeneratedCampaignResult
import com.example.core.model.GeneratedPostResult
import com.example.core.model.PhotoAnalysisResult
import java.util.Locale

enum class AccuracyWarningCategory {
    DISCOUNT,
    PRICE,
    DEADLINE,
    STOCK,
    GUARANTEE
}

/**
 * Pure Kotlin post-generation safeguard that checks AI-generated marketing copy
 * for potentially ungrounded commercial claims (discounts, prices, deadlines,
 * stock scarcity, guarantees/certifications) not present in user-provided input
 * or active brand profile text.
 *
 * Never mutates or silently drops user-editable text — returns warning categories
 * so the UI can clearly prompt the user to verify commercial details before publishing.
 */
object AiClaimValidator {

    private val PERCENT_PATTERN = Regex("\\b\\d{1,3}\\s*%")
    private val CURRENCY_PATTERN = Regex(
        "(?:[$€£¥]\\s*\\d+(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?\\s*(?:USD|EUR|GBP|MAD|DH|AED|SAR|CAD|usd|eur|gbp|mad|dh|aed|sar|cad|€|\\$|£|درهم|ريال|د\\.م))\\b"
    )

    private val DISCOUNT_KEYWORDS = listOf(
        // EN
        "discount", "off your", "% off", "promo code", "coupon", "flash sale",
        "half off", "half price", "bogo", "buy one get one", "free shipping",
        "free delivery", "save $", "save €", "save £", "clearance",
        // FR
        "remise", "réduction", "reduction", "code promo", "solde", "soldes",
        "vente flash", "livraison gratuite", "moitié prix", "coupon",
        // ES
        "descuento", "rebaja", "código promo", "codigo promo", "oferta flash",
        "envío gratis", "envio gratis", "a mitad de precio", "cupón", "cupon",
        // AR
        "خصم", "تخفيض", "تخفيضات", "كوبون", "كود خصم", "شحن مجاني", "توصيل مجاني", "عرض خاص"
    )

    private val PRICE_KEYWORDS = listOf(
        "starting at $", "starting at €", "starting at £",
        "only $", "only €", "only £", "priced at", "costs $", "costs €",
        "à partir de", "seulement ", "precio de", "por solo",
        "بسعر", "فقط بـ", "ابتداءً من"
    )

    private val DEADLINE_KEYWORDS = listOf(
        // EN
        "ends tonight", "ends today", "today only", "tonight only", "this weekend only",
        "limited time", "limited-time", "offer expires", "expires soon", "last chance",
        "hurry before", "before midnight", "deadline", "valid until", "ends soon",
        // FR
        "offre valable jusqu", "valable jusqu", "dernier jour", "dernière chance",
        "derniere chance", "temps limité", "temps limite", "fin ce soir", "aujourd'hui seulement",
        // ES
        "solo hoy", "tiempo limitado", "último día", "ultimo dia", "última oportunidad",
        "ultima oportunidad", "válido hasta", "valido hasta", "termina hoy",
        // AR
        "آخر يوم", "لفترة محدودة", "ينتهي اليوم", "ينتهي الليلة", "اليوم فقط", "الفرصة الأخيرة", "صالح حتى"
    )

    private val STOCK_KEYWORDS = listOf(
        // EN
        "while supplies last", "while stocks last", "limited stock", "low stock",
        "almost sold out", "selling fast", "only a few left", "last few",
        // FR
        "stock limité", "stock limite", "quantités limitées", "quantites limitees",
        "jusqu'à épuisement", "presque épuisé", "dernières pièces",
        // ES
        "stock limitado", "unidades limitadas", "últimas unidades", "ultimas unidades",
        "hasta agotar existencias", "casi agotado",
        // AR
        "كمية محدودة", "الكمية محدودة", "نفاد الكمية", "حتى نفاد", "القطع المتبقية", "أوشك على النفاد"
    )

    private val GUARANTEE_KEYWORDS = listOf(
        // EN
        "money-back guarantee", "money back guarantee", "100% guaranteed", "lifetime warranty",
        "satisfaction guaranteed", "fda approved", "certified organic", "clinically proven",
        "risk-free guarantee", "warranty included", "certified", "guarantee",
        // FR
        "satisfait ou remboursé", "garantie à vie", "garantie incluse", "certifié bio",
        "prouvé cliniquement", "garanti 100", "garantie",
        // ES
        "garantía de devolución", "garantia de devolucion", "garantía de por vida",
        "certificado orgánico", "clínicamente probado", "100% garantizado", "garantía",
        // AR
        "ضمان استرجاع", "ضمان مدى الحياة", "مضمون 100", "معتمد طبيا", "عضوي معتمد", "ضمان"
    )

    private val EXACT_COUNT_SCARCITY_REGEX = Regex(
        "\\bonly\\s+\\d+\\s+left\\b|\\bplus que\\s+\\d+\\b|\\bsolo quedan\\s+\\d+\\b",
        RegexOption.IGNORE_CASE
    )

    fun buildSourceTextForPost(request: ContentRequest, brand: BrandProfile?): String = buildString {
        appendLine(request.topic)
        appendLine(request.productOrService)
        appendLine(request.audience)
        appendLine(request.tone)
        appendLine(request.objective)
        appendLine(request.callToAction)
        appendBrandSource(brand)
    }

    fun buildSourceTextForPhoto(contextNote: String, brand: BrandProfile?): String = buildString {
        appendLine(contextNote)
        appendBrandSource(brand)
    }

    fun buildSourceTextForCampaign(request: CampaignRequest, brand: BrandProfile?): String = buildString {
        appendLine(request.objective)
        appendLine(request.productOrService)
        appendLine(request.audience)
        appendLine(request.tone)
        appendBrandSource(brand)
    }

    fun validatePost(
        result: GeneratedPostResult,
        sourceText: String
    ): List<AccuracyWarningCategory> {
        val outputText = buildString {
            appendLine(result.hook)
            appendLine(result.mainCaption)
            appendLine(result.alternativeCaption)
            appendLine(result.callToAction)
            appendLine(result.visualConcept)
        }
        return validateText(outputText, sourceText)
    }

    fun validatePhotoAnalysis(
        result: PhotoAnalysisResult,
        sourceText: String
    ): List<AccuracyWarningCategory> {
        val outputText = buildString {
            result.visibleCharacteristics.forEach { appendLine(it) }
            result.productDescriptions.forEach { appendLine(it) }
            result.advertisingConcepts.forEach { appendLine(it) }
            result.promotionalCaptions.forEach { appendLine(it) }
            result.contentIdeas.forEach { appendLine(it) }
            appendLine(result.shortVideoScript)
            result.visualShotList.forEach { appendLine(it) }
        }
        return validateText(outputText, sourceText)
    }

    fun validateCampaign(
        result: GeneratedCampaignResult,
        sourceText: String
    ): List<AccuracyWarningCategory> {
        val outputText = buildString {
            appendLine(result.name)
            appendLine(result.concept)
            result.dailyPlan.forEach { day ->
                appendLine(day.title)
                appendLine(day.idea)
                appendLine(day.caption)
                appendLine(day.callToAction)
                appendLine(day.visualDirection)
            }
        }
        return validateText(outputText, sourceText)
    }

    fun validateText(outputText: String, sourceText: String): List<AccuracyWarningCategory> {
        if (outputText.isBlank()) return emptyList()
        val outLower = outputText.lowercase(Locale.ROOT)
        val srcLower = sourceText.lowercase(Locale.ROOT)

        val warnings = mutableListOf<AccuracyWarningCategory>()

        val hasUngroundedPercent = PERCENT_PATTERN.findAll(outLower).any { match ->
            val token = match.value.replace(" ", "")
            val normalizedSrc = srcLower.replace(" ", "")
            !normalizedSrc.contains(token)
        }
        val hasUngroundedDiscountKeyword = DISCOUNT_KEYWORDS.any { kw ->
            outLower.contains(kw) && !srcLower.contains(kw)
        }
        if (hasUngroundedPercent || hasUngroundedDiscountKeyword) {
            warnings.add(AccuracyWarningCategory.DISCOUNT)
        }

        val hasUngroundedCurrency = CURRENCY_PATTERN.findAll(outputText).any { match ->
            val token = match.value.lowercase(Locale.ROOT).replace(" ", "")
            val normalizedSrc = srcLower.replace(" ", "")
            !normalizedSrc.contains(token)
        }
        val hasUngroundedPriceKeyword = PRICE_KEYWORDS.any { kw ->
            outLower.contains(kw) && !srcLower.contains(kw)
        }
        if (hasUngroundedCurrency || hasUngroundedPriceKeyword) {
            warnings.add(AccuracyWarningCategory.PRICE)
        }

        if (DEADLINE_KEYWORDS.any { kw -> outLower.contains(kw) && !srcLower.contains(kw) }) {
            warnings.add(AccuracyWarningCategory.DEADLINE)
        }

        val hasUngroundedStock = STOCK_KEYWORDS.any { kw ->
            outLower.contains(kw) && !srcLower.contains(kw)
        } || EXACT_COUNT_SCARCITY_REGEX.findAll(outputText).any { match ->
            !srcLower.contains(match.value.lowercase(Locale.ROOT))
        }
        if (hasUngroundedStock) {
            warnings.add(AccuracyWarningCategory.STOCK)
        }

        if (GUARANTEE_KEYWORDS.any { kw -> outLower.contains(kw) && !srcLower.contains(kw) }) {
            warnings.add(AccuracyWarningCategory.GUARANTEE)
        }

        return warnings
    }

    private fun StringBuilder.appendBrandSource(brand: BrandProfile?) {
        if (brand == null) return
        appendLine(brand.businessName)
        appendLine(brand.description)
        appendLine(brand.audience)
        appendLine(brand.guidelines)
        brand.wordsToUse.forEach { appendLine(it) }
        brand.visualReferenceNote?.let { appendLine(it) }
    }
}
