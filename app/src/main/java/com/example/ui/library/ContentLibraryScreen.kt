package com.example.ui.library

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CalendarPostInput
import com.example.core.model.CampaignRecord
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.SocialPlatform
import com.example.core.model.UiState
import com.example.core.preferences.LocalAvatarState
import com.example.ui.calendar.CalendarDraftDialog
import com.example.ui.components.AmbientAuroraBackground
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.IconSquircle
import com.example.ui.components.StatusBadge
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.PostPilotTheme

private enum class LibraryTab { POSTS, CAMPAIGNS }

@Composable
fun ContentLibraryScreen(
    brands: List<BrandProfile>,
    postsState: UiState<List<GeneratedContentRecord>>,
    campaignsState: UiState<List<CampaignRecord>>,
    isBusy: Boolean,
    onUpdatePost: (
        contentId: String,
        hook: String,
        mainCaption: String,
        altCaption: String,
        cta: String,
        hashtags: List<String>,
        visualConcept: String,
        status: ContentStatus,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeletePost: (String) -> Unit,
    onDeleteCampaign: (String) -> Unit,
    onSchedulePost: (CalendarPostInput, () -> Unit) -> Unit,
    onScheduleCampaign: (CampaignRecord, String, (Int) -> Unit) -> Unit,
    onOpenCreate: () -> Unit,
    onShowMessage: (String) -> Unit,
    activeBrandId: String? = null,
    brandLogoLocalCache: Map<String, LocalAvatarState> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val s = LocalStudioStrings.current
    val appStrings = LocalAppStrings.current
    val colors = PostPilotTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var activeTab by remember { mutableStateOf(LibraryTab.POSTS) }
    var searchQuery by remember { mutableStateOf("") }
    var platformFilter by remember { mutableStateOf<SocialPlatform?>(null) }
    var statusFilter by remember { mutableStateOf<ContentStatus?>(null) }
    var brandIdFilter by remember { mutableStateOf(activeBrandId) }

    LaunchedEffect(activeBrandId) {
        brandIdFilter = activeBrandId
    }

    var editingPost by remember { mutableStateOf<GeneratedContentRecord?>(null) }
    var schedulingPost by remember { mutableStateOf<GeneratedContentRecord?>(null) }
    var schedulingCampaign by remember { mutableStateOf<CampaignRecord?>(null) }
    var deletingPost by remember { mutableStateOf<GeneratedContentRecord?>(null) }
    var deletingCampaign by remember { mutableStateOf<CampaignRecord?>(null) }

    val brandMap = remember(brands) { brands.associateBy { it.id } }
    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val allCampaigns = (campaignsState as? UiState.Success)?.data ?: emptyList()

    val filteredPosts = remember(allPosts, searchQuery, platformFilter, statusFilter, brandIdFilter) {
        ContentLibraryHelper.filterPosts(allPosts, searchQuery, platformFilter, statusFilter, brandIdFilter)
    }
    val filteredCampaigns = remember(allCampaigns, searchQuery, brandIdFilter) {
        ContentLibraryHelper.filterCampaigns(allCampaigns, searchQuery, brandIdFilter)
    }

    val shareText: (String, String) -> Unit = { subject, body ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(sendIntent, s.shareExport))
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
                                text = s.libraryTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = s.librarySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = String.format(s.savedCountFmt, allPosts.size + allCampaigns.size),
                            containerColor = colors.primarySoft,
                            contentColor = colors.primary
                        )
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = s.librarySearchHint,
                                color = colors.textMuted
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.primary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = appTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input")
                    )

                    // Posts / Campaigns Switcher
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
                            LibraryTab.POSTS to "${s.libraryPostsTab} (${allPosts.size})",
                            LibraryTab.CAMPAIGNS to "${s.libraryCampaignsTab} (${allCampaigns.size})"
                        ).forEach { (tab, label) ->
                            val selected = tab == activeTab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.primary else Color.Transparent)
                                    .clickable { activeTab = tab }
                                    .testTag("library_tab_${tab.name.lowercase()}")
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.onPrimary else colors.textSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Brand Filter Chips (defaults to active brand; All brands option available)
                    if (brands.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterPill(
                                label = s.allBrandsFilter,
                                selected = brandIdFilter == null,
                                onClick = { brandIdFilter = null },
                                testTag = "library_brand_filter_all"
                            )
                            brands.forEach { brand ->
                                val cachedLogo = brandLogoLocalCache[brand.id]
                                FilterPill(
                                    label = brand.businessName,
                                    selected = brandIdFilter == brand.id,
                                    leadingBrand = brand,
                                    leadingBrandLogo = cachedLogo,
                                    onClick = { brandIdFilter = brand.id },
                                    testTag = "library_brand_filter_${brand.id}"
                                )
                            }
                        }
                    }

                    if (activeTab == LibraryTab.POSTS) {
                        // Platform Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterPill(
                                label = s.libraryAllFilter,
                                selected = platformFilter == null,
                                onClick = { platformFilter = null }
                            )
                            SocialPlatform.entries.forEach { plat ->
                                FilterPill(
                                    label = plat.label,
                                    selected = platformFilter == plat,
                                    onClick = { platformFilter = if (platformFilter == plat) null else plat }
                                )
                            }
                        }

                        // Status Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterPill(
                                label = s.libraryAllFilter,
                                selected = statusFilter == null,
                                onClick = { statusFilter = null }
                            )
                            ContentStatus.entries.forEach { st ->
                                val stLabel = when (st) {
                                    ContentStatus.DRAFT -> s.statusDraft
                                    ContentStatus.PLANNED -> s.statusPlanned
                                    ContentStatus.READY -> s.statusReady
                                }
                                FilterPill(
                                    label = stLabel,
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = if (statusFilter == st) null else st }
                                )
                            }
                        }

                        when (postsState) {
                            is UiState.Loading -> LoadingCard(s.loadingPosts)
                            is UiState.Error -> ErrorTextCard(postsState.message)
                            is UiState.Success -> {
                                if (filteredPosts.isEmpty()) {
                                    EmptyLibraryCard(
                                        message = s.libraryEmptyPosts,
                                        actionLabel = s.studioTitle,
                                        onAction = onOpenCreate
                                    )
                                } else {
                                    filteredPosts.forEach { post ->
                                        val postBrand = post.brandId?.let { brandMap[it] }
                                        LibraryPostCard(
                                            post = post,
                                            brand = postBrand,
                                            brandLogo = postBrand?.id?.let { brandLogoLocalCache[it] },
                                            onCopy = {
                                                val text = ContentLibraryHelper.formatPostExport(post)
                                                clipboard.setText(AnnotatedString(text))
                                                onShowMessage(s.postCopiedToast)
                                            },
                                            onShare = {
                                                shareText(
                                                    post.topic.ifBlank { s.sharePostFallback },
                                                    ContentLibraryHelper.formatPostExport(post)
                                                )
                                            },
                                            onSchedule = { schedulingPost = post },
                                            onEdit = { editingPost = post },
                                            onDelete = { deletingPost = post }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        when (campaignsState) {
                            is UiState.Loading -> LoadingCard(s.loadingCampaigns)
                            is UiState.Error -> ErrorTextCard(campaignsState.message)
                            is UiState.Success -> {
                                if (filteredCampaigns.isEmpty()) {
                                    EmptyLibraryCard(
                                        message = s.libraryEmptyCampaigns,
                                        actionLabel = s.studioTitle,
                                        onAction = onOpenCreate
                                    )
                                } else {
                                    filteredCampaigns.forEach { campaign ->
                                        val campaignBrand = campaign.brandId?.let { brandMap[it] }
                                        LibraryCampaignCard(
                                            campaign = campaign,
                                            brand = campaignBrand,
                                            brandLogo = campaignBrand?.id?.let { brandLogoLocalCache[it] },
                                            onCopy = {
                                                val text = ContentLibraryHelper.formatCampaignExport(campaign)
                                                clipboard.setText(AnnotatedString(text))
                                                onShowMessage(s.campaignCopiedToast)
                                            },
                                            onShare = {
                                                shareText(
                                                    campaign.name.ifBlank { s.shareCampaignFallback },
                                                    ContentLibraryHelper.formatCampaignExport(campaign)
                                                )
                                            },
                                            onSchedule = { schedulingCampaign = campaign },
                                            onDelete = { deletingCampaign = campaign }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    val toEdit = editingPost
    if (toEdit != null) {
        LibraryEditPostDialog(
            post = toEdit,
            isBusy = isBusy,
            onDismiss = { editingPost = null },
            onSave = { hook, main, alt, cta, tags, visual, status ->
                onUpdatePost(toEdit.id, hook, main, alt, cta, tags, visual, status) {
                    editingPost = null
                }
            }
        )
    }

    val toSchedule = schedulingPost
    if (toSchedule != null) {
        CalendarDraftDialog(
            initialDateIso = CalendarDateUtils.todayIso(),
            prefillContent = toSchedule,
            brands = brands,
            defaultBrandId = toSchedule.brandId ?: brandIdFilter ?: activeBrandId,
            brandLogoLocalCache = brandLogoLocalCache,
            isBusy = isBusy,
            onDismiss = { schedulingPost = null },
            onSave = { input ->
                onSchedulePost(input) { schedulingPost = null }
            }
        )
    }

    val campaignToSchedule = schedulingCampaign
    if (campaignToSchedule != null) {
        ScheduleCampaignDialog(
            campaign = campaignToSchedule,
            isBusy = isBusy,
            onDismiss = { schedulingCampaign = null },
            onSchedule = { startDateIso ->
                onScheduleCampaign(campaignToSchedule, startDateIso) {
                    schedulingCampaign = null
                }
            }
        )
    }

    val postToDelete = deletingPost
    if (postToDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingPost = null },
            containerColor = colors.surface,
            title = { Text(s.deletePostTitle, color = colors.textPrimary) },
            text = { Text(String.format(s.deletePostBodyFmt, postToDelete.topic), color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePost(postToDelete.id)
                        deletingPost = null
                    }
                ) {
                    Text(appStrings.delete, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPost = null }) {
                    Text(appStrings.cancel, color = colors.textSecondary)
                }
            }
        )
    }

    val campaignToDelete = deletingCampaign
    if (campaignToDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingCampaign = null },
            containerColor = colors.surface,
            title = { Text(s.deleteCampaignTitle, color = colors.textPrimary) },
            text = { Text(String.format(s.deleteCampaignBodyFmt, campaignToDelete.name), color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCampaign(campaignToDelete.id)
                        deletingCampaign = null
                    }
                ) {
                    Text(appStrings.delete, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCampaign = null }) {
                    Text(appStrings.cancel, color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    leadingBrand: BrandProfile? = null,
    leadingBrandLogo: LocalAvatarState? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val colors = PostPilotTheme.colors
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colors.primarySoft else colors.elevatedSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.border),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (leadingBrand != null) 6.dp else 12.dp,
                end = 12.dp,
                top = 5.dp,
                bottom = 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingBrand != null) {
                BrandLogoImage(
                    brandName = leadingBrand.businessName,
                    logoFilePath = leadingBrandLogo?.filePath,
                    logoVersion = leadingBrandLogo?.version ?: 0L,
                    logoUrl = null,
                    size = 20.dp,
                    cornerRadius = 6.dp,
                    contentDescription = leadingBrand.businessName
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.primary else colors.textSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LibraryPostCard(
    post: GeneratedContentRecord,
    brand: BrandProfile?,
    brandLogo: LocalAvatarState?,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSchedule: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStudioStrings.current
    val appStrings = LocalAppStrings.current
    val colors = PostPilotTheme.colors
    val status = ContentStatus.fromKey(post.status)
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
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusBadge(
                        label = post.platform.replaceFirstChar { it.uppercase() },
                        containerColor = colors.primarySoft,
                        contentColor = colors.primary
                    )
                    StatusBadge(
                        label = statusLabel,
                        containerColor = statusBg,
                        contentColor = statusFg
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
                            size = 20.dp,
                            cornerRadius = 6.dp,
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
            }
            Text(
                text = post.topic.ifBlank { appStrings.untitledPost },
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (post.hook.isNotBlank()) {
                Text(
                    text = post.hook,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (post.mainCaption.isNotBlank()) {
                Text(
                    text = post.mainCaption,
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
                    IconButton(onClick = onSchedule) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = s.addToCalendar,
                            tint = colors.success,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = s.copyActionLabel,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = s.shareExport,
                            tint = colors.gold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = s.editPostDesc,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = s.deletePostDesc,
                            tint = colors.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCampaignCard(
    campaign: CampaignRecord,
    brand: BrandProfile?,
    brandLogo: LocalAvatarState?,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSchedule: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStudioStrings.current
    val colors = PostPilotTheme.colors
    var expanded by remember(campaign.id) { mutableStateOf(false) }

    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (brand != null) {
                        BrandLogoImage(
                            brandName = brand.businessName,
                            logoFilePath = brandLogo?.filePath,
                            logoVersion = brandLogo?.version ?: 0L,
                            logoUrl = null,
                            size = 36.dp,
                            cornerRadius = 10.dp,
                            contentDescription = brand.businessName
                        )
                    } else {
                        IconSquircle(
                            icon = Icons.Rounded.RocketLaunch,
                            tint = colors.primary,
                            containerColor = colors.primarySoft,
                            size = 36.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = campaign.name.ifBlank { s.campaignPlanFallback },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val brandName = brand?.businessName
                        Text(
                            text = String.format(s.campaignPlanBadgeFmt, campaign.durationDays) +
                                if (!brandName.isNullOrBlank()) " · $brandName" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary
                        )
                    }
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) s.collapseLabel else s.expandLabel,
                        tint = colors.primary
                    )
                }
            }
            Text(
                text = campaign.concept.ifBlank { campaign.objective },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = if (expanded) 10 else 2,
                overflow = TextOverflow.Ellipsis
            )

            AnimatedVisibility(visible = expanded && campaign.dailyPlan.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    campaign.dailyPlan.forEachIndexed { idx, map ->
                        val day = map["day"] ?: (idx + 1)
                        val title = map["title"]?.toString().orEmpty()
                        val plat = map["platform"]?.toString().orEmpty().replaceFirstChar { it.uppercase() }
                        val caption = map["caption"]?.toString().orEmpty()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.elevatedSurface)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "${String.format(s.campaignDayLabelFmt, day, title)} ($plat)",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (caption.isNotBlank()) {
                                Text(
                                    text = caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(
                        onClick = onSchedule,
                        enabled = campaign.dailyPlan.isNotEmpty(),
                        modifier = Modifier.testTag("schedule_campaign_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = s.scheduleCampaign,
                            tint = if (campaign.dailyPlan.isNotEmpty()) colors.success else colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = s.copyCampaignDesc,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = s.shareCampaignDesc,
                            tint = colors.gold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = s.deleteCampaignDesc,
                        tint = colors.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = PostPilotTheme.colors
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconSquircle(
                icon = Icons.Rounded.FolderCopy,
                tint = colors.primary,
                containerColor = colors.primarySoft,
                size = 48.dp
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            GradientPrimaryButton(
                text = actionLabel,
                leadingIcon = Icons.Rounded.AutoAwesome,
                onClick = onAction
            )
        }
    }
}

@Composable
private fun LoadingCard(text: String) {
    val colors = PostPilotTheme.colors
    GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun ErrorTextCard(message: String) {
    val colors = PostPilotTheme.colors
    GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.error
        )
    }
}
