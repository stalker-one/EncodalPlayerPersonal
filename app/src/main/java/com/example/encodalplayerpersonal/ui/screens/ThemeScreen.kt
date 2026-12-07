package com.example.encodalplayerpersonal.ui.screens

import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.encodalplayerpersonal.data.local.PlayerSettings
import com.example.encodalplayerpersonal.data.local.ThemeMode
import com.example.encodalplayerpersonal.ui.theme.FontChoices
import com.example.encodalplayerpersonal.ui.theme.fontFamilyFor
import androidx.compose.foundation.horizontalScroll

private data class Swatch(val accent: Long, val mode: ThemeMode)

private val SolidAccents =
  listOf(
    0xFFFB6350, 0xFFFF9950, 0xFFFFC431, 0xFFA0654C, 0xFFCFD818, 0xFFA0DA4F,
    0xFF4FCE60, 0xFF1BC48C, 0xFF4DB0E5, 0xFF5489E0, 0xFF5368E8, 0xFF9966EC,
    0xFFD955E5, 0xFFFF4D8D, 0xFFE84393,
  )

/** Light swatches first (plus a neutral grey), then the same accents on a dark base. */
private val ClassicSwatches: List<Swatch> =
  SolidAccents.map { Swatch(it, ThemeMode.LIGHT) } +
    Swatch(0xFF8A94A6, ThemeMode.LIGHT) +
    SolidAccents.map { Swatch(it, ThemeMode.DARK) }

private data class ArtTheme(val name: String, val accent: Long, val mode: ThemeMode, val top: Color, val bottom: Color)

// Original gradient themes (no third-party artwork): a name, an accent and two background colours.
private val ArtThemes =
  listOf(
    ArtTheme("Aurora", 0xFF2DD4BF, ThemeMode.LIGHT, Color(0xFFB8F3E6), Color(0xFF8EC5FC)),
    ArtTheme("Aurora", 0xFF2DD4BF, ThemeMode.DARK, Color(0xFF0B3B3C), Color(0xFF1B2A5C)),
    ArtTheme("Sunset", 0xFFFF7A59, ThemeMode.LIGHT, Color(0xFFFFD6A5), Color(0xFFFF9AA2)),
    ArtTheme("Sunset", 0xFFFF7A59, ThemeMode.DARK, Color(0xFF3A1C3F), Color(0xFF7A2E3B)),
    ArtTheme("Ocean", 0xFF38BDF8, ThemeMode.LIGHT, Color(0xFFBDE6FF), Color(0xFF5BC0EB)),
    ArtTheme("Ocean", 0xFF38BDF8, ThemeMode.DARK, Color(0xFF0A1F44), Color(0xFF0E5A8A)),
    ArtTheme("Forest", 0xFF4ADE80, ThemeMode.LIGHT, Color(0xFFD4F5C4), Color(0xFF8FD694)),
    ArtTheme("Forest", 0xFF4ADE80, ThemeMode.DARK, Color(0xFF0F2A1D), Color(0xFF1F5B3A)),
    ArtTheme("Violet", 0xFFA78BFA, ThemeMode.LIGHT, Color(0xFFE4D9FF), Color(0xFFB9A4F7)),
  )

@Composable
fun ThemeScreen(
  settings: PlayerSettings,
  onChoose: (ThemeMode, Long) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  onTextStyle: (Float, String) -> Unit = { _, _ -> },
  onUiScale: (Float) -> Unit = {},
) {
  val usingMode = settings.themeMode
  val usingAccent = settings.accentColor

  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(title = "App Theme", subtitle = "Modes, Classic Swatches & Gradient Art Themes", onBack = onBack)
    Column(
      modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      SectionTitle("Display Mode")
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        ModeCard("Adaptive", "Follows system light/dark", Icons.Outlined.DesktopWindows,
          usingMode == ThemeMode.ADAPTIVE && usingAccent == 0L, Modifier.weight(1f)) { onChoose(ThemeMode.ADAPTIVE, 0L) }
        ModeCard("Light Theme", "Crisp #F4F7FC surface", Icons.Outlined.LightMode,
          usingMode == ThemeMode.LIGHT && usingAccent == 0L, Modifier.weight(1f)) { onChoose(ThemeMode.LIGHT, 0L) }
        ModeCard("Dark Theme", "Obsidian #090B0E studio", Icons.Outlined.DarkMode,
          usingMode == ThemeMode.DARK && usingAccent == 0L, Modifier.weight(1f)) { onChoose(ThemeMode.DARK, 0L) }
      }

      SectionTitle("Text Size")
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        listOf("Small" to 0.85f, "Compact" to 0.92f, "Normal" to 1.0f, "Large" to 1.12f, "Extra large" to 1.25f).forEach { (label, value) ->
          androidx.compose.material3.FilterChip(
            selected = kotlin.math.abs(settings.fontScale - value) < 0.02f,
            onClick = { onTextStyle(value, settings.fontFamilyKey) },
            label = { Text(label) },
          )
        }
      }

      var sliderPx by androidx.compose.runtime.remember(settings.fontScale) {
        androidx.compose.runtime.mutableFloatStateOf((settings.fontScale * 14f).coerceIn(10f, 24f))
      }
      Text(
        "Custom size: ${sliderPx.toInt()} px",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      androidx.compose.material3.Slider(
        value = sliderPx,
        onValueChange = { sliderPx = it },
        onValueChangeFinished = { onTextStyle(sliderPx.toInt() / 14f, settings.fontFamilyKey) },
        valueRange = 10f..24f,
        steps = 13,
      )

      SectionTitle("Interface Size (lists & buttons)")
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        listOf("Tiny" to 0.75f, "Compact" to 0.85f, "Snug" to 0.92f, "Normal" to 1.0f, "Large" to 1.1f).forEach { (label, value) ->
          androidx.compose.material3.FilterChip(
            selected = kotlin.math.abs(settings.uiScale - value) < 0.02f,
            onClick = { onUiScale(value) },
            label = { Text(label) },
          )
        }
      }
      var uiSlider by androidx.compose.runtime.remember(settings.uiScale) {
        androidx.compose.runtime.mutableFloatStateOf(settings.uiScale.coerceIn(0.7f, 1.15f))
      }
      Text(
        "Custom: ${(uiSlider * 100).toInt()}%",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      androidx.compose.material3.Slider(
        value = uiSlider,
        onValueChange = { uiSlider = it },
        onValueChangeFinished = { onUiScale(uiSlider) },
        valueRange = 0.7f..1.15f,
      )

      SectionTitle("Font Style")
      FontChoices.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
          row.forEach { (key, label) ->
            val chosen = settings.fontFamilyKey == key
            val accent = MaterialTheme.colorScheme.primary
            val shape = RoundedCornerShape(20.dp)
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.weight(1f)
                  .clip(shape)
                  .background(if (chosen) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
                  .border(if (chosen) 1.5.dp else 1.dp, if (chosen) accent else MaterialTheme.colorScheme.outlineVariant, shape)
                  .clickable { onTextStyle(settings.fontScale, key) }
                  .padding(vertical = 14.dp),
            ) {
              Text("Aa", fontSize = 26.sp, fontFamily = fontFamilyFor(key))
              Text(label, style = MaterialTheme.typography.bodyMedium)
            }
          }
          repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
      }

      SectionTitle("Classic Light Swatches")
      SwatchGrid(ClassicSwatches.filter { it.mode == ThemeMode.LIGHT }, usingMode, usingAccent, onChoose)

      SectionTitle("Classic Dark Swatches")
      SwatchGrid(ClassicSwatches.filter { it.mode == ThemeMode.DARK }, usingMode, usingAccent, onChoose)

      SectionTitle("Other Themes (Art Gradients)")
      ArtThemes.filter { it.mode == ThemeMode.LIGHT }.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
          row.forEach { theme ->
            ArtTile(
              theme = theme,
              selected = usingAccent == theme.accent && usingMode == theme.mode,
              modifier = Modifier.weight(1f),
            ) {
              onChoose(theme.mode, theme.accent)
            }
          }
          repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
        }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
private fun SectionTitle(text: String) {
  Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun SwatchGrid(
  swatches: List<Swatch>,
  usingMode: ThemeMode,
  usingAccent: Long,
  onChoose: (ThemeMode, Long) -> Unit,
) {
  swatches.chunked(8).forEach { row ->
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      row.forEach { sw ->
        SwatchTile(
          swatch = sw,
          selected = usingAccent == sw.accent && usingMode == sw.mode,
          modifier = Modifier.weight(1f),
        ) {
          onChoose(sw.mode, sw.accent)
        }
      }
      repeat(8 - row.size) { Spacer(Modifier.weight(1f)) }
    }
  }
}

@Composable
private fun ModeCard(
  label: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val accent = MaterialTheme.colorScheme.primary
  val shape = RoundedCornerShape(24.dp)
  Column(
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      modifier
        .clip(shape)
        .background(if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
        .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant, shape)
        .clickable(onClick = onClick)
        .padding(16.dp)
        .testTag("theme_mode_${label.replace(" ", "_").lowercase()}"),
  ) {
    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(32.dp))
    Spacer(Modifier.height(6.dp))
    Text(label, style = MaterialTheme.typography.titleMedium)
    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun SwatchTile(swatch: Swatch, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
  val color = Color(swatch.accent.toInt())
  val shape = RoundedCornerShape(18.dp)
  Box(
    modifier =
      modifier
        .aspectRatio(1f)
        .clip(shape)
        .clickable(onClick = onClick)
        .border(BorderStroke(1.dp, color.copy(alpha = 0.6f)), shape),
    contentAlignment = Alignment.Center,
  ) {
    val base = if (swatch.mode == ThemeMode.DARK) Color(0xFF2C2F3B) else Color(0xFFF1F3F8)
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            androidx.compose.ui.graphics.Brush.linearGradient(
              0.0f to color,
              0.5f to color,
              0.5f to base,
              1.0f to base,
            )
          )
    )
    if (selected) {
      Box(
        modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Default.Check, contentDescription = "Using", tint = Color(0xFF1B2A4A), modifier = Modifier.size(16.dp))
      }
    }
  }
}

@Composable
private fun ArtTile(theme: ArtTheme, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
  val shape = RoundedCornerShape(26.dp)
  Box(
    modifier =
      modifier
        .height(88.dp)
        .clip(shape)
        .background(Brush.linearGradient(listOf(theme.top, theme.bottom)))
        .clickable(onClick = onClick)
        .then(if (selected) Modifier.border(BorderStroke(3.dp, Color(theme.accent.toInt())), shape) else Modifier),
  ) {
    Column(modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp)) {
      Text(theme.name, color = Color(0xFF1B2A4A), style = MaterialTheme.typography.titleLarge)
      Text(
        "#%06X".format(theme.accent and 0xFFFFFF),
        color = Color(0xFF1B2A4A).copy(alpha = 0.75f),
        style = MaterialTheme.typography.bodyLarge,
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
      )
    }
  }
}
