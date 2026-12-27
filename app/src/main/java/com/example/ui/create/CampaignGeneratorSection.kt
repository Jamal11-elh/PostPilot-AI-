package com.example.ui.create

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ai.AccuracyWarningCategory
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.CampaignDayPlan
import com.example.core.model.CampaignRequest
import com.example.core.model.GeneratedCampaignResult
import com.example.core.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.IconSquircle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PostPilotTheme
import kotlinx.coroutines.delay

@Composable
fun CampaignGeneratorSection(
    activeBrand: BrandProfile?,
    defaultLocale: AppLocale,
    campaignState: UiState<GeneratedCampaignResult?>,
    accuracyWarnings: List<AccuracyWarningCategory> = emptyList(),
    generationVersion: Int = 0,
    savedCampaignId: String?,
    isSaving: Boolean,
    lastRequest: CampaignRequest?,
    onGenerate: (CampaignRequest) -> Unit,
    onSave: (CampaignRequest, GeneratedCampaignResult) -> Unit,
    onCopyToast: (String) -> Unit,
    onScrollToResult: suspend (targetTopInRoot: Float) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val s = LocalStudioStrings.current
    val colors = PostPilotTheme.colors

    var objective by rememberSaveable { mutableStateOf("") }
    var productOrService by rememberSaveable { mutableStateOf("") }
    var audience by rememberSaveable(activeBrand?.id) { mutableStateOf(activeBrand?.audience.orEmpty()) }
    var tone by rememberSaveable(activeBrand?.id) { mutableStateOf(activeBrand?.toneOfVoice.orEmpty()) }
    var showMoreOptions by rememberSaveable { mutableStateOf(false) }
    var resultTopInRoot by remember { mutableFloatStateOf(0f) }
    var durationDays by rememberSaveable { mutableIntStateOf(7) }
    var selectedLanguage by rememberSaveable(activeBrand?.id) {
        mutableStateOf(AppLocale.fromCode(activeBrand?.preferredLanguage ?: defaultLocale.code))
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val filledOptionalCount = remember(audience, tone) {
        listOf(audience, tone).count { it.isNotBlank() }
    }

    LaunchedEffect(generationVersion) {
        if (generationVersion > 0 && campaignState is UiState.Success && campaignState.data != null) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            delay(180L)
            if (resultTopInRoot > 0f) {
                onScrollToResult(resultTopInRoot)
            }
        }
    }

    val buildRequest: () -> CampaignRequest = {
        CampaignRequest(
            objective = objective.trim(),
            productOrService = productOrService.trim(),
            durationDays = durationDays.coerceIn(3, 14),
            audience = audience.trim().ifEmpty { activeBrand?.audience.orEmpty() },
            tone = tone.trim().ifEmpty { activeBrand?.toneOfVoice ?: s.defaultCampaignToneFallback },
            language = selectedLanguage.code
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Campaign Builder Form
        GlassCard(
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconSquircle(
                        icon = Icons.Rounded.RocketLaunch,
                        tint = colors.primary,
                        containerColor = colors.primarySoft,
                        size = 38.dp
                    )
                    Column {
                        Text(
                            text = s.campaignTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = s.campaignSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                // Duration Stepper (48.dp touch targets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.elevatedSurface)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = s.campaignDurationLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = s.campaignDaysRecommendedFmt.format(durationDays),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (durationDays > 3) durationDays-- },
                            enabled = durationDays > 3,
                            modifier = Modifier.testTag("campaign_days_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = s.campaignDecreaseDays,
                                tint = if (durationDays > 3) colors.primary else colors.textMuted
                            )
                        }
                        Text(
                            text = "$durationDays",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (durationDays < 14) durationDays++ },
                            enabled = durationDays < 14,
                            modifier = Modifier.testTag("campaign_days_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = s.campaignIncreaseDays,
                                tint = if (durationDays < 14) colors.primary else colors.textMuted
                            )
                        }
                    }
                }

                StudioChipSelector(
                    label = s.outputLanguageLabel,
                    items = AppLocale.entries,
                    selectedItem = selectedLanguage,
                    itemLabel = { it.nativeLabel },
                    onSelect = { selectedLanguage = it },
                    tagPrefix = "campaign_lang"
                )

                StudioTextField(
                    value = objective,
                    onValueChange = {
                        objective = it
                        if (validationError != null) validationError = null
                    },
                    label = s.campaignObjectiveLabel,
                    placeholder = s.campaignObjectivePlaceholder,
                    testTag = "campaign_objective_input"
                )

                StudioTextField(
                    value = productOrService,
                    onValueChange = {
                        productOrService = it
                        if (validationError != null) validationError = null
                    },
                    label = "${s.productLabel} *",
                    placeholder = s.campaignProductPlaceholder,
                    testTag = "campaign_product_input"
                )

                StudioMoreOptionsSection(
                    expanded = showMoreOptions,
                    filledCount = filledOptionalCount,
                    onToggle = { showMoreOptions = !showMoreOptions },
                    testTag = "campaign_more_options_toggle"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioTextField(
                            value = audience,
                            onValueChange = { audience = it },
                            label = s.audienceLabel,
                            placeholder = s.campaignAudiencePlaceholder,
                            modifier = Modifier.weight(1f),
                            testTag = "campaign_audience_input"
                        )
                        StudioTextField(
                            value = tone,
                            onValueChange = { tone = it },
                            label = s.toneLabel,
                            placeholder = s.campaignTonePlaceholder,
                            modifier = Modifier.weight(1f),
                            testTag = "campaign_tone_input"
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                GradientPrimaryButton(
                    text = if (campaignState is UiState.Loading) s.buildingPlan else "${s.generateCampaign} ($durationDays)",
                    leadingIcon = Icons.Rounded.RocketLaunch,
                    isLoading = campaignState is UiState.Loading,
                    onClick = {
                        if (objective.isBlank() || productOrService.isBlank()) {
                            validationError = s.campaignValidationError
                        } else {
                            validationError = null
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onGenerate(buildRequest())
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_campaign_button")
                )
            }
        }

        // State Output Area
        when (campaignState) {
            is UiState.Loading -> {
                StudioGeneratingCard(
                    title = s.campaignLoadingTitleFmt.format(durationDays),
                    subtitle = s.campaignLoadingSubtitle
                )
            }
            is UiState.Error -> {
                StudioErrorCard(
                    message = campaignState.message,
                    onRetry = {
                        onGenerate(lastRequest ?: buildRequest())
                    }
                )
            }
            is UiState.Success -> {
                val result = campaignState.data
                if (result != null) {
                    val activeReq = lastRequest ?: buildRequest()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                resultTopInRoot = coords.positionInRoot().y
                            },
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioAccuracyWarningBanner(categories = accuracyWarnings)

                        // Overview Banner + Save CTA
                        GlassCard(
                            highlighted = false,
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(
                                    label = s.campaignPlanBadgeFmt.format(result.durationDays),
                                    containerColor = colors.goldSoft,
                                    contentColor = colors.gold
                                )
                                if (savedCampaignId != null) {
                                    StatusBadge(
                                        label = s.savedBadge,
                                        containerColor = colors.successSoft,
                                        contentColor = colors.success
                                    )
                                }
                            }
                            Text(
                                text = result.name.ifBlank { s.campaignPlanFallback },
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = result.concept,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            GradientPrimaryButton(
                                text = if (savedCampaignId != null) s.campaignSaved else s.saveCampaign,
                                leadingIcon = if (savedCampaignId != null) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkBorder,
                                isLoading = isSaving,
                                enabled = !isSaving && savedCampaignId == null,
                                onClick = { onSave(activeReq, result) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_campaign_button")
                            )
                        }
                    }
                    }

                    // Daily Timeline Cards
                    result.dailyPlan.forEach { day ->
                        CampaignDayCard(
                            plan = day,
                            onCopy = {
                                val text = buildString {
                                    appendLine("${s.campaignDayLabelFmt.format(day.day)}: ${day.title} (${day.platform.uppercase()})")
                                    if (day.idea.isNotBlank()) appendLine("${s.campaignIdeaPrefix}: ${day.idea}")
                                    appendLine()
                                    appendLine(day.caption)
                                    if (day.callToAction.isNotBlank()) appendLine().appendLine("${s.campaignCtaPrefix}: ${day.callToAction}")
                                    if (day.visualDirection.isNotBlank()) appendLine("${s.campaignVisualPrefix}: ${day.visualDirection}")
                                }.trim()
                                clipboard.setText(AnnotatedString(text))
                                onCopyToast(s.copiedFmt.format(s.campaignDayLabelFmt.format(day.day)))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CampaignDayCard(
    plan: CampaignDayPlan,
    onCopy: () -> Unit
) {
    val colors = PostPilotTheme.colors
    val s = LocalStudioStrings.current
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${s.campaignDayShortPrefix}${plan.day}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = plan.title.ifBlank { s.campaignDayLabelFmt.format(plan.day) },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.primarySoft,
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = plan.platform.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = s.copyTargetFmt.format(s.campaignDayLabelFmt.format(plan.day)),
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (plan.idea.isNotBlank()) {
                Text(
                    text = plan.idea,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                    fontWeight = FontWeight.Medium
                )
            }
            if (plan.caption.isNotBlank()) {
                Text(
                    text = plan.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
            }
            if (plan.callToAction.isNotBlank()) {
                Text(
                    text = "${s.campaignCtaPrefix}: ${plan.callToAction}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.success,
                    fontWeight = FontWeight.Medium
                )
            }
            if (plan.visualDirection.isNotBlank()) {
                Text(
                    text = "${s.campaignVisualPrefix}: ${plan.visualDirection}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}
