package com.example.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CalendarPostInput
import com.example.core.model.CalendarPostRecord
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.ContentStatus
import com.example.core.model.SocialPlatform
import com.example.core.model.UiState
import com.example.core.preferences.LocalAvatarState
import com.example.ui.components.AmbientAuroraBackground
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.IconSquircle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PostPilotTheme

private enum class CalendarViewMode { MONTH, WEEK, UPCOMING }

@Composable
fun ContentCalendarScreen(
    calendarState: UiState<List<CalendarPostRecord>>,
    isBusy: Boolean,
    onCreateDraft: (CalendarPostInput, () -> Unit) -> Unit,
    onUpdateDraft: (String, String, String, SocialPlatform, String, ContentStatus, String?, () -> Unit) -> Unit,
    onDuplicateDraft: (CalendarPostRecord) -> Unit,
    onMoveDraftDate: (CalendarPostRecord, String, () -> Unit) -> Unit,
    onDeleteDraft: (String) -> Unit,
    brands: List<BrandProfile> = emptyList(),
    activeBrandId: String? = null,
    brandLogoLocalCache: Map<String, LocalAvatarState> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val s = LocalStudioStrings.current
    val appStrings = LocalAppStrings.current
    val colors = PostPilotTheme.colors
    val today = remember { CalendarDateUtils.todayIso() }
    val initialYm = remember { CalendarDateUtils.currentYearMonth() }

    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
    var displayYear by remember { mutableIntStateOf(initialYm.first) }
    var displayMonth by remember { mutableIntStateOf(initialYm.second) }
    var selectedDate by remember { mutableStateOf(today) }
    var brandIdFilter by remember { mutableStateOf(activeBrandId) }

    LaunchedEffect(activeBrandId) {
        brandIdFilter = activeBrandId
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingDraft by remember { mutableStateOf<CalendarPostRecord?>(null) }
    var movingDraft by remember { mutableStateOf<CalendarPostRecord?>(null) }
    var deletingDraft by remember { mutableStateOf<CalendarPostRecord?>(null) }

    val brandMap = remember(brands) { brands.associateBy { it.id } }
    val allPosts: List<CalendarPostRecord> = (calendarState as? UiState.Success)?.data ?: emptyList()
    val posts = remember(allPosts, brandIdFilter) {
        ContentLibraryHelper.filterCalendarPosts(allPosts, brandIdFilter)
    }
    val postsByDate = remember(posts) { posts.groupBy { it.plannedDate } }
    val visiblePosts = remember(posts, selectedDate, viewMode, today) {
        when (viewMode) {
            CalendarViewMode.UPCOMING -> posts.filter { it.plannedDate >= today }.sortedBy { it.plannedDate }
            else -> postsByDate[selectedDate].orEmpty()
        }
    }

    AmbientAuroraBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.calendarTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = s.calendarSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = String.format(s.draftsCountFmt, posts.size),
                            containerColor = colors.goldSoft,
                            contentColor = colors.gold
                        )
                    }

                    // Internal Planning Disclaimer Banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.warningSoft.copy(alpha = 0.85f))
                            .border(1.dp, colors.warning.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = s.calendarInternalNotice,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Brand Filter Row (defaults to active brand; All brands option available)
                    if (brands.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val allSelected = brandIdFilter == null
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (allSelected) colors.primarySoft else colors.elevatedSurface,
                                border = BorderStroke(1.dp, if (allSelected) colors.primary else colors.border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { brandIdFilter = null }
                                    .testTag("calendar_brand_filter_all")
                            ) {
                                Text(
                                    text = s.allBrandsFilter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (allSelected) colors.primary else colors.textSecondary,
                                    fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                            brands.forEach { brand ->
                                val selected = brandIdFilter == brand.id
                                val logo = brandLogoLocalCache[brand.id]
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) colors.primarySoft else colors.elevatedSurface,
                                    border = BorderStroke(1.dp, if (selected) colors.primary else colors.border),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { brandIdFilter = brand.id }
                                        .testTag("calendar_brand_filter_${brand.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        BrandLogoImage(
                                            brandName = brand.businessName,
                                            logoFilePath = logo?.filePath,
                                            logoVersion = logo?.version ?: 0L,
                                            logoUrl = null,
                                            size = 20.dp,
                                            cornerRadius = 6.dp,
                                            contentDescription = brand.businessName
                                        )
                                        Text(
                                            text = brand.businessName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) colors.primary else colors.textSecondary,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // View Mode Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.elevatedSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            CalendarViewMode.MONTH to s.calendarMonthView,
                            CalendarViewMode.WEEK to s.calendarWeekView,
                            CalendarViewMode.UPCOMING to s.calendarAllUpcoming
                        ).forEach { (mode, label) ->
                            val selected = mode == viewMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.primary else Color.Transparent)
                                    .clickable { viewMode = mode }
                                    .testTag("calendar_mode_${mode.name.lowercase()}")
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) colors.onPrimary else colors.textSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Calendar Surface (Month or Week)
                    if (viewMode == CalendarViewMode.MONTH) {
                        MonthGridCard(
                            year = displayYear,
                            month = displayMonth,
                            todayIso = today,
                            selectedDateIso = selectedDate,
                            postsByDate = postsByDate,
                            onPrevMonth = {
                                val next = CalendarDateUtils.shiftMonth(displayYear, displayMonth, -1)
                                displayYear = next.first
                                displayMonth = next.second
                            },
                            onNextMonth = {
                                val next = CalendarDateUtils.shiftMonth(displayYear, displayMonth, 1)
                                displayYear = next.first
                                displayMonth = next.second
                            },
                            onSelectDate = { selectedDate = it }
                        )
                    } else if (viewMode == CalendarViewMode.WEEK) {
                        WeekStripCard(
                            anchorIso = selectedDate,
                            todayIso = today,
                            postsByDate = postsByDate,
                            onSelectDate = { selectedDate = it }
                        )
                    }

                    // Quick Schedule CTA
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (viewMode == CalendarViewMode.UPCOMING) {
                                s.calendarAllUpcoming
                            } else {
                                selectedDate
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        GradientPrimaryButton(
                            text = s.calendarNewDraft,
                            leadingIcon = Icons.Rounded.Add,
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("calendar_new_draft_button")
                        )
                    }

                    // Day/Upcoming Draft List
                    when (calendarState) {
                        is UiState.Loading -> {
                            GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = s.loadingDrafts,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is UiState.Error -> {
                            GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = calendarState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.error
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (visiblePosts.isEmpty()) {
                                GlassCard(
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(20.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        IconSquircle(
                                            icon = Icons.Rounded.CalendarMonth,
                                            tint = colors.primary,
                                            containerColor = colors.primarySoft,
                                            size = 40.dp
                                        )
                                        Text(
                                            text = s.calendarEmptyDay,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            } else {
                                visiblePosts.forEach { post ->
                                    val draftBrand = post.brandId?.let { brandMap[it] }
                                    CalendarDraftCard(
                                        draft = post,
                                        brand = draftBrand,
                                        brandLogo = draftBrand?.id?.let { brandLogoLocalCache[it] },
                                        onDuplicate = { onDuplicateDraft(post) },
                                        onMoveDate = { movingDraft = post },
                                        onEdit = { editingDraft = post },
                                        onDelete = { deletingDraft = post }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    if (showCreateDialog) {
        CalendarDraftDialog(
            initialDateIso = selectedDate,
            brands = brands,
            defaultBrandId = brandIdFilter ?: activeBrandId,
            brandLogoLocalCache = brandLogoLocalCache,
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onSave = { input ->
                onCreateDraft(input) {
                    showCreateDialog = false
                    selectedDate = input.plannedDate
                }
            }
        )
    }

    val toEdit = editingDraft
    if (toEdit != null) {
        CalendarDraftDialog(
            initialDateIso = toEdit.plannedDate,
            existingDraft = toEdit,
            brands = brands,
            defaultBrandId = activeBrandId,
            brandLogoLocalCache = brandLogoLocalCache,
            isBusy = isBusy,
            onDismiss = { editingDraft = null },
            onSave = {},
            onUpdate = { id, title, caption, platform, date, status, brandId ->
                onUpdateDraft(id, title, caption, platform, date, status, brandId) {
                    editingDraft = null
                    selectedDate = date
                }
            }
        )
    }

    val toMove = movingDraft
    if (toMove != null) {
        MoveDraftDateDialog(
            draft = toMove,
            isBusy = isBusy,
            onDismiss = { movingDraft = null },
            onConfirm = { newDateIso ->
                onMoveDraftDate(toMove, newDateIso) {
                    movingDraft = null
                    selectedDate = newDateIso
                }
            }
        )
    }

    val toDelete = deletingDraft
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingDraft = null },
            containerColor = colors.surface,
            title = { Text(s.deleteDraftTitle, color = colors.textPrimary) },
            text = { Text(String.format(s.deleteDraftBodyFmt, toDelete.title), color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDraft(toDelete.id)
                        deletingDraft = null
                    }
                ) {
                    Text(appStrings.delete, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingDraft = null }) {
                    Text(appStrings.cancel, color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun MonthGridCard(
    year: Int,
    month: Int,
    todayIso: String,
    selectedDateIso: String,
    postsByDate: Map<String, List<CalendarPostRecord>>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit
) {
    val s = LocalStudioStrings.current
    val colors = PostPilotTheme.colors
    val daysCount = CalendarDateUtils.daysInMonth(year, month)
    val startOffset = CalendarDateUtils.firstDayOffsetMondayBased(year, month)
    val totalCells = startOffset + daysCount
    val rowCount = (totalCells + 6) / 7
    val headers = listOf("M", "T", "W", "T", "F", "S", "S")

    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth, modifier = Modifier.testTag("calendar_prev_month")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = s.prevMonthDesc,
                        tint = colors.primary
                    )
                }
                Text(
                    text = CalendarDateUtils.monthLabel(year, month),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onNextMonth, modifier = Modifier.testTag("calendar_next_month")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = s.nextMonthDesc,
                        tint = colors.primary
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                headers.forEach { dayHeader ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = dayHeader,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            for (row in 0 until rowCount) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - startOffset + 1
                        if (dayNum in 1..daysCount) {
                            val iso = CalendarDateUtils.formatIsoDate(year, month, dayNum)
                            val isSelected = iso == selectedDateIso
                            val isToday = iso == todayIso
                            val count = postsByDate[iso]?.size ?: 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> colors.primarySoft
                                            isToday -> colors.elevatedSurface
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isSelected || isToday) 1.dp else 0.dp,
                                        color = when {
                                            isSelected -> colors.primary
                                            isToday -> colors.gold.copy(alpha = 0.75f)
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectDate(iso) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) colors.primary else colors.textPrimary,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (count > 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            repeat(count.coerceAtMost(3)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) colors.primary else colors.gold)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStripCard(
    anchorIso: String,
    todayIso: String,
    postsByDate: Map<String, List<CalendarPostRecord>>,
    onSelectDate: (String) -> Unit
) {
    val colors = PostPilotTheme.colors
    val weekDates = remember(anchorIso) { CalendarDateUtils.weekDatesFor(anchorIso) }
    val dayNames = listOf("M", "T", "W", "T", "F", "S", "S")

    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            weekDates.forEachIndexed { idx, iso ->
                val dayNum = iso.takeLast(2).trimStart('0').ifEmpty { "0" }
                val isSelected = iso == anchorIso
                val isToday = iso == todayIso
                val count = postsByDate[iso]?.size ?: 0
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) colors.primarySoft else colors.elevatedSurface.copy(alpha = 0.7f))
                        .border(
                            1.dp,
                            when {
                                isSelected -> colors.primary
                                isToday -> colors.gold.copy(alpha = 0.75f)
                                else -> colors.border
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectDate(iso) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = dayNames[idx],
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = dayNum,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isSelected) colors.primary else colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (count > 0) colors.gold else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDraftCard(
    draft: CalendarPostRecord,
    brand: BrandProfile?,
    brandLogo: LocalAvatarState?,
    onDuplicate: () -> Unit,
    onMoveDate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStudioStrings.current
    val colors = PostPilotTheme.colors
    val status = ContentStatus.fromKey(draft.status)
    val (statusLabel, statusBg, statusFg) = when (status) {
        ContentStatus.READY -> Triple(s.statusReady, colors.successSoft, colors.success)
        ContentStatus.PLANNED -> Triple(s.statusPlanned, colors.goldSoft, colors.gold)
        ContentStatus.DRAFT -> Triple(s.statusDraft, colors.primarySoft, colors.primary)
    }

    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        label = draft.platform.replaceFirstChar { it.uppercase() },
                        containerColor = colors.primarySoft,
                        contentColor = colors.primary
                    )
                    StatusBadge(
                        label = statusLabel,
                        containerColor = statusBg,
                        contentColor = statusFg
                    )
                }
                Text(
                    text = draft.plannedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            if (brand != null && brand.businessName.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BrandLogoImage(
                        brandName = brand.businessName,
                        logoFilePath = brandLogo?.filePath,
                        logoVersion = brandLogo?.version ?: 0L,
                        logoUrl = null,
                        size = 18.dp,
                        cornerRadius = 5.dp,
                        contentDescription = brand.businessName
                    )
                    Text(
                        text = brand.businessName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = draft.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            if (draft.caption.isNotBlank()) {
                Text(
                    text = draft.caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(
                        onClick = onMoveDate,
                        modifier = Modifier.testTag("calendar_move_draft_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventRepeat,
                            contentDescription = s.moveDate,
                            tint = colors.gold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier.testTag("calendar_duplicate_draft_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = s.duplicateDraft,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = s.editDraftDesc,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = s.deleteDraftDesc,
                            tint = colors.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
