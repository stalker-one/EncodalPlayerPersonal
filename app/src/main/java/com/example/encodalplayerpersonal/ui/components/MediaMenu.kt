package com.example.encodalplayerpersonal.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sync
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile
import com.example.encodalplayerpersonal.data.repository.MediaStoreItemType

enum class MediaMenuAction {
  PLAY,
  CONVERT,
  SHARE,
  RENAME,
  CUT,
  PROPERTIES,
  DELETE,
  FAVORITE,
  ADD_TO_PLAYLIST,
  PRIVATE,
  SEND_TRANSFER,
  DOWNLOAD_COPY,
}

/** What the ⋮ menu acts on: either a linked-library entry or a file found through MediaStore. */
data class MediaTarget(
  val title: String,
  val uri: String,
  val mimeType: String,
  val isAudio: Boolean,
  val isVideo: Boolean,
  val isDevice: Boolean,
  val isFavorite: Boolean = false,
)

fun mediaTargetOf(entry: MediaEntryEntity) =
  MediaTarget(
    title = entry.title,
    uri = entry.uri,
    mimeType = entry.mimeType,
    isAudio = entry.isAudioOnly,
    isVideo = !entry.isAudioOnly && !entry.isImage && !entry.isStream,
    isDevice = false,
    isFavorite = entry.isFavorite,
  )

fun mediaTargetOf(file: DeviceMediaFile) =
  MediaTarget(
    title = file.title.ifBlank { file.displayName },
    uri = file.contentUri,
    mimeType = file.mimeType,
    isAudio = file.type == MediaStoreItemType.AUDIO,
    isVideo = file.type == MediaStoreItemType.VIDEO,
    isDevice = true,
  )

/**
 * Menu rows in the same order as the reference design: Play, Favorites, Playlist, Rename, Cut,
 * Private Folder, File Transfer, Download Copy, Properties, Recycle Bin. Share and extract-audio are
 * kept as extras. Rename/cut/delete only touch real device files.
 */
fun buildMediaMenu(target: MediaTarget, onAction: (MediaMenuAction) -> Unit): List<SheetAction> =
  buildList {
    add(SheetAction("Play", Icons.Outlined.PlayArrow) { onAction(MediaMenuAction.PLAY) })
    if (!target.isDevice) {
      add(
        SheetAction(
          if (target.isFavorite) "Remove from Favorites" else "Add to Favorites",
          if (target.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        ) {
          onAction(MediaMenuAction.FAVORITE)
        }
      )
      add(SheetAction("Add to Playlist", Icons.AutoMirrored.Outlined.PlaylistAdd) { onAction(MediaMenuAction.ADD_TO_PLAYLIST) })
    }
    if (target.isDevice) {
      add(SheetAction("Rename", Icons.Outlined.Edit) { onAction(MediaMenuAction.RENAME) })
    }
    if (target.isVideo && target.isDevice) {
      add(SheetAction("Cut / Trim Range", Icons.Outlined.ContentCut) { onAction(MediaMenuAction.CUT) })
    }
    if (target.isDevice) {
      add(SheetAction("Move to Private Folder", Icons.Outlined.Lock) { onAction(MediaMenuAction.PRIVATE) })
    }
    add(SheetAction("Send via File Transfer", Icons.Outlined.Sync) { onAction(MediaMenuAction.SEND_TRANSFER) })
    if (target.isDevice) {
      add(SheetAction("Download Copy", Icons.Outlined.FileDownload) { onAction(MediaMenuAction.DOWNLOAD_COPY) })
    }
    add(SheetAction("Share", Icons.Outlined.Share) { onAction(MediaMenuAction.SHARE) })
    if (target.isVideo) {
      add(SheetAction("Extract audio (M4A)", Icons.Outlined.Headphones) { onAction(MediaMenuAction.CONVERT) })
    }
    add(SheetAction("Properties", Icons.Outlined.Info) { onAction(MediaMenuAction.PROPERTIES) })
    add(
      SheetAction(
        if (target.isDevice) "Move to Recycle Bin" else "Remove from Library",
        Icons.Outlined.DeleteOutline,
        destructive = true,
      ) {
        onAction(MediaMenuAction.DELETE)
      }
    )
  }
