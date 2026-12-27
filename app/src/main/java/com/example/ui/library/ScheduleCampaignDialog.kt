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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalStudioStrings
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CampaignRecord
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PlannedDatePickerField
import com.example.ui.theme.PostPilotTheme

@Composable
fun ScheduleCampaignDialog(
    campaign: CampaignRecord,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSchedule: (startDateIso: String) -> Unit
) {
    val s = LocalStudioStrings.current
    val appStrings = LocalAppStrings.current
    val colors = PostPilotTheme.colors
    val today = remember { CalendarDateUtils.todayIso() }
    val presets = remember(today, s) {
        listOf(
            s.presetToday to today,
            s.presetTomorrow to CalendarDateUtils.addDays(today, 1),
            s.presetPlus3Days to CalendarDateUtils.addDays(today, 3),
            s.presetNextMon to CalendarDateUtils.nextMondayIso(today)
        )
    }

    var startDate by remember(campaign.id) { mutableStateOf(today) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val dayCount = campaign.dailyPlan.size.coerceAtLeast(0)
    val previewEndDate = remember(startDate, dayCount) {
        if (CalendarDateUtils.isValidIsoDate(startDate) && dayCount > 0) {
            CalendarDateUtils.addDays(startDate, (dayCount - 1).coerceAtLeast(0))
        } else {
            null
        }
    }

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
                    text = s.scheduleCampaignTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = campaign.name.ifBlank { s.campaignPlanFallback },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = s.calendarInternalNotice,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (label, iso) ->
                        val selected = startDate.trim() == iso
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) colors.primarySoft else colors.elevatedSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) colors.primary else colors.border
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    startDate = iso
                                    errorText = null
                                }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.primary else colors.textSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                PlannedDatePickerField(
                    selectedDateIso = startDate,
                    label = s.startDateLabel,
                    confirmLabel = s.pickerOkLabel,
                    isError = errorText != null && !CalendarDateUtils.isValidIsoDate(startDate),
                    onDateSelected = { iso ->
                        startDate = iso
                        errorText = null
                    },
                    testTag = "schedule_campaign_date_input"
                )

                if (previewEndDate != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.elevatedSurface,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = String.format(s.plannedDraftsCountFmt, dayCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$startDate → $previewEndDate",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary
                            )
                        }
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error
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
                        text = s.scheduleCampaign,
                        isLoading = isBusy,
                        enabled = !isBusy && dayCount > 0,
                        onClick = {
                            if (!CalendarDateUtils.isValidIsoDate(startDate)) {
                                errorText = appStrings.errInvalidDate
                            } else {
                                onSchedule(startDate.trim())
                            }
                        },
                        modifier = Modifier
                            .weight(1.35f)
                            .testTag("schedule_campaign_confirm_button")
                    )
                }
            }
        }
    }
}
