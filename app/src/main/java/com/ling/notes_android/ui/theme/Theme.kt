package com.ling.notes_android.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Entry point for Moji's design system.
 *
 * Usage:
 * ```
 * MojiTheme(darkTheme = darkTheme) { AppContent() }
 * ```
 * Inside the content, read tokens via [MojiTheme.colors], [MojiTheme.typography] and
 * [MojiTheme.isDark]. Material3 components (dialogs, ripples, text selection handles, ...)
 * automatically follow the same scheme because [MaterialTheme] is configured below.
 */
object MojiTheme {
    val colors: MojiColors
        @Composable @ReadOnlyComposable get() = LocalMojiColors.current

    val typography: MojiTypography
        @Composable @ReadOnlyComposable get() = LocalMojiTypography.current

    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalMojiColors.current.isDark
}

@Composable
fun MojiTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkMojiColors else LightMojiColors
    val colorScheme = if (darkTheme) DarkMojiColorScheme else LightMojiColorScheme

    // Keep system bar icons readable in both themes. The app is edge-to-edge, so screens
    // draw behind the status/navigation bars and the icon appearance must follow our theme
    // rather than the system's dark-mode setting.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalMojiColors provides colors,
        LocalMojiTypography provides MojiTypographyDefaults,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MojiMaterialTypography,
            shapes = MojiShapes,
            content = content,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Material3 bridge
// ---------------------------------------------------------------------------------------------

private val LightMojiColorScheme = lightColorScheme(
    primary = LightMojiColors.primary,
    onPrimary = LightMojiColors.onPrimary,
    primaryContainer = LightMojiColors.primarySoft,
    onPrimaryContainer = LightMojiColors.textPrimary,
    inversePrimary = LightMojiColors.primary,
    secondary = LightMojiColors.primary,
    onSecondary = LightMojiColors.onPrimary,
    secondaryContainer = LightMojiColors.primarySoft,
    onSecondaryContainer = LightMojiColors.textPrimary,
    tertiary = LightMojiColors.primary,
    onTertiary = LightMojiColors.onPrimary,
    tertiaryContainer = LightMojiColors.primarySoft,
    onTertiaryContainer = LightMojiColors.textPrimary,
    background = LightMojiColors.background,
    onBackground = LightMojiColors.textPrimary,
    surface = LightMojiColors.surface,
    onSurface = LightMojiColors.textPrimary,
    surfaceVariant = LightMojiColors.surfaceMuted,
    onSurfaceVariant = LightMojiColors.textSecondary,
    surfaceTint = LightMojiColors.primary,
    inverseSurface = LightMojiColors.textPrimary,
    inverseOnSurface = LightMojiColors.background,
    error = LightMojiColors.danger,
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF7A1A1D),
    outline = LightMojiColors.border,
    outlineVariant = LightMojiColors.divider,
    scrim = LightMojiColors.scrim,
    surfaceBright = LightMojiColors.surface,
    surfaceDim = LightMojiColors.surfaceMuted,
    surfaceContainerLowest = LightMojiColors.surface,
    surfaceContainerLow = LightMojiColors.surface,
    surfaceContainer = LightMojiColors.surface,
    surfaceContainerHigh = LightMojiColors.surface,
    surfaceContainerHighest = LightMojiColors.surfaceMuted,
)

private val DarkMojiColorScheme = darkColorScheme(
    primary = DarkMojiColors.primary,
    onPrimary = DarkMojiColors.onPrimary,
    primaryContainer = DarkMojiColors.primarySoft,
    onPrimaryContainer = DarkMojiColors.textPrimary,
    inversePrimary = DarkMojiColors.primary,
    secondary = DarkMojiColors.primary,
    onSecondary = DarkMojiColors.onPrimary,
    secondaryContainer = DarkMojiColors.primarySoft,
    onSecondaryContainer = DarkMojiColors.textPrimary,
    tertiary = DarkMojiColors.primary,
    onTertiary = DarkMojiColors.onPrimary,
    tertiaryContainer = DarkMojiColors.primarySoft,
    onTertiaryContainer = DarkMojiColors.textPrimary,
    background = DarkMojiColors.background,
    onBackground = DarkMojiColors.textPrimary,
    surface = DarkMojiColors.surface,
    onSurface = DarkMojiColors.textPrimary,
    surfaceVariant = DarkMojiColors.surfaceMuted,
    onSurfaceVariant = DarkMojiColors.textSecondary,
    surfaceTint = DarkMojiColors.primary,
    inverseSurface = DarkMojiColors.textPrimary,
    inverseOnSurface = DarkMojiColors.background,
    error = DarkMojiColors.danger,
    onError = Color(0xFF2B0B0D),
    errorContainer = Color(0xFF3A1D1F),
    onErrorContainer = Color(0xFFFFDAD9),
    outline = DarkMojiColors.border,
    outlineVariant = DarkMojiColors.divider,
    scrim = DarkMojiColors.scrim,
    surfaceBright = DarkMojiColors.surface,
    surfaceDim = DarkMojiColors.surfaceMuted,
    surfaceContainerLowest = DarkMojiColors.surface,
    surfaceContainerLow = DarkMojiColors.surface,
    surfaceContainer = DarkMojiColors.surface,
    surfaceContainerHigh = DarkMojiColors.surface,
    surfaceContainerHighest = DarkMojiColors.surfaceMuted,
)

private val MojiMaterialTypography: Typography = MojiTypographyDefaults.let { t ->
    Typography(
        displayLarge = t.brand.copy(fontSize = 34.sp, lineHeight = 40.sp),
        displayMedium = t.brand.copy(fontSize = 30.sp, lineHeight = 36.sp),
        displaySmall = t.brand.copy(fontSize = 28.sp, lineHeight = 34.sp),
        headlineLarge = t.screenTitle.copy(fontSize = 28.sp, lineHeight = 34.sp),
        headlineMedium = t.screenTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
        headlineSmall = t.screenTitle.copy(fontSize = 20.sp, lineHeight = 26.sp),
        titleLarge = t.screenTitle,
        titleMedium = t.sectionTitle,
        titleSmall = t.cardTitle,
        bodyLarge = t.body,
        bodyMedium = t.bodySmall,
        bodySmall = t.caption,
        labelLarge = t.button,
        labelMedium = t.label,
        labelSmall = t.caption.copy(fontWeight = FontWeight.Medium),
    )
}

private val MojiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// ---------------------------------------------------------------------------------------------
// Compatibility shim for the template entry point. New code must use MojiTheme.
// ---------------------------------------------------------------------------------------------

@Deprecated(
    message = "Use MojiTheme(darkTheme, content) instead.",
    replaceWith = ReplaceWith("MojiTheme(darkTheme, content)", "com.ling.notes_android.ui.theme.MojiTheme"),
)
@Composable
fun Notes_AndroidTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    @Suppress("UNUSED_VARIABLE") val ignoredDynamicColor = dynamicColor
    MojiTheme(darkTheme = darkTheme, content = content)
}
