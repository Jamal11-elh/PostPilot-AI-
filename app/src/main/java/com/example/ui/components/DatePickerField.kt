package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.model.CalendarDateUtils
import com.example.ui.theme.PostPilotTheme
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure UTC date-only conversion helpers for Material 3 [DatePicker].
 * Material 3 DatePicker represents calendar days as UTC midnight epoch milliseconds;
 * using UTC explicitly avoids ±1 day off-by-one shifts across negative/positive time zones.
 */
object PlannedDatePickerUtils {
    private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

    fun isoDateToUtcMillis(isoDate: String): Long? {
        if (!CalendarDateUtils.isValidIsoDate(isoDate)) return null
        val parts = isoDate.trim().split("-")
        val year = parts[0].toInt()
        val month1Based = parts[1].toInt()
        val day = parts[2].toInt()
        return Calendar.getInstance(UTC_TZ).apply {
            clear()
            set(year, month1Based - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun utcMillisToIsoDate(utcMillis: Long): String {
        val cal = Calendar.getInstance(UTC_TZ).apply {
            timeInMillis = utcMillis
        }
        return CalendarDateUtils.formatIsoDate(
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun initialPickerMillis(currentIso: String, todayIso: String = CalendarDateUtils.todayIso()): Long {
        return isoDateToUtcMillis(currentIso)
            ?: isoDateToUtcMillis(todayIso)
            ?: System.currentTimeMillis()
    }
}

/**
 * Read-only, date-only field that opens a themed Material 3 [DatePickerDialog].
 * Always saves and displays ISO YYYY-MM-DD strings without exposing the soft keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannedDatePickerField(
    selectedDateIso: String,
    label: String,
    confirmLabel: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    testTag: String? = null
) {
    val colors = PostPilotTheme.colors
    val appStrings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var showDialog by remember { mutableStateOf(false) }

    val displayValue = selectedDateIso.trim().ifEmpty { CalendarDateUtils.todayIso() }
    val fieldShape = RoundedCornerShape(12.dp)
    val baseModifier = modifier.fillMaxWidth()
    val taggedModifier = if (testTag != null) baseModifier.testTag(testTag) else baseModifier

    Column(
        modifier = taggedModifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isError) colors.error else colors.textSecondary,
            fontWeight = FontWeight.Medium
        )
        Surface(
            shape = fieldShape,
            color = colors.elevatedSurface,
            border = BorderStroke(
                width = 1.dp,
                color = if (isError) colors.error else colors.borderStrong
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(fieldShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "$label: $displayValue"
                }
                .clickable {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    showDialog = true
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showDialog) {
        val initialMillis = remember(displayValue) {
            PlannedDatePickerUtils.initialPickerMillis(displayValue)
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis
        )
        val pickerColors = DatePickerDefaults.colors(
            containerColor = colors.surface,
            titleContentColor = colors.textSecondary,
            headlineContentColor = colors.textPrimary,
            weekdayContentColor = colors.textMuted,
            subheadContentColor = colors.textPrimary,
            navigationContentColor = colors.textPrimary,
            yearContentColor = colors.textSecondary,
            disabledYearContentColor = colors.textMuted,
            currentYearContentColor = colors.primary,
            selectedYearContentColor = colors.onPrimary,
            selectedYearContainerColor = colors.primary,
            dayContentColor = colors.textPrimary,
            disabledDayContentColor = colors.textMuted,
            selectedDayContentColor = colors.onPrimary,
            selectedDayContainerColor = colors.primary,
            todayContentColor = colors.primary,
            todayDateBorderColor = colors.primary,
            dividerColor = colors.border,
            dateTextFieldColors = appTextFieldColors()
        )

        DatePickerDialog(
            onDismissRequest = {
                showDialog = false
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            },
            colors = pickerColors,
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosenMillis = datePickerState.selectedDateMillis
                        if (chosenMillis != null) {
                            onDateSelected(PlannedDatePickerUtils.utcMillisToIsoDate(chosenMillis))
                        }
                        showDialog = false
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                    },
                    enabled = datePickerState.selectedDateMillis != null,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.primary),
                    modifier = Modifier.testTag("date_picker_confirm_button")
                ) {
                    Text(
                        text = confirmLabel,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDialog = false
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                    modifier = Modifier.testTag("date_picker_cancel_button")
                ) {
                    Text(appStrings.cancel)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = pickerColors,
                showModeToggle = false
            )
        }
    }
}
