package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ZorvexThemeMode {
  DARK,
  LIGHT,
  SYSTEM,
}

/**
 * Holds the active theme preference so Settings can switch themes dynamically in Part 3 & Part 7.
 */
class ThemeController(initialMode: ZorvexThemeMode = ZorvexThemeMode.DARK) {
  private val _themeMode = MutableStateFlow(initialMode)
  val themeMode: StateFlow<ZorvexThemeMode> = _themeMode.asStateFlow()

  fun setThemeMode(mode: ZorvexThemeMode) {
    _themeMode.value = mode
  }
}

@Immutable
data class ZorvexExtendedColors(
  val isDark: Boolean,
  val obsidianBackdrop: Color,
  val deepVoid: Color,
  val glassFill: Color,
  val glassHighlight: Color,
  val hairlineBorder: Color,
  val chromeLight: Color,
  val chromeMid: Color,
  val chromeShadow: Color,
  val cyanGlow: Color,
  val cyanSoft: Color,
  val violetGlow: Color,
  val violetSoft: Color,
  val crimsonGlow: Color,
  val crimsonSoft: Color,
  val statusSuccess: Color,
  val textMuted: Color,
)

private val ZorvexDarkExtendedColors =
  ZorvexExtendedColors(
    isDark = true,
    obsidianBackdrop = ZorvexObsidian,
    deepVoid = ZorvexDeepVoid,
    glassFill = ZorvexGlassFill,
    glassHighlight = ZorvexGlassHighlight,
    hairlineBorder = ZorvexHairline,
    chromeLight = ZorvexChromeLight,
    chromeMid = ZorvexChromeMid,
    chromeShadow = ZorvexChromeShadow,
    cyanGlow = ZorvexCyan,
    cyanSoft = ZorvexCyanSoft,
    violetGlow = ZorvexViolet,
    violetSoft = ZorvexVioletSoft,
    crimsonGlow = ZorvexCrimson,
    crimsonSoft = ZorvexCrimsonSoft,
    statusSuccess = ZorvexSuccess,
    textMuted = ZorvexTextMuted,
  )

private val ZorvexLightExtendedColors =
  ZorvexExtendedColors(
    isDark = false,
    obsidianBackdrop = ZorvexLightCanvas,
    deepVoid = ZorvexLightDeep,
    glassFill = ZorvexLightGlassFill,
    glassHighlight = ZorvexLightGlassHighlight,
    hairlineBorder = ZorvexLightHairline,
    chromeLight = ZorvexLightChromeDark,
    chromeMid = ZorvexLightChromeMid,
    chromeShadow = ZorvexLightChromeShadow,
    cyanGlow = ZorvexLightCyan,
    cyanSoft = ZorvexLightCyanSoft,
    violetGlow = ZorvexLightViolet,
    violetSoft = ZorvexLightVioletSoft,
    crimsonGlow = ZorvexLightCrimson,
    crimsonSoft = ZorvexLightCrimsonSoft,
    statusSuccess = ZorvexLightSuccess,
    textMuted = ZorvexLightTextMuted,
  )

private val LocalZorvexExtendedColors = staticCompositionLocalOf { ZorvexDarkExtendedColors }

private val ZorvexDarkColorScheme =
  darkColorScheme(
    primary = ZorvexCyan,
    onPrimary = ZorvexObsidian,
    primaryContainer = ZorvexSurfaceElevated,
    onPrimaryContainer = ZorvexChromeLight,
    secondary = ZorvexViolet,
    onSecondary = ZorvexObsidian,
    secondaryContainer = ZorvexSurface,
    onSecondaryContainer = ZorvexTextPrimary,
    tertiary = ZorvexCrimson,
    onTertiary = ZorvexChromeLight,
    background = ZorvexObsidian,
    onBackground = ZorvexTextPrimary,
    surface = ZorvexSurface,
    onSurface = ZorvexTextPrimary,
    surfaceVariant = ZorvexSurfaceElevated,
    onSurfaceVariant = ZorvexTextSecondary,
    outline = ZorvexHairline,
    outlineVariant = ZorvexGlassHighlight,
  )

private val ZorvexLightColorScheme =
  lightColorScheme(
    primary = ZorvexLightCyan,
    onPrimary = ZorvexLightSurface,
    primaryContainer = ZorvexLightSurfaceElevated,
    onPrimaryContainer = ZorvexLightTextPrimary,
    secondary = ZorvexLightViolet,
    onSecondary = ZorvexLightSurface,
    secondaryContainer = ZorvexLightSurfaceElevated,
    onSecondaryContainer = ZorvexLightTextPrimary,
    tertiary = ZorvexLightCrimson,
    onTertiary = ZorvexLightSurface,
    background = ZorvexLightCanvas,
    onBackground = ZorvexLightTextPrimary,
    surface = ZorvexLightSurface,
    onSurface = ZorvexLightTextPrimary,
    surfaceVariant = ZorvexLightSurfaceElevated,
    onSurfaceVariant = ZorvexLightTextSecondary,
    outline = ZorvexLightHairline,
    outlineVariant = ZorvexLightGlassHighlight,
  )

object ZorvexThemeTokens {
  val colors: ZorvexExtendedColors
    @Composable @ReadOnlyComposable get() = LocalZorvexExtendedColors.current
}

/**
 * Root theme for ZORVEX supporting Dark, Light, and System modes while defaulting to the signature
 * dark obsidian aesthetic.
 */
@Composable
fun ZorvexTheme(
  themeMode: ZorvexThemeMode = ZorvexThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val useDarkTheme =
    when (themeMode) {
      ZorvexThemeMode.DARK -> true
      ZorvexThemeMode.LIGHT -> false
      ZorvexThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !useDarkTheme
        insetsController.isAppearanceLightNavigationBars = !useDarkTheme
      }
    }
  }

  val extendedColors = if (useDarkTheme) ZorvexDarkExtendedColors else ZorvexLightExtendedColors
  val colorScheme = if (useDarkTheme) ZorvexDarkColorScheme else ZorvexLightColorScheme

  CompositionLocalProvider(LocalZorvexExtendedColors provides extendedColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = ZorvexTypography,
      shapes = ZorvexShapes,
      content = content,
    )
  }
}
