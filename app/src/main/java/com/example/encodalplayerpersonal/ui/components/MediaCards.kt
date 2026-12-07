package com.example.encodalplayerpersonal.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.local.PlaylistWithItems
import com.example.encodalplayerpersonal.ui.theme.CobaltBlue
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.MintAccent
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg
import com.example.encodalplayerpersonal.ui.viewmodel.FolderSummary
import com.example.encodalplayerpersonal.util.ThumbnailHelper
import com.example.encodalplayerpersonal.util.formatDuration
import com.example.encodalplayerpersonal.util.formatFileSize

private val ThumbnailScrimBrush =
  Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))

@Composable
fun MediaThumbnailBox(
  entry: MediaEntryEntity,
  modifier: Modifier = Modifier,
  showFormatBadge: Boolean = true,
) {
  val context = LocalContext.current
  var bitmap by remember(entry.uri) {
    mutableStateOf<ImageBitmap?>(ThumbnailHelper.getCachedThumbnail(entry.uri))
  }

  LaunchedEffect(entry.uri) {
    if (bitmap == null && !entry.isStream && !entry.isAudioOnly) {
      bitmap =
        ThumbnailHelper.getOrCreateVideoThumbnail(
          context = context,
          uriString = entry.uri,
          isStream = entry.isStream,
          isAudioOnly = entry.isAudioOnly,
          isImage = entry.isImage,
        )
    }
  }

  val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
  val surfaceLow = MaterialTheme.colorScheme.surfaceContainer
  val placeholderBrush =
    remember(surfaceHigh, surfaceLow) {
      Brush.linearGradient(colors = listOf(surfaceHigh, surfaceLow))
    }

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(placeholderBrush),
    contentAlignment = Alignment.Center,
  ) {
    val bmp = bitmap
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = entry.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(modifier = Modifier.fillMaxSize().background(ThumbnailScrimBrush))
    } else {
      Icon(
        imageVector =
          when {
            entry.isStream -> Icons.Default.Public
            entry.isImage -> Icons.Default.Image
            entry.isAudioOnly -> Icons.Default.MusicNote
            else -> Icons.Default.VideoFile
          },
        contentDescription = null,
        tint = ElectricCyan.copy(alpha = 0.85f),
        modifier = Modifier.size(30.dp),
      )
    }

    // Format badge top-left
    if (showFormatBadge) {
      Surface(
        color = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
      ) {
        Text(
          text = entry.formatBadge,
          style = MaterialTheme.typography.labelSmall,
          color = ElectricCyan,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
      }
    }

    // Duration badge bottom-right
    if (entry.durationMs > 0L) {
      Surface(
        color = Color.Black.copy(alpha = 0.78f),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
      ) {
        Text(
          text = formatDuration(entry.durationMs),
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
      }
    }

    // Resume progress bar at bottom of thumbnail
    if (entry.durationMs > 0L && entry.lastPositionMs > 1000L) {
      val progress = (entry.lastPositionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
      LinearProgressIndicator(
        progress = { progress },
        color = ElectricCyan,
        trackColor = Color.White.copy(alpha = 0.25f),
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
      )
    }
  }
}

@Composable
fun MediaListCard(
  entry: MediaEntryEntity,
  onPlay: () -> Unit,
  onToggleFavorite: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onShowInfo: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var menuExpanded by remember { mutableStateOf(false) }

  Card(
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    shape = RoundedCornerShape(16.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(
          width = 1.dp,
          color = MaterialTheme.colorScheme.outlineVariant,
          shape = RoundedCornerShape(16.dp),
        )
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onPlay)
        .testTag("media_item_card_${entry.id}"),
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      MediaThumbnailBox(
        entry = entry,
        modifier = Modifier.width(124.dp).aspectRatio(16f / 9f),
      )

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          entry.resolutionLabel?.let { res ->
            Surface(
              color = CobaltBlue.copy(alpha = 0.22f),
              shape = RoundedCornerShape(4.dp),
            ) {
              Text(
                text = res,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
              )
            }
          }
          if (entry.subtitleUri != null) {
            Surface(
              color = MintAccent.copy(alpha = 0.2f),
              shape = RoundedCornerShape(4.dp),
            ) {
              Text(
                text = "CC",
                style = MaterialTheme.typography.labelSmall,
                color = MintAccent,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
              )
            }
          }
          val metaParts = buildList {
            add(entry.folderName)
            val sizeText = formatFileSize(entry.fileSizeBytes)
            if (sizeText.isNotEmpty()) add(sizeText)
          }
          Text(
            text = metaParts.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (entry.lastPositionMs > 1500L && entry.durationMs > 0L) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Resume at ${formatDuration(entry.lastPositionMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = ElectricCyan,
          )
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier.testTag("favorite_btn_${entry.id}"),
      ) {
        Icon(
          imageVector =
            if (entry.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
          contentDescription = "Toggle favorite",
          tint =
            if (entry.isFavorite) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.testTag("more_btn_${entry.id}"),
        ) {
          Icon(
            imageVector = Icons.Default.MoreVert,
            contentDescription = "Media options",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
          DropdownMenuItem(
            text = { Text("Play") },
            leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
            onClick = {
              menuExpanded = false
              onPlay()
            },
          )
          DropdownMenuItem(
            text = { Text("Add to Playlist") },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
            onClick = {
              menuExpanded = false
              onAddToPlaylist()
            },
          )
          DropdownMenuItem(
            text = { Text("Media Details") },
            leadingIcon = { Icon(Icons.Default.Info, null) },
            onClick = {
              menuExpanded = false
              onShowInfo()
            },
          )
          DropdownMenuItem(
            text = { Text("Remove from Library") },
            leadingIcon = { Icon(Icons.Default.DeleteOutline, null) },
            onClick = {
              menuExpanded = false
              onDelete()
            },
          )
        }
      }
    }
  }
}

@Composable
fun MediaGridCard(
  entry: MediaEntryEntity,
  onPlay: () -> Unit,
  onToggleFavorite: () -> Unit,
  modifier: Modifier = Modifier,
  onMore: (() -> Unit)? = null,
  selectionMode: Boolean = false,
  selected: Boolean = false,
  onLongPress: (() -> Unit)? = null,
) {
  Card(
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    shape = RoundedCornerShape(16.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(
          width = 1.dp,
          color = MaterialTheme.colorScheme.outlineVariant,
          shape = RoundedCornerShape(16.dp),
        )
        .clip(RoundedCornerShape(16.dp))
        .combinedClickable(onClick = onPlay, onLongClick = onLongPress)
        .testTag("media_grid_card_${entry.id}"),
  ) {
    Column {
      Box {
        MediaThumbnailBox(
          entry = entry,
          modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
        )
        if (selectionMode) {
          Box(
            modifier =
              Modifier.matchParentSize()
                .background(
                  if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f) else Color.Transparent
                )
          )
          Icon(
            imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = if (selected) "Selected" else "Not selected",
            tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(24.dp),
          )
        } else if (entry.isFavorite) {
          Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = "Favorite",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(16.dp),
          )
        }
        if (!entry.isImage && !selectionMode) {
          Box(
            modifier =
              Modifier.align(Alignment.Center)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Default.PlayArrow,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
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
        if (onMore != null && !selectionMode) {
          IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) {
            Icon(
              imageVector = Icons.Default.MoreVert,
              contentDescription = "Media options",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
        } else if (onMore == null) {
          IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
            Icon(
              imageVector = if (entry.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
              contentDescription = "Favorite",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun AddStreamDialog(
  onDismiss: () -> Unit,
  onConfirm: (url: String, title: String?) -> Unit,
) {
  var url by remember { mutableStateOf("") }
  var title by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Open Network Stream") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Supports MP4, MKV, HLS (.m3u8), DASH (.mpd), and RTSP URLs.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = url,
          onValueChange = { url = it },
          label = { Text("Stream URL") },
          placeholder = { Text("https://example.com/video.m3u8") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("stream_url_input"),
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("stream_title_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(url.trim(), title.trim().ifBlank { null }) },
        enabled = url.trim().startsWith("http", true) || url.trim().startsWith("rtsp", true),
        modifier = Modifier.testTag("confirm_stream_btn"),
      ) {
        Text("Play & Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

private data class StreamInfo(val title: String, val rows: List<Pair<String, String>>)

private fun readStreams(context: android.content.Context, uri: String): List<StreamInfo> {
  val ex = android.media.MediaExtractor()
  return try {
    ex.setDataSource(context, android.net.Uri.parse(uri), null)
    (0 until ex.trackCount).map { i ->
      val f = ex.getTrackFormat(i)
      val mime = f.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
      val rows = mutableListOf<Pair<String, String>>()
      val video = mime.startsWith("video/")
      rows += "Type" to if (video) "Video" else if (mime.startsWith("audio/")) "Audio" else "Other"
      rows += "Codec" to mime.substringAfter('/').uppercase()
      if (video && f.containsKey(android.media.MediaFormat.KEY_WIDTH)) {
        rows += "Resolution" to "${f.getInteger(android.media.MediaFormat.KEY_WIDTH)} x ${f.getInteger(android.media.MediaFormat.KEY_HEIGHT)}"
      }
      if (video && f.containsKey(android.media.MediaFormat.KEY_FRAME_RATE)) {
        rows += "Frame rate" to f.getInteger(android.media.MediaFormat.KEY_FRAME_RATE).toString()
      }
      if (!video && f.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) {
        rows += "Sample rate" to "${f.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)} Hz"
      }
      if (!video && f.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) {
        val ch = f.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)
        rows += "Channels" to (if (ch == 1) "Mono" else if (ch == 2) "Stereo" else "$ch channels")
      }
      if (f.containsKey(android.media.MediaFormat.KEY_BIT_RATE)) {
        rows += "Bit rate" to "%.1f kbits/sec".format(f.getInteger(android.media.MediaFormat.KEY_BIT_RATE) / 1000.0)
      }
      if (f.containsKey(android.media.MediaFormat.KEY_LANGUAGE)) {
        rows += "Language" to (f.getString(android.media.MediaFormat.KEY_LANGUAGE) ?: "")
      }
      StreamInfo("Stream #${i + 1}", rows)
    }
  } catch (_: Exception) {
    emptyList()
  } finally {
    runCatching { ex.release() }
  }
}

@Composable
fun MediaInfoDialog(entry: MediaEntryEntity, onDismiss: () -> Unit) {
  val context = androidx.compose.ui.platform.LocalContext.current
  var streams by remember { mutableStateOf<List<StreamInfo>>(emptyList()) }
  androidx.compose.runtime.LaunchedEffect(entry.uri) {
    streams = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { readStreams(context, entry.uri) }
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
      ) {
        InfoHeader("File")
        InfoRow("File", entry.title)
        InfoRow("Location", entry.uri)
        formatFileSize(entry.fileSizeBytes).takeIf { it.isNotEmpty() }?.let {
          InfoRow("Size", "$it (${"%,d".format(entry.fileSizeBytes)} bytes)")
        }
        val activeLocale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
        InfoRow("Date", java.text.SimpleDateFormat("d MMMM yyyy 'at' h:mm a", activeLocale).format(java.util.Date(entry.addedAt)))
        InfoHeader("Media")
        InfoRow("Format", entry.formatBadge)
        if (entry.width > 0 && entry.height > 0) InfoRow("Resolution", "${entry.width} x ${entry.height}")
        if (entry.durationMs > 0L) InfoRow("Length", formatDuration(entry.durationMs))
        streams.forEach { st ->
          InfoHeader(st.title)
          st.rows.forEach { (k, v) -> InfoRow(k, v) }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}

@Composable
private fun InfoHeader(text: String) {
  Text(
    text,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
  )
}

@Composable
private fun InfoRow(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.4f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.6f),
    )
  }
}

@Composable
fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create Playlist") },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Playlist Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name.trim()) },
        enabled = name.trim().isNotEmpty(),
        modifier = Modifier.testTag("create_playlist_confirm"),
      ) {
        Text("Create")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun AddToPlaylistDialog(
  playlists: List<PlaylistWithItems>,
  onSelectPlaylist: (Long) -> Unit,
  onCreateNew: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add to Playlist") },
    text = {
      if (playlists.isEmpty()) {
        Text("No playlists yet. Create one to organize your media.")
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          playlists.forEach { pl ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(10.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onSelectPlaylist(pl.playlist.id) },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(pl.playlist.name, style = MaterialTheme.typography.titleSmall)
                Text(
                  "${pl.items.size} items",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onCreateNew) { Text("New Playlist") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun FolderSummaryCard(
  folder: FolderSummary,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val folderTint = when {
    folder.name.contains("camera", ignoreCase = true) || folder.name.contains("dcim", ignoreCase = true) -> Color(0xFF3B82F6)
    folder.name.contains("movie", ignoreCase = true) || folder.name.contains("video", ignoreCase = true) -> Color(0xFFFBBF24)
    folder.name.contains("download", ignoreCase = true) -> Color(0xFF34D399)
    folder.name.contains("whatsapp", ignoreCase = true) -> Color(0xFF22C55E)
    folder.name.contains("screen", ignoreCase = true) -> Color(0xFFA78BFA)
    folder.name.contains("anime", ignoreCase = true) -> Color(0xFFFB7185)
    else -> ElectricCyan
  }
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    shape = RoundedCornerShape(17.dp),
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, folderTint.copy(alpha = 0.22f), RoundedCornerShape(17.dp))
      .clip(RoundedCornerShape(17.dp))
      .clickable(onClick = onClick)
      .testTag("folder_card_${folder.name}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(13.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Surface(
          color = folderTint.copy(alpha = 0.15f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Folder, contentDescription = null, tint = folderTint, modifier = Modifier.size(27.dp))
          }
        }
        Surface(color = folderTint.copy(alpha = 0.13f), shape = RoundedCornerShape(7.dp)) {
          Text(
            text = "${folder.fileCount} items",
            color = folderTint,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
          )
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = folder.name,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val details = buildList {
          if (folder.videoCount > 0) add("${folder.videoCount} videos")
          if (folder.imageCount > 0) add("${folder.imageCount} photos")
          if (folder.audioCount > 0) add("${folder.audioCount} audio")
          val totalSize = formatFileSize(folder.totalSizeBytes)
          if (totalSize.isNotEmpty()) add(totalSize)
        }
        Text(
          text = if (details.isNotEmpty()) details.joinToString(" • ") else "Open folder",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun MediaAccessPromptDialog(
  onBrowseMediaAndPhotos: () -> Unit,
  onLinkDeviceFolder: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Default.PermMedia,
        contentDescription = null,
        tint = ElectricCyan,
        modifier = Modifier.size(34.dp),
      )
    },
    title = { Text("Access Your Videos & Media") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Choose how to show your device videos, photos, and audio in Encodal Player:",
          style = MaterialTheme.typography.bodyMedium,
        )
        Text(
          text = "• Media & Photos: Select videos and images across all device albums at once without extra permissions.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "• Link a Folder: Grant persistent access to folders like Movies or Downloads so files appear organized automatically.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onBrowseMediaAndPhotos,
        colors =
          androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = ElectricCyan,
            contentColor = ObsidianBg,
          ),
        modifier = Modifier.testTag("prompt_browse_media_btn"),
      ) {
        Icon(Icons.Default.PermMedia, null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Media & Photos", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(
          onClick = onLinkDeviceFolder,
          modifier = Modifier.testTag("prompt_link_folder_btn"),
        ) {
          Icon(Icons.Default.CreateNewFolder, null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Link Folder")
        }
        TextButton(onClick = onDismiss) { Text("Later") }
      }
    },
  )
}
