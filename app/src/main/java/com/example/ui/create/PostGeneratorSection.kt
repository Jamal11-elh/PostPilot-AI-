package com.example.ui.create

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.core.model.ContentFormat
import com.example.core.model.ContentRequest
import com.example.core.model.GeneratedPostResult
import com.example.core.model.SocialPlatform
import com.example.core.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.IconSquircle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PostPilotTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostGeneratorSection(
    activeBrand: BrandProfile?,
    defaultLocale: AppLocale,
    postState: UiState<GeneratedPostResult?>,
    accuracyWarnings: List<AccuracyWarningCategory> = emptyList(),
    generationVersion: Int,
    savedPostId: String?,
    isSaving: Boolean,
    lastRequest: ContentRequest?,
    onGenerate: (ContentRequest) -> Unit,
    onUpdateDraft: (GeneratedPostResult) -> Unit,
    onSave: (ContentRequest, GeneratedPostResult) -> Unit,
    onCopyToast: (String) -> Unit,
    onScrollToResult: suspend (targetTopInRoot: Float) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val s = LocalStudioStrings.current
    val colors = PostPilotTheme.colors

    var selectedPlatform by rememberSaveable { mutableStateOf(SocialPlatform.INSTAGRAM) }
    var selectedFormat by rememberSaveable { mutableStateOf(ContentFormat.PROMOTIONAL) }
    var selectedLanguage by rememberSaveable(activeBrand?.id) {
        mutableStateOf(AppLocale.fromCode(activeBrand?.preferredLanguage ?: defaultLocale.code))
    }
    var topic by rememberSaveable { mutableStateOf("") }
    var productOrService by rememberSaveable { mutableStateOf("") }
    var audience by rememberSaveable(activeBrand?.id) { mutableStateOf(activeBrand?.audience.orEmpty()) }
    var tone by rememberSaveable(activeBrand?.id) { mutableStateOf(activeBrand?.toneOfVoice.orEmpty()) }
    var objective by rememberSaveable { mutableStateOf("") }
    var callToAction by rememberSaveable { mutableStateOf("") }
    var showMoreOptions by rememberSaveable { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var resultTopInRoot by remember { mutableFloatStateOf(0f) }

    val filledOptionalCount = remember(audience, tone, objective, callToAction) {
        listOf(audience, tone, objective, callToAction).count { it.isNotBlank() }
    }

    LaunchedEffect(generationVersion) {
        if (generationVersion > 0 && postState is UiState.Success && postState.data != null) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            delay(180L)
            if (resultTopInRoot > 0f) {
                onScrollToResult(resultTopInRoot)
            }
        }
    }

    val buildRequest: () -> ContentRequest = {
        ContentRequest(
            platform = selectedPlatform,
            format = selectedFormat,
            topic = topic.trim(),
            productOrService = productOrService.trim(),
            audience = audience.trim().ifEmpty { activeBrand?.audience.orEmpty() },
            tone = tone.trim().ifEmpty { activeBrand?.toneOfVoice ?: s.defaultToneFallback },
            language = selectedLanguage.code,
            objective = objective.trim(),
            callToAction = callToAction.trim()
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Input Composer Card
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
                        icon = Icons.Rounded.AutoAwesome,
                        tint = colors.gold,
                        containerColor = colors.goldSoft,
                        size = 38.dp
                    )
                    Column {
                        Text(
                            text = s.postTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = s.postSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                StudioChipSelector(
                    label = s.platformLabel,
                    items = SocialPlatform.entries,
                    selectedItem = selectedPlatform,
                    itemLabel = { it.label },
                    onSelect = { selectedPlatform = it },
                    tagPrefix = "post_platform"
                )

                StudioChipSelector(
                    label = s.formatLabel,
                    items = ContentFormat.entries,
                    selectedItem = selectedFormat,
                    itemLabel = { it.label },
                    onSelect = { selectedFormat = it },
                    tagPrefix = "post_format"
                )

                StudioChipSelector(
                    label = s.outputLanguageLabel,
                    items = AppLocale.entries,
                    selectedItem = selectedLanguage,
                    itemLabel = { it.nativeLabel },
                    onSelect = { selectedLanguage = it },
                    tagPrefix = "post_lang"
                )

                StudioTextField(
                    value = topic,
                    onValueChange = {
                        topic = it
                        if (validationError != null) validationError = null
                    },
                    label = s.topicLabel,
                    placeholder = s.topicPlaceholder,
                    testTag = "post_topic_input"
                )

                StudioTextField(
                    value = productOrService,
                    onValueChange = { productOrService = it },
                    label = s.productLabel,
                    placeholder = s.productPlaceholder,
                    testTag = "post_product_input"
                )

                StudioMoreOptionsSection(
                    expanded = showMoreOptions,
                    filledCount = filledOptionalCount,
                    onToggle = { showMoreOptions = !showMoreOptions },
                    testTag = "post_more_options_toggle"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioTextField(
                            value = audience,
                            onValueChange = { audience = it },
                            label = s.audienceLabel,
                            placeholder = s.audiencePlaceholder,
                            modifier = Modifier.weight(1f),
                            testTag = "post_audience_input"
                        )
                        StudioTextField(
                            value = tone,
                            onValueChange = { tone = it },
                            label = s.toneLabel,
                            placeholder = s.tonePlaceholder,
                            modifier = Modifier.weight(1f),
                            testTag = "post_tone_input"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioTextField(
                            value = objective,
                            onValueChange = { objective = it },
                            label = s.objectiveLabel,
                            placeholder = s.objectivePlaceholder,
                            modifier = Modifier.weight(1f),
                            testTag = "post_objective_input"
                        )
                        StudioTextField(
                            value = callToAction,
                            onValueChange = { callToAction = it },
                            label = s.ctaLabel,
                            placeholder = s.ctaPlaceholder,
                            modifier = Modifier.weight(1f),
                            testTag = "post_cta_input"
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
                    text = if (postState is UiState.Loading) s.generating else s.generatePost,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    isLoading = postState is UiState.Loading,
                    onClick = {
                        if (topic.isBlank() && productOrService.isBlank()) {
                            validationError = s.postValidationError
                        } else {
                            validationError = null
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onGenerate(buildRequest())
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_post_button")
                )
            }
        }

        // State Output Area
        when (postState) {
            is UiState.Loading -> {
                StudioGeneratingCard(
                    title = s.craftingCopyTitleFmt.format(selectedPlatform.label),
                    subtitle = s.craftingCopySubtitleFmt.format(activeBrand?.businessName ?: "PostPilot")
                )
            }
            is UiState.Error -> {
                StudioErrorCard(
                    message = postState.message,
                    onRetry = {
                        val req = lastRequest ?: buildRequest()
                        onGenerate(req)
                    }
                )
            }
            is UiState.Success -> {
                val result = postState.data
                if (result != null) {
                    val activeRequest = lastRequest ?: buildRequest()
                    // Keyed on generationVersion so editing hashtags never resets cursor/spaces mid-typing
                    var hashtagText by remember(generationVersion) {
                        mutableStateOf(result.hashtags.joinToString(" "))
                    }

                    // Anchor used for smooth auto-scroll after generation
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                resultTopInRoot = coords.positionInRoot().y
                            },
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioAccuracyWarningBanner(categories = accuracyWarnings)

                        // Header bar with status + Regenerate & Save
                        GlassCard(
                            highlighted = false,
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusBadge(
                                        label = activeRequest.platform.label,
                                        containerColor = colors.primarySoft,
                                        contentColor = colors.primary
                                    )
                                    StatusBadge(
                                        label = activeRequest.format.label,
                                        containerColor = colors.goldSoft,
                                        contentColor = colors.gold
                                    )
                                }
                                if (savedPostId != null) {
                                    StatusBadge(
                                        label = s.savedBadge,
                                        containerColor = colors.successSoft,
                                        contentColor = colors.success
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onGenerate(activeRequest) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.borderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("regenerate_post_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.regenerate)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val fullCopy = buildString {
                                            if (result.hook.isNotBlank()) appendLine(result.hook).appendLine()
                                            appendLine(result.mainCaption)
                                            if (result.callToAction.isNotBlank()) appendLine().appendLine(result.callToAction)
                                            if (result.hashtags.isNotEmpty()) appendLine().appendLine(result.hashtags.joinToString(" "))
                                        }.trim()
                                        clipboard.setText(AnnotatedString(fullCopy))
                                        onCopyToast(s.copyFullPostToast)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("copy_full_post_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.copyAll)
                                }
                            }

                            GradientPrimaryButton(
                                text = if (savedPostId != null) s.savedToFirestore else s.saveDraft,
                                leadingIcon = if (savedPostId != null) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkBorder,
                                isLoading = isSaving,
                                enabled = !isSaving && savedPostId == null,
                                onClick = { onSave(activeRequest, result) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_post_button")
                            )
                        }
                    }
                    }

                    // Editable structured cards
                    EditableOutputCard(
                        title = s.hookLabel,
                        icon = Icons.Rounded.Bolt,
                        accent = colors.gold,
                        accentContainer = colors.goldSoft,
                        value = result.hook,
                        singleLine = false,
                        minLines = 2,
                        onValueChange = { onUpdateDraft(result.copy(hook = it)) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(result.hook))
                            onCopyToast(s.copiedFmt.format(s.hookLabel))
                        }
                    )

                    EditableOutputCard(
                        title = s.mainCaptionLabel,
                        icon = Icons.Rounded.Description,
                        accent = colors.primary,
                        accentContainer = colors.primarySoft,
                        value = result.mainCaption,
                        singleLine = false,
                        minLines = 4,
                        onValueChange = { onUpdateDraft(result.copy(mainCaption = it)) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(result.mainCaption))
                            onCopyToast(s.copiedFmt.format(s.mainCaptionLabel))
                        }
                    )

                    EditableOutputCard(
                        title = s.altCaptionLabel,
                        icon = Icons.Rounded.AutoAwesome,
                        accent = colors.primary,
                        accentContainer = colors.primarySoft,
                        value = result.alternativeCaption,
                        singleLine = false,
                        minLines = 3,
                        onValueChange = { onUpdateDraft(result.copy(alternativeCaption = it)) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(result.alternativeCaption))
                            onCopyToast(s.copiedFmt.format(s.altCaptionLabel))
                        }
                    )

                    EditableOutputCard(
                        title = s.ctaLabel,
                        icon = Icons.Rounded.Campaign,
                        accent = colors.success,
                        accentContainer = colors.successSoft,
                        value = result.callToAction,
                        singleLine = false,
                        minLines = 2,
                        onValueChange = { onUpdateDraft(result.copy(callToAction = it)) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(result.callToAction))
                            onCopyToast(s.copiedFmt.format(s.ctaLabel))
                        }
                    )

                    // Hashtags Card with chips + editable input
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconSquircle(
                                        icon = Icons.Rounded.Tag,
                                        tint = colors.gold,
                                        containerColor = colors.goldSoft,
                                        size = 32.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = s.hashtagsLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(result.hashtags.joinToString(" ")))
                                        onCopyToast(s.copiedFmt.format(s.hashtagsLabel))
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = s.copyTargetFmt.format(s.hashtagsLabel),
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (result.hashtags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    result.hashtags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.elevatedSurface,
                                            border = BorderStroke(1.dp, colors.border)
                                        ) {
                                            Text(
                                                text = if (tag.startsWith("#")) tag else "#$tag",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            StudioTextField(
                                value = hashtagText,
                                onValueChange = { raw ->
                                    hashtagText = raw
                                    val parsed = raw.split(Regex("[\\s,]+"))
                                        .map { it.trim() }
                                        .filter { it.isNotEmpty() }
                                        .map { if (it.startsWith("#")) it else "#$it" }
                                        .distinct()
                                        .take(30)
                                    onUpdateDraft(result.copy(hashtags = parsed))
                                },
                                label = s.editHashtagsLabel,
                                placeholder = s.hashtagPlaceholder,
                                singleLine = false,
                                minLines = 2
                            )
                        }
                    }

                    EditableOutputCard(
                        title = s.visualConceptLabel,
                        icon = Icons.Rounded.Image,
                        accent = colors.gold,
                        accentContainer = colors.goldSoft,
                        value = result.visualConcept,
                        singleLine = false,
                        minLines = 3,
                        onValueChange = { onUpdateDraft(result.copy(visualConcept = it)) },
                        onCopy = {
                            clipboard.setText(AnnotatedString(result.visualConcept))
                            onCopyToast(s.copiedFmt.format(s.visualConceptLabel))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditableOutputCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    accentContainer: Color,
    value: String,
    singleLine: Boolean,
    minLines: Int,
    onValueChange: (String) -> Unit,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconSquircle(
                        icon = icon,
                        tint = accent,
                        containerColor = accentContainer,
                        size = 32.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = s.copyTargetFmt.format(title),
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            StudioTextField(
                value = value,
                onValueChange = onValueChange,
                label = s.editTargetFmt.format(title),
                placeholder = "",
                singleLine = singleLine,
                minLines = minLines,
                maxLines = 8
            )
        }
    }
}
