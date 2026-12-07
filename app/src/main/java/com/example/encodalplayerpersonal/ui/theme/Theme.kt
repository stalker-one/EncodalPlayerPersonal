package com.example.encodalplayerpersonal.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

private val EncodalDarkColorScheme =
  darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ObsidianSurfaceHighlight,
    onPrimaryContainer = ElectricCyan,
    secondary = CobaltBlue,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF172B57),
    onSecondaryContainer = CobaltSoft,
    tertiary = MintAccent,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighlight,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF1D2944),
    error = RoseDanger,
    onError = TextPrimary,
  )

private val EncodalLightColorScheme =
  lightColorScheme(
    primary = CobaltBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = ElectricCyanDim,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = MintAccent,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0xFFCBD5E1),
    error = RoseDanger,
    onError = Color.White,
  )

val EncodalShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

/** Re-tints the primary roles of [base] with a user-picked [accent] colour. */
private fun androidx.compose.material3.ColorScheme.withAccent(accent: Color, dark: Boolean) =
  if (dark) {
    copy(
      primary = accent,
      onPrimary = Color(0xFF0B1020),
      primaryContainer = lerp(surface, accent, 0.28f),
      onPrimaryContainer = accent,
      secondary = accent,
    )
  } else {
    copy(
      primary = accent,
      onPrimary = Color.White,
      primaryContainer = lerp(Color.White, accent, 0.18f),
      onPrimaryContainer = lerp(accent, Color.Black, 0.45f),
      secondary = accent,
    )
  }

/** Untouched density (default text size, default interface size) for chrome that must not change. */
val LocalBaseDensity = androidx.compose.runtime.staticCompositionLocalOf<Density> { Density(1f) }

@Composable
fun EncodalPlayerTheme(
  darkTheme: Boolean = true,
  accent: Color? = null,
  fontScale: Float = 1f,
  uiScale: Float = 1f,
  fontFamilyKey: String = "default",
  content: @Composable () -> Unit,
) {
  val base = if (darkTheme) EncodalDarkColorScheme else EncodalLightColorScheme
  val colorScheme = if (accent != null) base.withAccent(accent, darkTheme) else base

  val typography = remember(fontFamilyKey) { EncodalTypography.withFamily(fontFamilyFor(fontFamilyKey)) }
  val baseDensity = LocalDensity.current
  val baseDp = baseDensity.density * uiScale
  // sp = dp-density x fontScale, so divide to keep text size independent of the interface size.
  val userScale = fontScale / uiScale
  // Absolute, linear text scale (independent of the system font size, no non-linear curve).
  val scaled =
    remember(baseDp, userScale) {
      object : Density {
        override val density: Float = baseDp
        override val fontScale: Float = userScale
      }
    }

  val defaultDensity =
    remember(baseDensity.density) {
      object : Density {
        override val density: Float = baseDensity.density
        override val fontScale: Float = 1f
      }
    }

  CompositionLocalProvider(LocalDensity provides scaled, LocalBaseDensity provides defaultDensity) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = EncodalShapes,
      content = content,
    )
  }
}

/** Font choices offered on the App Theme screen. */
val FontChoices: List<Pair<String, String>> =
  listOf(
    "default" to "Jakarta",
    "grotesk" to "Grotesk",
    "sans" to "Sans",
    "serif" to "Serif",
    "mono" to "Mono",
    "cursive" to "Cursive",
  )

fun fontFamilyFor(key: String): FontFamily? =
  when (key) {
    "grotesk" -> SpaceGroteskFontFamily
    "sans" -> FontFamily.SansSerif
    "serif" -> FontFamily.Serif
    "mono" -> JetBrainsMonoFontFamily
    "cursive" -> FontFamily.Cursive
    else -> null // keep the per-style families defined in Type.kt
  }

private fun Typography.withFamily(family: FontFamily?): Typography =
  if (family == null) this
  else
    copy(
      displayLarge = displayLarge.copy(fontFamily = family),
      displayMedium = displayMedium.copy(fontFamily = family),
      displaySmall = displaySmall.copy(fontFamily = family),
      headlineLarge = headlineLarge.copy(fontFamily = family),
      headlineMedium = headlineMedium.copy(fontFamily = family),
      headlineSmall = headlineSmall.copy(fontFamily = family),
      titleLarge = titleLarge.copy(fontFamily = family),
      titleMedium = titleMedium.copy(fontFamily = family),
      titleSmall = titleSmall.copy(fontFamily = family),
      bodyLarge = bodyLarge.copy(fontFamily = family),
      bodyMedium = bodyMedium.copy(fontFamily = family),
      bodySmall = bodySmall.copy(fontFamily = family),
      labelLarge = labelLarge.copy(fontFamily = family),
      labelMedium = labelMedium.copy(fontFamily = family),
      labelSmall = labelSmall.copy(fontFamily = family),
    )
