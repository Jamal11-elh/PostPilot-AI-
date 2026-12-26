package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.model.ImageUploadState
import com.example.core.model.UserAccount
import com.example.core.model.UserProfileInput
import com.example.core.preferences.LocalAvatarState
import com.example.ui.components.AppSecondaryButton
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.ImageCropShape
import com.example.ui.components.ImagePickRequest
import com.example.ui.components.ImagePickerCoordinator
import com.example.ui.components.ImageRemoveRequest
import com.example.ui.components.ImageUploadStatusBar
import com.example.ui.components.UserAvatar
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.PostPilotTheme
import java.io.File

@Composable
fun EditProfileDialog(
    account: UserAccount,
    email: String?,
    fallbackDisplayName: String,
    avatarState: LocalAvatarState,
    avatarUploadState: ImageUploadState,
    isBusy: Boolean,
    onUploadAvatarBytes: (ByteArray) -> Unit,
    onRemovePhoto: () -> Unit,
    onDismissUploadError: () -> Unit,
    onPhotoError: (String) -> Unit,
    onSave: (UserProfileInput) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors
    val fieldColors = appTextFieldColors()

    var displayName by remember(account.userId, account.displayName) {
        mutableStateOf(account.displayName.ifBlank { fallbackDisplayName })
    }
    var jobTitle by remember(account.userId, account.jobTitle) {
        mutableStateOf(account.jobTitle.orEmpty())
    }
    var companyName by remember(account.userId, account.companyName) {
        mutableStateOf(account.companyName.orEmpty())
    }
    var bio by remember(account.userId, account.bio) {
        mutableStateOf(account.bio.orEmpty())
    }
    var socialHandle by remember(account.userId, account.socialHandle) {
        mutableStateOf(account.socialHandle.orEmpty())
    }
    var website by remember(account.userId, account.website) {
        mutableStateOf(account.website.orEmpty())
    }
    var location by remember(account.userId, account.location) {
        mutableStateOf(account.location.orEmpty())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val hasLocalFile = !avatarState.filePath.isNullOrBlank() && File(avatarState.filePath).exists()
    val hasAvatar = hasLocalFile || !account.avatarUrl.isNullOrBlank()
    val isUploadingPhoto = avatarUploadState is ImageUploadState.Uploading
    val uploadProgress = (avatarUploadState as? ImageUploadState.Uploading)?.progress ?: 0f

    var imageSourceRequest by remember { mutableStateOf<ImagePickRequest?>(null) }
    var imageRemoveRequest by remember { mutableStateOf<ImageRemoveRequest?>(null) }

    val openPhotoPicker = {
        if (!isUploadingPhoto) {
            imageSourceRequest = ImagePickRequest(
                targetKey = "user_avatar",
                shape = ImageCropShape.CIRCLE,
                hasExistingImage = hasAvatar,
                title = profileStrings.imageSourceAvatarTitle,
                subtitle = profileStrings.photoCloudNote
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Dialog Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profileStrings.editProfileTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = profileStrings.editProfileSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("profile_editor_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.close,
                            tint = colors.textSecondary
                        )
                    }
                }

                HorizontalDivider(color = colors.border)

                // Scrollable Form Content
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Avatar Picker Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.elevatedSurface, RoundedCornerShape(18.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UserAvatar(
                            displayName = displayName.ifBlank { fallbackDisplayName },
                            avatarFilePath = avatarState.filePath,
                            avatarVersion = avatarState.version,
                            avatarUrl = account.avatarUrl,
                            isUploading = isUploadingPhoto,
                            uploadProgress = uploadProgress,
                            size = 88.dp,
                            contentDescription = profileStrings.avatarContentDescription,
                            showEditBadge = true,
                            onClick = openPhotoPicker,
                            modifier = Modifier.testTag("profile_avatar_picker_trigger")
                        )

                        ImageUploadStatusBar(
                            state = avatarUploadState,
                            onDismissError = onDismissUploadError
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppSecondaryButton(
                                text = profileStrings.changePhoto,
                                onClick = openPhotoPicker,
                                enabled = !isUploadingPhoto,
                                leadingIcon = Icons.Rounded.PhotoCamera,
                                modifier = Modifier.testTag("profile_change_photo_button")
                            )
                            if (hasAvatar) {
                                TextButton(
                                    onClick = {
                                        imageRemoveRequest = ImageRemoveRequest(
                                            targetKey = "user_avatar",
                                            shape = ImageCropShape.CIRCLE
                                        )
                                    },
                                    enabled = !isUploadingPhoto,
                                    modifier = Modifier.testTag("profile_remove_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = profileStrings.removePhoto,
                                        color = colors.error,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(14.dp)
                            )
                            Text(
                                text = profileStrings.photoCloudNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                    }

                    // Display Name (Required)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it.take(120)
                            errorText = null
                        },
                        label = { Text(profileStrings.displayNameLabel) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.primary)
                        },
                        isError = errorText != null,
                        supportingText = errorText?.let { err ->
                            { Text(err, color = colors.error) }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_display_name_input")
                    )

                    // Role / Job Title
                    OutlinedTextField(
                        value = jobTitle,
                        onValueChange = { jobTitle = it.take(100) },
                        label = { Text(profileStrings.jobTitleLabel) },
                        placeholder = { Text(profileStrings.jobTitlePlaceholder) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Badge, contentDescription = null, tint = colors.textSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_job_title_input")
                    )

                    // Company / Studio
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it.take(120) },
                        label = { Text(profileStrings.companyNameLabel) },
                        placeholder = { Text(profileStrings.companyNamePlaceholder) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Business, contentDescription = null, tint = colors.textSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_company_input")
                    )

                    // Bio
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(500) },
                        label = { Text(profileStrings.bioLabel) },
                        placeholder = { Text(profileStrings.bioPlaceholder) },
                        supportingText = {
                            Text("${bio.length}/500", color = colors.textMuted)
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input")
                    )

                    // Social Handle
                    OutlinedTextField(
                        value = socialHandle,
                        onValueChange = { socialHandle = it.take(80) },
                        label = { Text(profileStrings.socialHandleLabel) },
                        placeholder = { Text(profileStrings.socialHandlePlaceholder) },
                        leadingIcon = {
                            Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = colors.textSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_social_handle_input")
                    )

                    // Website
                    OutlinedTextField(
                        value = website,
                        onValueChange = { website = it.take(300) },
                        label = { Text(profileStrings.websiteLabel) },
                        placeholder = { Text(profileStrings.websitePlaceholder) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = colors.textSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_website_input")
                    )

                    // Location
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it.take(100) },
                        label = { Text(profileStrings.locationLabel) },
                        placeholder = { Text(profileStrings.locationPlaceholder) },
                        leadingIcon = {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = colors.textSecondary)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_location_input")
                    )

                    // Read-only Google Account Email
                    if (!email.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.elevatedSurface.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Email,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profileStrings.emailReadOnlyLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profileStrings.emailManagedByGoogle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                }

                HorizontalDivider(color = colors.border)

                // Footer Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppSecondaryButton(
                        text = strings.cancel,
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("profile_editor_cancel")
                    )
                    GradientPrimaryButton(
                        text = profileStrings.saveProfile,
                        isLoading = isBusy,
                        enabled = !isBusy,
                        onClick = {
                            if (displayName.trim().isEmpty()) {
                                errorText = profileStrings.displayNameRequiredError
                            } else {
                                onSave(
                                    UserProfileInput(
                                        displayName = displayName.trim(),
                                        jobTitle = jobTitle.trim().takeIf { it.isNotEmpty() },
                                        companyName = companyName.trim().takeIf { it.isNotEmpty() },
                                        bio = bio.trim().takeIf { it.isNotEmpty() },
                                        website = website.trim().takeIf { it.isNotEmpty() },
                                        socialHandle = socialHandle.trim().takeIf { it.isNotEmpty() },
                                        location = location.trim().takeIf { it.isNotEmpty() }
                                    )
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1.35f)
                            .testTag("profile_editor_save")
                    )
                }
            }
        }
    }

    ImagePickerCoordinator(
        sourceRequest = imageSourceRequest,
        removeRequest = imageRemoveRequest,
        onDismissSource = { imageSourceRequest = null },
        onDismissRemove = { imageRemoveRequest = null },
        onRequestRemove = { req -> imageRemoveRequest = req },
        onImageCropped = { _, jpegBytes -> onUploadAvatarBytes(jpegBytes) },
        onRemoveConfirmed = { _ -> onRemovePhoto() },
        onError = onPhotoError
    )
}
