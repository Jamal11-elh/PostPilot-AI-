package com.example

import com.example.core.localization.AppLocale
import com.example.core.localization.studioStringsFor
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CampaignRecord
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3UnitTest {

    @Test
    fun calendarDateUtils_validatesIsoDatesAndRejectsInvalid() {
        assertTrue(CalendarDateUtils.isValidIsoDate("2026-12-31"))
        assertTrue(CalendarDateUtils.isValidIsoDate("2024-02-29")) // leap year
        assertFalse(CalendarDateUtils.isValidIsoDate("2026-02-29")) // non-leap year
        assertFalse(CalendarDateUtils.isValidIsoDate("31/12/2026"))
        assertFalse(CalendarDateUtils.isValidIsoDate("2026-13-01"))
        assertFalse(CalendarDateUtils.isValidIsoDate(""))
    }

    @Test
    fun calendarDateUtils_weekDatesAndMonthShiftWork() {
        val week = CalendarDateUtils.weekDatesFor("2026-12-24")
        assertEquals(7, week.size)
        assertTrue(week.contains("2026-12-24"))
        assertEquals("2026-12-21", week.first()) // Monday
        assertEquals("2026-12-27", week.last())  // Sunday

        assertEquals(2027 to 1, CalendarDateUtils.shiftMonth(2026, 12, 1))
        assertEquals(2025 to 12, CalendarDateUtils.shiftMonth(2026, 1, -1))
        assertEquals(31, CalendarDateUtils.daysInMonth(2026, 12))
    }

    @Test
    fun contentLibraryHelper_filtersPostsByQueryPlatformStatusAndBrandKeepingLegacyUnbranded() {
        val posts = listOf(
            GeneratedContentRecord(
                id = "1",
                brandId = "brand_a",
                platform = "instagram",
                topic = "Autumn Espresso Launch",
                hook = "Cozy morning pour",
                mainCaption = "Small batch coffee.",
                hashtags = listOf("#Coffee", "#Autumn"),
                status = "draft"
            ),
            GeneratedContentRecord(
                id = "2",
                brandId = "brand_b",
                platform = "linkedin",
                topic = "B2B SaaS Growth Playbook",
                hook = "Three lessons from 2026",
                mainCaption = "Retention beats acquisition.",
                hashtags = listOf("#SaaS"),
                status = "ready"
            ),
            GeneratedContentRecord(
                id = "3",
                brandId = null,
                platform = "instagram",
                topic = "Legacy Post Without Brand",
                hook = "Old post",
                mainCaption = "Still visible",
                hashtags = listOf("#Legacy"),
                status = "draft"
            )
        )

        assertEquals(1, ContentLibraryHelper.filterPosts(posts, "espresso", null, null, null).size)
        assertEquals(1, ContentLibraryHelper.filterPosts(posts, "#saas", null, null, null).size)
        assertEquals(2, ContentLibraryHelper.filterPosts(posts, "", SocialPlatform.INSTAGRAM, null, null).size)
        assertEquals(1, ContentLibraryHelper.filterPosts(posts, "", null, ContentStatus.READY, null).size)
        // Filtering by brand_b keeps brand_b + legacy null brandId visible (2 items)
        assertEquals(2, ContentLibraryHelper.filterPosts(posts, "", null, null, "brand_b").size)
        // All brands (null) returns all 3 items
        assertEquals(3, ContentLibraryHelper.filterPosts(posts, "", null, null, null).size)
        assertEquals(0, ContentLibraryHelper.filterPosts(posts, "", SocialPlatform.TIKTOK, null, null).size)

        val calendarPosts = listOf(
            com.example.core.model.CalendarPostRecord(id = "c1", brandId = "brand_a", title = "A"),
            com.example.core.model.CalendarPostRecord(id = "c2", brandId = "brand_b", title = "B"),
            com.example.core.model.CalendarPostRecord(id = "c3", brandId = null, title = "Legacy")
        )
        assertEquals(listOf("c1", "c3"), ContentLibraryHelper.filterCalendarPosts(calendarPosts, "brand_a").map { it.id })
        assertEquals(listOf("c2", "c3"), ContentLibraryHelper.filterCalendarPosts(calendarPosts, "brand_b").map { it.id })
        assertEquals(3, ContentLibraryHelper.filterCalendarPosts(calendarPosts, null).size)
    }

    @Test
    fun contentLibraryHelper_formatsExportsCleanly() {
        val post = GeneratedContentRecord(
            hook = "Stop scrolling.",
            mainCaption = "Here is our best release yet.",
            callToAction = "Tap link in bio.",
            hashtags = listOf("#Launch", "#Design")
        )
        val postExport = ContentLibraryHelper.formatPostExport(post)
        assertTrue(postExport.contains("Stop scrolling."))
        assertTrue(postExport.contains("Tap link in bio."))
        assertTrue(postExport.contains("#Launch #Design"))

        val campaign = CampaignRecord(
            name = "Winter Drop",
            objective = "Preorders",
            concept = "Five days of reveals.",
            durationDays = 5,
            dailyPlan = listOf(
                mapOf(
                    "day" to 1,
                    "title" to "Teaser",
                    "platform" to "instagram",
                    "caption" to "Ready for Friday?",
                    "callToAction" to "Save this post"
                )
            )
        )
        val campExport = ContentLibraryHelper.formatCampaignExport(campaign)
        assertTrue(campExport.contains("Winter Drop"))
        assertTrue(campExport.contains("Day 1: Teaser (INSTAGRAM)"))
        assertTrue(campExport.contains("CTA: Save this post"))
    }

    @Test
    fun studioStrings_providesAllFourLocales() {
        AppLocale.entries.forEach { locale ->
            val strings = studioStringsFor(locale)
            assertTrue(strings.studioTitle.isNotBlank())
            assertTrue(strings.calendarTitle.isNotBlank())
            assertTrue(strings.libraryTitle.isNotBlank())
            assertTrue(strings.calendarInternalNotice.isNotBlank())
        }
    }
}
