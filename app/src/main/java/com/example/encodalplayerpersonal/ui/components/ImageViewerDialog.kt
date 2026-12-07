package com.example.encodalplayerpersonal.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.util.formatFileSize

@Composable
fun ImageViewerDialog(
  entry: MediaEntryEntity,
  onToggleFavorite: () -> Unit,
  onShowInfo: () -> Unit,
  onDismiss: () -> Unit,
) {
  var scale by remember(entry.uri) { mutableFloatStateOf(1f) }
  var offset by remember(entry.uri) { mutableStateOf(Offset.Zero) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color.Black)
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .testTag("image_viewer_dialog"),
    ) {
      AsyncImage(
        model = Uri.parse(entry.uri),
        contentDescription = entry.title,
        contentScale = ContentScale.Fit,
        modifier =
          Modifier.fillMaxSize()
            .pointerInput(entry.uri) {
              detectTransformGestures { _, pan, zoom, _ ->
                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                scale = nextScale
                offset =
                  if (nextScale > 1f) {
                    Offset(offset.x + pan.x, offset.y + pan.y)
                  } else {
                    Offset.Zero
                  }
              }
            }
            .pointerInput(entry.uri) {
              detectTapGestures(
                onDoubleTap = {
                  if (scale > 1.2f) {
                    scale = 1f
                    offset = Offset.Zero
                  } else {
                    scale = 2.5f
                  }
                }
              )
            }
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              translationX = offset.x
              translationY = offset.y
            },
      )

      Surface(
        color = Color.Black.copy(alpha = 0.68f),
        modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("image_viewer_close")) {
              Icon(Icons.Default.Close, contentDescription = "Close image", tint = Color.White)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val meta = buildList {
                add(entry.formatBadge)
                if (entry.width > 0 && entry.height > 0) add("${entry.width}×${entry.height}")
                val sizeStr = formatFileSize(entry.fileSizeBytes)
                if (sizeStr.isNotEmpty()) add(sizeStr)
              }.joinToString(" • ")
              Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
              )
            }
          }
          Row {
            IconButton(onClick = onToggleFavorite) {
              Icon(
                imageVector =
                  if (entry.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (entry.isFavorite) MaterialTheme.colorScheme.error else Color.White,
              )
            }
            IconButton(onClick = onShowInfo) {
              Icon(Icons.Default.Info, contentDescription = "Details", tint = Color.White)
            }
          }
        }
      }
    }
  }
}
