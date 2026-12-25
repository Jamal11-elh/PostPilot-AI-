package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic design tokens for the PostPilot AI warm coral & desert-inspired enterprise system.
 * Both Dark (default) and Light palettes share identical roles so every screen adapts cleanly.
 */
@Immutable
data class PostPilotPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val surfaceHighlight: Color,
    val border: Color,
    val borderStrong: Color,
    val primary: Color,
    val primaryPressed: Color,
    val primarySoft: Color,
    val onPrimary: Color,
    val secondary: Color,
    val secondarySoft: Color,
    val gold: Color,
    val goldSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val error: Color,
    val errorSoft: Color
)

val DarkPostPilotPalette = PostPilotPalette(
    isDark = true,
    background = Color(0xFF121110),
    surface = Color(0xFF1D1A18),
    elevatedSurface = Color(0xFF29221F),
    surfaceHighlight = Color(0xFF342B27),
    border = Color(0xFF39312C),
    borderStrong = Color(0xFF4E433C),
    primary = Color(0xFFF08061),
    primaryPressed = Color(0xFFD96A4C),
    primarySoft = Color(0xFF33211B),
    onPrimary = Color(0xFF1A120E),
    secondary = Color(0xFFE5C89E),
    secondarySoft = Color(0xFF2D251C),
    gold = Color(0xFFBE9244),
    goldSoft = Color(0xFF2C2316),
    textPrimary = Color(0xFFF7F3ED),
    textSecondary = Color(0xFFBDB1A6),
    textMuted = Color(0xFF94877C),
    success = Color(0xFF4CAF7D),
    successSoft = Color(0xFF182A20),
    warning = Color(0xFFE5B15A),
    warningSoft = Color(0xFF2E2414),
    error = Color(0xFFF07167),
    errorSoft = Color(0xFF341C1A)
)

val LightPostPilotPalette = PostPilotPalette(
    isDark = false,
    background = Color(0xFFF7F3ED),
    surface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFEFE7DD),
    surfaceHighlight = Color(0xFFE6DCD0),
    border = Color(0xFFE6DCD0),
    borderStrong = Color(0xFFD4C6B6),
    primary = Color(0xFFC85F43),
    primaryPressed = Color(0xFFAA4D34),
    primarySoft = Color(0xFFF8E5DF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF654433),
    secondarySoft = Color(0xFFEEE5DC),
    gold = Color(0xFF946B24),
    goldSoft = Color(0xFFF6ECD7),
    textPrimary = Color(0xFF211B17),
    textSecondary = Color(0xFF71665D),
    textMuted = Color(0xFF766A61),
    success = Color(0xFF1E7A4C),
    successSoft = Color(0xFFE3F2E9),
    warning = Color(0xFF986210),
    warningSoft = Color(0xFFF9EED9),
    error = Color(0xFFB83A2D),
    errorSoft = Color(0xFFFBE7E4)
)
