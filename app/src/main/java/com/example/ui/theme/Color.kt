package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic design tokens for the PostPilot AI Midnight Indigo system.
 * Dark is the default experience; Light uses the same roles with WCAG 2.2 AA (>= 4.5:1) contrast
 * for normal text and >= 3.0:1 for strong UI component boundaries (borderStrong).
 *
 * Brand anchors:
 * - Dark background: Midnight Indigo (#0B1020), surface (#141C2F), elevated (#1C263F)
 * - Dark Primary Indigo: (#7667F8), pressed (#6353E5), dark onPrimary (#0B1020, 4.57:1)
 * - Dark Accent Cyan: (#36C8F0)
 * - Dark Text: primary (#F3F5FC), secondary (#AAB5CF); borders (#293654)
 * - Light background: cool off-white (#F7F8FC), surface (#FFFFFF), primary (#6855E8, 5.18:1 vs white)
 * - Semantic gold, warning, success (distinct emerald), and error retain recognizable hues.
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
    background = Color(0xFF0B1020),
    surface = Color(0xFF141C2F),
    elevatedSurface = Color(0xFF1C263F),
    surfaceHighlight = Color(0xFF243150),
    border = Color(0xFF293654),
    borderStrong = Color(0xFF556893),
    primary = Color(0xFF7667F8),
    primaryPressed = Color(0xFF6353E5),
    primarySoft = Color(0xFF211E45),
    onPrimary = Color(0xFF0B1020),
    secondary = Color(0xFF36C8F0),
    secondarySoft = Color(0xFF0E2A3C),
    gold = Color(0xFFE5B95C),
    goldSoft = Color(0xFF2B2416),
    textPrimary = Color(0xFFF3F5FC),
    textSecondary = Color(0xFFAAB5CF),
    textMuted = Color(0xFF8B99B8),
    success = Color(0xFF4ADE80),
    successSoft = Color(0xFF112D24),
    warning = Color(0xFFF5BE62),
    warningSoft = Color(0xFF2F2414),
    error = Color(0xFFFF878E),
    errorSoft = Color(0xFF351D24)
)

val LightPostPilotPalette = PostPilotPalette(
    isDark = false,
    background = Color(0xFFF7F8FC),
    surface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFEEF1F9),
    surfaceHighlight = Color(0xFFE2E7F4),
    border = Color(0xFFCFD6E6),
    borderStrong = Color(0xFF7B88A6),
    primary = Color(0xFF6855E8),
    primaryPressed = Color(0xFF5341D4),
    primarySoft = Color(0xFFF1EFFE),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF066F8E),
    secondarySoft = Color(0xFFE3F5FB),
    gold = Color(0xFF8A5E10),
    goldSoft = Color(0xFFFBF0D9),
    textPrimary = Color(0xFF11182C),
    textSecondary = Color(0xFF45506E),
    textMuted = Color(0xFF55607F),
    success = Color(0xFF157347),
    successSoft = Color(0xFFE0F3E8),
    warning = Color(0xFF915E0C),
    warningSoft = Color(0xFFFBF0DA),
    error = Color(0xFFB83240),
    errorSoft = Color(0xFFFCE8EA)
)
