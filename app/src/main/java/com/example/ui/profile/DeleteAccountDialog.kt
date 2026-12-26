package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.preferences.LocalAvatarState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.PostPilotTheme

@Composable
fun DeleteAccountDialog(
    email: String?,
    isDeleting: Boolean,
    errorMessage: String? = null,
    displayName: String = "",
    avatarState: LocalAvatarState = LocalAvatarState(),
    avatarUrl: String? = null,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors
    var acknowledged by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        containerColor = colors.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = profileStrings.deleteAccountTitle,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = profileStrings.deleteAccountBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                if (!email.isNullOrBlank()) {
                    Surface(
                        color = colors.elevatedSurface,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAvatar(
                                displayName = displayName.ifBlank { email },
                                avatarFilePath = avatarState.filePath,
                                avatarVersion = avatarState.version,
                                avatarUrl = avatarUrl,
                                size = 32.dp,
                                contentDescription = profileStrings.avatarContentDescription
                            )
                            Text(
                                text = email,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
                Surface(
                    color = colors.warningSoft.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = profileStrings.deleteAccountUsageNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            enabled = !isDeleting,
                            role = Role.Checkbox,
                            onClick = { acknowledged = !acknowledged }
                        )
                        .padding(vertical = 4.dp)
                        .testTag("delete_account_ack_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = acknowledged,
                        onCheckedChange = if (!isDeleting) {
                            { acknowledged = it }
                        } else null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.error,
                            checkmarkColor = colors.onPrimary,
                            uncheckedColor = colors.borderStrong
                        ),
                        modifier = Modifier.testTag("delete_account_ack_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = profileStrings.deleteAccountAckLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                        modifier = Modifier.testTag("delete_account_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = acknowledged && !isDeleting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.error,
                    contentColor = colors.onPrimary,
                    disabledContainerColor = colors.border,
                    disabledContentColor = colors.textMuted
                ),
                modifier = Modifier.testTag("confirm_delete_account_button")
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        color = colors.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(profileStrings.deleteAccountInProgress)
                } else {
                    Text(profileStrings.deleteAccountConfirmButton)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                modifier = Modifier.testTag("cancel_delete_account_button")
            ) {
                Text(strings.cancel, color = colors.textSecondary)
            }
        }
    )
}
