package com.example.encodalplayerpersonal.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.encodalplayerpersonal.player.EqualizerUiState
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg
import com.example.encodalplayerpersonal.ui.viewmodel.PlayerUiState
import com.example.encodalplayerpersonal.ui.viewmodel.TrackOption
import com.example.encodalplayerpersonal.util.formatDuration
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpeedBottomSheet(
  currentSpeed: Float,
  onSelectSpeed: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
        Text(
          text = String.format(Locale.US, "%.2fx", currentSpeed),
          style = MaterialTheme.typography.titleMedium,
          color = ElectricCyan,
        )
      }
      Slider(
        value = currentSpeed,
        onValueChange = { onSelectSpeed((it * 20f).toInt() / 20f) },
        valueRange = 0.25f..4.0f,
        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f).forEach { preset ->
          FilterChip(
            selected = kotlin.math.abs(currentSpeed - preset) < 0.04f,
            onClick = { onSelectSpeed(preset) },
            label = { Text("${preset}x") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                selectedLabelColor = ElectricCyan,
              ),
          )
        }
      }
      Spacer(modifier = Modifier.height(14.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTracksBottomSheet(
  audioTracks: List<TrackOption>,
  onSelectTrack: (TrackOption) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Audio Tracks", style = MaterialTheme.typography.titleLarge)
      if (audioTracks.isEmpty()) {
        Text(
          "No selectable audio tracks detected for this media.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      } else {
        audioTracks.forEach { track ->
          TrackRowItem(
            label = track.label,
            selected = track.isSelected,
            onClick = {
              onSelectTrack(track)
              onDismiss()
            },
          )
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitlesBottomSheet(
  subtitleTracks: List<TrackOption>,
  subtitlesEnabled: Boolean,
  subtitleFontSizeSp: Float,
  onSelectTrack: (TrackOption?) -> Unit,
  onPickExternalSubtitle: () -> Unit,
  onSubtitleSizeChange: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Subtitles & Captions", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = onPickExternalSubtitle) {
          Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Open .SRT / .VTT")
        }
      }

      TrackRowItem(
        label = "Off (Disable Subtitles)",
        selected = !subtitlesEnabled,
        leadingIcon = { Icon(Icons.Default.SubtitlesOff, null, modifier = Modifier.size(18.dp)) },
        onClick = {
          onSelectTrack(null)
          onDismiss()
        },
      )

      subtitleTracks.forEach { track ->
        TrackRowItem(
          label = track.label,
          selected = subtitlesEnabled && track.isSelected,
          leadingIcon = { Icon(Icons.Default.ClosedCaption, null, modifier = Modifier.size(18.dp)) },
          onClick = {
            onSelectTrack(track)
            onDismiss()
          },
        )
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Text Size", style = MaterialTheme.typography.titleSmall)
        Text(
          "${subtitleFontSizeSp.toInt()} sp",
          style = MaterialTheme.typography.labelMedium,
          color = ElectricCyan,
        )
      }
      Slider(
        value = subtitleFontSizeSp,
        onValueChange = onSubtitleSizeChange,
        valueRange = 14f..28f,
        colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
      )
      Spacer(modifier = Modifier.height(14.dp))
    }
  }
}

@Composable
private fun TrackRowItem(
  label: String,
  selected: Boolean,
  leadingIcon: (@Composable () -> Unit)? = null,
  onClick: () -> Unit,
) {
  Surface(
    color =
      if (selected) ElectricCyan.copy(alpha = 0.16f)
      else MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(12.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (leadingIcon != null) {
        leadingIcon()
        Spacer(modifier = Modifier.width(10.dp))
      }
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) ElectricCyan else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      if (selected) {
        Icon(Icons.Default.Check, null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerBottomSheet(
  eqState: EqualizerUiState,
  onToggleEnabled: (Boolean) -> Unit,
  onBandChange: (bandIndex: Int, levelMb: Int) -> Unit,
  onSelectPreset: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.GraphicEq, null, tint = ElectricCyan)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Audio Equalizer", style = MaterialTheme.typography.titleLarge)
        }
        Switch(
          checked = eqState.isEnabled,
          onCheckedChange = onToggleEnabled,
          enabled = eqState.isSupported,
        )
      }

      if (!eqState.isSupported) {
        Text(
          "Hardware Equalizer initializes once audio playback begins on a supported device.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        if (eqState.presets.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            eqState.presets.take(8).forEachIndexed { idx, presetName ->
              FilterChip(
                selected = eqState.activePresetIndex == idx,
                onClick = { onSelectPreset(idx) },
                label = { Text(presetName) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                    selectedLabelColor = ElectricCyan,
                  ),
              )
            }
          }
        }

        eqState.bands.forEach { band ->
          val freqLabel =
            if (band.centerFreqHz >= 1000) "${band.centerFreqHz / 1000} kHz"
            else "${band.centerFreqHz} Hz"
          val db = band.levelMb / 100f
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = freqLabel,
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.width(58.dp),
            )
            Slider(
              value = band.levelMb.toFloat(),
              onValueChange = { onBandChange(band.bandIndex, it.toInt()) },
              valueRange = eqState.minLevelMb.toFloat()..eqState.maxLevelMb.toFloat(),
              enabled = eqState.isEnabled,
              colors =
                SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
              modifier = Modifier.weight(1f),
            )
            Text(
              text = String.format(Locale.US, "%+.1fdB", db),
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.width(52.dp),
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerBottomSheet(
  uiState: PlayerUiState,
  onStartTimer: (Int) -> Unit,
  onEndOfMedia: () -> Unit,
  onCancelTimer: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
      if (uiState.sleepTimerSecondsLeft > 0) {
        Text(
          "Remaining: ${formatDuration(uiState.sleepTimerSecondsLeft * 1000L)}",
          style = MaterialTheme.typography.titleMedium,
          color = ElectricCyan,
        )
      } else if (uiState.sleepAtEndOfMedia) {
        Text(
          "Scheduled to pause after current media finishes.",
          style = MaterialTheme.typography.bodyMedium,
          color = ElectricCyan,
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(10, 15, 30, 45, 60).forEach { mins ->
          FilterChip(
            selected = uiState.sleepTimerMinutes == mins,
            onClick = {
              onStartTimer(mins)
              onDismiss()
            },
            label = { Text("${mins}m") },
          )
        }
        FilterChip(
          selected = uiState.sleepAtEndOfMedia,
          onClick = {
            onEndOfMedia()
            onDismiss()
          },
          label = { Text("End of video") },
        )
      }

      if (uiState.sleepTimerSecondsLeft > 0 || uiState.sleepAtEndOfMedia) {
        Button(
          onClick = {
            onCancelTimer()
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
        ) {
          Text("Turn Off Sleep Timer", fontWeight = FontWeight.Bold)
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
  uiState: PlayerUiState,
  onSelectIndex: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
      Text(
        "Up Next (${uiState.queue.size})",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(bottom = 10.dp),
      )
      LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(300.dp),
      ) {
        itemsIndexed(uiState.queue) { index, item ->
          val active = index == uiState.currentIndex
          Surface(
            color =
              if (active) ElectricCyan.copy(alpha = 0.16f)
              else MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelectIndex(index)
                  onDismiss()
                },
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (active) {
                Icon(Icons.Default.PlayArrow, null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = if (active) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = item.formatBadge,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (item.durationMs > 0L) {
                Text(
                  text = formatDuration(item.durationMs),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(14.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoSpecsBottomSheet(
  uiState: PlayerUiState,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Stream & Codec Inspector", style = MaterialTheme.typography.titleLarge)
      val entry = uiState.currentEntry
      if (entry != null) {
        SpecLine("Title", entry.title)
        SpecLine("Decoder Mode", uiState.decoderBadge)
        if (uiState.videoResolution.isNotBlank()) SpecLine("Resolution", uiState.videoResolution)
        if (uiState.frameRate > 0f) {
          SpecLine("Frame Rate", String.format(Locale.US, "%.2f fps", uiState.frameRate))
        }
        if (uiState.videoCodec.isNotBlank()) SpecLine("Video Codec", uiState.videoCodec)
        if (uiState.audioCodec.isNotBlank()) SpecLine("Audio Codec", uiState.audioCodec)
        SpecLine("Container / Protocol", entry.formatBadge)
        SpecLine("URI", entry.uri)
      }
      Spacer(modifier = Modifier.height(18.dp))
    }
  }
}

@Composable
private fun SpecLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
