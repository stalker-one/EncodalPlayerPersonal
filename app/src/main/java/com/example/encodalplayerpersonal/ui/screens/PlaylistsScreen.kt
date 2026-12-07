package com.example.encodalplayerpersonal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.local.PlaylistWithItems
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile
import com.example.encodalplayerpersonal.ui.components.MediaThumbnailBox
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg

@Composable
fun PlaylistsScreen(
  playlists: List<PlaylistWithItems>,
  recentlyPlayed: List<MediaEntryEntity>,
  onCreatePlaylistClick: () -> Unit,
  onPlayPlaylist: (PlaylistWithItems) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onPlayRecent: (MediaEntryEntity) -> Unit,
  audioFiles: List<DeviceMediaFile>,
  onPlayDeviceAudio: (DeviceMediaFile) -> Unit,
  modifier: Modifier = Modifier,
  favoritesCount: Int = 0,
  onBrowseLibrary: () -> Unit = {},
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    modifier = modifier.fillMaxSize(),
  ) {
    item(contentType = "music_hero") {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(
              androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(Color(0xFF1D4ED8), Color(0xFF0B1220), Color(0xFF05070B))
              )
            )
            .padding(horizontal = 24.dp, vertical = 22.dp)
      ) {
        Icon(
          Icons.Default.Album,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.16f),
          modifier = Modifier.align(Alignment.CenterEnd).size(96.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            "ENCODAL MUSIC",
            color = Color(0xFF7DD3FC),
            style = MaterialTheme.typography.labelLarge,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            letterSpacing = 2.sp,
          )
          Text("Collections & Mixes", color = Color.White, style = MaterialTheme.typography.headlineMedium)
          Text(
            "$favoritesCount favorites · ${playlists.size} custom playlists",
            color = Color.White.copy(alpha = 0.75f),
            style = MaterialTheme.typography.bodyLarge,
          )
          Spacer(Modifier.height(6.dp))
          Surface(
            color = Color.White.copy(alpha = 0.14f),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .clickable(onClick = onCreatePlaylistClick)
                .testTag("new_playlist_btn"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(20.dp))
              Text("New Playlist", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
          }
        }
      }
    }

    if (recentlyPlayed.isNotEmpty()) {
      item {
        Text("Recently Played", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
          items(recentlyPlayed, key = { "recent_${it.id}" }) { entry ->
            Surface(
              color = MaterialTheme.colorScheme.surface,
              shape = RoundedCornerShape(20.dp),
              modifier =
                Modifier.width(176.dp)
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                  .clip(RoundedCornerShape(20.dp))
                  .clickable { onPlayRecent(entry) },
            ) {
              Column {
                MediaThumbnailBox(
                  entry = entry,
                  showFormatBadge = false,
                  modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                )
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                  Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = entry.folderName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    item {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Custom Playlists", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onCreatePlaylistClick) {
          Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("Create", style = MaterialTheme.typography.titleMedium)
        }
      }
    }

    if (playlists.isEmpty()) {
      item {
        Card(
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(28.dp),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.AutoMirrored.Filled.PlaylistPlay,
              null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(48.dp),
            )
            Text("No Custom Playlists", style = MaterialTheme.typography.titleLarge)
            Text(
              "Organize your audio or video tracks into quick mixes.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onBrowseLibrary) {
              Text("Browse Library", style = MaterialTheme.typography.titleMedium)
            }
          }
        }
      }
    } else {
      items(playlists, key = { it.playlist.id }) { pl ->
        Card(
          colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
              .clip(RoundedCornerShape(16.dp))
              .clickable(enabled = pl.items.isNotEmpty()) { onPlayPlaylist(pl) },
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              color = ElectricCyan.copy(alpha = 0.16f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.size(48.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.AutoMirrored.Filled.PlaylistPlay,
                  null,
                  tint = ElectricCyan,
                  modifier = Modifier.size(26.dp),
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(pl.playlist.name, style = MaterialTheme.typography.titleMedium)
              Text(
                "${pl.items.size} item(s)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (pl.items.isNotEmpty()) {
              IconButton(onClick = { onPlayPlaylist(pl) }) {
                Icon(Icons.Default.PlayArrow, "Play playlist", tint = ElectricCyan)
              }
            }
            IconButton(onClick = { onDeletePlaylist(pl.playlist.id) }) {
              Icon(
                Icons.Default.DeleteOutline,
                "Delete playlist",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
