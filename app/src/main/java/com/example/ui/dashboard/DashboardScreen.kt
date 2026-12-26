package com.example.ui.dashboard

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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.CalendarPostRecord
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.SubscriptionRecord
import com.example.core.model.SubscriptionTier
import com.example.core.model.UsageRecord
import com.example.core.preferences.LocalAvatarState
import com.example.ui.components.AmbientAuroraBackground
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.DemoEngagementChart
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.IconSquircle
import com.example.ui.components.QuotaRadialGauge
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.PostPilotTheme

@Composable
fun DashboardScreen(
    displayName: String,
    avatarState: LocalAvatarState,
    avatarUrl: String? = null,
    activeBrand: BrandProfile?,
    activeBrandLogoState: LocalAvatarState? = null,
    brandCount: Int,
    savedPostsCount: Int,
    campaignsCount: Int,
    plannedDraftsCount: Int,
    recentPosts: List<GeneratedContentRecord>,
    upcomingDrafts: List<CalendarPostRecord>,
    subscription: SubscriptionRecord?,
    usage: UsageRecord?,
    onOpenProfile: () -> Unit,
    onOpenBrands: () -> Unit,
    onOpenCreate: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenLibrary: () -> Unit,
    brands: List<BrandProfile> = emptyList(),
    selectedBrandFilter: String? = activeBrand?.id,
    onSelectBrandFilter: (String?) -> Unit = {},
    brandLogoLocalCache: Map<String, LocalAvatarState> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val studioStrings = LocalStudioStrings.current
    val colors = PostPilotTheme.colors
    val tier = subscription?.resolvedTier ?: SubscriptionTier.FREE
    val monthlyQuota = (subscription?.monthlyQuota ?: tier.monthlyQuota.toLong()).coerceAtLeast(1L)
    val used = (usage?.generationsUsed ?: 0L).coerceAtLeast(0L)
    val brandLimit = subscription?.brandLimit ?: tier.brandLimit.toLong()
    val usageFraction = (used.toFloat() / monthlyQuota.toFloat()).coerceIn(0f, 1f)

    AmbientAuroraBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Refined Welcome Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                displayName = displayName,
                                avatarFilePath = avatarState.filePath,
                                avatarVersion = avatarState.version,
                                avatarUrl = null,
                                size = 44.dp,
                                contentDescription = profileStrings.tapToEditProfileHint,
                                onClick = onOpenProfile,
                                modifier = Modifier.testTag("dashboard_avatar_button")
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "${strings.welcomePrefix}, ${displayName.substringBefore(" ")}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = strings.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = tier.displayName,
                            containerColor = colors.primarySoft,
                            contentColor = colors.primary
                        )
                    }

                    // 2. Primary Focus Card: Content Creation Hub
                    GlassCard(
                        highlighted = true,
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = colors.gold,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = strings.dashboardStudioBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.gold,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = strings.dashboardHeroTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = strings.dashboardHeroSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GradientPrimaryButton(
                                    text = strings.dashboardCreateContent,
                                    leadingIcon = Icons.Rounded.AutoAwesome,
                                    trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                    onClick = onOpenCreate,
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .testTag("dashboard_create_content_button")
                                )
                                OutlinedButton(
                                    onClick = onOpenCalendar,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.borderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = colors.textPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(50.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.navCalendar,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 3. Compact Monthly AI Generation Usage Card
                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            QuotaRadialGauge(
                                used = used,
                                limit = monthlyQuota,
                                size = 56.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.aiQuotaTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StatusBadge(
                                        label = strings.devPreviewBadge,
                                        containerColor = colors.elevatedSurface,
                                        contentColor = colors.textSecondary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { usageFraction },
                                    color = if (usageFraction >= 0.85f) colors.gold else colors.primary,
                                    trackColor = colors.border,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                Text(
                                    text = "${strings.dashboardQuotaUsedFmt.format(used, monthlyQuota)} · ${strings.aiQuotaSubtitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 4. Improved Active Brand Card
                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(16.dp),
                        onClick = onOpenBrands,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_manage_brands_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BrandLogoImage(
                                brandName = activeBrand?.businessName ?: "P",
                                logoFilePath = activeBrandLogoState?.filePath,
                                logoVersion = activeBrandLogoState?.version ?: 0L,
                                logoUrl = null,
                                size = 44.dp,
                                cornerRadius = 12.dp,
                                contentDescription = activeBrand?.businessName
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = strings.activeBrandLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                    StatusBadge(
                                        label = "$brandCount/$brandLimit",
                                        containerColor = colors.primarySoft,
                                        contentColor = colors.primary
                                    )
                                }
                                Text(
                                    text = activeBrand?.businessName ?: strings.noBrandYet,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (activeBrand != null) {
                                    Text(
                                        text = "${activeBrand.toneOfVoice} · ${activeBrand.preferredLanguage.uppercase()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = strings.manageBrandsAction,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // 4b. Workspace Scope Filter (defaults to active brand; All brands option available)
                    if (brands.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val allSelected = selectedBrandFilter == null
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (allSelected) colors.primarySoft else colors.elevatedSurface,
                                border = BorderStroke(1.dp, if (allSelected) colors.primary else colors.border),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onSelectBrandFilter(null) }
                                    .testTag("dashboard_brand_filter_all")
                            ) {
                                Text(
                                    text = studioStrings.allBrandsFilter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (allSelected) colors.primary else colors.textSecondary,
                                    fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                            brands.forEach { brand ->
                                val selected = selectedBrandFilter == brand.id
                                val logo = brandLogoLocalCache[brand.id]
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) colors.primarySoft else colors.elevatedSurface,
                                    border = BorderStroke(1.dp, if (selected) colors.primary else colors.border),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onSelectBrandFilter(brand.id) }
                                        .testTag("dashboard_brand_filter_${brand.id}")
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

                    // 5. Live Workspace Snapshot Counts (Real Firestore Data)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WorkspaceStatMiniCard(
                            label = strings.dashboardStatSavedPosts,
                            value = "$savedPostsCount",
                            onClick = onOpenLibrary,
                            modifier = Modifier.weight(1f)
                        )
                        WorkspaceStatMiniCard(
                            label = strings.dashboardStatCampaigns,
                            value = "$campaignsCount",
                            onClick = onOpenLibrary,
                            modifier = Modifier.weight(1f)
                        )
                        WorkspaceStatMiniCard(
                            label = strings.dashboardStatPlanned,
                            value = "$plannedDraftsCount",
                            onClick = onOpenCalendar,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 5b. Live Upcoming Drafts Preview (Real Firestore Data)
                    PreviewSectionHeader(
                        title = studioStrings.upcomingDraftsTitle,
                        actionLabel = studioStrings.viewAll,
                        onAction = onOpenCalendar
                    )
                    if (upcomingDrafts.isEmpty()) {
                        GlassCard(
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = onOpenCalendar,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = studioStrings.emptyUpcomingDrafts,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    } else {
                        upcomingDrafts.take(3).forEach { draft ->
                            UpcomingDraftPreviewRow(
                                draft = draft,
                                onClick = onOpenCalendar
                            )
                        }
                    }

                    // 5c. Live Recent Content Preview (Real Firestore Data)
                    PreviewSectionHeader(
                        title = studioStrings.recentContentTitle,
                        actionLabel = studioStrings.viewAll,
                        onAction = onOpenLibrary
                    )
                    if (recentPosts.isEmpty()) {
                        GlassCard(
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = onOpenCreate,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = studioStrings.emptyRecentPosts,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    } else {
                        recentPosts.take(3).forEach { post ->
                            RecentPostPreviewRow(
                                post = post,
                                onClick = onOpenLibrary
                            )
                        }
                    }

                    // 6. Workspace Shortcuts
                    Text(
                        text = strings.dashboardWorkspaceSection,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    WorkspaceLinkRow(
                        icon = Icons.Rounded.FolderCopy,
                        title = strings.dashboardLibraryTitle,
                        subtitle = strings.dashboardLibrarySubtitleFmt.format(savedPostsCount, campaignsCount),
                        tint = colors.primary,
                        containerColor = colors.primarySoft,
                        onClick = onOpenLibrary
                    )
                    WorkspaceLinkRow(
                        icon = Icons.Rounded.CalendarMonth,
                        title = strings.dashboardCalendarTitle,
                        subtitle = strings.dashboardCalendarSubtitleFmt.format(plannedDraftsCount),
                        tint = colors.gold,
                        containerColor = colors.goldSoft,
                        onClick = onOpenCalendar
                    )
                    WorkspaceLinkRow(
                        icon = Icons.Rounded.Palette,
                        title = strings.dashboardBrandsTitle,
                        subtitle = strings.dashboardBrandsSubtitle,
                        tint = colors.success,
                        containerColor = colors.successSoft,
                        onClick = onOpenBrands
                    )

                    // 7. Visually Restrained Demo Analytics Section (secondary hierarchy)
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
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconSquircle(
                                        icon = Icons.Rounded.Insights,
                                        tint = colors.textSecondary,
                                        containerColor = colors.elevatedSurface,
                                        size = 34.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = strings.demoChartTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = strings.demoChartSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted,
                                            maxLines = 2
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusBadge(
                                    label = strings.demoDataBadge,
                                    containerColor = colors.warningSoft,
                                    contentColor = colors.warning
                                )
                            }
                            DemoEngagementChart()
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun BrandMonogram(
    name: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "B"
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.primarySoft, shape)
            .border(1.dp, colors.primary.copy(alpha = 0.38f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleMedium,
            color = colors.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WorkspaceStatMiniCard(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    GlassCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WorkspaceLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit
) {
    val colors = PostPilotTheme.colors
    GlassCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconSquircle(
                icon = icon,
                tint = tint,
                containerColor = containerColor,
                size = 38.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PreviewSectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = PostPilotTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
        TextButton(onClick = onAction) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary
            )
        }
    }
}

@Composable
private fun UpcomingDraftPreviewRow(
    draft: CalendarPostRecord,
    onClick: () -> Unit
) {
    val colors = PostPilotTheme.colors
    val studioStrings = LocalStudioStrings.current
    val status = ContentStatus.fromKey(draft.status)
    val (statusLabel, statusBg, statusFg) = when (status) {
        ContentStatus.READY -> Triple(studioStrings.statusReady, colors.successSoft, colors.success)
        ContentStatus.PLANNED -> Triple(studioStrings.statusPlanned, colors.goldSoft, colors.gold)
        ContentStatus.DRAFT -> Triple(studioStrings.statusDraft, colors.primarySoft, colors.primary)
    }

    GlassCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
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
                    text = draft.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = draft.plannedDate,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun RecentPostPreviewRow(
    post: GeneratedContentRecord,
    onClick: () -> Unit
) {
    val colors = PostPilotTheme.colors
    val strings = LocalAppStrings.current
    GlassCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    label = post.platform.replaceFirstChar { it.uppercase() },
                    containerColor = colors.primarySoft,
                    contentColor = colors.primary
                )
                Text(
                    text = post.format.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
            Text(
                text = post.topic.ifBlank { strings.untitledPost },
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (post.mainCaption.isNotBlank()) {
                Text(
                    text = post.mainCaption,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
