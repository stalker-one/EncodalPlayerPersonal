package com.example.encodalplayerpersonal.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.encodalplayerpersonal.data.local.AspectMode
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.local.PlayerPreferences
import com.example.encodalplayerpersonal.data.local.PlayerSettings
import com.example.encodalplayerpersonal.data.local.PlaylistWithItems
import com.example.encodalplayerpersonal.data.repository.MediaRepository
import com.example.encodalplayerpersonal.util.GitHubUpdateChecker
import com.example.encodalplayerpersonal.util.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
  ALL("All"),
  VIDEOS("Videos"),
  IMAGES("Images"),
  AUDIO("Audio"),
  STREAMS("Streams"),
  FAVORITES("Favorites"),
}

enum class LibrarySort(val label: String) {
  RECENT("Date"),
  NAME("Title"),
  DURATION("Length"),
  SIZE("Size"),
  PLAYED_TIME("Played time"),
  STATUS("Status"),
  RESOLUTION("Resolution"),
  PATH("Path"),
  FRAME_RATE("Frame rate"),
  TYPE("Type"),
}

data class FolderSummary(
  val name: String,
  val fileCount: Int,
  val videoCount: Int,
  val imageCount: Int,
  val audioCount: Int,
  val totalSizeBytes: Long,
)

data class LibraryUiState(
  val allItems: List<MediaEntryEntity> = emptyList(),
  val filteredItems: List<MediaEntryEntity> = emptyList(),
  val folders: List<String> = emptyList(),
  val folderGroups: List<FolderSummary> = emptyList(),
  val selectedFolder: String? = null,
  val selectedFilter: LibraryFilter = LibraryFilter.ALL,
  val sortOrder: LibrarySort = LibrarySort.RECENT,
  val sortAscending: Boolean = false,
  val searchQuery: String = "",
  val isGridMode: Boolean = false,
  val isFoldersView: Boolean = true,
  val isImporting: Boolean = false,
  val lastPlayed: MediaEntryEntity? = null,
  val recentlyPlayed: List<MediaEntryEntity> = emptyList(),
  val streams: List<MediaEntryEntity> = emptyList(),
  val playlists: List<PlaylistWithItems> = emptyList(),
  val settings: PlayerSettings = PlayerSettings.Default,
  val message: String? = null,
)

class LibraryViewModel(
  private val repository: MediaRepository,
  private val preferences: PlayerPreferences,
) : ViewModel() {

  // Restore the view choices saved last time (read once, synchronously, so there is no flash of
  // the defaults before the saved layout appears).
  private val saved: PlayerSettings =
    runCatching { kotlinx.coroutines.runBlocking { preferences.settingsFlow.first() } }
      .getOrDefault(PlayerSettings.Default)
  private val savedSort = LibrarySort.entries.firstOrNull { it.name == saved.uiSort } ?: LibrarySort.RECENT

  private val selectedFolder = MutableStateFlow<String?>(null)
  private val selectedFilter =
    MutableStateFlow(LibraryFilter.entries.firstOrNull { it.name == saved.uiFilter } ?: LibraryFilter.ALL)
  private val sortOrder = MutableStateFlow(savedSort)
  private val sortAscending = MutableStateFlow(saved.uiSortAscending ?: savedSort.defaultAscending())
  private val searchQuery = MutableStateFlow("")
  private val isGridMode = MutableStateFlow(saved.uiGridMode)
  private val isFoldersView = MutableStateFlow(saved.uiFoldersView)
  private val isImporting = MutableStateFlow(false)
  private val message = MutableStateFlow<String?>(null)
  private val _updateState = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
  val updateState: StateFlow<UpdateCheckResult> = _updateState.asStateFlow()

  init {
    viewModelScope.launch {
      // Let startup logo animation and initial Room UI render cleanly before scanning linked folders
      delay(400L)
      val savedFolders = preferences.settingsFlow.first().linkedFolderUris
      if (savedFolders.isNotEmpty()) {
        repository.rescanLinkedFolders(savedFolders)
      }
    }
  }

  private data class FilterCore(
    val folder: String?,
    val filter: LibraryFilter,
    val sort: LibrarySort,
    val ascending: Boolean,
    val query: String,
  )

  private data class ProcessedLibrary(
    val allItems: List<MediaEntryEntity>,
    val filteredItems: List<MediaEntryEntity>,
    val folders: List<String>,
    val folderGroups: List<FolderSummary>,
    val core: FilterCore,
  )

  private data class LibraryCollections(
    val lastPlayed: MediaEntryEntity?,
    val recentlyPlayed: List<MediaEntryEntity>,
    val streams: List<MediaEntryEntity>,
    val playlists: List<PlaylistWithItems>,
  )

  private data class UiFlags(
    val grid: Boolean,
    val foldersView: Boolean,
    val importing: Boolean,
    val message: String?,
  )

  private val filterCore =
    combine(selectedFolder, selectedFilter, sortOrder, sortAscending, searchQuery) {
      folder,
      filter,
      sort,
      ascending,
      query ->
      FilterCore(folder, filter, sort, ascending, query)
    }

  private val processedLibrary =
    combine(repository.allMedia, filterCore) { allItems, core ->
      val folderGroups =
        allItems
          .groupBy { it.folderName }
          .entries
          .sortedBy { it.key.lowercase() }
          .map { (name, items) ->
            FolderSummary(
              name = name,
              fileCount = items.size,
              videoCount = items.count { !it.isAudioOnly && !it.isImage && !it.isStream },
              imageCount = items.count { it.isImage },
              audioCount = items.count { it.isAudioOnly },
              totalSizeBytes = items.sumOf { it.fileSizeBytes.coerceAtLeast(0L) },
            )
          }
      val folders = folderGroups.map { it.name }
      val filtered =
        allItems
          .asSequence()
          .filter { item -> core.folder == null || item.folderName == core.folder }
          .filter { item ->
            when (core.filter) {
              LibraryFilter.ALL -> true
              LibraryFilter.VIDEOS -> !item.isAudioOnly && !item.isStream && !item.isImage
              LibraryFilter.IMAGES -> item.isImage
              LibraryFilter.AUDIO -> item.isAudioOnly
              LibraryFilter.STREAMS -> item.isStream
              LibraryFilter.FAVORITES -> item.isFavorite
            }
          }
          .filter { item ->
            core.query.isBlank() ||
              item.title.contains(core.query, ignoreCase = true) ||
              item.folderName.contains(core.query, ignoreCase = true) ||
              item.formatBadge.contains(core.query, ignoreCase = true)
          }
          .toList()
          .sortedForLibrary(core.sort, core.ascending)
      ProcessedLibrary(allItems, filtered, folders, folderGroups, core)
    }.flowOn(Dispatchers.Default)

  private val libraryCollections =
    combine(
      repository.lastPlayed,
      repository.recentlyPlayed,
      repository.streams,
      repository.playlistsWithItems,
    ) { lastPlayed, recentlyPlayed, streams, playlists ->
      LibraryCollections(lastPlayed, recentlyPlayed, streams, playlists)
    }

  private val uiFlags =
    combine(isGridMode, isFoldersView, isImporting, message) { grid, foldersView, importing, msg ->
      UiFlags(grid, foldersView, importing, msg)
    }

  val uiState: StateFlow<LibraryUiState> =
    combine(
      processedLibrary,
      libraryCollections,
      preferences.settingsFlow,
      uiFlags,
    ) { processed, collections, settings, flags ->
      LibraryUiState(
        allItems = processed.allItems,
        filteredItems = processed.filteredItems,
        folders = processed.folders,
        folderGroups = processed.folderGroups,
        selectedFolder = processed.core.folder,
        selectedFilter = processed.core.filter,
        sortOrder = processed.core.sort,
        sortAscending = processed.core.ascending,
        searchQuery = processed.core.query,
        isGridMode = flags.grid,
        isFoldersView = flags.foldersView,
        isImporting = flags.importing,
        lastPlayed = collections.lastPlayed,
        recentlyPlayed = collections.recentlyPlayed,
        streams = collections.streams,
        playlists = collections.playlists,
        settings = settings,
        message = flags.message,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = LibraryUiState(),
    )

  fun setFolder(folder: String?) {
    selectedFolder.value = folder
  }

  fun setFilter(filter: LibraryFilter) {
    selectedFilter.value = filter
    viewModelScope.launch { preferences.setUiFilter(filter.name) }
  }

  fun setSortOrder(sort: LibrarySort) {
    sortOrder.value = sort
    sortAscending.value = sort.defaultAscending()
    viewModelScope.launch { preferences.setUiSort(sort.name, sort.defaultAscending()) }
  }

  fun setSortAscending(ascending: Boolean) {
    sortAscending.value = ascending
    viewModelScope.launch { preferences.setUiAscending(ascending) }
  }

  fun setThemeChoice(mode: com.example.encodalplayerpersonal.data.local.ThemeMode, accent: Long) {
    viewModelScope.launch { preferences.setThemeChoice(mode, accent) }
  }

  fun setUiScale(scale: Float) {
    viewModelScope.launch { preferences.setUiScale(scale) }
  }

  fun setTextStyle(scale: Float, family: String) {
    viewModelScope.launch { preferences.setTextStyle(scale, family) }
  }

  fun setListViewMode(mode: com.example.encodalplayerpersonal.data.local.ListViewMode) {
    viewModelScope.launch { preferences.setListViewMode(mode) }
  }

  fun setShowLengthOnThumbnail(enabled: Boolean) {
    viewModelScope.launch { preferences.setShowLengthOnThumbnail(enabled) }
  }

  fun setShowHiddenFiles(enabled: Boolean) {
    viewModelScope.launch { preferences.setShowHiddenFiles(enabled) }
  }

  fun setRecognizeNoMedia(enabled: Boolean) {
    viewModelScope.launch { preferences.setRecognizeNoMedia(enabled) }
  }

  fun setFieldVisibility(size: Boolean, resolution: Boolean, newTag: Boolean) {
    viewModelScope.launch { preferences.setFieldVisibility(size, resolution, newTag) }
  }

  fun setFieldExtras(thumbnails: Boolean, date: Boolean, format: Boolean) {
    viewModelScope.launch { preferences.setFieldExtras(thumbnails, date, format) }
  }

  fun setTelemetryOverlay(enabled: Boolean) {
    viewModelScope.launch { preferences.setTelemetryOverlay(enabled) }
  }

  fun setAppLanguage(tag: String) {
    viewModelScope.launch { preferences.setAppLanguage(tag) }
  }

  fun setSubtitleStyle(backdropAlpha: Float, textColor: Long) {
    viewModelScope.launch { preferences.setSubtitleStyle(backdropAlpha, textColor) }
  }

  fun setPrivatePin(pinHash: String) {
    viewModelScope.launch { preferences.setPrivatePin(pinHash) }
  }

  fun setAutoPip(enabled: Boolean) {
    viewModelScope.launch { preferences.setAutoPip(enabled) }
  }

  fun setSkipSilence(enabled: Boolean) {
    viewModelScope.launch { preferences.setSkipSilence(enabled) }
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun toggleGridMode() {
    val next = !isGridMode.value
    isGridMode.value = next
    viewModelScope.launch { preferences.setUiGridMode(next) }
  }

  fun toggleFoldersView() {
    val next = !isFoldersView.value
    isFoldersView.value = next
    viewModelScope.launch { preferences.setUiFoldersView(next) }
    if (!next) selectedFolder.value = null
  }

  fun markOnboardingShown() {
    viewModelScope.launch { preferences.setOnboardingShown(true) }
  }

  fun clearMessage() {
    message.value = null
  }

  fun importPickedUris(uris: List<Uri>, folderName: String = "Device Media") {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      isImporting.value = true
      val imported = repository.importPickedUris(uris, folderName)
      isImporting.value = false
      message.value =
        if (imported.isNotEmpty()) {
          "Added ${imported.size} media item(s) to library"
        } else {
          "No readable media found in selection"
        }
    }
  }

  fun importFolderTree(treeUri: Uri) {
    viewModelScope.launch {
      isImporting.value = true
      preferences.addLinkedFolderUri(treeUri.toString())
      val count = repository.importFolderTree(treeUri)
      isImporting.value = false
      message.value =
        if (count > 0) {
          "Linked folder & added $count media file(s)"
        } else {
          "Folder linked — all supported files already in library"
        }
    }
  }

  fun rescanLinkedFolders() {
    viewModelScope.launch {
      val folders = preferences.settingsFlow.first().linkedFolderUris
      if (folders.isEmpty()) {
        message.value = "Link a device folder first to auto-scan videos"
        return@launch
      }
      isImporting.value = true
      val count = repository.rescanLinkedFolders(folders)
      isImporting.value = false
      message.value =
        if (count > 0) "Found $count new media file(s)"
        else "All linked folders are up to date"
    }
  }

  fun unlinkFolder(uri: String) {
    viewModelScope.launch {
      preferences.removeLinkedFolderUri(uri)
      message.value = "Unlinked folder from auto-scan"
    }
  }

  fun addStream(url: String, customTitle: String?, onAdded: (MediaEntryEntity) -> Unit = {}) {
    if (url.isBlank()) return
    viewModelScope.launch {
      val entry = repository.addStream(url, customTitle)
      message.value = "Saved stream: ${entry.title}"
      onAdded(entry)
    }
  }

  fun loadSampleStreams() {
    viewModelScope.launch {
      repository.loadPublicSampleStreams()
      message.value = "Loaded 3 public sample streams"
    }
  }

  fun toggleFavorite(entry: MediaEntryEntity) {
    viewModelScope.launch { repository.toggleFavorite(entry.id, entry.isFavorite) }
  }

  fun deleteMedia(entry: MediaEntryEntity) {
    viewModelScope.launch {
      repository.deleteMedia(entry.id)
      message.value = "Removed ${entry.title}"
    }
  }

  fun createPlaylist(name: String) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repository.createPlaylist(name)
      message.value = "Created playlist \"$name\""
    }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch { repository.deletePlaylist(playlistId) }
  }

  fun addToPlaylist(playlistId: Long, mediaId: Long) {
    viewModelScope.launch {
      repository.addMediaToPlaylist(playlistId, mediaId)
      message.value = "Added to playlist"
    }
  }

  fun removeFromPlaylist(playlistId: Long, mediaId: Long) {
    viewModelScope.launch { repository.removeMediaFromPlaylist(playlistId, mediaId) }
  }

  // Settings actions
  fun updateDoubleTapSeek(seconds: Int) {
    viewModelScope.launch { preferences.updateDoubleTapSeek(seconds) }
  }

  fun updateDefaultSpeed(speed: Float) {
    viewModelScope.launch { preferences.updateDefaultSpeed(speed) }
  }

  fun updateDefaultAspect(mode: AspectMode) {
    viewModelScope.launch { preferences.updateDefaultAspect(mode) }
  }

  fun setResumePlayback(enabled: Boolean) {
    viewModelScope.launch { preferences.setResumePlayback(enabled) }
  }

  fun setBrightnessGesture(enabled: Boolean) {
    viewModelScope.launch { preferences.setBrightnessGesture(enabled) }
  }

  fun setVolumeGesture(enabled: Boolean) {
    viewModelScope.launch { preferences.setVolumeGesture(enabled) }
  }

  fun setSeekGesture(enabled: Boolean) {
    viewModelScope.launch { preferences.setSeekGesture(enabled) }
  }

  fun setBackgroundPlay(enabled: Boolean) {
    viewModelScope.launch { preferences.setBackgroundPlay(enabled) }
  }

  fun setAutoPlayNext(enabled: Boolean) {
    viewModelScope.launch { preferences.setAutoPlayNext(enabled) }
  }

  fun setSubtitleFontSize(sizeSp: Float) {
    viewModelScope.launch { preferences.setSubtitleFontSize(sizeSp) }
  }

  fun setUseDarkTheme(dark: Boolean) {
    viewModelScope.launch { preferences.setUseDarkTheme(dark) }
  }

  fun setDecoderMode(mode: com.example.encodalplayerpersonal.data.local.DecoderMode) {
    viewModelScope.launch { preferences.setDecoderMode(mode) }
  }

  fun updateGithubRepo(repo: String) {
    viewModelScope.launch { preferences.setGithubRepo(repo) }
  }

  fun checkForUpdates() {
    viewModelScope.launch {
      _updateState.value = UpdateCheckResult.Checking
      val repo = preferences.settingsFlow.first().githubRepo
      _updateState.value = GitHubUpdateChecker.checkLatestRelease(repo)
    }
  }

  class Factory(
    private val repository: MediaRepository,
    private val preferences: PlayerPreferences,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return LibraryViewModel(repository, preferences) as T
    }
  }
}
