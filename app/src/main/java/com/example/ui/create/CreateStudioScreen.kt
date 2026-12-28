package com.example.ui.create

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ai.FirebasePostPilotAiService
import com.example.core.data.PostPilotRepository
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.SubscriptionRecord
import com.example.core.model.SubscriptionTier
import com.example.core.model.UsageRecord
import com.example.core.preferences.LocalAvatarState
import com.example.ui.components.AmbientAuroraBackground
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.GlassCard
import com.example.ui.components.IconSquircle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PostPilotTheme
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun CreateStudioScreen(
    uid: String,
    databaseId: String,
    activeBrand: BrandProfile?,
    activeBrandLogoState: LocalAvatarState? = null,
    subscription: SubscriptionRecord?,
    usage: UsageRecord?,
    selectedLocale: AppLocale,
    onOpenBrands: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val studioStrings = LocalStudioStrings.current
    val studioViewModel: CreateStudioViewModel = viewModel(
        key = "create_studio_$uid",
        factory = viewModelFactory {
            initializer {
                val repo = PostPilotRepository(FirebaseFirestore.getInstance(databaseId))
                val aiService = FirebasePostPilotAiService()
                CreateStudioViewModel(
                    aiService = aiService,
                    repository = repo,
                    initialStrings = studioStrings,
                    savedStateHandle = createSavedStateHandle()
                )
            }
        }
    )

    LaunchedEffect(studioStrings) {
        studioViewModel.updateStrings(studioStrings)
    }

    val selectedMode by studioViewModel.selectedMode.collectAsStateWithLifecycle()
    val postState by studioViewModel.postState.collectAsStateWithLifecycle()
    val photoState by studioViewModel.photoState.collectAsStateWithLifecycle()
    val selectedPhoto by studioViewModel.selectedPhoto.collectAsStateWithLifecycle()
    val photoErrorCanRetry by studioViewModel.photoErrorCanRetry.collectAsStateWithLifecycle()
    val campaignState by studioViewModel.campaignState.collectAsStateWithLifecycle()
    val postAccuracyWarnings by studioViewModel.postAccuracyWarnings.collectAsStateWithLifecycle()
    val photoAccuracyWarnings by studioViewModel.photoAccuracyWarnings.collectAsStateWithLifecycle()
    val campaignAccuracyWarnings by studioViewModel.campaignAccuracyWarnings.collectAsStateWithLifecycle()
    val isSaving by studioViewModel.isSaving.collectAsStateWithLifecycle()
    val savedPostId by studioViewModel.savedPostId.collectAsStateWithLifecycle()
    val postGenerationVersion by studioViewModel.postGenerationVersion.collectAsStateWithLifecycle()
    val photoGenerationVersion by studioViewModel.photoGenerationVersion.collectAsStateWithLifecycle()
    val campaignGenerationVersion by studioViewModel.campaignGenerationVersion.collectAsStateWithLifecycle()
    val savedCampaignId by studioViewModel.savedCampaignId.collectAsStateWithLifecycle()
    val lastPostRequest by studioViewModel.lastPostRequest.collectAsStateWithLifecycle()
    val lastCampaignRequest by studioViewModel.lastCampaignRequest.collectAsStateWithLifecycle()
    val feedbackMessage by studioViewModel.feedbackMessage.collectAsStateWithLifecycle()
    val colors = PostPilotTheme.colors
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var listTopInRoot by remember { mutableFloatStateOf(0f) }
    val scrollTopMarginPx = remember(density) { with(density) { 12.dp.toPx() } }

    val scrollToResult: suspend (Float) -> Unit = { targetTopInRoot ->
        val delta = targetTopInRoot - listTopInRoot - scrollTopMarginPx
        if (delta > 8f) {
            listState.animateScrollBy(delta)
        }
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            onShowMessage(msg)
            studioViewModel.clearFeedback()
        }
    }

    val tier = subscription?.resolvedTier ?: SubscriptionTier.FREE
    val monthlyQuota = (subscription?.monthlyQuota ?: tier.monthlyQuota.toLong()).coerceAtLeast(1L)
    val used = (usage?.generationsUsed ?: 0L).coerceAtLeast(0L)
    val quotaReached = used >= monthlyQuota

    AmbientAuroraBackground(modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    listTopInRoot = coords.positionInRoot().y
                },
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                                text = studioStrings.studioTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = studioStrings.studioSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = studioStrings.studioLiveBadge,
                            containerColor = colors.goldSoft,
                            contentColor = colors.gold
                        )
                    }

                    // Active Brand Context Strip
                    GlassCard(
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        onClick = onOpenBrands,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_active_brand_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BrandLogoImage(
                                brandName = activeBrand?.businessName ?: "P",
                                logoFilePath = activeBrandLogoState?.filePath,
                                logoVersion = activeBrandLogoState?.version ?: 0L,
                                logoUrl = null,
                                size = 28.dp,
                                cornerRadius = 8.dp,
                                contentDescription = activeBrand?.businessName
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeBrand?.businessName ?: studioStrings.noBrandSelected,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeBrand?.toneOfVoice ?: studioStrings.tapToConfigureVoice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Honest Quota Preview Note when quota reached
                    if (quotaReached) {
                        GlassCard(
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(14.dp),
                            accentBorder = Brush.verticalGradient(
                                listOf(colors.warning.copy(alpha = 0.7f), colors.warning.copy(alpha = 0.25f))
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IconSquircle(
                                    icon = Icons.Rounded.Info,
                                    tint = colors.warning,
                                    containerColor = colors.warningSoft,
                                    size = 32.dp
                                )
                                Text(
                                    text = studioStrings.previewQuotaNoteFmt.format(used, monthlyQuota),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Segmented Mode Switcher
                    StudioModeSwitcher(
                        selectedMode = selectedMode,
                        onSelect = { studioViewModel.selectMode(it) }
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    when (selectedMode) {
                        CreateStudioMode.POST -> PostGeneratorSection(
                            activeBrand = activeBrand,
                            defaultLocale = selectedLocale,
                            postState = postState,
                            accuracyWarnings = postAccuracyWarnings,
                            generationVersion = postGenerationVersion,
                            savedPostId = savedPostId,
                            isSaving = isSaving,
                            lastRequest = lastPostRequest,
                            onGenerate = { req -> studioViewModel.generatePost(req, activeBrand) },
                            onUpdateDraft = { updated -> studioViewModel.updatePostDraft(updated) },
                            onSave = { req, result ->
                                studioViewModel.savePost(activeBrand?.id, req, result)
                            },
                            onCopyToast = onShowMessage,
                            onScrollToResult = scrollToResult
                        )
                        CreateStudioMode.PHOTO -> PhotoAssistantSection(
                            activeBrand = activeBrand,
                            defaultLocale = selectedLocale,
                            selectedPhoto = selectedPhoto,
                            photoState = photoState,
                            photoErrorCanRetry = photoErrorCanRetry,
                            accuracyWarnings = photoAccuracyWarnings,
                            generationVersion = photoGenerationVersion,
                            onRestorePhoto = { ctx -> studioViewModel.restorePhotoIfNeeded(ctx) },
                            onPhotoSelected = { ctx, uri -> studioViewModel.onPhotoSelected(ctx, uri) },
                            onClearPhoto = { ctx -> studioViewModel.clearSelectedPhoto(ctx) },
                            onAnalyze = { ctx, note, lang ->
                                studioViewModel.analyzeSelectedPhoto(ctx, note, lang, activeBrand)
                            },
                            onCopyToast = onShowMessage,
                            onScrollToResult = scrollToResult
                        )
                        CreateStudioMode.CAMPAIGN -> CampaignGeneratorSection(
                            activeBrand = activeBrand,
                            defaultLocale = selectedLocale,
                            campaignState = campaignState,
                            accuracyWarnings = campaignAccuracyWarnings,
                            generationVersion = campaignGenerationVersion,
                            savedCampaignId = savedCampaignId,
                            isSaving = isSaving,
                            lastRequest = lastCampaignRequest,
                            onGenerate = { req -> studioViewModel.generateCampaign(req, activeBrand) },
                            onSave = { req, result ->
                                studioViewModel.saveCampaign(activeBrand?.id, req, result)
                            },
                            onCopyToast = onShowMessage,
                            onScrollToResult = scrollToResult
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun StudioModeSwitcher(
    selectedMode: CreateStudioMode,
    onSelect: (CreateStudioMode) -> Unit
) {
    val studioStrings = LocalStudioStrings.current
    val colors = PostPilotTheme.colors
    val entries: List<Triple<CreateStudioMode, String, ImageVector>> = remember(studioStrings) {
        listOf(
            Triple(CreateStudioMode.POST, studioStrings.tabPost, Icons.Rounded.AutoAwesome),
            Triple(CreateStudioMode.PHOTO, studioStrings.tabPhoto, Icons.Rounded.PhotoCamera),
            Triple(CreateStudioMode.CAMPAIGN, studioStrings.tabCampaign, Icons.Rounded.RocketLaunch)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.elevatedSurface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        entries.forEach { (mode, label, icon) ->
            val selected = mode == selectedMode
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(shape)
                    .background(
                        color = if (selected) colors.primary else Color.Transparent,
                        shape = shape
                    )
                    .clickable { onSelect(mode) }
                    .testTag("studio_tab_${mode.name.lowercase()}")
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) colors.onPrimary else colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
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
    }
}
