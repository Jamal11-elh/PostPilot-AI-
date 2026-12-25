package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic design tokens for the PostPilot AI Midnight Blue + Electric Indigo system.
 * Dark is the default experience; Light uses the same roles with accessible contrast.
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
    elevatedSurface = Color(0xFF1C2740),
    surfaceHighlight = Color(0xFF24314D),
    border = Color(0xFF293550),
    borderStrong = Color(0xFF3A4968),
    primary = Color(0xFF7667F8),
    primaryPressed = Color(0xFF6555E8),
    primarySoft = Color(0xFF28234F),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF36C8F0),
    secondarySoft = Color(0xFF123346),
    gold = Color(0xFF36C8F0),
    goldSoft = Color(0xFF123346),
    textPrimary = Color(0xFFF4F6FC),
    textSecondary = Color(0xFF929CB2),
    textMuted = Color(0xFF6E7890),
    success = Color(0xFF36C995),
    successSoft = Color(0xFF153A35),
    warning = Color(0xFFF4B860),
    warningSoft = Color(0xFF3A2D1D),
    error = Color(0xFFF07178),
    errorSoft = Color(0xFF3A202B)
)

val LightPostPilotPalette = PostPilotPalette(
    isDark = false,
    background = Color(0xFFF7F8FC),
    surface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFEEF1F8),
    surfaceHighlight = Color(0xFFE7EBF5),
    border = Color(0xFFE1E6F0),
    borderStrong = Color(0xFFC9D1E2),
    primary = Color(0xFF6855E8),
    primaryPressed = Color(0xFF5745D3),
    primarySoft = Color(0xFFECE9FF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF168EBB),
    secondarySoft = Color(0xFFE1F3F9),
    gold = Color(0xFF168EBB),
    goldSoft = Color(0xFFE1F3F9),
    textPrimary = Color(0xFF172033),
    textSecondary = Color(0xFF69758C),
    textMuted = Color(0xFF8490A5),
    success = Color(0xFF168C66),
    successSoft = Color(0xFFE1F4EC),
    warning = Color(0xFFB87918),
    warningSoft = Color(0xFFFBF1DE),
    error = Color(0xFFD84F5B),
    errorSoft = Color(0xFFFBE9EB)
)
