package com.example.encodalplayerpersonal.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile

private val MusicTabs = listOf("Tracks", "Playlists", "Albums", "Artists", "Folders")

private enum class GroupKind { ALBUM, ARTIST, FOLDER }

private data class GroupDetail(val kind: GroupKind, val name: String)

/**
 * Music tab: Tracks / Playlists / Albums / Artists / Folders. [playlistsContent] reuses the
 * existing playlists screen so that feature is unchanged.
 */
@Composable
fun MusicScreen(
  audioFiles: List<DeviceMediaFile>,
  currentUri: String?,
  playlistsContent: @Composable () -> Unit,
  onPlayTrack: (DeviceMediaFile, List<DeviceMediaFile>) -> Unit,
  onShuffleAll: (List<DeviceMediaFile>) -> Unit,
  onTrackMenu: (DeviceMediaFile) -> Unit,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var tab by rememberSaveable { mutableIntStateOf(0) }
  var query by rememberSaveable { mutableStateOf("") }
  var sortByTitle by rememberSaveable { mutableStateOf(true) }
  var menuOpen by remember { mutableStateOf(false) }
  var detail by remember { mutableStateOf<GroupDetail?>(null) }

  BackHandler(enabled = detail != null) { detail = null }

  val tracks =
    remember(audioFiles, query, sortByTitle) {
      audioFiles
        .filter { query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true) }
        .let { list ->
          if (sortByTitle) list.sortedBy { it.title.lowercase() } else list.sortedByDescending { it.dateAddedSeconds }
        }
    }

  Column(modifier = modifier.fillMaxSize()) {
    // Gradient header: title + shuffle/sort/new-playlist, then pill tabs.
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
              listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), MaterialTheme.colorScheme.background)
            )
          )
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Music", style = MaterialTheme.typography.titleLarge)
          Text(
            "${audioFiles.size} audio tracks",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.primary,
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier.clip(RoundedCornerShape(18.dp))
              .clickable(enabled = tracks.isNotEmpty()) { onShuffleAll(tracks) }
              .testTag("music_shuffle_all"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Default.Shuffle, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Text("Shuffle All", color = Color.White, style = MaterialTheme.typography.titleMedium)
          }
        }
        MusicSquareButton(Icons.Default.SwapVert, if (sortByTitle) "Sorted by title" else "Sorted by newest") {
          sortByTitle = !sortByTitle
        }
        Box {
          MusicSquareButton(Icons.Default.Add, "New playlist or rescan") { menuOpen = true }
          DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
              text = { Text("Rescan music") },
              onClick = {
                menuOpen = false
                onRefresh()
              },
            )
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        MusicTabs.forEachIndexed { index, label ->
          val selected = tab == index
          Surface(
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            modifier =
              Modifier.clip(RoundedCornerShape(20.dp))
                .border(
                  1.dp,
                  if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                  RoundedCornerShape(20.dp),
                )
                .clickable {
                  tab = index
                  detail = null
                }
                .testTag("music_tab_${label.lowercase()}"),
          ) {
            Text(
              label,
              style = MaterialTheme.typography.titleMedium,
              color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
          }
        }
      }
      androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }

    val d = detail
    when {
      d != null -> {
        val subset =
          when (d.kind) {
            GroupKind.ALBUM -> audioFiles.filter { it.album == d.name }
            GroupKind.ARTIST -> audioFiles.filter { it.artist == d.name }
            GroupKind.FOLDER -> audioFiles.filter { it.folderName == d.name }
          }.sortedBy { it.title.lowercase() }
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { detail = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
          Text(d.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TrackList(subset, currentUri, { onPlayTrack(it, subset) }, onTrackMenu)
      }
      tab == 0 -> {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search Songs...") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
              if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear") }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                unfocusedBorderColor = Color.Transparent,
              ),
            modifier = Modifier.weight(1f).testTag("music_search"),
          )
          OutlinedButton(
            onClick = { onShuffleAll(tracks) },
            shape = RoundedCornerShape(8.dp),
            enabled = tracks.isNotEmpty(),
            modifier = Modifier.testTag("music_shuffle_all"),
          ) {
            Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Shuffle All", fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = { sortByTitle = !sortByTitle }) {
            Icon(Icons.Default.SwapVert, contentDescription = if (sortByTitle) "Sorted by title" else "Sorted by newest")
          }
        }
        if (tracks.isEmpty()) EmptyMusic() else TrackList(tracks, currentUri, { onPlayTrack(it, tracks) }, onTrackMenu)
      }
      tab == 1 -> playlistsContent()
      tab == 2 ->
        GroupList(
          groups = audioFiles.groupBy { it.album }.toSortedList(),
          subtitleOf = { "${it.size} song${if (it.size == 1) "" else "s"}" },
          onOpen = { detail = GroupDetail(GroupKind.ALBUM, it) },
        )
      tab == 3 ->
        GroupList(
          groups = audioFiles.groupBy { it.artist }.toSortedList(),
          subtitleOf = { "${it.size} song${if (it.size == 1) "" else "s"}" },
          onOpen = { detail = GroupDetail(GroupKind.ARTIST, it) },
        )
      else ->
        GroupList(
          groups = audioFiles.groupBy { it.folderName }.toSortedList(),
          subtitleOf = { "${it.size} song${if (it.size == 1) "" else "s"}" },
          onOpen = { detail = GroupDetail(GroupKind.FOLDER, it) },
          folderIcon = true,
        )
    }
  }
}

private fun Map<String, List<DeviceMediaFile>>.toSortedList(): List<Pair<String, List<DeviceMediaFile>>> =
  entries.sortedBy { it.key.lowercase() }.map { it.key to it.value }

@Composable
private fun MusicSquareButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    shadowElevation = 2.dp,
    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = description) }
  }
}

@Composable
private fun EmptyMusic() {
  Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
    Text(
      "No music found. Grant audio access or add music to your device, then rescan from the ⋮ menu.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun TrackList(
  files: List<DeviceMediaFile>,
  currentUri: String?,
  onPlay: (DeviceMediaFile) -> Unit,
  onMenu: (DeviceMediaFile) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 96.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    items(files, key = { "track_${it.id}" }, contentType = { "track" }) { file ->
      val active = file.contentUri == currentUri
      val accent = MaterialTheme.colorScheme.primary
      Row(
        modifier = Modifier.fillMaxWidth().clickable { onPlay(file) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF8E8A99)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFF6A3FC2), modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            file.title,
            style = MaterialTheme.typography.titleMedium,
            color = if (active) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            file.artist.ifBlank { "Unknown" },
            style = MaterialTheme.typography.bodyMedium,
            color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
        IconButton(onClick = { onMenu(file) }) {
          Icon(Icons.Default.MoreVert, contentDescription = "Track options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}

@Composable
private fun GroupList(
  groups: List<Pair<String, List<DeviceMediaFile>>>,
  subtitleOf: (List<DeviceMediaFile>) -> String,
  onOpen: (String) -> Unit,
  folderIcon: Boolean = false,
) {
  if (groups.isEmpty()) {
    EmptyMusic()
    return
  }
  LazyColumn(
    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    items(groups, key = { it.first }, contentType = { "group" }) { (name, files) ->
      Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpen(name) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF8E8A99)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            if (folderIcon) Icons.Outlined.Folder else Icons.Default.MusicNote,
            contentDescription = null,
            tint = Color(0xFF6A3FC2),
            modifier = Modifier.size(32.dp),
          )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(subtitleOf(files), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}
