package com.example.encodalplayerpersonal.ui.screens

import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.outlined.FolderCopy
import com.example.encodalplayerpersonal.data.local.ListViewMode
import com.example.encodalplayerpersonal.ui.components.MediaMenuAction
import com.example.encodalplayerpersonal.ui.components.MediaTarget
import com.example.encodalplayerpersonal.ui.components.ViewOptions
import com.example.encodalplayerpersonal.ui.components.buildMediaMenu
import com.example.encodalplayerpersonal.ui.components.mediaTargetOf
import com.example.encodalplayerpersonal.ui.components.ViewOptionsDialog
import com.example.encodalplayerpersonal.ui.viewmodel.sortedForDevice
import com.example.encodalplayerpersonal.ui.viewmodel.defaultAscending
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.encodalplayerpersonal.R
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile
import com.example.encodalplayerpersonal.ui.components.FolderGridTile
import com.example.encodalplayerpersonal.ui.components.FolderListRow
import com.example.encodalplayerpersonal.ui.components.FolderRowUi
import com.example.encodalplayerpersonal.ui.components.MediaActionsSheet
import com.example.encodalplayerpersonal.ui.components.MediaGridCard
import com.example.encodalplayerpersonal.ui.components.ResumeLastPill
import com.example.encodalplayerpersonal.ui.components.SheetAction
import com.example.encodalplayerpersonal.ui.components.VideoListRow
import com.example.encodalplayerpersonal.ui.components.folderTintFor
import com.example.encodalplayerpersonal.ui.theme.CobaltBlue
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg
import com.example.encodalplayerpersonal.ui.viewmodel.FolderSummary
import com.example.encodalplayerpersonal.ui.viewmodel.LibraryFilter
import com.example.encodalplayerpersonal.ui.viewmodel.LibrarySort
import com.example.encodalplayerpersonal.ui.viewmodel.LibraryUiState
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreFilter
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreUiState
import com.example.encodalplayerpersonal.util.formatFileSize
import java.util.Locale

private sealed interface SheetTarget {
  data class Library(val entry: MediaEntryEntity) : SheetTarget

  data class Device(val file: DeviceMediaFile) : SheetTarget
}

/**
 * Local tab. Level 1 shows storage folders (list or grid), level 2 shows the videos inside the
 * chosen folder with a ⋮ actions sheet. Layout follows the supplied MX-style reference design.
 */
@Composable
fun LibraryScreen(
  uiState: LibraryUiState,
  mediaStoreState: MediaStoreUiState,
  onPickVideos: () -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenFolder: () -> Unit,
  onRescanFolders: () -> Unit,
  onOpenStreamDialog: () -> Unit,
  onLoadSampleStreams: () -> Unit,
  onPlayMedia: (MediaEntryEntity) -> Unit,
  onPlayDeviceMediaFile: (DeviceMediaFile) -> Unit,
  onToggleFavorite: (MediaEntryEntity) -> Unit,
  onAddToPlaylist: (MediaEntryEntity) -> Unit,
  onShowInfo: (MediaEntryEntity) -> Unit,
  onDeleteMedia: (MediaEntryEntity) -> Unit,
  onFolderSelected: (String?) -> Unit,
  onFilterSelected: (LibraryFilter) -> Unit,
  onSortSelected: (LibrarySort) -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onToggleGridMode: () -> Unit,
  onToggleFoldersView: () -> Unit,
  onSelectMediaStoreFolder: (String?) -> Unit,
  onMediaStoreFilterSelected: (MediaStoreFilter) -> Unit,
  onRefreshMediaStore: () -> Unit,
  isExpandedWidth: Boolean,
  modifier: Modifier = Modifier,
  onOpenTransfer: () -> Unit = {},
  onOpenSettings: () -> Unit = {},
  onSortAscendingChange: (Boolean) -> Unit = {},
  onListViewModeChange: (ListViewMode) -> Unit = {},
  onShowLengthChange: (Boolean) -> Unit = {},
  onShowHiddenChange: (Boolean) -> Unit = {},
  onRecognizeNoMediaChange: (Boolean) -> Unit = {},
  onFieldsChange: (Boolean, Boolean, Boolean) -> Unit = { _, _, _ -> },
  onExtrasChange: (Boolean, Boolean, Boolean) -> Unit = { _, _, _ -> },
  onMediaAction: (MediaMenuAction, MediaTarget) -> Unit = { _, _ -> },
  onBulkAction: (MediaMenuAction, List<MediaTarget>) -> Unit = { _, _ -> },
) {
  var sheetTarget by remember { mutableStateOf<SheetTarget?>(null) }
  var showOptions by remember { mutableStateOf(false) }
  val settings = uiState.settings

  val deviceFolder = mediaStoreState.selectedFolder
  val libraryFolder = uiState.selectedFolder
  val inFolder = deviceFolder != null || libraryFolder != null
  val searching = uiState.searchQuery.isNotBlank()

  BackHandler(enabled = inFolder) {
    onSelectMediaStoreFolder(null)
    onFolderSelected(null)
  }

  Box(modifier = modifier.fillMaxSize()) {
    if (inFolder) {
      FolderContents(
        uiState = uiState,
        mediaStoreState = mediaStoreState,
        title = deviceFolder?.folderName ?: libraryFolder.orEmpty(),
        isExpandedWidth = isExpandedWidth,
        onBack = {
          onSelectMediaStoreFolder(null)
          onFolderSelected(null)
        },
        onOpenOptions = { showOptions = true },
        onPlayMedia = onPlayMedia,
        onPlayDeviceMediaFile = onPlayDeviceMediaFile,
        onToggleFavorite = onToggleFavorite,
        onMore = { sheetTarget = it },
        onRefreshMediaStore = onRefreshMediaStore,
        onPickVideos = onPickVideos,
        onOpenFolder = onOpenFolder,
        onBulkAction = onBulkAction,
      )
    } else {
      FoldersRoot(
        uiState = uiState,
        mediaStoreState = mediaStoreState,
        searching = searching,
        isExpandedWidth = isExpandedWidth,
        onPickVideos = onPickVideos,
        onOpenFolder = onOpenFolder,
        onOpenStreamDialog = onOpenStreamDialog,
        onLoadSampleStreams = onLoadSampleStreams,
        onPlayMedia = onPlayMedia,
        onPlayDeviceMediaFile = onPlayDeviceMediaFile,
        onFolderSelected = {
          onSelectMediaStoreFolder(null)
          onFolderSelected(it)
        },
        onSelectMediaStoreFolder = {
          onFolderSelected(null)
          onSelectMediaStoreFolder(it)
        },
        onSearchQueryChanged = onSearchQueryChanged,
        onToggleGridMode = onToggleGridMode,
        onRefreshMediaStore = onRefreshMediaStore,
        onOpenTransfer = onOpenTransfer,
        onOpenSettings = onOpenSettings,
        onOpenOptions = { showOptions = true },
        onMore = { sheetTarget = it },
      )
      val last = uiState.lastPlayed
      if (last != null && !searching) {
        ResumeLastPill(
          onClick = { onPlayMedia(last) },
          modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
      }
    }
  }

  if (showOptions) {
    ViewOptionsDialog(
      initial =
        ViewOptions(
          viewMode = settings.listViewMode,
          isGrid = uiState.isGridMode,
          sort = uiState.sortOrder,
          ascending = uiState.sortAscending,
          showLength = settings.showLengthOnThumbnail,
          showHidden = settings.showHiddenFiles,
          recognizeNoMedia = settings.recognizeNoMedia,
          fieldSize = settings.fieldShowSize,
          fieldResolution = settings.fieldShowResolution,
          fieldNewTag = settings.fieldShowNewTag,
          fieldThumbnails = settings.fieldShowThumbnails,
          fieldDate = settings.fieldShowDate,
          fieldFormat = settings.fieldShowFormat,
        ),
      onDismiss = { showOptions = false },
      onApply = { o ->
        showOptions = false
        if (o.isGrid != uiState.isGridMode) onToggleGridMode()
        if (o.sort != uiState.sortOrder) onSortSelected(o.sort)
        if (o.ascending != (if (o.sort != uiState.sortOrder) o.sort.defaultAscending() else uiState.sortAscending)) {
          onSortAscendingChange(o.ascending)
        }
        if (o.viewMode != settings.listViewMode) onListViewModeChange(o.viewMode)
        if (o.showLength != settings.showLengthOnThumbnail) onShowLengthChange(o.showLength)
        if (o.showHidden != settings.showHiddenFiles) onShowHiddenChange(o.showHidden)
        if (o.recognizeNoMedia != settings.recognizeNoMedia) onRecognizeNoMediaChange(o.recognizeNoMedia)
        if (o.fieldSize != settings.fieldShowSize ||
            o.fieldResolution != settings.fieldShowResolution ||
            o.fieldNewTag != settings.fieldShowNewTag) {
          onFieldsChange(o.fieldSize, o.fieldResolution, o.fieldNewTag)
        }
        if (o.fieldThumbnails != settings.fieldShowThumbnails ||
            o.fieldDate != settings.fieldShowDate ||
            o.fieldFormat != settings.fieldShowFormat) {
          onExtrasChange(o.fieldThumbnails, o.fieldDate, o.fieldFormat)
        }
      },
    )
  }

  sheetTarget?.let { target ->
    when (target) {
      is SheetTarget.Library -> {
        val entry = target.entry
        val mt = mediaTargetOf(entry)
        MediaActionsSheet(
          title = entry.title,
          subtitle = "${mt.mimeType.substringAfter('/', "").uppercase()} · ${formatFileSize(entry.fileSizeBytes)}",
          onDismiss = { sheetTarget = null },
          actions =
            buildMediaMenu(mt) { action ->
              when (action) {
                MediaMenuAction.PLAY -> onPlayMedia(entry)
                MediaMenuAction.FAVORITE -> onToggleFavorite(entry)
                MediaMenuAction.ADD_TO_PLAYLIST -> onAddToPlaylist(entry)
                MediaMenuAction.PROPERTIES -> onShowInfo(entry)
                MediaMenuAction.DELETE -> onDeleteMedia(entry)
                else -> onMediaAction(action, mt)
              }
            },
        )
      }
      is SheetTarget.Device -> {
        val file = target.file
        val mt = mediaTargetOf(file)
        MediaActionsSheet(
          title = mt.title,
          subtitle = "${mt.mimeType.substringAfter('/', "").uppercase()} · ${formatFileSize(file.sizeBytes)}",
          onDismiss = { sheetTarget = null },
          actions =
            buildMediaMenu(mt) { action ->
              when (action) {
                MediaMenuAction.PLAY -> onPlayDeviceMediaFile(file)
                MediaMenuAction.PROPERTIES -> onShowInfo(file.toMediaEntryEntity())
                else -> onMediaAction(action, mt)
              }
            },
        )
      }
    }
  }
}

// ---------------------------------------------------------------------------------------------
// Level 1: folders
// ---------------------------------------------------------------------------------------------

@Composable
private fun FoldersRoot(
  uiState: LibraryUiState,
  mediaStoreState: MediaStoreUiState,
  searching: Boolean,
  isExpandedWidth: Boolean,
  onPickVideos: () -> Unit,
  onOpenFolder: () -> Unit,
  onOpenStreamDialog: () -> Unit,
  onLoadSampleStreams: () -> Unit,
  onPlayMedia: (MediaEntryEntity) -> Unit,
  onPlayDeviceMediaFile: (DeviceMediaFile) -> Unit,
  onFolderSelected: (String) -> Unit,
  onSelectMediaStoreFolder: (String) -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onToggleGridMode: () -> Unit,
  onRefreshMediaStore: () -> Unit,
  onOpenTransfer: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenOptions: () -> Unit,
  onMore: (SheetTarget) -> Unit,
) {
  val focusRequester = remember { FocusRequester() }
  Column(modifier = Modifier.fillMaxSize()) {
    // Pinned top bar: stays visible while the list scrolls.
    LocalHeader(
      query = uiState.searchQuery,
      focusRequester = focusRequester,
      mediaCount = mediaStoreState.folders.sumOf { it.totalCount },
      totalBytes = mediaStoreState.folders.sumOf { it.totalSizeBytes },
      isImporting = uiState.isImporting,
      onSearchQueryChanged = onSearchQueryChanged,
      onRefresh = onRefreshMediaStore,
      onOpenOptions = onOpenOptions,
      onOpenTransfer = onOpenTransfer,
      onPickVideos = onPickVideos,
      onOpenFolder = onOpenFolder,
      onOpenStreamDialog = onOpenStreamDialog,
    )
    FoldersBody(
      uiState = uiState,
      mediaStoreState = mediaStoreState,
      searching = searching,
      isExpandedWidth = isExpandedWidth,
      focusRequester = focusRequester,
      onPickVideos = onPickVideos,
      onOpenFolder = onOpenFolder,
      onOpenStreamDialog = onOpenStreamDialog,
      onLoadSampleStreams = onLoadSampleStreams,
      onPlayMedia = onPlayMedia,
      onPlayDeviceMediaFile = onPlayDeviceMediaFile,
      onFolderSelected = onFolderSelected,
      onSelectMediaStoreFolder = onSelectMediaStoreFolder,
      onSearchQueryChanged = onSearchQueryChanged,
      onToggleGridMode = onToggleGridMode,
      onRefreshMediaStore = onRefreshMediaStore,
      onOpenTransfer = onOpenTransfer,
      onOpenSettings = onOpenSettings,
      onMore = onMore,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun LocalHeader(
  query: String,
  focusRequester: FocusRequester,
  mediaCount: Int,
  totalBytes: Long,
  isImporting: Boolean,
  onSearchQueryChanged: (String) -> Unit,
  onRefresh: () -> Unit,
  onOpenOptions: () -> Unit,
  onOpenTransfer: () -> Unit,
  onPickVideos: () -> Unit,
  onOpenFolder: () -> Unit,
  onOpenStreamDialog: () -> Unit,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val primary = MaterialTheme.colorScheme.primary
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(primary.copy(alpha = 0.22f), MaterialTheme.colorScheme.background)))
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0B1220)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF3B82F6), modifier = Modifier.size(28.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text("Encodal Player", style = MaterialTheme.typography.titleLarge)
        Text(
          "$mediaCount media · ${formatFileSize(totalBytes)}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (isImporting) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
      SquareHeaderButton(Icons.Default.Sync, "Refresh", onRefresh)
      SquareHeaderButton(Icons.Default.Tune, "View options", onOpenOptions, Modifier.testTag("view_options_btn"))
    }
    OutlinedTextField(
      value = query,
      onValueChange = onSearchQueryChanged,
      placeholder = { Text("Search videos, music, photos...") },
      leadingIcon = { Icon(Icons.Default.Search, null) },
      trailingIcon = {
        if (query.isNotEmpty()) {
          IconButton(onClick = { onSearchQueryChanged("") }) { Icon(Icons.Default.Close, "Clear search") }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(18.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = primary,
          unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          focusedContainerColor = MaterialTheme.colorScheme.surface,
          unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .focusRequester(focusRequester)
          .testTag("library_search_input"),
    )
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      ActionChip("Media Access", Icons.Default.VerifiedUser, Color(0xFF10B981)) {
        runCatching {
          context.startActivity(
            android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
              .setData(android.net.Uri.parse("package:${context.packageName}"))
              .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
          )
        }
      }
      ActionChip("File Transfer", Icons.Default.Share, Color(0xFF5B6CE0), onOpenTransfer)
      ActionChip("Add Media", Icons.Default.Add, Color(0xFF10B981), onPickVideos)
      ActionChip("Link Folder", Icons.Default.CreateNewFolder, Color(0xFFF59E0B), onOpenFolder)
      ActionChip("Stream URL", Icons.Default.Link, Color(0xFFA78BFA), onOpenStreamDialog)
    }
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
  }
}

@Composable
private fun SquareHeaderButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    shadowElevation = 2.dp,
    modifier = modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = description) }
  }
}

@Composable
private fun FoldersBody(
  uiState: LibraryUiState,
  mediaStoreState: MediaStoreUiState,
  searching: Boolean,
  isExpandedWidth: Boolean,
  onPickVideos: () -> Unit,
  onOpenFolder: () -> Unit,
  onOpenStreamDialog: () -> Unit,
  onLoadSampleStreams: () -> Unit,
  onPlayMedia: (MediaEntryEntity) -> Unit,
  onPlayDeviceMediaFile: (DeviceMediaFile) -> Unit,
  onFolderSelected: (String) -> Unit,
  onSelectMediaStoreFolder: (String) -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onToggleGridMode: () -> Unit,
  onRefreshMediaStore: () -> Unit,
  onOpenTransfer: () -> Unit,
  onOpenSettings: () -> Unit,
  onMore: (SheetTarget) -> Unit,
  focusRequester: FocusRequester,
  modifier: Modifier = Modifier,
) {
  val freeStorage = remember { freeInternalStorageLabel() }

  val settings = uiState.settings
  val viewMode = settings.listViewMode
  val showHidden = settings.showHiddenFiles
  val folderRows =
    remember(uiState.folderGroups, mediaStoreState.folders, viewMode, showHidden) {
      buildList {
        mediaStoreState.folders.forEach { folder ->
          if (!showHidden && folder.folderName.startsWith(".")) return@forEach
          if (viewMode == ListViewMode.FOLDERS && folder.toFolderSummary().videoCount == 0) return@forEach
          add(
            folderRowOf(
              key = "device_${folder.bucketId}",
              summary = folder.toFolderSummary(),
              subtitle = folder.relativePath.trim('/').let { if (it.isEmpty()) "Internal storage" else "/$it" },
              onClick = { onSelectMediaStoreFolder(folder.bucketId) },
              thumb =
                (folder.videos.firstOrNull() ?: folder.images.firstOrNull())?.toMediaEntryEntity(),
            )
          )
        }
        val deviceNames = mediaStoreState.folders.map { it.folderName.lowercase() }.toSet()
        uiState.folderGroups
          .filter { it.name.lowercase() !in deviceNames }
          .filter { showHidden || !it.name.startsWith(".") }
          .filter { viewMode != ListViewMode.FOLDERS || it.videoCount > 0 }
          .forEach { group ->
            add(
              folderRowOf(
                key = "library_${group.name}",
                summary = group,
                subtitle = "Linked library",
                onClick = { onFolderSelected(group.name) },
                thumb = uiState.allItems.firstOrNull { it.folderName == group.name && !it.isAudioOnly },
              )
            )
          }
      }
    }

  val header: @Composable () -> Unit = {
    FoldersHeader(
      query = uiState.searchQuery,
      isGridMode = uiState.isGridMode && !searching,
      showGridToggle = !searching,
      focusRequester = focusRequester,
      folderCount = folderRows.size,
      freeStorage = freeStorage,
      searching = searching,
      isImporting = uiState.isImporting,
      onSearchQueryChanged = onSearchQueryChanged,
      onToggleGridMode = onToggleGridMode,
      onOpenSettings = onOpenSettings,
      onOpenTransfer = onOpenTransfer,
      onPickVideos = onPickVideos,
      onOpenFolder = onOpenFolder,
      onOpenStreamDialog = onOpenStreamDialog,
    )
  }

  // "Files" view mode shows every video as one flat list, the same layout search results use.
  val flat = searching || viewMode == ListViewMode.FILES
  val deviceHits =
    remember(mediaStoreState.folders, flat, showHidden, viewMode, uiState.sortOrder, uiState.sortAscending) {
      if (flat) {
        mediaStoreState.folders
          .flatMap { it.allFiles }
          .distinctBy { it.contentUri }
          .filter { showHidden || !it.displayName.startsWith(".") }
          .filter { searching || it.type == com.example.encodalplayerpersonal.data.repository.MediaStoreItemType.VIDEO }
          .sortedForDevice(uiState.sortOrder, uiState.sortAscending)
      } else {
        emptyList()
      }
    }
  val libraryHits = if (flat) uiState.filteredItems else emptyList()
  val bottomSpace = 88.dp // keeps the last row clear of the floating Resume Last button

  if (flat) {
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomSpace),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = modifier.fillMaxSize(),
    ) {
      item(contentType = "header") { header() }
      if (deviceHits.isEmpty() && libraryHits.isEmpty()) {
        item(contentType = "empty") {
          LibraryEmptyState(
            hasAnyMedia = true,
            onRefreshMediaStore = onRefreshMediaStore,
            onBrowseMedia = onPickVideos,
            onLoadSampleStreams = onLoadSampleStreams,
          )
        }
      }
      items(deviceHits, key = { "hit_dev_${it.type.name}_${it.id}" }, contentType = { "row" }) { file ->
        val entry = remember(file) { file.toMediaEntryEntity() }
        VideoListRow(
          entry = entry,
          onPlay = { onPlayDeviceMediaFile(file) },
          onMore = { onMore(SheetTarget.Device(file)) },
          showSize = settings.fieldShowSize,
          showThumbnail = settings.fieldShowThumbnails,
          showDate = settings.fieldShowDate,
          showFormat = settings.fieldShowFormat,
          showResolution = settings.fieldShowResolution,
          showNewTag = settings.fieldShowNewTag,
          showLength = settings.showLengthOnThumbnail,
        )
      }
      items(libraryHits, key = { "hit_lib_${it.id}" }, contentType = { "row" }) { entry ->
        VideoListRow(
          entry = entry,
          onPlay = { onPlayMedia(entry) },
          onMore = { onMore(SheetTarget.Library(entry)) },
          showSize = settings.fieldShowSize,
          showThumbnail = settings.fieldShowThumbnails,
          showDate = settings.fieldShowDate,
          showFormat = settings.fieldShowFormat,
          showResolution = settings.fieldShowResolution,
          showNewTag = settings.fieldShowNewTag,
          showLength = settings.showLengthOnThumbnail,
        )
      }
    }
    return
  }

  val emptyContent: @Composable () -> Unit = {
    when {
      mediaStoreState.isLoading && folderRows.isEmpty() ->
        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = ElectricCyan)
        }
      folderRows.isEmpty() && mediaStoreState.errorMessage != null ->
        MediaStoreEmptyCard(
          errorMessage = mediaStoreState.errorMessage,
          onRefresh = onRefreshMediaStore,
          onPickVideos = onPickVideos,
          onOpenFolder = onOpenFolder,
        )
      folderRows.isEmpty() ->
        LibraryEmptyState(
          hasAnyMedia = false,
          onRefreshMediaStore = onRefreshMediaStore,
          onBrowseMedia = onPickVideos,
          onLoadSampleStreams = onLoadSampleStreams,
        )
      else -> Unit
    }
  }

  if (uiState.isGridMode) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(if (isExpandedWidth) 3 else 2),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomSpace),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = modifier.fillMaxSize(),
    ) {
      item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
      if (folderRows.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "empty") { emptyContent() }
      }
      items(folderRows, key = { it.key }, contentType = { "folder_tile" }) { FolderGridTile(it) }
    }
  } else {
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomSpace),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = modifier.fillMaxSize(),
    ) {
      item(contentType = "header") { header() }
      if (folderRows.isEmpty()) {
        item(contentType = "empty") { emptyContent() }
      }
      items(folderRows, key = { it.key }, contentType = { "folder_row" }) { FolderListRow(it) }
    }
  }
}

private fun folderRowOf(
  key: String,
  summary: FolderSummary,
  subtitle: String,
  onClick: () -> Unit,
  thumb: MediaEntryEntity? = null,
): FolderRowUi {
  val countLabel = "${summary.fileCount} file${if (summary.fileCount == 1) "" else "s"}"
  return FolderRowUi(
    key = key,
    name = summary.name,
    subtitle = subtitle,
    countLabel = countLabel,
    sizeLabel = formatFileSize(summary.totalSizeBytes),
    tint = folderTintFor(summary.name),
    onClick = onClick,
    thumb = thumb,
  )
}

private fun freeInternalStorageLabel(): String =
  runCatching {
      val bytes = StatFs(Environment.getDataDirectory().path).availableBytes
      String.format(Locale.US, "%.1f GB Free", bytes / (1024.0 * 1024.0 * 1024.0))
    }
    .getOrDefault("")

@Composable
private fun FoldersHeader(
  query: String,
  isGridMode: Boolean,
  showGridToggle: Boolean,
  focusRequester: FocusRequester,
  folderCount: Int,
  freeStorage: String,
  searching: Boolean,
  isImporting: Boolean,
  onSearchQueryChanged: (String) -> Unit,
  onToggleGridMode: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenTransfer: () -> Unit,
  onPickVideos: () -> Unit,
  onOpenFolder: () -> Unit,
  onOpenStreamDialog: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = if (searching) "SEARCH RESULTS" else "INTERNAL STORAGE ($folderCount FOLDERS)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
      )
      if (!searching && freeStorage.isNotEmpty()) {
        Text(
          text = freeStorage,
          style = MaterialTheme.typography.labelMedium,
          color = ElectricCyan,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun HeaderIconButton(
  icon: ImageVector,
  description: String,
  tint: Color,
  testTag: String? = null,
  onClick: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = CircleShape,
    modifier =
      Modifier.size(38.dp)
        .clip(CircleShape)
        .clickable(onClick = onClick)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(19.dp))
    }
  }
}

@Composable
private fun ActionChip(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
      Text(label, style = MaterialTheme.typography.titleSmall)
    }
  }
}

// ---------------------------------------------------------------------------------------------
// Level 2: folder contents
// ---------------------------------------------------------------------------------------------

@Composable
private fun FolderContents(
  uiState: LibraryUiState,
  mediaStoreState: MediaStoreUiState,
  title: String,
  isExpandedWidth: Boolean,
  onBack: () -> Unit,
  onOpenOptions: () -> Unit,
  onPlayMedia: (MediaEntryEntity) -> Unit,
  onPlayDeviceMediaFile: (DeviceMediaFile) -> Unit,
  onToggleFavorite: (MediaEntryEntity) -> Unit,
  onMore: (SheetTarget) -> Unit,
  onRefreshMediaStore: () -> Unit,
  onPickVideos: () -> Unit,
  onOpenFolder: () -> Unit,
  onBulkAction: (MediaMenuAction, List<MediaTarget>) -> Unit,
) {
  val isDevice = mediaStoreState.selectedFolder != null
  val sort = uiState.sortOrder
  val settings = uiState.settings
  val showHidden = settings.showHiddenFiles

  val deviceFiles =
    remember(mediaStoreState.selectedFolderFiles, sort, uiState.sortAscending, showHidden) {
      mediaStoreState.selectedFolderFiles
        .filter { showHidden || !it.displayName.startsWith(".") }
        .sortedForDevice(sort, uiState.sortAscending)
    }
  val libraryItems =
    remember(uiState.filteredItems, showHidden) {
      uiState.filteredItems.filter { showHidden || !it.title.startsWith(".") }
    }

  val count = if (isDevice) deviceFiles.size else libraryItems.size
  val totalBytes =
    if (isDevice) deviceFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    else libraryItems.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
  val allVideos =
    if (isDevice) deviceFiles.all { it.type == com.example.encodalplayerpersonal.data.repository.MediaStoreItemType.VIDEO }
    else libraryItems.all { !it.isAudioOnly && !it.isImage }
  val noun = if (allVideos) (if (count == 1) "Video" else "Videos") else (if (count == 1) "Item" else "Items")
  val subtitle =
    listOf("$count $noun", formatFileSize(totalBytes)).filter { it.isNotEmpty() }.joinToString(" • ")

  // Multi-select: long-press any item to start; keys are stable per item.
  var selectedKeys by remember(title, isDevice) { mutableStateOf(setOf<String>()) }
  val selecting = selectedKeys.isNotEmpty()
  fun devKey(f: DeviceMediaFile) = "d${f.type.name}_${f.id}"
  fun libKey(e: MediaEntryEntity) = "l${e.id}"
  fun toggleKey(k: String) {
    selectedKeys = if (k in selectedKeys) selectedKeys - k else selectedKeys + k
  }
  val allKeys = if (isDevice) deviceFiles.map { devKey(it) } else libraryItems.map { libKey(it) }
  val selectedTargets: List<MediaTarget> =
    if (isDevice) deviceFiles.filter { devKey(it) in selectedKeys }.map { mediaTargetOf(it) }
    else libraryItems.filter { libKey(it) in selectedKeys }.map { mediaTargetOf(it) }
  androidx.activity.compose.BackHandler(enabled = selecting) { selectedKeys = emptySet() }

  Column(modifier = Modifier.fillMaxSize()) {
    if (selecting) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = { selectedKeys = emptySet() }) {
          Icon(Icons.Default.Close, contentDescription = "Cancel selection")
        }
        Text(
          text = "${selectedKeys.size} selected",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        TextButton(
          onClick = {
            selectedKeys = if (selectedKeys.size == allKeys.size) emptySet() else allKeys.toSet()
          }
        ) {
          Text(if (selectedKeys.size == allKeys.size) "Deselect all" else "Select all")
        }
      }
    } else {
      FolderTopBar(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        onOpenOptions = onOpenOptions,
      )
    }

    val bottomPadding = 24.dp
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
    when {
      count == 0 -> {
        LazyColumn(
          contentPadding = PaddingValues(16.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          item {
            if (isDevice) {
              MediaStoreEmptyCard(
                errorMessage = mediaStoreState.errorMessage,
                onRefresh = onRefreshMediaStore,
                onPickVideos = onPickVideos,
                onOpenFolder = onOpenFolder,
              )
            } else {
              LibraryEmptyState(
                hasAnyMedia = uiState.allItems.isNotEmpty(),
                onRefreshMediaStore = onRefreshMediaStore,
                onBrowseMedia = onPickVideos,
                onLoadSampleStreams = {},
              )
            }
          }
        }
      }
      uiState.isGridMode -> {
        LazyVerticalGrid(
          columns = GridCells.Fixed(if (isExpandedWidth) 3 else 2),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          if (isDevice) {
            items(deviceFiles, key = { "grid_dev_${it.type.name}_${it.id}" }, contentType = { "media_grid" }) { file ->
              val entry = remember(file) { file.toMediaEntryEntity() }
              MediaGridCard(
                entry = entry,
                onPlay = { if (selecting) toggleKey(devKey(file)) else onPlayDeviceMediaFile(file) },
                onToggleFavorite = { onMore(SheetTarget.Device(file)) },
                onMore = { onMore(SheetTarget.Device(file)) },
                selectionMode = selecting,
                selected = devKey(file) in selectedKeys,
                onLongPress = { toggleKey(devKey(file)) },
              )
            }
          } else {
            items(libraryItems, key = { "grid_lib_${it.id}" }, contentType = { "media_grid" }) { entry ->
              MediaGridCard(
                entry = entry,
                onPlay = { if (selecting) toggleKey(libKey(entry)) else onPlayMedia(entry) },
                onToggleFavorite = { onToggleFavorite(entry) },
                onMore = { onMore(SheetTarget.Library(entry)) },
                selectionMode = selecting,
                selected = libKey(entry) in selectedKeys,
                onLongPress = { toggleKey(libKey(entry)) },
              )
            }
          }
        }
      }
      else -> {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          if (isDevice) {
            items(deviceFiles, key = { "row_dev_${it.type.name}_${it.id}" }, contentType = { "media_row" }) { file ->
              val entry = remember(file) { file.toMediaEntryEntity() }
              VideoListRow(
                entry = entry,
                onPlay = { if (selecting) toggleKey(devKey(file)) else onPlayDeviceMediaFile(file) },
                onMore = { onMore(SheetTarget.Device(file)) },
                selectionMode = selecting,
                selected = devKey(file) in selectedKeys,
                onLongPress = { toggleKey(devKey(file)) },
                showSize = settings.fieldShowSize,
                showThumbnail = settings.fieldShowThumbnails,
                showDate = settings.fieldShowDate,
                showFormat = settings.fieldShowFormat,
                showResolution = settings.fieldShowResolution,
                showNewTag = settings.fieldShowNewTag,
                showLength = settings.showLengthOnThumbnail,
              )
            }
          } else {
            items(libraryItems, key = { "row_lib_${it.id}" }, contentType = { "media_row" }) { entry ->
              VideoListRow(
                entry = entry,
                onPlay = { if (selecting) toggleKey(libKey(entry)) else onPlayMedia(entry) },
                onMore = { onMore(SheetTarget.Library(entry)) },
                selectionMode = selecting,
                selected = libKey(entry) in selectedKeys,
                onLongPress = { toggleKey(libKey(entry)) },
                showSize = settings.fieldShowSize,
                showThumbnail = settings.fieldShowThumbnails,
                showDate = settings.fieldShowDate,
                showFormat = settings.fieldShowFormat,
                showResolution = settings.fieldShowResolution,
                showNewTag = settings.fieldShowNewTag,
                showLength = settings.showLengthOnThumbnail,
              )
            }
          }
        }
      }
    }
    }
    if (selecting) {
      Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          BulkButton(Icons.Default.Share, "Share") {
            onBulkAction(MediaMenuAction.SHARE, selectedTargets)
            selectedKeys = emptySet()
          }
          BulkButton(Icons.AutoMirrored.Filled.Send, "Send") {
            onBulkAction(MediaMenuAction.SEND_TRANSFER, selectedTargets)
            selectedKeys = emptySet()
          }
          if (!isDevice) {
            BulkButton(Icons.Default.Favorite, "Favorite") {
              libraryItems.filter { libKey(it) in selectedKeys && !it.isFavorite }.forEach(onToggleFavorite)
              selectedKeys = emptySet()
            }
          }
          BulkButton(Icons.Default.Delete, "Delete") {
            onBulkAction(MediaMenuAction.DELETE, selectedTargets)
            selectedKeys = emptySet()
          }
        }
      }
    }
  }
}

@Composable
private fun BulkButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
  ) {
    Icon(icon, contentDescription = label)
    Text(label, style = MaterialTheme.typography.labelSmall)
  }
}

@Composable
private fun FolderTopBar(
  title: String,
  subtitle: String,
  onBack: () -> Unit,
  onOpenOptions: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(onClick = onBack, modifier = Modifier.testTag("folder_back_breadcrumb")) {
      Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to all folders")
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    IconButton(onClick = onOpenOptions, modifier = Modifier.testTag("sort_menu_btn")) {
      Icon(Icons.Outlined.FolderCopy, contentDescription = "View options")
    }
  }
}

@Composable
private fun LibraryEmptyState(
  hasAnyMedia: Boolean,
  onRefreshMediaStore: () -> Unit,
  onBrowseMedia: () -> Unit,
  onLoadSampleStreams: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    shape = RoundedCornerShape(20.dp),
    modifier =
      Modifier.fillMaxWidth()
        .padding(top = 8.dp)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(64.dp)
            .clip(CircleShape)
            .background(CobaltBlue.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.VideoLibrary,
          contentDescription = null,
          tint = ElectricCyan,
          modifier = Modifier.size(32.dp),
        )
      }
      Text(
        text =
          if (hasAnyMedia) "No matching media"
          else stringResource(R.string.empty_library_title),
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text =
          if (hasAnyMedia) "Try clearing your search or switching folder/category filters."
          else "No MediaStore items are currently visible. Refresh device media, add media from your gallery, or try sample streams.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!hasAnyMedia) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = onBrowseMedia,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
            modifier = Modifier.testTag("empty_browse_media_btn"),
          ) {
            Text("Add Media", fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = onRefreshMediaStore,
            modifier = Modifier.testTag("empty_refresh_mediastore_btn"),
          ) {
            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Refresh")
          }
        }
        OutlinedButton(
          onClick = onLoadSampleStreams,
          modifier = Modifier.testTag("load_sample_streams_btn"),
        ) {
          Icon(Icons.Default.Public, null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_load_samples))
        }
      }
    }
  }
}

@Composable
private fun MediaStoreEmptyCard(
  errorMessage: String?,
  onRefresh: () -> Unit,
  onPickVideos: () -> Unit,
  onOpenFolder: () -> Unit,
) {
  Card(
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    shape = RoundedCornerShape(20.dp),
    modifier =
      Modifier.fillMaxWidth()
        .padding(top = 8.dp)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(58.dp)
            .clip(CircleShape)
            .background(CobaltBlue.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.PermMedia,
          contentDescription = null,
          tint = ElectricCyan,
          modifier = Modifier.size(28.dp),
        )
      }
      Text(
        text = errorMessage ?: "No MediaStore folders visible",
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text =
          "Android scoped storage limits automatic MediaStore indexing to app-visible media. Use Refresh or the + menu to add media or link a folder.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onRefresh, modifier = Modifier.testTag("mediastore_retry_btn")) {
          Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Refresh")
        }
        Button(
          onClick = onPickVideos,
          colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
        ) {
          Text("Add Media", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = onOpenFolder) {
          Text("Link Folder")
        }
      }
    }
  }
}


