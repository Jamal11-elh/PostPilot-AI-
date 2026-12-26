package com.example.ui.brands

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.billing.BillingProvider
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.model.BrandColorUtils
import com.example.core.model.BrandProfile
import com.example.core.model.BrandProfileInput
import com.example.core.model.ImageUploadState
import com.example.core.model.SubscriptionRecord
import com.example.core.model.SubscriptionTier
import com.example.core.model.UserAccount
import com.example.core.preferences.LocalAvatarState
import com.example.ui.components.AmbientAuroraBackground
import com.example.ui.components.AppSecondaryButton
import com.example.ui.components.AppSegmentedControl
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.IconSquircle
import com.example.ui.components.ImageCropShape
import com.example.ui.components.ImagePickRequest
import com.example.ui.components.ImagePickerCoordinator
import com.example.ui.components.ImageRemoveRequest
import com.example.ui.components.ImageUploadStatusBar
import com.example.ui.components.LanguageSwitcherRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PostPilotTheme
import java.io.File

@Composable
fun BrandProfilesScreen(
    account: UserAccount,
    fallbackDisplayName: String,
    email: String?,
    avatarState: LocalAvatarState,
    avatarUploadState: ImageUploadState = ImageUploadState.Idle,
    brandLogoLocalCache: Map<String, LocalAvatarState> = emptyMap(),
    brandLogoUploadStates: Map<String, ImageUploadState> = emptyMap(),
    brands: List<BrandProfile>,
    activeBrandId: String?,
    subscription: SubscriptionRecord?,
    selectedLocale: AppLocale,
    themeMode: AppThemeMode,
    billingProvider: BillingProvider,
    isBusy: Boolean,
    onEditProfile: () -> Unit,
    onSelectLocale: (AppLocale) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSetActiveBrand: (String) -> Unit,
    onCreateBrand: (BrandProfileInput, Boolean, () -> Unit) -> Unit,
    onUpdateBrand: (String, BrandProfileInput, () -> Unit) -> Unit,
    onDeleteBrand: (String, String?) -> Unit,
    onUploadBrandLogo: (brandId: String, jpegBytes: ByteArray) -> Unit = { _, _ -> },
    onRemoveBrandLogo: (brandId: String) -> Unit = {},
    onDismissBrandLogoError: (brandId: String) -> Unit = {},
    onMediaError: (String) -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors
    val currentTier = subscription?.resolvedTier ?: SubscriptionTier.FREE
    val brandLimit = (subscription?.brandLimit ?: currentTier.brandLimit.toLong()).toInt()
    val canAddBrand = brands.size < brandLimit

    var showEditorFor by remember { mutableStateOf<BrandEditorTarget?>(null) }
    var deleteCandidate by remember { mutableStateOf<BrandProfile?>(null) }
    var logoSourceRequest by remember { mutableStateOf<ImagePickRequest?>(null) }
    var logoRemoveRequest by remember { mutableStateOf<ImageRemoveRequest?>(null) }

    val openLogoPicker: (BrandProfile) -> Unit = { brand ->
        val localPath = brandLogoLocalCache[brand.id]?.filePath
        val hasLogo = !localPath.isNullOrBlank() && File(localPath).exists()
        logoSourceRequest = ImagePickRequest(
            targetKey = brand.id,
            shape = ImageCropShape.ROUNDED_SQUARE,
            hasExistingImage = hasLogo,
            title = profileStrings.imageSourceBrandTitle,
            subtitle = "${brand.businessName} · ${profileStrings.brandLogoCloudNote}"
        )
    }

    AmbientAuroraBackground(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 700.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.brandsTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.brandsSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { showEditorFor = BrandEditorTarget.Create },
                            enabled = canAddBrand && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                                disabledContainerColor = colors.border,
                                disabledContentColor = colors.textMuted
                            ),
                            modifier = Modifier.testTag("add_brand_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addBrand)
                        }
                    }

                    if (!canAddBrand) {
                        Surface(
                            color = colors.warningSoft.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = colors.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${strings.brandLimitReachedTitle} (${brands.size}/$brandLimit)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.warning
                                    )
                                    Text(
                                        text = strings.brandLimitReachedDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(brands, key = { it.id }) { brand ->
                val isActive = brand.id == activeBrandId || (activeBrandId == null && brand == brands.firstOrNull())
                BrandCard(
                    brand = brand,
                    isActive = isActive,
                    localLogo = brandLogoLocalCache[brand.id],
                    uploadState = brandLogoUploadStates[brand.id] ?: ImageUploadState.Idle,
                    onPickLogo = { openLogoPicker(brand) },
                    onRequestRemoveLogo = {
                        logoRemoveRequest = ImageRemoveRequest(
                            targetKey = brand.id,
                            shape = ImageCropShape.ROUNDED_SQUARE
                        )
                    },
                    onDismissUploadError = { onDismissBrandLogoError(brand.id) },
                    onSetActive = { onSetActiveBrand(brand.id) },
                    onEdit = { showEditorFor = BrandEditorTarget.Edit(brand) },
                    onDelete = { deleteCandidate = brand }
                )
            }

            // Settings, Localization & Plans
            item {
                Column(
                    modifier = Modifier.widthIn(max = 700.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    // Profile & Account Card (placed prominently at top of Settings)
                    val resolvedName = account.displayName.ifBlank { fallbackDisplayName }
                    val roleCompany = listOfNotNull(
                        account.jobTitle?.takeIf { it.isNotBlank() },
                        account.companyName?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")

                    GlassCard(
                        highlighted = true,
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_profile_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                UserAvatar(
                                    displayName = resolvedName,
                                    avatarFilePath = avatarState.filePath,
                                    avatarVersion = avatarState.version,
                                    avatarUrl = null,
                                    isUploading = avatarUploadState is ImageUploadState.Uploading,
                                    uploadProgress = (avatarUploadState as? ImageUploadState.Uploading)?.progress ?: 0f,
                                    size = 58.dp,
                                    contentDescription = profileStrings.tapToEditProfileHint,
                                    showEditBadge = true,
                                    onClick = onEditProfile,
                                    modifier = Modifier.testTag("settings_profile_avatar")
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = profileStrings.profileSectionTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = resolvedName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (roleCompany.isNotBlank()) {
                                        Text(
                                            text = roleCompany,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    if (!email.isNullOrBlank()) {
                                        Text(
                                            text = email,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                    }
                                }
                            }

                            if (!account.bio.isNullOrBlank()) {
                                Text(
                                    text = account.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }

                            val metaItems = listOfNotNull(
                                account.socialHandle?.takeIf { it.isNotBlank() },
                                account.location?.takeIf { it.isNotBlank() },
                                account.website?.takeIf { it.isNotBlank() }
                            )
                            if (metaItems.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    metaItems.forEach { item ->
                                        StatusBadge(
                                            label = item,
                                            containerColor = colors.surface,
                                            contentColor = colors.textSecondary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppSecondaryButton(
                                    text = profileStrings.editProfileButton,
                                    onClick = onEditProfile,
                                    leadingIcon = Icons.Rounded.Edit,
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("settings_edit_profile_button")
                                )
                                OutlinedButton(
                                    onClick = onSignOut,
                                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .testTag("settings_sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        tint = colors.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.signOut, color = colors.error, maxLines = 1)
                                }
                            }

                            TextButton(
                                onClick = onDeleteAccount,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_delete_account_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = profileStrings.deleteAccountButton,
                                    color = colors.error,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = strings.appearanceLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            AppSegmentedControl(
                                options = listOf(
                                    AppThemeMode.DARK to strings.themeDarkLabel,
                                    AppThemeMode.LIGHT to strings.themeLightLabel
                                ),
                                selected = themeMode,
                                onSelect = onSelectThemeMode,
                                testTagPrefix = "theme_mode"
                            )
                            Text(
                                text = strings.languageLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            LanguageSwitcherRow(
                                selectedLocale = selectedLocale,
                                onSelectLocale = onSelectLocale
                            )
                        }
                    }

                    // Elevated Plan Architecture Cards (Dev Preview)
                    GlassCard(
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconSquircle(
                                        icon = Icons.Rounded.WorkspacePremium,
                                        tint = colors.primary,
                                        containerColor = colors.primarySoft,
                                        size = 38.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.plansTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                StatusBadge(
                                    label = strings.devPreviewBadge,
                                    containerColor = colors.elevatedSurface,
                                    contentColor = colors.textSecondary
                                )
                            }
                            Text(
                                text = strings.plansDevNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            billingProvider.availablePlans().forEach { plan ->
                                val isCurrent = plan == currentTier
                                GlassCard(
                                    highlighted = isCurrent,
                                    cornerRadius = 16.dp,
                                    contentPadding = PaddingValues(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = plan.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = colors.textPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (isCurrent) {
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    StatusBadge(
                                                        label = strings.planCurrentBadge,
                                                        containerColor = colors.successSoft,
                                                        contentColor = colors.success
                                                    )
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = colors.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "${plan.monthlyQuota} ${strings.planGenerationsLabel} · ${plan.brandLimit} ${strings.planBrandsLabel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                        }
                                        Text(
                                            text = if (plan.monthlyPriceUsd == 0) "$0" else "$${plan.monthlyPriceUsd}${strings.planPerMonth}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (isCurrent) colors.primary else colors.textPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Prototype vs. Production Environment Status Card
                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("environment_status_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconSquircle(
                                        icon = Icons.Rounded.VerifiedUser,
                                        tint = colors.gold,
                                        containerColor = colors.goldSoft,
                                        size = 38.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.statusCardTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                StatusBadge(
                                    label = strings.statusWebReadyBadge,
                                    containerColor = colors.elevatedSurface,
                                    contentColor = colors.primary
                                )
                            }

                            Text(
                                text = strings.statusLiveLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.success,
                                fontWeight = FontWeight.SemiBold
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusChecklistRow(
                                    icon = Icons.Rounded.CheckCircle,
                                    tint = colors.success,
                                    label = strings.statusLiveAuth
                                )
                                StatusChecklistRow(
                                    icon = Icons.Rounded.CheckCircle,
                                    tint = colors.success,
                                    label = strings.statusLiveDb
                                )
                                StatusChecklistRow(
                                    icon = Icons.Rounded.CheckCircle,
                                    tint = colors.success,
                                    label = strings.statusLiveAi
                                )
                            }

                            Text(
                                text = strings.statusPreviewLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.warning,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusChecklistRow(
                                    icon = Icons.Rounded.Schedule,
                                    tint = colors.warning,
                                    label = strings.statusPreviewBilling
                                )
                                StatusChecklistRow(
                                    icon = Icons.Rounded.Schedule,
                                    tint = colors.warning,
                                    label = strings.statusPreviewCalendar
                                )
                                StatusChecklistRow(
                                    icon = Icons.Rounded.Schedule,
                                    tint = colors.warning,
                                    label = strings.statusPreviewAnalytics
                                )
                                StatusChecklistRow(
                                    icon = Icons.Rounded.Schedule,
                                    tint = colors.warning,
                                    label = strings.statusPreviewMedia
                                )
                            }

                            Text(
                                text = strings.backendArchitectureNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                }
            }
        }
    }

    when (val target = showEditorFor) {
        BrandEditorTarget.Create -> {
            BrandEditorDialog(
                initial = null,
                defaultLocale = selectedLocale.code,
                onDismiss = { showEditorFor = null },
                onSave = { input ->
                    onCreateBrand(input, brands.isEmpty()) { showEditorFor = null }
                }
            )
        }
        is BrandEditorTarget.Edit -> {
            val latestBrand = brands.firstOrNull { it.id == target.brand.id } ?: target.brand
            BrandEditorDialog(
                initial = latestBrand,
                defaultLocale = selectedLocale.code,
                localLogo = brandLogoLocalCache[latestBrand.id],
                uploadState = brandLogoUploadStates[latestBrand.id] ?: ImageUploadState.Idle,
                onPickLogo = { openLogoPicker(latestBrand) },
                onRequestRemoveLogo = {
                    logoRemoveRequest = ImageRemoveRequest(
                        targetKey = latestBrand.id,
                        shape = ImageCropShape.ROUNDED_SQUARE
                    )
                },
                onDismissUploadError = { onDismissBrandLogoError(latestBrand.id) },
                onDismiss = { showEditorFor = null },
                onSave = { input ->
                    onUpdateBrand(latestBrand.id, input) { showEditorFor = null }
                }
            )
        }
        null -> Unit
    }

    deleteCandidate?.let { brand ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = colors.surface,
            title = { Text(strings.deleteBrandConfirmTitle, color = colors.textPrimary) },
            text = { Text("${strings.deleteBrandConfirmBody}\n\n${brand.businessName}", color = colors.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val nextActive = brands.firstOrNull { it.id != brand.id }?.id
                        onDeleteBrand(brand.id, nextActive)
                        deleteCandidate = null
                    },
                    modifier = Modifier.testTag("confirm_delete_brand")
                ) {
                    Text(strings.delete, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(strings.cancel, color = colors.textSecondary)
                }
            }
        )
    }

    ImagePickerCoordinator(
        sourceRequest = logoSourceRequest,
        removeRequest = logoRemoveRequest,
        onDismissSource = { logoSourceRequest = null },
        onDismissRemove = { logoRemoveRequest = null },
        onRequestRemove = { req -> logoRemoveRequest = req },
        onImageCropped = { brandId, jpegBytes -> onUploadBrandLogo(brandId, jpegBytes) },
        onRemoveConfirmed = { brandId -> onRemoveBrandLogo(brandId) },
        onError = onMediaError
    )
}

private sealed interface BrandEditorTarget {
    data object Create : BrandEditorTarget
    data class Edit(val brand: BrandProfile) : BrandEditorTarget
}

@Composable
private fun StatusChecklistRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrandCard(
    brand: BrandProfile,
    isActive: Boolean,
    localLogo: LocalAvatarState?,
    uploadState: ImageUploadState,
    onPickLogo: () -> Unit,
    onRequestRemoveLogo: () -> Unit,
    onDismissUploadError: () -> Unit,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors
    val hasLocalFile = !localLogo?.filePath.isNullOrBlank() && File(localLogo!!.filePath!!).exists()
    val hasLogo = hasLocalFile
    val isUploading = uploadState is ImageUploadState.Uploading
    val uploadProgress = (uploadState as? ImageUploadState.Uploading)?.progress ?: 0f

    GlassCard(
        highlighted = isActive,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.widthIn(max = 700.dp).fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogoImage(
                        brandName = brand.businessName,
                        logoFilePath = localLogo?.filePath,
                        logoVersion = localLogo?.version ?: 0L,
                        logoUrl = null,
                        isUploading = isUploading,
                        uploadProgress = uploadProgress,
                        size = 52.dp,
                        cornerRadius = 14.dp,
                        contentDescription = "${brand.businessName} ${profileStrings.brandLogoContentDescription}",
                        showEditBadge = true,
                        onClick = if (isUploading) null else onPickLogo,
                        modifier = Modifier.testTag("brand_logo_${brand.id}")
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = brand.businessName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${brand.toneOfVoice} · ${brand.preferredLanguage.uppercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary
                        )
                        val primaryBrandColor = remember(brand.primaryColorHex) {
                            parseBrandColorOrNull(brand.primaryColorHex)
                        }
                        val secondaryBrandColor = remember(brand.secondaryColorHex) {
                            parseBrandColorOrNull(brand.secondaryColorHex)
                        }
                        if (primaryBrandColor != null || secondaryBrandColor != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                if (primaryBrandColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(primaryBrandColor)
                                            .border(1.dp, colors.borderStrong, CircleShape)
                                    )
                                }
                                if (secondaryBrandColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(secondaryBrandColor)
                                            .border(1.dp, colors.borderStrong, CircleShape)
                                    )
                                }
                                Text(
                                    text = listOfNotNull(
                                        BrandColorUtils.normalizeHex(brand.primaryColorHex),
                                        BrandColorUtils.normalizeHex(brand.secondaryColorHex)
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }
                if (isActive) {
                    StatusBadge(
                        label = strings.activeChip,
                        containerColor = colors.successSoft,
                        contentColor = colors.success
                    )
                }
            }

            ImageUploadStatusBar(
                state = uploadState,
                onDismissError = onDismissUploadError
            )

            if (brand.description.isNotBlank()) {
                Text(
                    text = brand.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            if (brand.wordsToUse.isNotEmpty() || brand.wordsToAvoid.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    brand.wordsToUse.forEach { word ->
                        StatusBadge(
                            label = "+ $word",
                            containerColor = colors.successSoft,
                            contentColor = colors.success
                        )
                    }
                    brand.wordsToAvoid.forEach { word ->
                        StatusBadge(
                            label = "− $word",
                            containerColor = colors.errorSoft,
                            contentColor = colors.error
                        )
                    }
                }
            }

            Text(
                text = profileStrings.brandLogoCloudNote,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = onPickLogo,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    modifier = Modifier.testTag("pick_brand_logo_${brand.id}")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasLogo) profileStrings.brandLogoReplaceButton else profileStrings.brandLogoButton)
                }
                if (hasLogo) {
                    TextButton(
                        onClick = onRequestRemoveLogo,
                        enabled = !isUploading,
                        modifier = Modifier.testTag("remove_brand_logo_${brand.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(profileStrings.removePhoto, color = colors.error)
                    }
                }
                if (!isActive) {
                    TextButton(
                        onClick = onSetActive,
                        modifier = Modifier.testTag("set_active_brand_${brand.id}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.setActive)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_brand_${brand.id}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = strings.edit, tint = colors.primary)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_brand_${brand.id}")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = colors.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrandEditorDialog(
    initial: BrandProfile?,
    defaultLocale: String,
    localLogo: LocalAvatarState? = null,
    uploadState: ImageUploadState = ImageUploadState.Idle,
    onPickLogo: () -> Unit = {},
    onRequestRemoveLogo: () -> Unit = {},
    onDismissUploadError: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (BrandProfileInput) -> Unit
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors
    var name by remember { mutableStateOf(initial?.businessName.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var audience by remember { mutableStateOf(initial?.audience.orEmpty()) }
    var tone by remember { mutableStateOf(initial?.toneOfVoice.orEmpty()) }
    var language by remember { mutableStateOf(initial?.preferredLanguage ?: defaultLocale) }
    var guidelines by remember { mutableStateOf(initial?.guidelines.orEmpty()) }
    var visualNote by remember { mutableStateOf(initial?.visualReferenceNote.orEmpty()) }
    var primaryColorHex by remember {
        mutableStateOf(BrandColorUtils.normalizeHex(initial?.primaryColorHex))
    }
    var secondaryColorHex by remember {
        mutableStateOf(BrandColorUtils.normalizeHex(initial?.secondaryColorHex))
    }
    var wordsToUse by remember { mutableStateOf(initial?.wordsToUse ?: emptyList()) }
    var wordsToAvoid by remember { mutableStateOf(initial?.wordsToAvoid ?: emptyList()) }
    var newUseWord by remember { mutableStateOf("") }
    var newAvoidWord by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val fieldColors = appTextFieldColors()
    val hasLocalLogo = !localLogo?.filePath.isNullOrBlank() && File(localLogo!!.filePath!!).exists()
    val hasLogo = hasLocalLogo
    val isUploadingLogo = uploadState is ImageUploadState.Uploading
    val uploadProgress = (uploadState as? ImageUploadState.Uploading)?.progress ?: 0f

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = if (initial == null) strings.addBrand else strings.editBrand,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial != null) {
                    Surface(
                        color = colors.elevatedSurface,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BrandLogoImage(
                                    brandName = name.ifBlank { initial.businessName },
                                    logoFilePath = localLogo?.filePath,
                                    logoVersion = localLogo?.version ?: 0L,
                                    logoUrl = null,
                                    isUploading = isUploadingLogo,
                                    uploadProgress = uploadProgress,
                                    size = 56.dp,
                                    cornerRadius = 14.dp,
                                    contentDescription = profileStrings.brandLogoContentDescription,
                                    showEditBadge = true,
                                    onClick = if (isUploadingLogo) null else onPickLogo,
                                    modifier = Modifier.testTag("brand_editor_logo_preview")
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profileStrings.brandLogoContentDescription,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = onPickLogo,
                                            enabled = !isUploadingLogo,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, colors.borderStrong),
                                            modifier = Modifier.testTag("brand_editor_pick_logo")
                                        ) {
                                            Text(
                                                if (hasLogo) profileStrings.brandLogoReplaceButton
                                                else profileStrings.brandLogoButton
                                            )
                                        }
                                        if (hasLogo) {
                                            TextButton(
                                                onClick = onRequestRemoveLogo,
                                                enabled = !isUploadingLogo,
                                                modifier = Modifier.testTag("brand_editor_remove_logo")
                                            ) {
                                                Text(profileStrings.removePhoto, color = colors.error)
                                            }
                                        }
                                    }
                                }
                            }
                            ImageUploadStatusBar(
                                state = uploadState,
                                onDismissError = onDismissUploadError
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text(strings.businessNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("brand_editor_name")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.brandDescriptionLabel) },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = audience,
                    onValueChange = { audience = it },
                    label = { Text(strings.targetAudienceLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tone,
                    onValueChange = { tone = it; errorText = null },
                    label = { Text(strings.toneOfVoiceLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("brand_editor_tone")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLocale.entries.forEach { loc ->
                        FilterChip(
                            selected = language == loc.code,
                            onClick = { language = loc.code },
                            label = { Text(loc.nativeLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.primarySoft,
                                selectedLabelColor = colors.primary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = guidelines,
                    onValueChange = { guidelines = it },
                    label = { Text(strings.guidelinesLabel) },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                ChipListEditor(
                    title = strings.wordsToUseLabel,
                    hint = strings.chipHintComma,
                    input = newUseWord,
                    onInputChange = { newUseWord = it },
                    chips = wordsToUse,
                    onAdd = {
                        val trimmed = newUseWord.trim()
                        if (trimmed.isNotEmpty() && trimmed !in wordsToUse && wordsToUse.size < 30) {
                            wordsToUse = wordsToUse + trimmed
                            newUseWord = ""
                        }
                    },
                    onRemove = { word -> wordsToUse = wordsToUse - word }
                )
                ChipListEditor(
                    title = strings.wordsToAvoidLabel,
                    hint = strings.chipHintComma,
                    input = newAvoidWord,
                    onInputChange = { newAvoidWord = it },
                    chips = wordsToAvoid,
                    onAdd = {
                        val trimmed = newAvoidWord.trim()
                        if (trimmed.isNotEmpty() && trimmed !in wordsToAvoid && wordsToAvoid.size < 30) {
                            wordsToAvoid = wordsToAvoid + trimmed
                            newAvoidWord = ""
                        }
                    },
                    onRemove = { word -> wordsToAvoid = wordsToAvoid - word }
                )
                OutlinedTextField(
                    value = visualNote,
                    onValueChange = { visualNote = it },
                    label = { Text(strings.visualRefNoteLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                BrandColorPickerSection(
                    title = strings.brandColorsLabel,
                    hint = strings.brandColorsHint,
                    primaryLabel = strings.brandPrimaryColorLabel,
                    secondaryLabel = strings.brandSecondaryColorLabel,
                    clearLabel = strings.clearColorLabel,
                    selectedPrimary = primaryColorHex,
                    selectedSecondary = secondaryColorHex,
                    onSelectPrimary = { primaryColorHex = it },
                    onSelectSecondary = { secondaryColorHex = it }
                )
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = colors.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            GradientPrimaryButton(
                text = strings.save,
                onClick = {
                    if (name.isBlank() || tone.isBlank()) {
                        errorText = strings.validationRequired
                    } else {
                        onSave(
                            BrandProfileInput(
                                businessName = name,
                                description = description,
                                audience = audience,
                                toneOfVoice = tone,
                                preferredLanguage = language,
                                guidelines = guidelines,
                                wordsToUse = wordsToUse,
                                wordsToAvoid = wordsToAvoid,
                                visualReferenceNote = visualNote.ifBlank { null },
                                primaryColorHex = primaryColorHex,
                                secondaryColorHex = secondaryColorHex
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("brand_editor_save")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = colors.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipListEditor(
    title: String,
    hint: String,
    input: String,
    onInputChange: (String) -> Unit,
    chips: List<String>,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit
) {
    val colors = PostPilotTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                placeholder = { Text(hint) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = appTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, contentDescription = title, tint = colors.primary)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            chips.forEach { chip ->
                InputChip(
                    selected = false,
                    onClick = { onRemove(chip) },
                    label = { Text(chip) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = chip,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                )
            }
        }
    }
}

private fun parseBrandColorOrNull(hex: String?): Color? {
    val normalized = BrandColorUtils.normalizeHex(hex) ?: return null
    return try {
        Color(android.graphics.Color.parseColor(normalized))
    } catch (_: IllegalArgumentException) {
        null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrandColorPickerSection(
    title: String,
    hint: String,
    primaryLabel: String,
    secondaryLabel: String,
    clearLabel: String,
    selectedPrimary: String?,
    selectedSecondary: String?,
    onSelectPrimary: (String?) -> Unit,
    onSelectSecondary: (String?) -> Unit
) {
    val colors = PostPilotTheme.colors
    Surface(
        color = colors.elevatedSurface,
        border = BorderStroke(1.dp, colors.border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
            BrandColorSwatchRow(
                label = primaryLabel,
                clearLabel = clearLabel,
                selectedHex = selectedPrimary,
                tagPrefix = "brand_primary_color",
                onSelect = onSelectPrimary
            )
            BrandColorSwatchRow(
                label = secondaryLabel,
                clearLabel = clearLabel,
                selectedHex = selectedSecondary,
                tagPrefix = "brand_secondary_color",
                onSelect = onSelectSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrandColorSwatchRow(
    label: String,
    clearLabel: String,
    selectedHex: String?,
    tagPrefix: String,
    onSelect: (String?) -> Unit
) {
    val colors = PostPilotTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (selectedHex != null) "$label · $selectedHex" else label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            if (selectedHex != null) {
                TextButton(
                    onClick = { onSelect(null) },
                    modifier = Modifier.testTag("${tagPrefix}_clear")
                ) {
                    Text(clearLabel, color = colors.primary)
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            BrandColorUtils.PRESET_SWATCHES.forEach { hex ->
                val swatchColor = remember(hex) { parseBrandColorOrNull(hex) ?: colors.primary }
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                val checkTint = if (
                    (0.2126f * swatchColor.red + 0.7152f * swatchColor.green + 0.0722f * swatchColor.blue) > 0.5f
                ) Color.Black else Color.White
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(if (isSelected) null else hex) }
                        .testTag("${tagPrefix}_${hex.removePrefix("#").lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) colors.textPrimary else colors.borderStrong,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "$label $hex",
                                tint = checkTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

