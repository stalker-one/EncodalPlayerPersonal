package com.example.encodalplayerpersonal.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreUiState
import com.example.encodalplayerpersonal.util.PrivateVault
import com.example.encodalplayerpersonal.util.RecycleBin
import com.example.encodalplayerpersonal.util.StatusSaver
import com.example.encodalplayerpersonal.util.ThumbnailHelper
import com.example.encodalplayerpersonal.util.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---- shared bits ---------------------------------------------------------------------------------

@Composable
private fun InfoText(text: String, modifier: Modifier = Modifier) {
  Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier,
  )
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxWidth().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(icon, null, modifier = Modifier.size(54.dp), tint = MaterialTheme.colorScheme.primary)
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    InfoText(body)
  }
}

@Composable
private fun Thumb(uri: String, isVideo: Boolean, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(ThumbnailHelper.getCachedThumbnail(uri)) }
  LaunchedEffect(uri) {
    if (bitmap == null) {
      bitmap =
        ThumbnailHelper.getOrCreateVideoThumbnail(
          context = context,
          uriString = uri,
          isStream = false,
          isAudioOnly = false,
          isImage = !isVideo,
        )
    }
  }
  Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
    val b = bitmap
    if (b != null) {
      Image(bitmap = b, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    } else {
      Icon(if (isVideo) Icons.Outlined.Movie else Icons.Outlined.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

// ---- Private folder ------------------------------------------------------------------------------

@Composable
fun PrivateFolderScreen(
  hasPin: Boolean,
  verify: (String) -> Boolean,
  onSetPin: (String) -> Unit,
  onPlay: (uri: String, title: String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  var unlocked by remember { mutableStateOf(false) }
  var version by remember { mutableIntStateOf(0) }
  var entries by remember { mutableStateOf(emptyList<PrivateVault.Entry>()) }

  LaunchedEffect(unlocked, version) {
    if (unlocked) entries = withContext(Dispatchers.IO) { PrivateVault.list(context) }
  }

  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      if (uris.isNotEmpty()) {
        scope.launch {
          val (added, removed) = PrivateVault.add(context, uris)
          version++
          val msg =
            when {
              added == 0 -> "Could not add the files"
              removed == added -> "Moved $added file(s) here"
              else -> "Added $added file(s). Originals could not be removed; delete them from your gallery."
            }
          Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
      }
    }

  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(
      title = "Private Folder",
      onBack = onBack,
      actions = {
        if (unlocked) {
          TextButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.testTag("private_add")) {
            Text("Add files")
          }
        }
      },
    )
    if (!unlocked) {
      PinGate(hasPin = hasPin, verify = verify, onSetPin = onSetPin, onUnlocked = { unlocked = true })
    } else if (entries.isEmpty()) {
      EmptyState(
        Icons.Outlined.Lock,
        "Nothing hidden yet",
        "Add videos, music or photos. They are moved into the app's private storage, so other apps and the gallery cannot see them.",
      )
    } else {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(entries, key = { it.name }) { entry ->
          Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), shadowElevation = 1.dp) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                InfoText(formatFileSize(entry.sizeBytes).ifEmpty { "0 B" })
              }
              IconButton(onClick = { onPlay(entry.uriString, entry.name) }) { Icon(Icons.Default.PlayArrow, "Play") }
              IconButton(
                onClick = {
                  scope.launch {
                    val ok = PrivateVault.export(context, entry)
                    version++
                    Toast.makeText(
                      context,
                      if (ok) "Restored to Download/Encodal" else "Restore needs Android 10 or newer",
                      Toast.LENGTH_SHORT,
                    ).show()
                  }
                }
              ) {
                Icon(Icons.Outlined.FileDownload, "Take out of private folder")
              }
              IconButton(
                onClick = {
                  PrivateVault.delete(entry)
                  version++
                }
              ) {
                Icon(Icons.Outlined.Delete, "Delete")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PinGate(hasPin: Boolean, verify: (String) -> Boolean, onSetPin: (String) -> Unit, onUnlocked: () -> Unit) {
  var pin by remember { mutableStateOf("") }
  var confirm by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
    Text(
      if (hasPin) "Enter your PIN" else "Create a PIN",
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
    )
    if (!hasPin) InfoText("Choose at least 4 digits. If you forget it, the hidden files cannot be unlocked.")
    OutlinedTextField(
      value = pin,
      onValueChange = { pin = it.filter(Char::isDigit).take(8); error = null },
      label = { Text("PIN") },
      singleLine = true,
      visualTransformation = PasswordVisualTransformation(),
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
      modifier = Modifier.fillMaxWidth().testTag("private_pin"),
    )
    if (!hasPin) {
      OutlinedTextField(
        value = confirm,
        onValueChange = { confirm = it.filter(Char::isDigit).take(8); error = null },
        label = { Text("Confirm PIN") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
      )
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    Button(
      onClick = {
        if (hasPin) {
          if (verify(pin)) onUnlocked() else error = "Wrong PIN"
        } else if (pin.length < 4) {
          error = "Use at least 4 digits"
        } else if (pin != confirm) {
          error = "PINs do not match"
        } else {
          onSetPin(pin)
          onUnlocked()
        }
      },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(if (hasPin) "Unlock" else "Set PIN")
    }
  }
}

// ---- Recycle bin ---------------------------------------------------------------------------------

enum class BinAction { RESTORE, DELETE }

@Composable
fun RecycleBinScreen(
  refreshKey: Int,
  onAction: (BinAction, List<RecycleBin.Item>) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var items by remember { mutableStateOf(emptyList<RecycleBin.Item>()) }
  var selected by remember { mutableStateOf(emptySet<String>()) }

  LaunchedEffect(refreshKey) {
    items = RecycleBin.list(context)
    selected = emptySet()
  }

  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(title = "Recycle Bin", subtitle = "Restore or permanently delete", onBack = onBack)
    if (!RecycleBin.supported) {
      EmptyState(
        Icons.Outlined.Delete,
        "Needs Android 11 or newer",
        "On this Android version deleted files are removed immediately, so there is no bin.",
      )
    } else if (items.isEmpty()) {
      EmptyState(
        Icons.Outlined.Delete,
        "Recycle Bin is empty",
        "Files you delete from the library wait here for about 30 days before the system removes them.",
      )
    } else {
      val nowSeconds = System.currentTimeMillis() / 1000
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) {
        items(items, key = { it.uri.toString() }) { item ->
          val key = item.uri.toString()
          Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), shadowElevation = 1.dp) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { selected = if (key in selected) selected - key else selected + key }
                  .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Checkbox(
                checked = key in selected,
                onCheckedChange = { selected = if (it) selected + key else selected - key },
              )
              Thumb(key, isVideo = item.isVideo, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
              Column(modifier = Modifier.weight(1f)) {
                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                val days = if (item.expiresAtSeconds > nowSeconds) (item.expiresAtSeconds - nowSeconds) / 86_400 else -1
                InfoText(
                  (formatFileSize(item.sizeBytes).ifEmpty { "0 B" }) + if (days >= 0) " • $days days left" else ""
                )
              }
            }
          }
        }
      }
      val targets = items.filter { it.uri.toString() in selected }.ifEmpty { items }
      val all = selected.isEmpty()
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(onClick = { onAction(BinAction.DELETE, targets) }, modifier = Modifier.weight(1f)) {
          Text(if (all) "Empty bin" else "Delete (${targets.size})")
        }
        Button(onClick = { onAction(BinAction.RESTORE, targets) }, modifier = Modifier.weight(1f)) {
          Text(if (all) "Restore all" else "Restore (${targets.size})")
        }
      }
    }
  }
}

// ---- Status saver --------------------------------------------------------------------------------

@Composable
fun StatusSaverScreen(
  onPlay: (uri: String, title: String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  var tree by remember { mutableStateOf(StatusSaver.savedTree(context)) }
  var statuses by remember { mutableStateOf(emptyList<StatusSaver.Status>()) }
  var loading by remember { mutableStateOf(false) }

  val folderPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { picked ->
      if (picked != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        StatusSaver.saveTree(context, picked)
        tree = picked
      }
    }

  LaunchedEffect(tree) {
    val t = tree
    if (t != null) {
      loading = true
      statuses = StatusSaver.list(context, t)
      loading = false
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(
      title = "Status Saver",
      onBack = onBack,
      actions = {
        if (tree != null) {
          TextButton(onClick = { folderPicker.launch(StatusSaver.initialPickerUri()) }) { Text("Change folder") }
        }
      },
    )
    if (tree == null) {
      Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(Icons.Outlined.FileDownload, null, modifier = Modifier.size(56.dp), tint = Color(0xFF22C55E))
        Text("Save WhatsApp statuses", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        InfoText(
          "Open a status in WhatsApp first, then choose the .Statuses folder here. The picker opens in the right place; just press \"Use this folder\"."
        )
        Button(onClick = { folderPicker.launch(StatusSaver.initialPickerUri()) }, modifier = Modifier.testTag("status_pick")) {
          Text("Choose status folder")
        }
      }
    } else if (!loading && statuses.isEmpty()) {
      EmptyState(
        Icons.Outlined.FolderOpen,
        "No statuses found",
        "View a status in WhatsApp, then come back. If this stays empty, use \"Change folder\" and pick the .Statuses folder.",
      )
    } else {
      LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        gridItems(statuses, key = { it.uri.toString() }) { status ->
          Box(
            modifier =
              Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable {
                if (status.isVideo) {
                  onPlay(status.uri.toString(), status.name)
                } else {
                  runCatching {
                    context.startActivity(
                      Intent(Intent.ACTION_VIEW)
                        .setDataAndType(status.uri, status.mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                  }
                }
              }
          ) {
            Thumb(status.uri.toString(), status.isVideo, Modifier.fillMaxSize())
            if (status.isVideo) {
              Icon(
                Icons.Default.PlayArrow,
                null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(34.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape),
              )
            }
            IconButton(
              onClick = {
                scope.launch {
                  val ok = StatusSaver.save(context, status)
                  Toast.makeText(context, if (ok) "Saved to gallery" else "Could not save", Toast.LENGTH_SHORT).show()
                }
              },
              modifier = Modifier.align(Alignment.BottomEnd).size(38.dp),
            ) {
              Icon(
                Icons.Outlined.FileDownload,
                "Save",
                tint = Color.White,
                modifier = Modifier.background(Color(0xFF22C55E), CircleShape).padding(5.dp),
              )
            }
          }
        }
      }
    }
  }
}

// ---- Cloud drive ---------------------------------------------------------------------------------

@Composable
fun CloudDriveScreen(
  linkedFolders: Set<String>,
  onConnect: () -> Unit,
  onUnlink: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(title = "Cloud Drive", subtitle = "Open your cloud storage", onBack = onBack)
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item {
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), shadowElevation = 1.dp) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Icon(Icons.Outlined.CloudQueue, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
              Text("Connect a cloud folder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            InfoText(
              "Google Drive, OneDrive, Dropbox and similar apps show up in the system file picker when they are installed. Pick a folder there and its videos and music appear in your library."
            )
            Button(onClick = onConnect, modifier = Modifier.fillMaxWidth().testTag("cloud_connect")) { Text("Choose cloud folder") }
          }
        }
      }
      if (linkedFolders.isNotEmpty()) {
        item { Text("Linked folders", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) }
        items(linkedFolders.toList(), key = { it }) { uri ->
          Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), shadowElevation = 1.dp) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                Uri.decode(uri.substringAfterLast("/tree/")).ifBlank { uri },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = { onUnlink(uri) }) { Text("Unlink") }
            }
          }
        }
      }
    }
  }
}

// ---- Pop-up play ---------------------------------------------------------------------------------

@Composable
fun PopupPlayScreen(autoPip: Boolean, onAutoPipChange: (Boolean) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(title = "Custom Pop-up Play", subtitle = "Floating window playback", onBack = onBack)
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), shadowElevation = 1.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Pop-up when leaving the player", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            InfoText("Keeps a video playing in a small floating window when you press Home while it is playing.")
          }
          Switch(checked = autoPip, onCheckedChange = onAutoPipChange, modifier = Modifier.testTag("popup_switch"))
        }
      }
      InfoText(
        "You can also open the pop-up any time from the player's ⋮ menu. Drag the window to move it, pinch or use the corner to resize it. Pop-up play needs Android 8 or newer."
      )
    }
  }
}

// ---- Media manager -------------------------------------------------------------------------------

@Composable
fun MediaManagerScreen(
  state: MediaStoreUiState,
  onVideos: () -> Unit,
  onMusic: () -> Unit,
  onImages: () -> Unit,
  onBin: () -> Unit,
  onPrivate: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val videoBytes = remember(state.folders) { state.folders.sumOf { f -> f.videos.sumOf { it.sizeBytes } } }
  val audioBytes = remember(state.folders) { state.folders.sumOf { f -> f.audioFiles.sumOf { it.sizeBytes } } }
  val imageBytes = remember(state.folders) { state.folders.sumOf { f -> f.images.sumOf { it.sizeBytes } } }
  val (total, free) =
    remember {
      runCatching {
          val st = StatFs(Environment.getExternalStorageDirectory().path)
          st.totalBytes to st.availableBytes
        }
        .getOrDefault(0L to 0L)
    }

  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(title = "Media Manager", subtitle = "Storage and duplicate cleanup", onBack = onBack)
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item {
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), shadowElevation = 1.dp) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Device storage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (total > 0) {
              LinearProgressIndicator(
                progress = { ((total - free).toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
              )
              InfoText("${formatFileSize(total - free)} used of ${formatFileSize(total)} • ${formatFileSize(free)} free")
            }
          }
        }
      }
      item { ManagerRow(Icons.Outlined.Movie, "Videos", "${state.totalVideoCount} files • ${formatFileSize(videoBytes).ifEmpty { "0 B" }}", onVideos) }
      item { ManagerRow(Icons.Outlined.MusicNote, "Music", "${state.totalAudioCount} files • ${formatFileSize(audioBytes).ifEmpty { "0 B" }}", onMusic) }
      item { ManagerRow(Icons.Outlined.Image, "Images", "${state.totalImageCount} files • ${formatFileSize(imageBytes).ifEmpty { "0 B" }}", onImages) }
      item { ManagerRow(Icons.Outlined.Delete, "Recycle Bin", "Restore or permanently delete", onBin) }
      item { ManagerRow(Icons.Outlined.Lock, "Private Folder", "PIN-protected hidden files", onPrivate) }
    }
  }
}

@Composable
private fun ManagerRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(14.dp),
    shadowElevation = 1.dp,
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        InfoText(subtitle)
      }
    }
  }
}
