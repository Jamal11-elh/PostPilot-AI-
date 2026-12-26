package com.example.ui.components

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.media.CropTransform
import com.example.core.media.ImageCropMath
import com.example.core.media.ImageProcessingHelper
import com.example.core.media.ImageValidationError
import com.example.core.media.ImageValidationException
import com.example.core.model.ImageUploadState
import com.example.ui.dashboard.BrandMonogram
import com.example.ui.theme.PostPilotTheme
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

enum class ImageCropShape {
    CIRCLE,
    ROUNDED_SQUARE
}

data class ImagePickRequest(
    val targetKey: String,
    val shape: ImageCropShape,
    val hasExistingImage: Boolean,
    val title: String,
    val subtitle: String? = null
)

data class ImageRemoveRequest(
    val targetKey: String,
    val shape: ImageCropShape
)

/**
 * Reusable brand logo image component with deterministic fallback hierarchy:
 * local cache file -> remote Firebase Storage HTTPS URL -> BrandMonogram initials.
 */
@Composable
fun BrandLogoImage(
    brandName: String,
    logoFilePath: String?,
    logoVersion: Long = 0L,
    logoUrl: String? = null,
    isUploading: Boolean = false,
    uploadProgress: Float = 0f,
    size: Dp = 50.dp,
    cornerRadius: Dp = 14.dp,
    contentDescription: String? = null,
    showEditBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(cornerRadius)
    val hasValidFile = !logoFilePath.isNullOrBlank() && File(logoFilePath).exists()
    val hasRemoteUrl = !logoUrl.isNullOrBlank()

    val outerModifier = modifier.let { base ->
        val padded = if (showEditBadge) base.padding(end = 4.dp, bottom = 4.dp) else base
        if (onClick != null) {
            padded
                .minimumInteractiveComponentSize()
                .clickable(onClick = onClick)
        } else {
            padded
        }
    }

    Box(
        modifier = outerModifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .border(
                    width = 1.dp,
                    color = if (hasValidFile || hasRemoteUrl) colors.primary.copy(alpha = 0.55f) else Color.Transparent,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            BrandMonogram(name = brandName, size = size)

            if (hasValidFile) {
                val request = ImageRequest.Builder(context)
                    .data(File(logoFilePath))
                    .memoryCacheKey("brand_logo_${logoFilePath}_$logoVersion")
                    .diskCacheKey("brand_logo_${logoFilePath}_$logoVersion")
                    .crossfade(true)
                    .build()
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription ?: brandName,
                    contentScale = ContentScale.Crop,
                    onError = { state ->
                        android.util.Log.w(
                            "PostPilotImage",
                            "Failed to load local brand logo ($brandName): ${state.result.throwable.message}"
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (hasRemoteUrl) {
                val cacheKey = if (logoVersion > 0L) {
                    "brand_logo_url_${logoUrl}_$logoVersion"
                } else {
                    "brand_logo_url_$logoUrl"
                }
                val request = ImageRequest.Builder(context)
                    .data(logoUrl)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .crossfade(true)
                    .build()
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription ?: brandName,
                    contentScale = ContentScale.Crop,
                    onError = { state ->
                        android.util.Log.w(
                            "PostPilotImage",
                            "Failed to load remote brand logo ($brandName, $logoUrl): ${state.result.throwable.message}"
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isUploading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    val indicatorSize = (size * 0.48f).coerceIn(18.dp, 32.dp)
                    if (uploadProgress > 0f && uploadProgress < 1f) {
                        CircularProgressIndicator(
                            progress = { uploadProgress },
                            color = colors.secondary,
                            trackColor = colors.border,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(indicatorSize)
                        )
                    } else {
                        CircularProgressIndicator(
                            color = colors.secondary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(indicatorSize)
                        )
                    }
                }
            }
        }

        if (showEditBadge) {
            val badgeSize = (size * 0.34f).coerceIn(18.dp, 26.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .background(colors.primary, CircleShape)
                    .border(2.dp, colors.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(badgeSize * 0.56f)
                )
            }
        }
    }
}

/**
 * Reusable inline upload status banner showing determinate/indeterminate progress
 * or a clear error message.
 */
@Composable
fun ImageUploadStatusBar(
    state: ImageUploadState,
    onDismissError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors

    when (state) {
        ImageUploadState.Idle, ImageUploadState.Success -> Unit
        is ImageUploadState.Uploading -> {
            val percent = (state.progress * 100f).roundToInt().coerceIn(0, 100)
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(colors.elevatedSurface, RoundedCornerShape(10.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = profileStrings.uploadingImageFmt.format(percent),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondary,
                        fontWeight = FontWeight.Medium
                    )
                    CircularProgressIndicator(
                        color = colors.secondary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                }
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0.05f, 1f) },
                    color = colors.secondary,
                    trackColor = colors.border,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
        is ImageUploadState.Error -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .background(colors.errorSoft, RoundedCornerShape(10.dp))
                    .border(1.dp, colors.error.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = colors.error,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onDismissError) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = colors.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Orchestrates the full Gallery / Camera -> Validation -> Interactive Crop & Preview -> Upload
 * and Remove Confirmation flows using Midnight Navy modal surfaces.
 */
@Composable
fun ImagePickerCoordinator(
    sourceRequest: ImagePickRequest?,
    removeRequest: ImageRemoveRequest?,
    onDismissSource: () -> Unit,
    onDismissRemove: () -> Unit,
    onRequestRemove: (ImageRemoveRequest) -> Unit,
    onImageCropped: (targetKey: String, jpegBytes: ByteArray) -> Unit,
    onRemoveConfirmed: (targetKey: String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profileStrings = LocalProfileStrings.current

    var savedTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    var savedTargetShapeName by rememberSaveable { mutableStateOf(ImageCropShape.CIRCLE.name) }
    var savedTargetHasExisting by rememberSaveable { mutableStateOf(false) }
    var savedTargetTitle by rememberSaveable { mutableStateOf("") }
    var savedTargetSubtitle by rememberSaveable { mutableStateOf<String?>(null) }
    var tempCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var isDecoding by remember { mutableStateOf(false) }
    var isCompressing by remember { mutableStateOf(false) }
    var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val activeTarget: ImagePickRequest? = savedTargetKey?.let { key ->
        ImagePickRequest(
            targetKey = key,
            shape = runCatching { ImageCropShape.valueOf(savedTargetShapeName) }
                .getOrDefault(ImageCropShape.CIRCLE),
            hasExistingImage = savedTargetHasExisting,
            title = savedTargetTitle,
            subtitle = savedTargetSubtitle
        )
    }

    fun setActiveTarget(request: ImagePickRequest?) {
        if (request == null) {
            savedTargetKey = null
            savedTargetSubtitle = null
        } else {
            savedTargetKey = request.targetKey
            savedTargetShapeName = request.shape.name
            savedTargetHasExisting = request.hasExistingImage
            savedTargetTitle = request.title
            savedTargetSubtitle = request.subtitle
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Release reference cleanly so GC frees native pixel memory without racing Compose draw passes.
            // Do NOT delete tempCameraFilePath here because Activity recreation from Camera needs it.
            cropBitmap = null
        }
    }

    fun clearCropSession() {
        cropBitmap = null
        tempCameraFilePath?.let { path ->
            ImageProcessingHelper.cleanupTempCameraFile(File(path))
        }
        tempCameraFilePath = null
        isDecoding = false
        isCompressing = false
    }

    fun loadSelectedUri(uri: Uri, target: ImagePickRequest) {
        setActiveTarget(target)
        isDecoding = true
        scope.launch {
            ImageProcessingHelper.loadOrientedPreviewBitmap(context, uri)
                .onSuccess { loaded ->
                    isDecoding = false
                    cropBitmap = loaded.bitmap
                }
                .onFailure { throwable ->
                    android.util.Log.e(
                        "PostPilotImage",
                        "loadSelectedUri failed for $uri: ${throwable.javaClass.simpleName}: ${throwable.message}",
                        throwable
                    )
                    clearCropSession()
                    val msg = when ((throwable as? ImageValidationException)?.error) {
                        ImageValidationError.UNSUPPORTED_FORMAT -> profileStrings.errUnsupportedImageFormat
                        ImageValidationError.INPUT_TOO_LARGE -> profileStrings.errImageTooLarge
                        ImageValidationError.UNREADABLE_IMAGE -> profileStrings.errImageUnreadable
                        ImageValidationError.OUTPUT_TOO_LARGE -> profileStrings.errImageTooLarge
                        null -> profileStrings.errImageUnreadable
                    }
                    onError(msg)
                }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = activeTarget
        if (uri != null) {
            if (target != null) {
                loadSelectedUri(uri, target)
            } else {
                android.util.Log.w("PostPilotImage", "Gallery returned URI but activeTarget was null.")
                onError(profileStrings.errPickerLostState)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val target = activeTarget
        val file = tempCameraFilePath?.let(::File)
        if (captured) {
            if (target != null && file != null && file.exists()) {
                loadSelectedUri(Uri.fromFile(file), target)
            } else {
                android.util.Log.w(
                    "PostPilotImage",
                    "Camera returned success but target=$target or file=${file?.exists()} unavailable."
                )
                ImageProcessingHelper.cleanupTempCameraFile(file)
                tempCameraFilePath = null
                onError(profileStrings.errPickerLostState)
            }
        } else {
            ImageProcessingHelper.cleanupTempCameraFile(file)
            tempCameraFilePath = null
        }
    }

    if (sourceRequest != null) {
        ImageSourceSheet(
            title = sourceRequest.title,
            subtitle = sourceRequest.subtitle,
            hasExistingImage = sourceRequest.hasExistingImage,
            onDismiss = onDismissSource,
            onChooseGallery = {
                setActiveTarget(sourceRequest)
                onDismissSource()
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onTakePhoto = {
                setActiveTarget(sourceRequest)
                onDismissSource()
                try {
                    val (uri, file) = ImageProcessingHelper.createTempCameraUri(context)
                    tempCameraFilePath = file.absolutePath
                    cameraLauncher.launch(uri)
                } catch (_: ActivityNotFoundException) {
                    tempCameraFilePath?.let { ImageProcessingHelper.cleanupTempCameraFile(File(it)) }
                    tempCameraFilePath = null
                    onError(profileStrings.errCameraUnavailable)
                } catch (_: Exception) {
                    tempCameraFilePath?.let { ImageProcessingHelper.cleanupTempCameraFile(File(it)) }
                    tempCameraFilePath = null
                    onError(profileStrings.errCameraUnavailable)
                }
            },
            onRequestRemove = {
                onDismissSource()
                onRequestRemove(
                    ImageRemoveRequest(
                        targetKey = sourceRequest.targetKey,
                        shape = sourceRequest.shape
                    )
                )
            }
        )
    }

    if (isDecoding) {
        Dialog(onDismissRequest = {}) {
            Surface(
                color = PostPilotTheme.colors.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, PostPilotTheme.colors.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = PostPilotTheme.colors.secondary,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = profileStrings.loadingImageLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PostPilotTheme.colors.textPrimary
                    )
                }
            }
        }
    }

    val previewBitmap = cropBitmap
    val cropTarget = activeTarget
    if (previewBitmap != null && cropTarget != null && !previewBitmap.isRecycled) {
        ImageCropAndPreviewDialog(
            bitmap = previewBitmap,
            shape = cropTarget.shape,
            isProcessing = isCompressing,
            onDismiss = {
                if (!isCompressing) {
                    clearCropSession()
                    setActiveTarget(null)
                }
            },
            onConfirm = { viewportSizePx, transform ->
                if (!isCompressing) {
                    isCompressing = true
                    scope.launch {
                        ImageProcessingHelper.cropAndCompressToJpeg(
                            source = previewBitmap,
                            viewportSizePx = viewportSizePx,
                            transform = transform
                        ).onSuccess { jpegBytes ->
                            val targetKey = cropTarget.targetKey
                            clearCropSession()
                            setActiveTarget(null)
                            onImageCropped(targetKey, jpegBytes)
                        }.onFailure { throwable ->
                            android.util.Log.e(
                                "PostPilotImage",
                                "cropAndCompressToJpeg failed: ${throwable.javaClass.simpleName}: ${throwable.message}",
                                throwable
                            )
                            isCompressing = false
                            val msg = when ((throwable as? ImageValidationException)?.error) {
                                ImageValidationError.OUTPUT_TOO_LARGE -> profileStrings.errImageTooLarge
                                else -> profileStrings.errImageUnreadable
                            }
                            onError(msg)
                        }
                    }
                }
            }
        )
    }

    if (removeRequest != null) {
        ConfirmRemoveImageDialog(
            shape = removeRequest.shape,
            onDismiss = onDismissRemove,
            onConfirm = {
                val key = removeRequest.targetKey
                onDismissRemove()
                onRemoveConfirmed(key)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImageSourceSheet(
    title: String,
    subtitle: String?,
    hasExistingImage: Boolean,
    onDismiss: () -> Unit,
    onChooseGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onRequestRemove: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))

            ImageSourceOptionRow(
                icon = Icons.Rounded.PhotoLibrary,
                label = profileStrings.chooseFromGallery,
                tint = colors.primary,
                containerColor = colors.primarySoft,
                onClick = onChooseGallery,
                modifier = Modifier.testTag("image_source_gallery_button")
            )
            ImageSourceOptionRow(
                icon = Icons.Rounded.CameraAlt,
                label = profileStrings.takePhoto,
                tint = colors.secondary,
                containerColor = colors.secondarySoft,
                onClick = onTakePhoto,
                modifier = Modifier.testTag("image_source_camera_button")
            )
            if (hasExistingImage) {
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 2.dp))
                ImageSourceOptionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = profileStrings.removeImageOption,
                    tint = colors.error,
                    containerColor = colors.errorSoft,
                    onClick = onRequestRemove,
                    modifier = Modifier.testTag("image_source_remove_button")
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .testTag("image_source_cancel_button")
            ) {
                Text(strings.cancel, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun ImageSourceOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = colors.elevatedSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun ImageCropAndPreviewDialog(
    bitmap: Bitmap,
    shape: ImageCropShape,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (viewportSizePx: Float, transform: CropTransform) -> Unit
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors

    var viewportSizePx by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val overlayScrim = colors.background.copy(alpha = 0.72f)
    val frameStrokeColor = colors.primary

    fun applyClamped(newScale: Float, newX: Float, newY: Float) {
        val clamped = ImageCropMath.clampTransform(
            imageWidth = bitmap.width,
            imageHeight = bitmap.height,
            viewportSizePx = viewportSizePx,
            scale = newScale,
            offsetX = newX,
            offsetY = newY
        )
        scale = clamped.scale
        offsetX = clamped.offsetX
        offsetY = clamped.offsetY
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
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (shape == ImageCropShape.CIRCLE) profileStrings.cropTitleAvatar else profileStrings.cropTitleBrand,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = profileStrings.cropSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        StatusBadge(
                            label = profileStrings.previewBadge,
                            containerColor = colors.secondarySoft,
                            contentColor = colors.secondary
                        )
                    }

                    // Interactive Square Crop Viewport
                    Box(
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.background)
                            .onSizeChanged { size ->
                                viewportSizePx = minOf(size.width, size.height).toFloat()
                                applyClamped(scale, offsetX, offsetY)
                            }
                            .pointerInput(bitmap, viewportSizePx) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    applyClamped(
                                        newScale = scale * zoom,
                                        newX = offsetX + pan.x,
                                        newY = offsetY + pan.y
                                    )
                                }
                            }
                            .testTag("crop_viewport"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = profileStrings.previewBadge,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                )
                        )

                        // Shape cutout mask overlay matching final avatar / logo shape
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val side = minOf(size.width, size.height)
                            val left = (size.width - side) / 2f
                            val top = (size.height - side) / 2f
                            val maskPath = Path().apply {
                                if (shape == ImageCropShape.CIRCLE) {
                                    addOval(Rect(left, top, left + side, top + side))
                                } else {
                                    val r = side * 0.22f
                                    addRoundRect(
                                        RoundRect(
                                            left = left,
                                            top = top,
                                            right = left + side,
                                            bottom = top + side,
                                            cornerRadius = CornerRadius(r, r)
                                        )
                                    )
                                }
                            }
                            clipPath(maskPath, clipOp = ClipOp.Difference) {
                                drawRect(color = overlayScrim)
                            }
                            drawPath(
                                path = maskPath,
                                color = frameStrokeColor.copy(alpha = 0.85f),
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }

                    // Accessible Zoom Slider + Reset
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = profileStrings.zoomLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Slider(
                            value = scale,
                            onValueChange = { applyClamped(it, offsetX, offsetY) },
                            valueRange = ImageCropMath.MIN_ZOOM..ImageCropMath.MAX_ZOOM,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.primary,
                                activeTrackColor = colors.primary,
                                inactiveTrackColor = colors.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("crop_zoom_slider")
                        )
                        TextButton(
                            onClick = { applyClamped(1f, 0f, 0f) },
                            modifier = Modifier.testTag("crop_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(profileStrings.resetCrop, color = colors.primary)
                        }
                    }
                }

                HorizontalDivider(color = colors.border)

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
                        enabled = !isProcessing,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("crop_cancel_button")
                    )
                    GradientPrimaryButton(
                        text = profileStrings.confirmAndUpload,
                        isLoading = isProcessing,
                        enabled = !isProcessing,
                        onClick = {
                            onConfirm(
                                viewportSizePx,
                                CropTransform(scale = scale, offsetX = offsetX, offsetY = offsetY)
                            )
                        },
                        modifier = Modifier
                            .weight(1.35f)
                            .testTag("crop_confirm_button")
                    )
                }
            }
        }
    }
}

@Composable
fun ConfirmRemoveImageDialog(
    shape: ImageCropShape,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val colors = PostPilotTheme.colors

    val title = if (shape == ImageCropShape.CIRCLE) {
        profileStrings.confirmRemoveAvatarTitle
    } else {
        profileStrings.confirmRemoveBrandLogoTitle
    }
    val body = if (shape == ImageCropShape.CIRCLE) {
        profileStrings.confirmRemoveAvatarBody
    } else {
        profileStrings.confirmRemoveBrandLogoBody
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = colors.error
            )
        },
        title = {
            Text(
                text = title,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_remove_image_button")
            ) {
                Text(profileStrings.removePhoto)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_remove_image_button")
            ) {
                Text(strings.cancel, color = colors.textSecondary)
            }
        }
    )
}
