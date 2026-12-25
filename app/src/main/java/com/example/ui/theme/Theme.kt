package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.localization.AppLocale

enum class AppThemeMode(val code: String) {
    DARK("dark"),
    LIGHT("light");

    val isDark: Boolean get() = this == DARK

    companion object {
        fun fromCode(code: String?): AppThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DARK
    }
}

val LocalPostPilotPalette = staticCompositionLocalOf<PostPilotPalette> { DarkPostPilotPalette }

private fun buildColorScheme(palette: PostPilotPalette): ColorScheme = if (palette.isDark) {
    darkColorScheme(
        primary = palette.primary,
        onPrimary = palette.onPrimary,
        primaryContainer = palette.primarySoft,
        onPrimaryContainer = palette.primary,
        secondary = palette.secondary,
        onSecondary = palette.background,
        secondaryContainer = palette.secondarySoft,
        onSecondaryContainer = palette.secondary,
        tertiary = palette.gold,
        onTertiary = palette.background,
        tertiaryContainer = palette.goldSoft,
        onTertiaryContainer = palette.gold,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.elevatedSurface,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainerLowest = palette.background,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.elevatedSurface,
        surfaceContainerHighest = palette.surfaceHighlight,
        outline = palette.border,
        outlineVariant = palette.borderStrong,
        error = palette.error,
        onError = palette.onPrimary,
        errorContainer = palette.errorSoft,
        onErrorContainer = palette.error
    )
} else {
    lightColorScheme(
        primary = palette.primary,
        onPrimary = palette.onPrimary,
        primaryContainer = palette.primarySoft,
        onPrimaryContainer = palette.primary,
        secondary = palette.secondary,
        onSecondary = palette.surface,
        secondaryContainer = palette.secondarySoft,
        onSecondaryContainer = palette.secondary,
        tertiary = palette.gold,
        onTertiary = palette.surface,
        tertiaryContainer = palette.goldSoft,
        onTertiaryContainer = palette.gold,
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.elevatedSurface,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainerLowest = palette.surface,
        surfaceContainerLow = palette.background,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.elevatedSurface,
        surfaceContainerHighest = palette.surfaceHighlight,
        outline = palette.border,
        outlineVariant = palette.borderStrong,
        error = palette.error,
        onError = palette.onPrimary,
        errorContainer = palette.errorSoft,
        onErrorContainer = palette.error
    )
}

val PostPilotShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object PostPilotTheme {
    val colors: PostPilotPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalPostPilotPalette.current
}

@Composable
fun PostPilotTheme(
    locale: AppLocale = AppLocale.EN,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val palette = if (themeMode.isDark) DarkPostPilotPalette else LightPostPilotPalette
    val colorScheme = remember(palette) { buildColorScheme(palette) }
    val typography = remember(locale) { buildTypography(locale) }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !themeMode.isDark
            insetsController.isAppearanceLightNavigationBars = !themeMode.isDark
        }
    }

    CompositionLocalProvider(LocalPostPilotPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = PostPilotShapes,
            content = content
        )
    }
}
