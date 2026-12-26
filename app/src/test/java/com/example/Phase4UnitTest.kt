package com.example

import com.example.core.localization.AppLocale
import com.example.core.localization.studioStringsFor
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CampaignRecord
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.ContentStatus
import com.example.core.model.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class Phase4UnitTest {

    @Test
    fun addDays_crossesMonthYearAndLeapYearBoundaries() {
        assertEquals("2026-01-01", CalendarDateUtils.addDays("2025-12-31", 1))
        assertEquals("2024-02-29", CalendarDateUtils.addDays("2024-02-28", 1))
        assertEquals("2025-03-01", CalendarDateUtils.addDays("2025-02-28", 1))
        assertEquals("2026-12-20", CalendarDateUtils.addDays("2026-12-27", -7))
    }

    @Test
    fun nextMondayIso_returnsUpcomingMonday() {
        val sampleDates = listOf("2026-12-21", "2026-12-24", "2026-12-26", "2026-12-27")
        sampleDates.forEach { start ->
            val nextMon = CalendarDateUtils.nextMondayIso(start)
            assertTrue("Expected next Monday $nextMon > $start", nextMon > start)
            val parts = nextMon.split("-")
            val cal = Calendar.getInstance().apply {
                clear()
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            }
            assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        }
    }

    @Test
    fun buildCampaignCalendarInputs_mapsSequentialDatesAndLinksCampaign() {
        val campaign = CampaignRecord(
            id = "camp_launch_2026",
            brandId = "brand_aurora",
            name = "Summer Drop",
            durationDays = 3,
            dailyPlan = listOf(
                mapOf(
                    "day" to 1,
                    "title" to "Teaser",
                    "platform" to "instagram",
                    "idea" to "Sneak peek photo",
                    "caption" to "Something fresh arrives Friday.",
                    "callToAction" to "Turn on reminders",
                    "visualDirection" to "Warm sunlight flatlay"
                ),
                mapOf(
                    "day" to 2,
                    "title" to "Behind the scenes",
                    "platform" to "tiktok",
                    "idea" to "Studio packing clip",
                    "caption" to "",
                    "callToAction" to "",
                    "visualDirection" to ""
                ),
                mapOf(
                    "day" to 3,
                    "title" to "Launch live",
                    "platform" to "unknown_net",
                    "caption" to "Doors are open!"
                )
            )
        )

        val inputs = ContentLibraryHelper.buildCampaignCalendarInputs(campaign, "2026-12-30")
        assertEquals(3, inputs.size)

        assertEquals("Day 1: Teaser", inputs[0].title)
        assertEquals("2026-12-30", inputs[0].plannedDate)
        assertEquals(SocialPlatform.INSTAGRAM, inputs[0].platform)
        assertEquals(ContentStatus.PLANNED, inputs[0].status)
        assertEquals("camp_launch_2026", inputs[0].linkedCampaignId)
        assertEquals("brand_aurora", inputs[0].brandId)
        assertTrue(inputs[0].caption.contains("Something fresh arrives Friday."))
        assertTrue(inputs[0].caption.contains("CTA: Turn on reminders"))
        assertTrue(inputs[0].caption.contains("Visual: Warm sunlight flatlay"))

        assertEquals("2026-12-31", inputs[1].plannedDate)
        assertEquals(SocialPlatform.TIKTOK, inputs[1].platform)
        assertEquals("brand_aurora", inputs[1].brandId)
        assertEquals("Studio packing clip", inputs[1].caption)

        assertEquals("2027-01-01", inputs[2].plannedDate)
        assertEquals(SocialPlatform.INSTAGRAM, inputs[2].platform)
        assertEquals("brand_aurora", inputs[2].brandId)
    }

    @Test
    fun buildCampaignCalendarInputs_capsTitleAndCaptionLengthsAndHandlesEmptyPlan() {
        val emptyCampaign = CampaignRecord(id = "empty_1", name = "Empty", dailyPlan = emptyList())
        assertTrue(ContentLibraryHelper.buildCampaignCalendarInputs(emptyCampaign, "2026-12-24").isEmpty())

        val longTitle = "A".repeat(250)
        val longCaption = "B".repeat(5000)
        val hugeCampaign = CampaignRecord(
            id = "huge_1",
            name = "Big",
            dailyPlan = listOf(mapOf("day" to 1, "title" to longTitle, "caption" to longCaption))
        )
        val result = ContentLibraryHelper.buildCampaignCalendarInputs(hugeCampaign, "2026-12-24").single()
        assertEquals(160, result.title.length)
        assertEquals(4000, result.caption.length)
    }

    @Test
    fun studioStrings_includeAllPhase4KeysAcrossAllLocales() {
        AppLocale.entries.forEach { locale ->
            val s = studioStringsFor(locale)
            assertTrue(s.scheduleCampaign.isNotBlank())
            assertTrue(s.scheduleCampaignTitle.isNotBlank())
            assertTrue(s.startDateLabel.isNotBlank())
            assertTrue(s.duplicateDraft.isNotBlank())
            assertTrue(s.moveDate.isNotBlank())
            assertTrue(s.moveDateTitle.isNotBlank())
            assertTrue(s.recentContentTitle.isNotBlank())
            assertTrue(s.upcomingDraftsTitle.isNotBlank())
            assertTrue(s.viewAll.isNotBlank())
            assertTrue(s.emptyRecentPosts.isNotBlank())
            assertTrue(s.emptyUpcomingDrafts.isNotBlank())
            assertTrue(s.allBrandsFilter.isNotBlank())
        }
    }
}
