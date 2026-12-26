package com.example

import com.example.core.ai.AiResponseParser
import com.example.core.model.BrandColorUtils
import com.example.core.model.BrandProfile
import com.example.core.model.CampaignDayPlan
import com.example.core.model.ContentFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase2UnitTest {

    @Test
    fun parsePost_extractsStructuredFieldsCleanly() {
        val raw = """
            {
              "hook": "Stop scrolling for your new morning ritual.",
              "mainCaption": "Meet our ceramic pour-over dripper crafted for clean, balanced flavor.",
              "alternativeCaption": "Elevate every cup at home with our small-batch stoneware dripper.",
              "callToAction": "Tap the link in bio to explore the drop.",
              "hashtags": ["#SpecialtyCoffee", "#PourOver", "  ", "#HomeBarista"],
              "visualConcept": "Top-down sunlight shot on dark slate with steam rising."
            }
        """.trimIndent()

        val result = AiResponseParser.parsePost(raw)
        assertEquals("Stop scrolling for your new morning ritual.", result.hook)
        assertTrue(result.mainCaption.contains("ceramic pour-over"))
        assertTrue(result.alternativeCaption.contains("stoneware"))
        assertEquals("Tap the link in bio to explore the drop.", result.callToAction)
        assertEquals(listOf("#SpecialtyCoffee", "#PourOver", "#HomeBarista"), result.hashtags)
        assertTrue(result.visualConcept.contains("dark slate"))
    }

    @Test
    fun parsePhotoAnalysis_extractsAllSectionsWithoutInventingData() {
        val raw = """
            {
              "visibleCharacteristics": ["Matte black bottle", "Minimalist white cap"],
              "productDescriptions": ["Clean matte black cylindrical bottle with a crisp white cap."],
              "advertisingConcepts": ["High-contrast studio lighting highlighting the matte texture."],
              "promotionalCaptions": ["Minimal design meets everyday clarity."],
              "contentIdeas": ["3-angle lighting showcase", "Unboxing closeup"],
              "shortVideoScript": "0-3s: Slow pan across bottle. 3-8s: Cap lift detail.",
              "visualShotList": ["Front hero angle", "45-degree matte texture closeup"]
            }
        """.trimIndent()

        val parsed = AiResponseParser.parsePhotoAnalysis(raw)
        assertEquals(2, parsed.visibleCharacteristics.size)
        assertEquals(1, parsed.productDescriptions.size)
        assertEquals(1, parsed.advertisingConcepts.size)
        assertEquals(1, parsed.promotionalCaptions.size)
        assertEquals(2, parsed.contentIdeas.size)
        assertTrue(parsed.shortVideoScript.startsWith("0-3s"))
        assertEquals(2, parsed.visualShotList.size)
    }

    @Test
    fun parseCampaign_normalizesPlatformAndClampsDuration() {
        val raw = """
            {
              "name": "Summer Drop",
              "concept": "Seven days from teaser to final call.",
              "durationDays": 7,
              "dailyPlan": [
                {
                  "day": 1,
                  "title": "Teaser",
                  "platform": "Instagram",
                  "idea": "Mystery silhouette",
                  "caption": "Something cool arrives Friday.",
                  "callToAction": "Turn on reminders",
                  "visualDirection": "Backlit macro silhouette"
                },
                {
                  "day": 2,
                  "title": "Reveal",
                  "platform": "TIKTOK",
                  "idea": "Full reveal video",
                  "caption": "Meet our newest release.",
                  "callToAction": "Comment your favorite shade",
                  "visualDirection": "Fast-cut transition clip"
                }
              ]
            }
        """.trimIndent()

        val campaign = AiResponseParser.parseCampaign(raw, fallbackDuration = 7)
        assertEquals("Summer Drop", campaign.name)
        assertEquals(7, campaign.durationDays)
        assertEquals(2, campaign.dailyPlan.size)
        assertEquals("instagram", campaign.dailyPlan[0].platform)
        assertEquals("tiktok", campaign.dailyPlan[1].platform)
    }

    @Test
    fun buildBrandContext_includesWordsToUseAndAvoid() {
        val brand = BrandProfile(
            id = "primary_brand",
            userId = "u1",
            businessName = "Aurora Roasters",
            description = "Small-batch specialty coffee.",
            audience = "Urban home brewers",
            toneOfVoice = "Warm & editorial",
            preferredLanguage = "fr",
            guidelines = "Focus on origin stories.",
            wordsToUse = listOf("single-origin", "crafted"),
            wordsToAvoid = listOf("cheap", "instant"),
            visualReferenceNote = "Sunlit ceramics on dark slate"
        )

        val context = AiResponseParser.buildBrandContext(brand)
        assertTrue(context.contains("Aurora Roasters"))
        assertTrue(context.contains("single-origin, crafted"))
        assertTrue(context.contains("cheap, instant"))
        assertTrue(context.contains("STRICTLY AVOID"))
        assertTrue(context.contains("Sunlit ceramics"))

        val emptyContext = AiResponseParser.buildBrandContext(null)
        assertFalse(emptyContext.contains("Aurora Roasters"))
    }

    @Test
    fun contentFormatFromKey_handlesCaseAndFallback() {
        assertEquals(ContentFormat.VIDEO_SCRIPT, ContentFormat.fromKey("VIDEO_SCRIPT"))
        assertEquals(ContentFormat.STORYTELLING, ContentFormat.fromKey("storytelling"))
        assertEquals(ContentFormat.PROMOTIONAL, ContentFormat.fromKey("unknown_format"))
        assertEquals(ContentFormat.PROMOTIONAL, ContentFormat.fromKey(null))
    }

    @Test
    fun campaignDayPlanToFirestoreMap_normalizesAndCapsFields() {
        val plan = CampaignDayPlan(
            day = 3,
            title = "  Community Proof  ",
            platform = "LINKEDIN",
            idea = "Share founder takeaway",
            caption = "Here is what we learned building this.",
            callToAction = "Ask us anything below",
            visualDirection = "Candid desk portrait"
        )

        val map = plan.toFirestoreMap()
        assertEquals(3, map["day"])
        assertEquals("Community Proof", map["title"])
        assertEquals("linkedin", map["platform"])
        assertEquals("Share founder takeaway", map["idea"])
        assertEquals("Here is what we learned building this.", map["caption"])
        assertEquals("Ask us anything below", map["callToAction"])
        assertEquals("Candid desk portrait", map["visualDirection"])
    }

    @Test
    fun brandColorUtils_validatesAndNormalizesHexColors() {
        assertTrue(BrandColorUtils.isValidHex("#0F766E"))
        assertTrue(BrandColorUtils.isValidHex(" #c2410c "))
        assertFalse(BrandColorUtils.isValidHex("teal"))
        assertFalse(BrandColorUtils.isValidHex("#FFF"))
        assertFalse(BrandColorUtils.isValidHex("#GGGGGG"))
        assertFalse(BrandColorUtils.isValidHex(null))

        assertEquals("#C2410C", BrandColorUtils.normalizeHex(" #c2410c "))
        assertEquals(null, BrandColorUtils.normalizeHex("invalid"))
        assertEquals(null, BrandColorUtils.normalizeHex(""))
    }

    @Test
    fun buildBrandContext_isolatesTwoBrandsIncludingBrandColors() {
        val brandA = BrandProfile(
            id = "brand_aurora",
            userId = "u1",
            businessName = "Aurora Roasters",
            description = "Small-batch specialty coffee roasted in Lyon.",
            audience = "Urban home brewers",
            toneOfVoice = "Warm & editorial",
            preferredLanguage = "fr",
            guidelines = "Lead with origin stories.",
            wordsToUse = listOf("single-origin", "crafted"),
            wordsToAvoid = listOf("cheap", "instant"),
            visualReferenceNote = "Sunlit ceramic cups on slate",
            primaryColorHex = "#c2410c",
            secondaryColorHex = "#ca8a04"
        )
        val brandB = BrandProfile(
            id = "brand_northwind",
            userId = "u1",
            businessName = "Northwind Gear",
            description = "Ultralight technical packs for alpine trails.",
            audience = "Weekend mountaineers",
            toneOfVoice = "Crisp & technical",
            preferredLanguage = "en",
            guidelines = "Highlight seam strength and pack weight.",
            wordsToUse = listOf("weatherproof", "ultralight"),
            wordsToAvoid = listOf("luxury", "delicate"),
            visualReferenceNote = "Misty ridgeline action photography",
            primaryColorHex = "#1D4ED8",
            secondaryColorHex = null
        )

        val ctxA = AiResponseParser.buildBrandContext(brandA)
        val ctxB = AiResponseParser.buildBrandContext(brandB)

        // Brand A assertions
        assertTrue(ctxA.contains("Aurora Roasters"))
        assertTrue(ctxA.contains("single-origin, crafted"))
        assertTrue(ctxA.contains("cheap, instant"))
        assertTrue(ctxA.contains("Primary #C2410C, Secondary #CA8A04"))
        assertFalse(ctxA.contains("Northwind Gear"))
        assertFalse(ctxA.contains("weatherproof"))
        assertFalse(ctxA.contains("#1D4ED8"))

        // Brand B assertions
        assertTrue(ctxB.contains("Northwind Gear"))
        assertTrue(ctxB.contains("weatherproof, ultralight"))
        assertTrue(ctxB.contains("luxury, delicate"))
        assertTrue(ctxB.contains("Primary #1D4ED8"))
        assertFalse(ctxB.contains("Secondary"))
        assertFalse(ctxB.contains("Aurora Roasters"))
        assertFalse(ctxB.contains("single-origin"))
        assertFalse(ctxB.contains("#C2410C"))
    }
}
