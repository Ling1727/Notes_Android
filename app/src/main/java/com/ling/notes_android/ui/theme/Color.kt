package com.ling.notes_android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Design tokens for the Moji (墨记) DSH-style visual language.
 *
 * Every color used by feature screens should come from here instead of ad-hoc literals so
 * that light and dark themes stay in sync. The public shape of this class is part of the
 * shared contract in docs/ARCHITECTURE.md §3.1 — do not rename or reorder the fields.
 */
@Immutable
data class MojiColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val border: Color,
    val divider: Color,
    val success: Color,
    val danger: Color,
    val codeBackground: Color,
    val scrim: Color,
    val isDark: Boolean,
)

val LightMojiColors: MojiColors = MojiColors(
    background = Color(0xFFFAFAFA),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF4F4F5),
    primary = Color(0xFF4176E6),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFEDF3FF),
    textPrimary = Color(0xFF0F1115),
    textSecondary = Color(0xFF68707C),
    textTertiary = Color(0xFF9AA0A8),
    border = Color(0xFFE6E7EA),
    divider = Color(0xFFEFEFF1),
    success = Color(0xFF1F9D6B),
    danger = Color(0xFFE5484D),
    codeBackground = Color(0xFFF3F4F6),
    scrim = Color(0x66000000),
    isDark = false,
)

val DarkMojiColors: MojiColors = MojiColors(
    background = Color(0xFF171717),
    surface = Color(0xFF232324),
    surfaceMuted = Color(0xFF2B2B2D),
    primary = Color(0xFF7AAAFF),
    onPrimary = Color(0xFF0B1220),
    primarySoft = Color(0xFF1E2A42),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFFADB2B8),
    textTertiary = Color(0xFF7E838A),
    border = Color(0xFF343437),
    divider = Color(0xFF2D2D30),
    success = Color(0xFF5BCB9A),
    danger = Color(0xFFFF6B6E),
    codeBackground = Color(0xFF2B2B2E),
    scrim = Color(0x99000000),
    isDark = true,
)

/**
 * Ambient Moji color tokens. Defaults to [LightMojiColors]; [MojiTheme] overrides it.
 */
val LocalMojiColors = staticCompositionLocalOf { LightMojiColors }
