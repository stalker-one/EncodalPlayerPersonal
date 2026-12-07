package com.example.encodalplayerpersonal.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFolder
import com.example.encodalplayerpersonal.data.repository.MediaStoreItemType
import com.example.encodalplayerpersonal.ui.components.MediaThumbnailBox
import com.example.encodalplayerpersonal.util.formatDuration
import com.example.encodalplayerpersonal.util.formatFileSize
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Blue = Color(0xFF2680FF)
private val Tabs = listOf("Recent", "Files", "Videos", "Apps", "Photos", "Music")
private const val APP_PREFIX = "app:"

private data class AppItem(
  val pkg: String,
  val label: String,
  val sizeBytes: Long,
  val installedAt: Long,
  val apkPath: String,
)

private data class Group(val key: String, val title: String, val files: List<DeviceMediaFile>)

/**
 * File picker for transfers: Recent / Files / Videos / Apps / Photos / Music. Selected items
 * (including installed apps, shared as their APK) are handed to [onNext] as content Uris.
 */
@Composable
fun SelectFilesScreen(
  folders: List<DeviceMediaFolder>,
  onBack: () -> Unit,
  onNext: (List<Uri>) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var tab by rememberSaveable { mutableIntStateOf(0) }
  var selected by remember { mutableStateOf(setOf<String>()) }
  var query by remember { mutableStateOf("") }
  var searching by remember { mutableStateOf(false) }
  var preparing by remember { mutableStateOf(false) }

  val all =
    remember(folders) {
      folders.flatMap { it.allFiles }.distinctBy { it.contentUri }.sortedByDescending { it.dateAddedSeconds }
    }
  fun matches(f: DeviceMediaFile) = query.isBlank() || f.displayName.contains(query, true) || f.title.contains(query, true)
  val videos = remember(all, query) { all.filter { it.type == MediaStoreItemType.VIDEO && matches(it) } }
  val photos = remember(all, query) { all.filter { it.type == MediaStoreItemType.IMAGE && matches(it) } }
  val songs = remember(all, query) { all.filter { it.type == MediaStoreItemType.AUDIO && matches(it) } }
  val recent = remember(all, query) { all.filter { matches(it) } }

  val toggle: (String) -> Unit = { k -> selected = if (k in selected) selected - k else selected + k }
  val toggleMany: (List<String>) -> Unit = { keys ->
    selected = if (keys.all { it in selected }) selected - keys.toSet() else selected + keys
  }

  val docPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      selected = selected + uris.map { it.toString() }
    }

  Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    // ---- top bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
      if (searching) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          singleLine = true,
          placeholder = { Text("Search") },
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { searching = false; query = "" }) { Icon(Icons.Default.Close, "Close search") }
      } else {
        Text("Select Files", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
        IconButton(onClick = { searching = true }) { Icon(Icons.Default.Search, "Search") }
      }
    }

    ScrollableTabRow(
      selectedTabIndex = tab,
      edgePadding = 8.dp,
      containerColor = Color.Transparent,
      divider = {},
    ) {
      Tabs.forEachIndexed { i, label ->
        Tab(
          selected = tab == i,
          onClick = { tab = i },
          text = {
            Text(
              label.uppercase(),
              style = MaterialTheme.typography.titleMedium,
              color = if (tab == i) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          },
        )
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when (tab) {
        0 -> MediaGroups(groupByDay(recent), selected, toggle, toggleMany)
        1 ->
          FilesTab(
            largeFiles = all.filter { it.sizeBytes > 50L * 1024 * 1024 && matches(it) },
            selected = selected,
            onToggle = toggle,
            onToggleMany = toggleMany,
            pick = { mimes -> docPicker.launch(mimes) },
          )
        2 -> SegmentedMedia(videos, listOf("Recent", "Folders"), selected, toggle, toggleMany)
        3 -> AppsTab(query, selected, toggle)
        4 -> SegmentedMedia(photos, listOf("Recent", "Folders"), selected, toggle, toggleMany)
        5 -> MusicTab(songs, selected, toggle, toggleMany)
      }
    }

    // ---- bottom bar
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          "${selected.size} file(s) selected",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f),
        )
        Surface(
          color = if (selected.isEmpty() || preparing) Blue.copy(alpha = 0.4f) else Blue,
          shape = RoundedCornerShape(14.dp),
          modifier =
            Modifier.width(190.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable(enabled = selected.isNotEmpty() && !preparing) {
                preparing = true
                scope.launch {
                  val uris = withContext(Dispatchers.IO) { resolveSelection(context, selected) }
                  preparing = false
                  onNext(uris)
                }
              },
        ) {
          Box(modifier = Modifier.padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
            if (preparing) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            else Text("NEXT", color = Color.White, style = MaterialTheme.typography.titleMedium)
          }
        }
      }
    }
  }
}

// ---------------------------------------------------------------- selection -> Uris

private fun resolveSelection(context: Context, keys: Set<String>): List<Uri> {
  val pm = context.packageManager
  val out = mutableListOf<Uri>()
  keys.forEach { key ->
    if (key.startsWith(APP_PREFIX)) {
      val pkg = key.removePrefix(APP_PREFIX)
      runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        val label = pm.getApplicationLabel(info).toString().replace(Regex("[^A-Za-z0-9._ -]"), "_")
        val dir = File(context.cacheDir, "share_apps").apply { mkdirs() }
        val target = File(dir, "$label.apk")
        File(info.sourceDir).copyTo(target, overwrite = true)
        out += FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
      }
    } else {
      out += Uri.parse(key)
    }
  }
  return out
}

// ---------------------------------------------------------------- grouping helpers

private fun startOfDay(ms: Long): Long =
  Calendar.getInstance()
    .apply {
      timeInMillis = ms
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    .timeInMillis

private fun dayLabel(seconds: Long): String {
  val diff = Math.round((startOfDay(System.currentTimeMillis()) - startOfDay(seconds * 1000)) / 86_400_000.0).toInt()
  return when (diff) {
    0 -> "Today"
    1 -> "Yesterday"
    2 -> "The day before yesterday"
    else -> SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(seconds * 1000))
  }
}

private fun groupByDay(files: List<DeviceMediaFile>): List<Group> =
  files.groupBy { startOfDay(it.dateAddedSeconds * 1000) }
    .toSortedMap(compareByDescending { it })
    .map { (day, list) -> Group("day$day", dayLabel(list.first().dateAddedSeconds), list) }

private fun groupByFolder(files: List<DeviceMediaFile>): List<Group> =
  files.groupBy { it.folderName.ifBlank { "Other" } }
    .map { (name, list) -> Group("folder$name", name, list) }
    .sortedBy { it.title.lowercase() }

// ---------------------------------------------------------------- reusable UI

@Composable
private fun SelectCircle(checked: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
  val base = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
  if (checked) {
    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = Blue, modifier = base.size(26.dp))
  } else {
    Box(
      modifier =
        base.size(26.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
    )
  }
}

@Composable
private fun Segmented(options: List<String>, index: Int, onSelect: (Int) -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
  ) {
    Row(modifier = Modifier.padding(4.dp)) {
      options.forEachIndexed { i, label ->
        val on = i == index
        Box(
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent)
              .clickable { onSelect(i) }
              .padding(vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun GroupCard(
  title: String,
  count: Int,
  allChecked: Boolean,
  onToggleAll: () -> Unit,
  content: @Composable () -> Unit,
) {
  var open by remember { mutableStateOf(true) }
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
        Spacer(Modifier.width(10.dp))
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
          Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
          Text("  ($count)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.width(12.dp))
        SelectCircle(allChecked, onClick = onToggleAll)
      }
      if (open) content()
    }
  }
}

@Composable
private fun MediaGroups(
  groups: List<Group>,
  selected: Set<String>,
  onToggle: (String) -> Unit,
  onToggleMany: (List<String>) -> Unit,
) {
  if (groups.isEmpty()) {
    EmptyHint("Nothing here yet")
    return
  }
  LazyColumn(modifier = Modifier.fillMaxSize()) {
    groups.forEach { group ->
      item(key = group.key) {
        val keys = group.files.map { it.contentUri }
        GroupCard(group.title, group.files.size, keys.all { it in selected }, { onToggleMany(keys) }) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            group.files.chunked(3).forEach { row ->
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { f -> MediaTile(f, f.contentUri in selected, { onToggle(f.contentUri) }, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(12.dp)) }
  }
}

@Composable
private fun MediaTile(file: DeviceMediaFile, checked: Boolean, onClick: () -> Unit, modifier: Modifier) {
  Box(modifier = modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)) {
    MediaThumbnailBox(entry = file.toMediaEntryEntity(), showFormatBadge = false, modifier = Modifier.fillMaxSize())
    if (file.type == MediaStoreItemType.VIDEO && file.durationMs > 0) {
      Text(
        formatDuration(file.durationMs),
        color = Color.White,
        fontSize = 12.sp,
        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
      )
    }
    if (checked) {
      Box(modifier = Modifier.fillMaxSize().background(Blue.copy(alpha = 0.25f)))
    }
    SelectCircle(checked, Modifier.align(Alignment.TopEnd).padding(6.dp))
  }
}

@Composable
private fun SegmentedMedia(
  files: List<DeviceMediaFile>,
  options: List<String>,
  selected: Set<String>,
  onToggle: (String) -> Unit,
  onToggleMany: (List<String>) -> Unit,
) {
  var idx by rememberSaveable(options.joinToString()) { mutableIntStateOf(0) }
  Column(modifier = Modifier.fillMaxSize()) {
    Segmented(options, idx) { idx = it }
    Box(modifier = Modifier.weight(1f)) {
      MediaGroups(if (idx == 0) groupByDay(files) else groupByFolder(files), selected, onToggle, onToggleMany)
    }
  }
}

@Composable
private fun EmptyHint(text: String) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
  }
}

// ---------------------------------------------------------------- Files tab

@Composable
private fun FilesTab(
  largeFiles: List<DeviceMediaFile>,
  selected: Set<String>,
  onToggle: (String) -> Unit,
  onToggleMany: (List<String>) -> Unit,
  pick: (Array<String>) -> Unit,
) {
  var showLarge by rememberSaveable { mutableStateOf(false) }
  if (showLarge) {
    Column(modifier = Modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable { showLarge = false }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
        Text("  Large Files (larger than 50MB)", style = MaterialTheme.typography.titleMedium)
      }
      MediaGroups(groupByFolder(largeFiles), selected, onToggle, onToggleMany)
    }
    return
  }
  val docs =
    listOf(
      Triple("ALL", Color(0xFFFFA726), arrayOf("*/*")),
      Triple("PDF", Color(0xFFEF5350), arrayOf("application/pdf")),
      Triple(
        "EXCEL", Color(0xFF2E9E5B),
        arrayOf("application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
      ),
      Triple(
        "PPT", Color(0xFFF4722B),
        arrayOf("application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
      ),
      Triple("TXT", Color(0xFF7C6FF0), arrayOf("text/plain")),
      Triple(
        "DOC", Color(0xFF29A8E8),
        arrayOf("application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
      ),
      Triple("WPS", Color(0xFF3B6FE8), arrayOf("application/wps-office.wps", "application/vnd.ms-works")),
    )
  Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Documents", style = MaterialTheme.typography.titleMedium)
        docs.chunked(4).forEach { row ->
          Row(modifier = Modifier.fillMaxWidth()) {
            row.forEach { (label, tint, mimes) ->
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { pick(mimes) },
              ) {
                Box(
                  modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.16f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(label.take(1), color = tint, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                }
                Spacer(Modifier.height(6.dp))
                Text(label, style = MaterialTheme.typography.titleMedium)
              }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
          }
        }
      }
    }
    FileRow("Zip", "zip, rar, iso, 7z", Color(0xFF2680FF), onClick = {
      pick(arrayOf("application/zip", "application/x-rar-compressed", "application/vnd.rar", "application/x-7z-compressed", "application/x-iso9660-image"))
    })
    FileRow("Large Files", "Larger than 50MB", Color(0xFFFFA726), onClick = { showLarge = true })
    FileRow("Browse phone storage", "Pick any file from the file manager", Color(0xFF29A8E8), onClick = { pick(arrayOf("*/*")) }, icon = true)
  }
}

@Composable
private fun FileRow(title: String, subtitle: String, tint: Color, onClick: () -> Unit, icon: Boolean = false) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(24.dp),
    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Box(
        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(tint),
        contentAlignment = Alignment.Center,
      ) {
        if (icon) Icon(Icons.Default.Storage, null, tint = Color.White) else Text(title.take(1), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

// ---------------------------------------------------------------- Apps tab

@Composable
private fun AppsTab(query: String, selected: Set<String>, onToggle: (String) -> Unit) {
  val context = LocalContext.current
  val apps by
    produceState<List<AppItem>?>(initialValue = null) {
      value =
        withContext(Dispatchers.IO) {
          val pm = context.packageManager
          runCatching {
              pm.getInstalledApplications(0)
                .filter {
                  (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 ||
                    (it.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                }
                .filter { it.packageName != context.packageName }
                .map {
                  val installed = runCatching { pm.getPackageInfo(it.packageName, 0).firstInstallTime }.getOrDefault(0L)
                  AppItem(
                    pkg = it.packageName,
                    label = pm.getApplicationLabel(it).toString(),
                    sizeBytes = File(it.sourceDir).length(),
                    installedAt = installed,
                    apkPath = it.sourceDir,
                  )
                }
            }
            .getOrDefault(emptyList())
        }
    }
  val list = apps
  if (list == null) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    return
  }
  val filtered = remember(list, query) { list.filter { query.isBlank() || it.label.contains(query, true) } }
  val newest = remember(filtered) { filtered.sortedByDescending { it.installedAt }.take(8) }
  val alphabetical = remember(filtered) { filtered.sortedBy { it.label.lowercase() } }

  LazyColumn(modifier = Modifier.fillMaxSize()) {
    item {
      Text(
        "Apps are shared as installable APK files.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
      )
    }
    if (newest.isNotEmpty()) {
      item(key = "new") {
        AppGroup("New", newest, selected, onToggle)
      }
    }
    item(key = "apps") {
      AppGroup("Apps", alphabetical, selected, onToggle)
    }
    item { Spacer(Modifier.height(12.dp)) }
  }
}

@Composable
private fun AppGroup(title: String, items: List<AppItem>, selected: Set<String>, onToggle: (String) -> Unit) {
  val keys = items.map { APP_PREFIX + it.pkg }
  GroupCard(
    title = title,
    count = items.size,
    allChecked = keys.isNotEmpty() && keys.all { it in selected },
    onToggleAll = {
      val everything = keys.all { it in selected }
      keys.forEach { k -> if (everything == (k in selected)) onToggle(k) }
    },
  ) {
    Column(modifier = Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      items.chunked(4).forEach { row ->
        Row(modifier = Modifier.fillMaxWidth()) {
          row.forEach { app ->
            AppTile(app, (APP_PREFIX + app.pkg) in selected, { onToggle(APP_PREFIX + app.pkg) }, Modifier.weight(1f))
          }
          repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
  }
}

@Composable
private fun AppTile(app: AppItem, checked: Boolean, onClick: () -> Unit, modifier: Modifier) {
  val context = LocalContext.current
  val icon =
    remember(app.pkg) {
      runCatching { context.packageManager.getApplicationIcon(app.pkg).toBitmap(120, 120).asImageBitmap() }.getOrNull()
    }
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp),
  ) {
    Box {
      if (icon != null) {
        Image(
          bitmap = icon,
          contentDescription = app.label,
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)),
        )
      } else {
        Box(modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
      }
      if (checked) {
        Box(modifier = Modifier.matchParentSize().clip(RoundedCornerShape(14.dp)).background(Blue.copy(alpha = 0.35f)))
        Icon(Icons.Default.CheckCircle, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(28.dp))
      }
    }
    Text(app.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(
      formatFileSize(app.sizeBytes),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

// ---------------------------------------------------------------- Music tab

@Composable
private fun MusicTab(
  songs: List<DeviceMediaFile>,
  selected: Set<String>,
  onToggle: (String) -> Unit,
  onToggleMany: (List<String>) -> Unit,
) {
  var idx by rememberSaveable { mutableIntStateOf(0) }
  val groups =
    remember(songs, idx) {
      when (idx) {
        0 -> songs.groupBy { (it.title.ifBlank { it.displayName }).firstOrNull()?.uppercaseChar()?.takeIf { c -> c.isLetter() }?.toString() ?: "#" }
        1 -> songs.groupBy { it.artist.ifBlank { "Unknown artist" } }
        2 -> songs.groupBy { it.album.ifBlank { "Unknown album" } }
        else -> songs.groupBy { it.folderName.ifBlank { "Other" } }
      }.toSortedMap(compareBy { it.lowercase() })
    }
  Column(modifier = Modifier.fillMaxSize()) {
    Segmented(listOf("Songs", "Artists", "Albums", "Folders"), idx) { idx = it }
    if (groups.isEmpty()) {
      EmptyHint("No music found")
      return@Column
    }
    LazyColumn(modifier = Modifier.weight(1f)) {
      groups.forEach { (name, files) ->
        item(key = "$idx$name") {
          val keys = files.map { it.contentUri }
          GroupCard(name, files.size, keys.all { it in selected }, { onToggleMany(keys) }) {
            Column {
              files.forEach { f ->
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable { onToggle(f.contentUri) }
                      .padding(horizontal = 16.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                  Box(
                    modifier = Modifier.size(56.dp).background(Color(0xFFA5D0FA)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(Icons.Default.MusicNote, null, tint = Color.White, modifier = Modifier.size(30.dp))
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(f.title.ifBlank { f.displayName }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatFileSize(f.sizeBytes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  SelectCircle(f.contentUri in selected)
                }
              }
            }
          }
        }
      }
    }
  }
}
