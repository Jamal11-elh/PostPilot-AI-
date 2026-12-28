package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale

enum class ContentStatus(val key: String, val label: String) {
    DRAFT("draft", "Draft"),
    PLANNED("planned", "Planned"),
    READY("ready", "Ready");

    companion object {
        fun fromKey(key: String?): ContentStatus =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class CalendarPostRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brandId: String? = null,
    val title: String = "",
    val caption: String = "",
    val platform: String = SocialPlatform.INSTAGRAM.key,
    val plannedDate: String = "",
    val status: String = ContentStatus.DRAFT.key,
    val linkedContentId: String? = null,
    val linkedCampaignId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CalendarPostInput(
    val title: String,
    val caption: String,
    val platform: SocialPlatform,
    val plannedDate: String,
    val status: ContentStatus = ContentStatus.PLANNED,
    val brandId: String? = null,
    val linkedContentId: String? = null,
    val linkedCampaignId: String? = null,
    val pendingPostId: String? = null
)

/**
 * Pure Kotlin date utilities using platform-independent ISO YYYY-MM-DD strings
 * compatible with the future React/TypeScript web app and API 24+ Android devices.
 */
object CalendarDateUtils {
    private val ISO_DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

    fun isValidIsoDate(raw: String): Boolean {
        if (!ISO_DATE_REGEX.matches(raw.trim())) return false
        val parts = raw.trim().split("-")
        val year = parts[0].toIntOrNull() ?: return false
        val month = parts[1].toIntOrNull() ?: return false
        val day = parts[2].toIntOrNull() ?: return false
        if (year < 2000 || year > 2100 || month !in 1..12) return false
        val maxDay = daysInMonth(year, month)
        return day in 1..maxDay
    }

    fun formatIsoDate(year: Int, month1Based: Int, dayOfMonth: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, dayOfMonth)

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIsoDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun shiftMonth(year: Int, month1Based: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1Based - 1, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1Based - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Returns 0 = Monday .. 6 = Sunday for the first day of the month.
     */
    fun firstDayOffsetMondayBased(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month1Based - 1, 1)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
        return (dow + 5) % 7
    }

    /**
     * Returns 7 sequential ISO dates for the Monday-based week containing [anchorIso].
     */
    fun weekDatesFor(anchorIso: String): List<String> {
        val cal = parseToCalendar(anchorIso) ?: Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val mondayOffset = -((dow + 5) % 7)
        cal.add(Calendar.DAY_OF_MONTH, mondayOffset)
        return (0 until 7).map { idx ->
            if (idx > 0) cal.add(Calendar.DAY_OF_MONTH, 1)
            formatIsoDate(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }

    fun addDays(isoDate: String, deltaDays: Int): String {
        val cal = parseToCalendar(isoDate) ?: Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatIsoDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun nextMondayIso(fromIso: String = todayIso()): String {
        val cal = parseToCalendar(fromIso) ?: Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
        val daysUntilMonday = when (dow) {
            Calendar.MONDAY -> 7
            Calendar.SUNDAY -> 1
            else -> Calendar.SATURDAY - dow + 2
        }
        cal.add(Calendar.DAY_OF_MONTH, daysUntilMonday)
        return formatIsoDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun monthLabel(year: Int, month1Based: Int): String {
        val months = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val name = months.getOrElse(month1Based - 1) { "Month" }
        return "$name $year"
    }

    private fun parseToCalendar(iso: String): Calendar? {
        if (!isValidIsoDate(iso)) return null
        val parts = iso.trim().split("-")
        return Calendar.getInstance().apply {
            clear()
            set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        }
    }
}

/**
 * Pure formatting and filtering helpers shared by Content Library and unit tests.
 */
object ContentLibraryHelper {
    /**
     * Brand filter rule that keeps legacy items without a brandId visible
     * when filtering by a specific active brand. Passing null shows all brands.
     */
    fun matchesBrandFilter(itemBrandId: String?, selectedBrandId: String?): Boolean =
        selectedBrandId.isNullOrBlank() ||
            itemBrandId.isNullOrBlank() ||
            itemBrandId == selectedBrandId

    fun filterPosts(
        posts: List<GeneratedContentRecord>,
        query: String,
        platformFilter: SocialPlatform?,
        statusFilter: ContentStatus?,
        brandIdFilter: String?
    ): List<GeneratedContentRecord> {
        val q = query.trim().lowercase(Locale.US)
        return posts.filter { post ->
            val matchesPlatform = platformFilter == null ||
                post.platform.equals(platformFilter.key, ignoreCase = true)
            val matchesStatus = statusFilter == null ||
                post.status.equals(statusFilter.key, ignoreCase = true)
            val matchesBrand = matchesBrandFilter(post.brandId, brandIdFilter)
            val matchesQuery = q.isEmpty() ||
                post.topic.lowercase(Locale.US).contains(q) ||
                post.hook.lowercase(Locale.US).contains(q) ||
                post.mainCaption.lowercase(Locale.US).contains(q) ||
                post.hashtags.any { it.lowercase(Locale.US).contains(q) }
            matchesPlatform && matchesStatus && matchesBrand && matchesQuery
        }
    }

    fun filterCampaigns(
        campaigns: List<CampaignRecord>,
        query: String,
        brandIdFilter: String?
    ): List<CampaignRecord> {
        val q = query.trim().lowercase(Locale.US)
        return campaigns.filter { camp ->
            val matchesBrand = matchesBrandFilter(camp.brandId, brandIdFilter)
            val matchesQuery = q.isEmpty() ||
                camp.name.lowercase(Locale.US).contains(q) ||
                camp.objective.lowercase(Locale.US).contains(q) ||
                camp.concept.lowercase(Locale.US).contains(q) ||
                camp.productOrService.lowercase(Locale.US).contains(q)
            matchesBrand && matchesQuery
        }
    }

    fun filterCalendarPosts(
        posts: List<CalendarPostRecord>,
        brandIdFilter: String?
    ): List<CalendarPostRecord> = posts.filter { post ->
        matchesBrandFilter(post.brandId, brandIdFilter)
    }

    fun formatPostExport(post: GeneratedContentRecord): String = buildString {
        if (post.hook.isNotBlank()) appendLine(post.hook).appendLine()
        if (post.mainCaption.isNotBlank()) appendLine(post.mainCaption)
        if (post.callToAction.isNotBlank()) appendLine().appendLine(post.callToAction)
        if (post.hashtags.isNotEmpty()) appendLine().appendLine(post.hashtags.joinToString(" "))
    }.trim()

    fun formatCampaignExport(campaign: CampaignRecord): String = buildString {
        appendLine(campaign.name.ifBlank { "PostPilot Campaign" })
        appendLine("${campaign.durationDays}-Day Plan · ${campaign.objective}")
        if (campaign.concept.isNotBlank()) appendLine().appendLine(campaign.concept)
        campaign.dailyPlan.forEachIndexed { idx, map ->
            val day = map["day"] ?: (idx + 1)
            val title = map["title"]?.toString().orEmpty()
            val platform = map["platform"]?.toString().orEmpty().uppercase(Locale.US)
            val caption = map["caption"]?.toString().orEmpty()
            val cta = map["callToAction"]?.toString().orEmpty()
            appendLine()
            appendLine("Day $day: $title ($platform)")
            if (caption.isNotBlank()) appendLine(caption)
            if (cta.isNotBlank()) appendLine("CTA: $cta")
        }
    }.trim()

    fun buildCampaignCalendarInputs(
        campaign: CampaignRecord,
        startDateIso: String
    ): List<CalendarPostInput> {
        val validStart = if (CalendarDateUtils.isValidIsoDate(startDateIso)) {
            startDateIso.trim()
        } else {
            CalendarDateUtils.todayIso()
        }
        val campaignId = campaign.id.takeIf { it.isNotBlank() }
        val brandId = campaign.brandId?.takeIf { it.isNotBlank() }
        return campaign.dailyPlan.take(30).mapIndexed { idx, map ->
            val parsedDay = when (val raw = map["day"]) {
                is Number -> raw.toInt()
                is String -> raw.toIntOrNull()
                else -> null
            } ?: (idx + 1)
            val dayOffset = (parsedDay - 1).coerceAtLeast(idx)
            val rawTitle = map["title"]?.toString()?.trim().orEmpty()
            val titlePrefix = campaign.name.trim().ifBlank { "Campaign" }
            val draftTitle = if (rawTitle.isNotEmpty()) {
                "Day $parsedDay: $rawTitle"
            } else {
                "$titlePrefix · Day $parsedDay"
            }.take(160)

            val idea = map["idea"]?.toString()?.trim().orEmpty()
            val caption = map["caption"]?.toString()?.trim().orEmpty()
            val cta = map["callToAction"]?.toString()?.trim().orEmpty()
            val visual = map["visualDirection"]?.toString()?.trim().orEmpty()
            val fullCaption = buildString {
                if (caption.isNotEmpty()) {
                    append(caption)
                } else if (idea.isNotEmpty()) {
                    append(idea)
                }
                if (cta.isNotEmpty()) {
                    if (isNotEmpty()) appendLine().appendLine()
                    append("CTA: ").append(cta)
                }
                if (visual.isNotEmpty()) {
                    if (isNotEmpty()) appendLine().appendLine()
                    append("Visual: ").append(visual)
                }
            }.trim().take(4000)

            val platform = SocialPlatform.fromKey(map["platform"]?.toString())
                ?: SocialPlatform.INSTAGRAM
            val plannedDate = CalendarDateUtils.addDays(validStart, dayOffset)

            CalendarPostInput(
                title = draftTitle,
                caption = fullCaption,
                platform = platform,
                plannedDate = plannedDate,
                status = ContentStatus.PLANNED,
                brandId = brandId,
                linkedCampaignId = campaignId
            )
        }
    }
}
