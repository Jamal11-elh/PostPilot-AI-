package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic design tokens for the PostPilot AI Midnight Navy + Teal + Cyan system.
 * Dark is the default experience; Light uses the same roles with WCAG 2.2 AA (>= 4.5:1) contrast
 * for normal text and >= 3.0:1 for strong UI component boundaries (borderStrong).
 *
 * Brand anchors:
 * - Dark background: Midnight Navy (#08131A), surface (#10212B), elevated (#18303B)
 * - Dark Primary Teal: (#14B8A6), pressed (#0D9488), dark onPrimary (#08131A, 7.54:1)
 * - Dark Secondary Cyan: (#22D3EE)
 * - Dark Text: primary (#F1F7F8), secondary (#A0B5BE); borders (#29424C)
 * - Light background: blue-tinted off-white (#F3F7F9), surface (#FFFFFF), deep teal primary (#0F766E, 5.47:1 vs white)
 * - Light Secondary Cyan accent: (#0E7490, 5.36:1 vs white)
 * - Semantic gold, warning, success, and error retain recognizable hues.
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
    background = Color(0xFF08131A),
    surface = Color(0xFF10212B),
    elevatedSurface = Color(0xFF18303B),
    surfaceHighlight = Color(0xFF203C49),
    border = Color(0xFF29424C),
    borderStrong = Color(0xFF5A8294),
    primary = Color(0xFF14B8A6),
    primaryPressed = Color(0xFF0D9488),
    primarySoft = Color(0xFF0C2F30),
    onPrimary = Color(0xFF08131A),
    secondary = Color(0xFF22D3EE),
    secondarySoft = Color(0xFF0C2E3A),
    gold = Color(0xFFE5B95C),
    goldSoft = Color(0xFF2A2315),
    textPrimary = Color(0xFFF1F7F8),
    textSecondary = Color(0xFFA0B5BE),
    textMuted = Color(0xFF87A0AB),
    success = Color(0xFF4ADE80),
    successSoft = Color(0xFF0E2B22),
    warning = Color(0xFFF5BE62),
    warningSoft = Color(0xFF2E2313),
    error = Color(0xFFFF878E),
    errorSoft = Color(0xFF331B22)
)

val LightPostPilotPalette = PostPilotPalette(
    isDark = false,
    background = Color(0xFFF3F7F9),
    surface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFE8F0F3),
    surfaceHighlight = Color(0xFFDCE7EC),
    border = Color(0xFFCBD9DF),
    borderStrong = Color(0xFF6B8B99),
    primary = Color(0xFF0F766E),
    primaryPressed = Color(0xFF0B5E58),
    primarySoft = Color(0xFFE0F4F1),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF0E7490),
    secondarySoft = Color(0xFFDFF2F7),
    gold = Color(0xFF8A5E10),
    goldSoft = Color(0xFFFBF0D9),
    textPrimary = Color(0xFF0E1F28),
    textSecondary = Color(0xFF3F5864),
    textMuted = Color(0xFF4E6773),
    success = Color(0xFF157347),
    successSoft = Color(0xFFE0F3E8),
    warning = Color(0xFF915E0C),
    warningSoft = Color(0xFFFBF0DA),
    error = Color(0xFFB83240),
    errorSoft = Color(0xFFFCE8EA)
)
