package com.example.ui.library

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.create.StudioTextField
import com.example.ui.theme.PostPilotTheme

@Composable
fun LibraryEditPostDialog(
    post: GeneratedContentRecord,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        hook: String,
        mainCaption: String,
        alternativeCaption: String,
        callToAction: String,
        hashtags: List<String>,
        visualConcept: String,
        status: ContentStatus
    ) -> Unit
) {
    val s = LocalStudioStrings.current
    val appStrings = LocalAppStrings.current
    val colors = PostPilotTheme.colors
    var hook by remember(post.id) { mutableStateOf(post.hook) }
    var mainCaption by remember(post.id) { mutableStateOf(post.mainCaption) }
    var altCaption by remember(post.id) { mutableStateOf(post.alternativeCaption) }
    var cta by remember(post.id) { mutableStateOf(post.callToAction) }
    var hashtagsRaw by remember(post.id) { mutableStateOf(post.hashtags.joinToString(" ")) }
    var visualConcept by remember(post.id) { mutableStateOf(post.visualConcept) }
    var status by remember(post.id) { mutableStateOf(ContentStatus.fromKey(post.status)) }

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
                    text = post.topic.ifBlank { s.editSavedPostTitle },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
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
                    value = hook,
                    onValueChange = { hook = it },
                    label = s.hookLabel,
                    placeholder = "",
                    singleLine = false,
                    minLines = 2
                )
                StudioTextField(
                    value = mainCaption,
                    onValueChange = { mainCaption = it },
                    label = s.mainCaptionLabel,
                    placeholder = "",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 7
                )
                StudioTextField(
                    value = altCaption,
                    onValueChange = { altCaption = it },
                    label = s.altCaptionLabel,
                    placeholder = "",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 6
                )
                StudioTextField(
                    value = cta,
                    onValueChange = { cta = it },
                    label = s.ctaLabel,
                    placeholder = "",
                    singleLine = false,
                    minLines = 1
                )
                StudioTextField(
                    value = hashtagsRaw,
                    onValueChange = { hashtagsRaw = it },
                    label = s.hashtagsLabel,
                    placeholder = s.hashtagPlaceholder,
                    singleLine = false,
                    minLines = 2
                )
                StudioTextField(
                    value = visualConcept,
                    onValueChange = { visualConcept = it },
                    label = s.visualConceptLabel,
                    placeholder = "",
                    singleLine = false,
                    minLines = 2
                )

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
                        text = appStrings.save,
                        isLoading = isBusy,
                        enabled = !isBusy,
                        onClick = {
                            val parsedTags = hashtagsRaw.split(Regex("[\\s,]+"))
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .map { if (it.startsWith("#")) it else "#$it" }
                                .distinct()
                                .take(30)
                            onSave(
                                hook,
                                mainCaption,
                                altCaption,
                                cta,
                                parsedTags,
                                visualConcept,
                                status
                            )
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("library_edit_save_button")
                    )
                }
            }
        }
    }
}
