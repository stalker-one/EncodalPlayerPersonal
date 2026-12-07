package com.example.encodalplayerpersonal.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.width
import android.os.Environment
import android.os.StatFs
import com.example.encodalplayerpersonal.util.formatFileSize
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Help
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class MeItem(val label: String, val icon: ImageVector, val isNew: Boolean = false) {
  FILE_TRANSFER("File Transfer", Icons.Outlined.SyncAlt),
  PRIVATE_FOLDER("Private Folder", Icons.Outlined.Lock),
  VIDEO_PLAYLISTS("Video Playlists", Icons.AutoMirrored.Outlined.PlaylistAdd),
  MEDIA_MANAGER("Media Manager", Icons.Outlined.FolderCopy),
  LOCAL_NETWORK("Local Network", Icons.Outlined.Lan, isNew = true),
  MUSIC_PLAYER("Music Player", Icons.Outlined.MusicNote),
  CLOUD_DRIVE("Cloud Drive", Icons.Outlined.CloudQueue),
  RECYCLE_BIN("Recycle Bin", Icons.Outlined.Delete),
  STATUS_SAVER("Status Saver", Icons.Outlined.FileDownload),
  POPUP_PLAY("Custom Pop-up Play", Icons.Outlined.PictureInPictureAlt),
}

private fun MeItem.tint(): Color =
  when (this) {
    MeItem.FILE_TRANSFER -> Color(0xFF16A34A)
    MeItem.PRIVATE_FOLDER -> Color(0xFF7C3AED)
    MeItem.VIDEO_PLAYLISTS -> Color(0xFFEA580C)
    MeItem.MEDIA_MANAGER -> Color(0xFF0284C7)
    MeItem.LOCAL_NETWORK -> Color(0xFF0D9488)
    MeItem.MUSIC_PLAYER -> Color(0xFFDB2777)
    MeItem.CLOUD_DRIVE -> Color(0xFF2563EB)
    MeItem.RECYCLE_BIN -> Color(0xFFDC2626)
    MeItem.STATUS_SAVER -> Color(0xFF22C55E)
    MeItem.POPUP_PLAY -> Color(0xFF9333EA)
  }

@Composable
fun MeScreen(
  onItem: (MeItem) -> Unit,
  onAppTheme: () -> Unit,
  onSettings: () -> Unit,
  onLegal: () -> Unit,
  onHelp: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val accent = MaterialTheme.colorScheme.primary
  val gridItems =
    listOf(
      MeItem.FILE_TRANSFER, MeItem.PRIVATE_FOLDER, MeItem.VIDEO_PLAYLISTS, MeItem.MEDIA_MANAGER,
      MeItem.LOCAL_NETWORK, MeItem.MUSIC_PLAYER, MeItem.CLOUD_DRIVE, MeItem.RECYCLE_BIN,
    )

  Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    // Gradient hero: app icon, name, tagline and a storage bar.
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), MaterialTheme.colorScheme.background)))
          .padding(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
          modifier = Modifier.size(68.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0B1220)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF3B82F6), modifier = Modifier.size(40.dp))
        }
        Column {
          Text("Encodal Player Hub", style = MaterialTheme.typography.headlineSmall)
          Text(
            "Local-First Vault & Hardware Suite",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      StorageCard()
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      gridItems.chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          row.forEach { item -> GridCell(item, Modifier.weight(1f)) { onItem(item) } }
          repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
      }

      Card {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { onItem(MeItem.STATUS_SAVER) }
              .padding(horizontal = 16.dp, vertical = 14.dp)
              .testTag("me_status_saver"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Box(
            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF22C55E).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Outlined.Image, null, tint = Color(0xFF16A34A), modifier = Modifier.size(28.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("Status Saver", style = MaterialTheme.typography.titleMedium)
            Text(
              "Save & archive status photos and short clips locally",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      Card {
        ListRow("App Theme", Icons.Outlined.Palette, Color(0xFF5B6CE0), "me_app_theme", onAppTheme)
        RowDivider()
        ListRow("Settings", Icons.Outlined.Settings, Color(0xFF0EA5E9), "me_settings", onSettings)
        RowDivider()
        ListRow("Custom Pop-up Play", MeItem.POPUP_PLAY.icon, Color(0xFFF59E0B), "me_popup", onClick = { onItem(MeItem.POPUP_PLAY) })
        RowDivider()
        ListRow("Legal & Licenses", Icons.Outlined.Gavel, Color(0xFF10B981), "me_legal", onLegal, trailing = Icons.Outlined.Description)
        RowDivider()
        ListRow("Help & Feedback", Icons.Outlined.Help, Color(0xFFA855F7), "me_help", onHelp)
      }
      Spacer(Modifier.height(8.dp))
    }
  }
}

@Composable
private fun RowDivider() {
  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun Card(content: @Composable () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(22.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
  ) {
    Column { content() }
  }
}

@Composable
private fun StorageCard() {
  val (total, free) =
    remember {
      runCatching {
          val st = StatFs(Environment.getExternalStorageDirectory().path)
          st.totalBytes to st.availableBytes
        }
        .getOrDefault(0L to 0L)
    }
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(22.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
  ) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Storage, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text("Device Media Storage", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (total > 0) {
          Text(
            "${formatFileSize(total - free)} / ${formatFileSize(total)}",
            style = MaterialTheme.typography.labelLarge,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      LinearProgressIndicator(
        progress = { if (total > 0) ((total - free).toFloat() / total.toFloat()).coerceIn(0.02f, 1f) else 0.02f },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      )
    }
  }
}

@Composable
private fun GridCell(item: MeItem, modifier: Modifier, onClick: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(20.dp),
    modifier =
      modifier
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onClick)
        .testTag("me_${item.name.lowercase()}"),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 14.dp).heightIn(min = 86.dp),
    ) {
      Box {
        Box(
          modifier = Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(item.tint().copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(item.icon, contentDescription = null, tint = item.tint(), modifier = Modifier.size(26.dp))
        }
        if (item.isNew) {
          Text(
            text = "NEW",
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier =
              Modifier.align(Alignment.TopEnd)
                .background(Color(0xFF5B6CE0), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }
      Text(
        item.label,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        maxLines = 2,
      )
    }
  }
}

@Composable
private fun ListRow(
  label: String,
  icon: ImageVector,
  tint: Color,
  testTag: String,
  onClick: () -> Unit,
  trailing: ImageVector? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp).testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
    Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    Icon(trailing ?: Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
