package com.example.ui.create

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.ai.AccuracyWarningCategory
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.PhotoAnalysisResult
import com.example.core.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.IconSquircle
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PostPilotTheme
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun PhotoAssistantSection(
    activeBrand: BrandProfile?,
    defaultLocale: AppLocale,
    selectedPhoto: SelectedPhotoState,
    photoState: UiState<PhotoAnalysisResult?>,
    photoErrorCanRetry: Boolean = true,
    accuracyWarnings: List<AccuracyWarningCategory> = emptyList(),
    generationVersion: Int = 0,
    onRestorePhoto: (Context) -> Unit,
    onPhotoSelected: (Context, Uri) -> Unit,
    onClearPhoto: (Context) -> Unit,
    onAnalyze: (Context, String, String) -> Unit,
    onCopyToast: (String) -> Unit,
    onScrollToResult: suspend (targetTopInRoot: Float) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val s = LocalStudioStrings.current
    val colors = PostPilotTheme.colors

    var contextNote by rememberSaveable { mutableStateOf("") }
    var showMoreOptions by rememberSaveable { mutableStateOf(false) }
    var resultTopInRoot by remember { mutableFloatStateOf(0f) }
    var selectedLanguage by rememberSaveable(activeBrand?.id) {
        mutableStateOf(AppLocale.fromCode(activeBrand?.preferredLanguage ?: defaultLocale.code))
    }

    LaunchedEffect(Unit) {
        onRestorePhoto(context)
    }

    LaunchedEffect(generationVersion) {
        if (generationVersion > 0 && photoState is UiState.Success && photoState.data != null) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            delay(180L)
            if (resultTopInRoot > 0f) {
                onScrollToResult(resultTopInRoot)
            }
        }
    }

    // Zero-permission Android Photo Picker (Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(context, uri)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Picker & Input Card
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
                        icon = Icons.Rounded.PhotoCamera,
                        tint = colors.gold,
                        containerColor = colors.goldSoft,
                        size = 38.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.photoTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = s.photoSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                // Ethical Grounding Notice
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.successSoft.copy(alpha = 0.85f))
                        .border(1.dp, colors.success.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = colors.success,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = s.photoEthicalNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.success,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Image preview from unaltered app-private cached copy or pick box
                val cachedPath = selectedPhoto.filePath
                val cachedFile = remember(cachedPath, selectedPhoto.version) {
                    cachedPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                }
                if (cachedFile != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.background)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    ) {
                        val imageRequest = remember(cachedFile.absolutePath, selectedPhoto.version) {
                            ImageRequest.Builder(context)
                                .data(cachedFile)
                                .memoryCacheKey("${cachedFile.name}_${selectedPhoto.version}")
                                .diskCacheKey("${cachedFile.name}_${selectedPhoto.version}")
                                .crossfade(true)
                                .build()
                        }
                        AsyncImage(
                            model = imageRequest,
                            contentDescription = s.photoContentDesc,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                        StatusBadge(
                            label = s.originalUnaltered,
                            containerColor = colors.surface.copy(alpha = 0.9f),
                            contentColor = colors.primary,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.borderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                            modifier = Modifier.testTag("change_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.changePhoto)
                        }
                        OutlinedButton(
                            onClick = { onClearPhoto(context) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
                            modifier = Modifier.testTag("remove_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.removePhotoLabel)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.elevatedSurface.copy(alpha = 0.7f))
                            .border(
                                width = 1.dp,
                                color = colors.border,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("pick_photo_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            IconSquircle(
                                icon = Icons.Rounded.AddPhotoAlternate,
                                tint = colors.primary,
                                containerColor = colors.primarySoft,
                                size = 48.dp
                            )
                            Text(
                                text = s.pickPhoto,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = s.photoPreviewNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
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
                    tagPrefix = "photo_lang"
                )

                StudioMoreOptionsSection(
                    expanded = showMoreOptions,
                    filledCount = if (contextNote.isNotBlank()) 1 else 0,
                    onToggle = { showMoreOptions = !showMoreOptions },
                    testTag = "photo_more_options_toggle"
                ) {
                    StudioTextField(
                        value = contextNote,
                        onValueChange = { contextNote = it },
                        label = s.contextNoteLabel,
                        placeholder = s.photoContextPlaceholder,
                        singleLine = false,
                        minLines = 2,
                        testTag = "photo_context_input"
                    )
                }

                val canAnalyze = selectedPhoto.hasPhoto &&
                    !selectedPhoto.isCopying &&
                    photoState !is UiState.Loading

                GradientPrimaryButton(
                    text = if (photoState is UiState.Loading || selectedPhoto.isCopying) s.analyzing else s.analyzePhoto,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    enabled = canAnalyze,
                    isLoading = photoState is UiState.Loading || selectedPhoto.isCopying,
                    onClick = {
                        if (selectedPhoto.hasPhoto) {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onAnalyze(context, contextNote, selectedLanguage.code)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analyze_photo_button")
                )
            }
        }

        // State Output Area
        when (photoState) {
            is UiState.Loading -> {
                StudioGeneratingCard(
                    title = s.photoLoadingTitle,
                    subtitle = s.photoLoadingSubtitle
                )
            }
            is UiState.Error -> {
                StudioErrorCard(
                    message = photoState.message,
                    onRetry = {
                        if (photoErrorCanRetry && selectedPhoto.hasPhoto) {
                            onAnalyze(context, contextNote, selectedLanguage.code)
                        } else {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    }
                )
            }
            is UiState.Success -> {
                val result = photoState.data
                if (result != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                resultTopInRoot = coords.positionInRoot().y
                            },
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioAccuracyWarningBanner(categories = accuracyWarnings)

                        StudioBulletOutputCard(
                            title = s.visibleTraitsLabel,
                            items = result.visibleCharacteristics,
                            icon = Icons.Rounded.Visibility,
                            accent = colors.success,
                            accentContainer = colors.successSoft,
                            onCopyAll = {
                                clipboard.setText(AnnotatedString(result.visibleCharacteristics.joinToString("\n• ", prefix = "• ")))
                                onCopyToast(s.copiedFmt.format(s.visibleTraitsLabel))
                            }
                        )
                    }

                    StudioBulletOutputCard(
                        title = s.descriptionsLabel,
                        items = result.productDescriptions,
                        icon = Icons.Rounded.Description,
                        accent = colors.gold,
                        accentContainer = colors.goldSoft,
                        onCopyAll = {
                            clipboard.setText(AnnotatedString(result.productDescriptions.joinToString("\n\n")))
                            onCopyToast(s.copiedFmt.format(s.descriptionsLabel))
                        }
                    )

                    StudioBulletOutputCard(
                        title = s.adConceptsLabel,
                        items = result.advertisingConcepts,
                        icon = Icons.Rounded.Campaign,
                        accent = colors.primary,
                        accentContainer = colors.primarySoft,
                        onCopyAll = {
                            clipboard.setText(AnnotatedString(result.advertisingConcepts.joinToString("\n\n")))
                            onCopyToast(s.copiedFmt.format(s.adConceptsLabel))
                        }
                    )

                    StudioBulletOutputCard(
                        title = s.promoCaptionsLabel,
                        items = result.promotionalCaptions,
                        icon = Icons.Rounded.AutoAwesome,
                        accent = colors.primary,
                        accentContainer = colors.primarySoft,
                        onCopyAll = {
                            clipboard.setText(AnnotatedString(result.promotionalCaptions.joinToString("\n\n")))
                            onCopyToast(s.copiedFmt.format(s.promoCaptionsLabel))
                        }
                    )

                    StudioBulletOutputCard(
                        title = s.contentIdeasLabel,
                        items = result.contentIdeas,
                        icon = Icons.Rounded.Lightbulb,
                        accent = colors.gold,
                        accentContainer = colors.goldSoft,
                        onCopyAll = {
                            clipboard.setText(AnnotatedString(result.contentIdeas.joinToString("\n• ", prefix = "• ")))
                            onCopyToast(s.copiedFmt.format(s.contentIdeasLabel))
                        }
                    )

                    if (result.shortVideoScript.isNotBlank()) {
                        StudioCopyCard(
                            title = s.shortVideoScriptLabel,
                            body = result.shortVideoScript,
                            icon = Icons.Rounded.Videocam,
                            accent = colors.primary,
                            accentContainer = colors.primarySoft,
                            onCopy = {
                                clipboard.setText(AnnotatedString(result.shortVideoScript))
                                onCopyToast(s.copiedFmt.format(s.shortVideoScriptLabel))
                            }
                        )
                    }

                    StudioBulletOutputCard(
                        title = s.shotListLabel,
                        items = result.visualShotList,
                        icon = Icons.Rounded.PhotoCamera,
                        accent = colors.success,
                        accentContainer = colors.successSoft,
                        onCopyAll = {
                            clipboard.setText(AnnotatedString(result.visualShotList.joinToString("\n• ", prefix = "• ")))
                            onCopyToast(s.copiedFmt.format(s.shotListLabel))
                        }
                    )
                }
            }
        }
    }
}
