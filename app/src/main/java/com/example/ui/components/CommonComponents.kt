package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.localization.AppLocale
import com.example.ui.theme.PostPilotTheme
import java.io.File

/**
 * Calm enterprise background using Midnight Navy (#08131A) or blue-tinted off-white (#F3F7F9)
 * with a whisper-soft Teal atmospheric wash.
 */
@Composable
fun AmbientAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = PostPilotTheme.colors
    val washAlpha = if (colors.isDark) 0.08f else 0.055f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .drawWithCache {
                val center = Offset(size.width * 0.5f, 0f)
                val radius = size.width * 0.95f
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = washAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                )
                onDrawBehind {
                    drawCircle(
                        brush = glowBrush,
                        radius = radius,
                        center = center
                    )
                }
            },
        content = content
    )
}

/**
 * Reusable enterprise card surface with crisp hairline border and subtle elevation hierarchy.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    highlighted: Boolean = false,
    accentBorder: Brush? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = PostPilotTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceColor = if (highlighted) colors.elevatedSurface else colors.surface
    val borderColor = if (highlighted) colors.primary.copy(alpha = 0.4f) else colors.border

    val baseModifier = modifier
        .clip(shape)
        .background(surfaceColor, shape)
        .let { mod ->
            if (accentBorder != null) {
                mod.border(width = 1.dp, brush = accentBorder, shape = shape)
            } else {
                mod.border(width = 1.dp, color = borderColor, shape = shape)
            }
        }
        .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }

    Box(modifier = baseModifier.padding(contentPadding)) {
        content()
    }
}

/**
 * Reusable primary action button in Teal with WCAG 2.2 AA-verified contrast.
 */
@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null
) {
    val colors = PostPilotTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val containerColor = if (enabled) colors.primary else colors.border
    val contentColor = if (enabled) colors.onPrimary else colors.textMuted

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(containerColor, shape)
            .clickable(enabled = enabled && !isLoading, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Reusable secondary outlined button matching the PostPilot enterprise token system.
 */
@Composable
fun AppSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val colors = PostPilotTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.borderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = colors.textPrimary,
            disabledContentColor = colors.textMuted
        ),
        modifier = modifier.height(48.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Shared text field colors for consistent form inputs across screens and dialogs.
 */
@Composable
fun appTextFieldColors(): TextFieldColors {
    val colors = PostPilotTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.elevatedSurface,
        unfocusedContainerColor = if (colors.isDark) colors.background.copy(alpha = 0.7f) else colors.surface,
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.borderStrong,
        focusedLabelColor = colors.primary,
        unfocusedLabelColor = colors.textSecondary,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedPlaceholderColor = colors.textMuted,
        unfocusedPlaceholderColor = colors.textMuted,
        cursorColor = colors.primary
    )
}

/**
 * Consistent enterprise top header bar for primary destinations.
 */
@Composable
fun AppTopBar(
    title: String,
    subtitle: String? = null,
    showBrandMark: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showBrandMark) {
                BrandMarkIcon(size = 38.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Reusable segmented control for switching themes, views, or tabs.
 */
@Composable
fun <T> AppSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String? = null
) {
    val colors = PostPilotTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.elevatedSurface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) colors.surface else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) colors.borderStrong else Color.Transparent,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable { onSelect(value) }
                    .let { m ->
                        if (testTagPrefix != null) {
                            m.testTag("${testTagPrefix}_${value.toString().lowercase()}")
                        } else {
                            m
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Restrained tinted rounded-square icon container for feature headers and KPI rows.
 */
@Composable
fun IconSquircle(
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor, shape)
            .border(1.dp, tint.copy(alpha = 0.2f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

/**
 * Compact circular quota gauge using Primary Teal and semantic gold near the limit.
 */
@Composable
fun QuotaRadialGauge(
    used: Long,
    limit: Long,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    val safeLimit = limit.coerceAtLeast(1L)
    val fraction = (used.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)
    val progressColor = if (fraction >= 0.85f) colors.gold else colors.primary

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 5.5.dp.toPx()
            val inset = strokeWidth / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = colors.border,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val sweep = if (fraction > 0f) 360f * fraction else 12f
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$used",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "/$safeLimit",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun LanguageSwitcherRow(
    selectedLocale: AppLocale,
    onSelectLocale: (AppLocale) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(colors.primarySoft)
                .border(1.dp, colors.primary.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(16.dp)
            )
        }
        AppLocale.entries.forEach { locale ->
            val selected = locale == selectedLocale
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) colors.primarySoft else colors.surface,
                border = BorderStroke(
                    1.dp,
                    if (selected) colors.primary.copy(alpha = 0.7f) else colors.border
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSelectLocale(locale) }
                    .testTag("lang_chip_${locale.code}")
            ) {
                Text(
                    text = locale.nativeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.primary else colors.textSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/**
 * Official PostPilot AI glowing cyan paper-plane brand mark.
 */
@Composable
fun BrandMarkIcon(
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    val shape = RoundedCornerShape(size * 0.26f)
    val borderColor = colors.secondary.copy(alpha = if (colors.isDark) 0.35f else 0.25f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_postpilot_logo_new),
            contentDescription = "PostPilot AI logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Official PostPilot AI wordmark: "PostPilot" in textPrimary + "AI" in Primary Teal.
 */
@Composable
fun PostPilotWordmark(
    fontSize: TextUnit = 19.sp,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append("PostPilot ")
            }
            withStyle(
                SpanStyle(
                    color = colors.primary,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append("AI")
            }
        },
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = fontSize,
            letterSpacing = (-0.3).sp
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Reusable enterprise loading placeholder block.
 */
@Composable
fun LoadingStateBlock(
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = colors.primary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}

/**
 * Reusable enterprise empty state block.
 */
@Composable
fun EmptyStateBlock(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconSquircle(
                icon = icon,
                tint = colors.primary,
                containerColor = colors.primarySoft,
                size = 46.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                GradientPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Visually restrained sample engagement trend chart.
 * Always paired with an explicit "Demo Data" badge so users never confuse sample metrics with live analytics.
 */
@Composable
fun DemoEngagementChart(
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    val points = listOf(0.28f, 0.42f, 0.36f, 0.58f, 0.53f, 0.72f, 0.80f)
    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val horizontalStep = size.width / (points.size - 1)
            val topPad = 12.dp.toPx()
            val bottomPad = 8.dp.toPx()
            val usableHeight = size.height - topPad - bottomPad

            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            listOf(0.25f, 0.6f, 0.95f).forEach { fraction ->
                val y = topPad + usableHeight * fraction
                drawLine(
                    color = colors.border.copy(alpha = 0.85f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
            }

            val coords = points.mapIndexed { index, value ->
                Offset(
                    x = index * horizontalStep,
                    y = topPad + usableHeight * (1f - value)
                )
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 0 until coords.size - 1) {
                    val p0 = coords[i]
                    val p1 = coords[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height - bottomPad)
                lineTo(coords.first().x, size.height - bottomPad)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
                        Color.Transparent
                    )
                )
            )

            drawPath(
                path = linePath,
                color = colors.primary,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            coords.forEachIndexed { index, point ->
                val isLast = index == coords.lastIndex
                drawCircle(
                    color = colors.surface,
                    radius = if (isLast) 4.5.dp.toPx() else 3.dp.toPx(),
                    center = point
                )
                drawCircle(
                    color = if (isLast) colors.gold else colors.secondary,
                    radius = if (isLast) 3.dp.toPx() else 2.dp.toPx(),
                    center = point
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            dayLabels.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == dayLabels.lastIndex) colors.textSecondary else colors.textMuted,
                    fontWeight = if (idx == dayLabels.lastIndex) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun BulletRow(
    text: String,
    accentColor: Color = PostPilotTheme.colors.primary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = PostPilotTheme.colors.textSecondary
        )
    }
}

/**
 * Reusable circular user avatar rendering the user's cached local profile photo
 * or cloud Firebase Storage [avatarUrl] with a Teal initials fallback,
 * optional edit badge, and upload progress indicator.
 */
@Composable
fun UserAvatar(
    displayName: String,
    avatarFilePath: String?,
    avatarVersion: Long = 0L,
    avatarUrl: String? = null,
    isUploading: Boolean = false,
    uploadProgress: Float = 0f,
    size: Dp = 44.dp,
    contentDescription: String? = null,
    showEditBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    val context = LocalContext.current
    val initials = displayName
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifEmpty { "P" }

    val hasValidFile = !avatarFilePath.isNullOrBlank() && File(avatarFilePath).exists()
    val hasRemoteUrl = !avatarUrl.isNullOrBlank()
    val containerModifier = modifier.let { base ->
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
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.primarySoft, CircleShape)
                .border(1.5.dp, colors.primary.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Always show initials underneath while remote image loads or if image fails
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = (size.value * 0.36f).sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.primary,
                maxLines = 1
            )

            if (hasValidFile) {
                val request = ImageRequest.Builder(context)
                    .data(File(avatarFilePath!!))
                    .memoryCacheKey("avatar_${avatarFilePath}_$avatarVersion")
                    .diskCacheKey("avatar_${avatarFilePath}_$avatarVersion")
                    .crossfade(true)
                    .build()
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription ?: displayName,
                    contentScale = ContentScale.Crop,
                    onError = { state ->
                        android.util.Log.w(
                            "PostPilotImage",
                            "Failed to load local avatar ($avatarFilePath): ${state.result.throwable.message}"
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (hasRemoteUrl) {
                val cacheKey = if (avatarVersion > 0L) {
                    "avatar_url_${avatarUrl}_$avatarVersion"
                } else {
                    "avatar_url_$avatarUrl"
                }
                val request = ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .crossfade(true)
                    .build()
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription ?: displayName,
                    contentScale = ContentScale.Crop,
                    onError = { state ->
                        android.util.Log.w(
                            "PostPilotImage",
                            "Failed to load remote avatar ($avatarUrl): ${state.result.throwable.message}"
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
                    val indicatorSize = (size * 0.52f).coerceIn(20.dp, 40.dp)
                    if (uploadProgress > 0f && uploadProgress < 1f) {
                        androidx.compose.material3.CircularProgressIndicator(
                            progress = { uploadProgress },
                            color = colors.secondary,
                            trackColor = colors.border,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(indicatorSize)
                        )
                    } else {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = colors.secondary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(indicatorSize)
                        )
                    }
                }
            }
        }
        if (showEditBadge) {
            val badgeSize = (size * 0.32f).coerceIn(18.dp, 30.dp)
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
                    modifier = Modifier.size(badgeSize * 0.54f)
                )
            }
        }
    }
}
