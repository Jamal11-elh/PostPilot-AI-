package com.example.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CalendarPostInput
import com.example.core.model.CalendarPostRecord
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.SocialPlatform
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.create.StudioChipSelector
import com.example.ui.create.StudioTextField
import com.example.ui.theme.PostPilotTheme

@Composable
fun CalendarDraftDialog(
    initialDateIso: String,
    existingDraft: CalendarPostRecord? = null,
    prefillContent: GeneratedContentRecord? = null,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (CalendarPostInput) -> Unit,
    onUpdate: ((postId: String, title: String, caption: String, platform: SocialPlatform, plannedDate: String, status: ContentStatus) -> Unit)? = null
) {
    val s = LocalStudioStrings.current
    val appStrings = LocalAppStrings.current
    val colors = PostPilotTheme.colors
    val isEditing = existingDraft != null

    var title by remember(existingDraft, prefillContent) {
        mutableStateOf(
            existingDraft?.title
                ?: prefillContent?.topic?.ifBlank { prefillContent.hook.take(60) }
                ?: ""
        )
    }
    var caption by remember(existingDraft, prefillContent) {
        mutableStateOf(
            existingDraft?.caption
                ?: prefillContent?.let {
                    buildString {
                        if (it.hook.isNotBlank()) appendLine(it.hook)
                        append(it.mainCaption)
                        if (it.callToAction.isNotBlank()) appendLine().append(it.callToAction)
                    }.trim()
                }
                ?: ""
        )
    }
    var platform by remember(existingDraft, prefillContent) {
        mutableStateOf(
            SocialPlatform.fromKey(existingDraft?.platform ?: prefillContent?.platform)
                ?: SocialPlatform.INSTAGRAM
        )
    }
    var plannedDate by remember(existingDraft, initialDateIso) {
        mutableStateOf(existingDraft?.plannedDate ?: initialDateIso)
    }
    var status by remember(existingDraft) {
        mutableStateOf(ContentStatus.fromKey(existingDraft?.status ?: ContentStatus.PLANNED.key))
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassCard(
            highlighted = false,
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isEditing) s.editPlannedDraftTitle else s.calendarNewDraft,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = s.calendarInternalNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )

                StudioTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = s.draftTitleLabel,
                    placeholder = s.draftTitlePlaceholder,
                    testTag = "calendar_draft_title_input"
                )

                StudioTextField(
                    value = plannedDate,
                    onValueChange = {
                        plannedDate = it
                        errorText = null
                    },
                    label = s.plannedDateLabel,
                    placeholder = CalendarDateUtils.todayIso(),
                    testTag = "calendar_draft_date_input"
                )

                StudioChipSelector(
                    label = s.platformLabel,
                    items = SocialPlatform.entries,
                    selectedItem = platform,
                    itemLabel = { it.label },
                    onSelect = { platform = it },
                    tagPrefix = "calendar_platform"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContentStatus.entries.forEach { option ->
                        val selected = option == status
                        val label = when (option) {
                            ContentStatus.DRAFT -> s.statusDraft
                            ContentStatus.PLANNED -> s.statusPlanned
                            ContentStatus.READY -> s.statusReady
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) colors.primarySoft else colors.elevatedSurface,
                            border = BorderStroke(1.dp, if (selected) colors.primary else colors.border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { status = option }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.primary else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                StudioTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = s.captionNotesLabel,
                    placeholder = s.captionNotesPlaceholder,
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    testTag = "calendar_draft_caption_input"
                )

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(appStrings.cancel)
                    }
                    GradientPrimaryButton(
                        text = if (isEditing) appStrings.save else s.addToCalendar,
                        isLoading = isBusy,
                        enabled = !isBusy,
                        onClick = {
                            when {
                                title.isBlank() -> errorText = s.errDraftTitleRequired
                                !CalendarDateUtils.isValidIsoDate(plannedDate) ->
                                    errorText = appStrings.errInvalidDate
                                isEditing && existingDraft != null && onUpdate != null -> {
                                    onUpdate(
                                        existingDraft.id,
                                        title.trim(),
                                        caption.trim(),
                                        platform,
                                        plannedDate.trim(),
                                        status
                                    )
                                }
                                else -> {
                                    onSave(
                                        CalendarPostInput(
                                            title = title.trim(),
                                            caption = caption.trim(),
                                            platform = platform,
                                            plannedDate = plannedDate.trim(),
                                            status = status,
                                            linkedContentId = prefillContent?.id,
                                            linkedCampaignId = prefillContent?.campaignId
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("calendar_draft_save_button")
                    )
                }
            }
        }
    }
}
