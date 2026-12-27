package com.example.ui.create

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.IconSquircle
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.PostPilotTheme

@Composable
fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    testTag: String? = null
) {
    val taggedModifier = if (testTag != null) modifier.fillMaxWidth().testTag(testTag) else modifier.fillMaxWidth()
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = {
            Text(
                text = placeholder,
                color = PostPilotTheme.colors.textMuted
            )
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(12.dp),
        colors = appTextFieldColors(),
        modifier = taggedModifier
    )
}

@Composable
fun <T> StudioChipSelector(
    label: String,
    items: List<T>,
    selectedItem: T,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEachIndexed { index, item ->
                val selected = item == selectedItem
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
                        .clickable { onSelect(item) }
                        .testTag("${tagPrefix}_$index")
                ) {
                    Text(
                        text = itemLabel(item),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) colors.primary else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StudioGeneratingCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    GlassCard(
        highlighted = false,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(18.dp),
        accentBorder = Brush.verticalGradient(
            listOf(colors.primary.copy(alpha = 0.55f), colors.border)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primarySoft)
                    .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = colors.primary,
                    strokeWidth = 2.5.dp
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun StudioErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(18.dp),
        accentBorder = Brush.verticalGradient(
            listOf(colors.error.copy(alpha = 0.7f), colors.error.copy(alpha = 0.25f))
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconSquircle(
                    icon = Icons.Rounded.ErrorOutline,
                    tint = colors.error,
                    containerColor = colors.errorSoft,
                    size = 38.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = com.example.core.localization.LocalStudioStrings.current.generationFailed,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.error.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                modifier = Modifier.testTag("studio_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(com.example.core.localization.LocalAppStrings.current.retry)
            }
        }
    }
}

@Composable
fun StudioCopyCard(
    title: String,
    body: String,
    icon: ImageVector = Icons.Rounded.AutoAwesome,
    accent: Color = PostPilotTheme.colors.gold,
    accentContainer: Color = PostPilotTheme.colors.goldSoft,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PostPilotTheme.colors
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconSquircle(
                        icon = icon,
                        tint = accent,
                        containerColor = accentContainer,
                        size = 32.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("copy_${title.lowercase().replace(" ", "_")}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = com.example.core.localization.LocalStudioStrings.current.copyTargetFmt.format(title),
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun StudioBulletOutputCard(
    title: String,
    items: List<String>,
    icon: ImageVector,
    accent: Color,
    accentContainer: Color,
    onCopyAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val colors = PostPilotTheme.colors
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconSquircle(
                        icon = icon,
                        tint = accent,
                        containerColor = accentContainer,
                        size = 32.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onCopyAll) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = com.example.core.localization.LocalStudioStrings.current.copyTargetFmt.format(title),
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            items.forEachIndexed { idx, line ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (idx < items.lastIndex) {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
fun StudioMoreOptionsSection(
    expanded: Boolean,
    filledCount: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "studio_more_options_toggle",
    content: @Composable () -> Unit
) {
    val colors = PostPilotTheme.colors
    val s = com.example.core.localization.LocalStudioStrings.current
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = shape,
            color = colors.elevatedSurface.copy(alpha = 0.7f),
            border = BorderStroke(
                width = 1.dp,
                color = if (expanded) colors.primary.copy(alpha = 0.5f) else colors.border
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(shape)
                .clickable(onClick = onToggle)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (expanded) s.fewerOptionsLabel else s.moreOptionsLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (expanded) colors.primary else colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!expanded && filledCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.primarySoft,
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "$filledCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) {
                        androidx.compose.material.icons.Icons.Rounded.KeyboardArrowUp
                    } else {
                        androidx.compose.material.icons.Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = if (expanded) s.collapseLabel else s.expandLabel,
                    tint = if (expanded) colors.primary else colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = expanded,
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun StudioAccuracyWarningBanner(
    categories: List<com.example.core.ai.AccuracyWarningCategory>,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return
    val colors = PostPilotTheme.colors
    val s = com.example.core.localization.LocalStudioStrings.current
    val labels = categories.distinct().map { cat ->
        when (cat) {
            com.example.core.ai.AccuracyWarningCategory.DISCOUNT -> s.accuracyCatDiscount
            com.example.core.ai.AccuracyWarningCategory.PRICE -> s.accuracyCatPrice
            com.example.core.ai.AccuracyWarningCategory.DEADLINE -> s.accuracyCatDeadline
            com.example.core.ai.AccuracyWarningCategory.STOCK -> s.accuracyCatStock
            com.example.core.ai.AccuracyWarningCategory.GUARANTEE -> s.accuracyCatGuarantee
        }
    }.joinToString(", ")

    GlassCard(
        highlighted = false,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        accentBorder = Brush.verticalGradient(
            listOf(colors.warning.copy(alpha = 0.75f), colors.warning.copy(alpha = 0.3f))
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_accuracy_warning_banner")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconSquircle(
                icon = androidx.compose.material.icons.Icons.Rounded.WarningAmber,
                tint = colors.warning,
                containerColor = colors.warningSoft,
                size = 34.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = s.accuracyWarningTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.warning,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = s.accuracyWarningBodyFmt.format(labels),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

