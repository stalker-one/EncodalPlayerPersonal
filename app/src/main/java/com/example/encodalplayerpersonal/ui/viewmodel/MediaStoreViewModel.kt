package com.example.encodalplayerpersonal.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFolder
import com.example.encodalplayerpersonal.data.repository.MediaStoreItemType
import com.example.encodalplayerpersonal.data.repository.MediaStoreRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MediaStoreFilter(val label: String) {
  ALL("All"),
  VIDEO("Videos"),
  IMAGE("Images"),
  AUDIO("Audio"),
}

sealed interface MediaStoreLoadState {
  data object Loading : MediaStoreLoadState

  data class Success(val folders: List<DeviceMediaFolder>) : MediaStoreLoadState

  data class Error(val message: String) : MediaStoreLoadState
}

data class MediaStoreUiState(
  val loadState: MediaStoreLoadState = MediaStoreLoadState.Loading,
  val folders: List<DeviceMediaFolder> = emptyList(),
  val selectedFolderBucketId: String? = null,
  val selectedFolder: DeviceMediaFolder? = null,
  val selectedFolderFiles: List<DeviceMediaFile> = emptyList(),
  val filter: MediaStoreFilter = MediaStoreFilter.ALL,
  val searchQuery: String = "",
  val totalVideoCount: Int = 0,
  val totalImageCount: Int = 0,
  val totalAudioCount: Int = 0,
) {
  val isLoading: Boolean
    get() = loadState is MediaStoreLoadState.Loading

  val errorMessage: String?
    get() = (loadState as? MediaStoreLoadState.Error)?.message
}

class MediaStoreViewModel(
  private val repository: MediaStoreRepository,
  computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

  private val loadState = MutableStateFlow<MediaStoreLoadState>(MediaStoreLoadState.Loading)
  private val selectedFolderBucketId = MutableStateFlow<String?>(null)
  private val filter = MutableStateFlow(MediaStoreFilter.ALL)
  private val searchQuery = MutableStateFlow("")

  init {
    observeDeviceMediaStore()
  }

  private fun observeDeviceMediaStore() {
    viewModelScope.launch {
      repository
        .observeCategorizedMediaFolders()
        .catch { err ->
          loadState.value =
            MediaStoreLoadState.Error(err.localizedMessage ?: "Unable to query MediaStore")
        }
        .collect { folders ->
          loadState.value = MediaStoreLoadState.Success(folders)
          val activeBucket = selectedFolderBucketId.value
          if (activeBucket != null && folders.none { it.bucketId == activeBucket }) {
            selectedFolderBucketId.value = null
          }
        }
    }
  }

  val uiState: StateFlow<MediaStoreUiState> =
    combine(loadState, selectedFolderBucketId, filter, searchQuery) {
        currentLoadState,
        bucketId,
        currentFilter,
        query ->
        val rawFolders =
          when (currentLoadState) {
            is MediaStoreLoadState.Success -> currentLoadState.folders
            MediaStoreLoadState.Loading,
            is MediaStoreLoadState.Error -> emptyList()
          }

        val totalVideos = rawFolders.sumOf { it.videoCount }
        val totalImages = rawFolders.sumOf { it.imageCount }
        val totalAudio = rawFolders.sumOf { it.audioCount }

        val visibleFolders =
          rawFolders
            .mapNotNull { folder ->
              val typeMatchingFiles =
                when (currentFilter) {
                  MediaStoreFilter.ALL -> folder.allFiles
                  MediaStoreFilter.VIDEO -> folder.videos
                  MediaStoreFilter.IMAGE -> folder.images
                  MediaStoreFilter.AUDIO -> folder.audioFiles
                }
              if (typeMatchingFiles.isEmpty()) return@mapNotNull null

              val queryMatchingFiles =
                if (query.isBlank()) {
                  typeMatchingFiles
                } else {
                  val folderMatches = folder.folderName.contains(query, ignoreCase = true)
                  if (folderMatches) {
                    typeMatchingFiles
                  } else {
                    typeMatchingFiles.filter { file ->
                      file.title.contains(query, ignoreCase = true) ||
                        file.displayName.contains(query, ignoreCase = true)
                    }
                  }
                }
              if (queryMatchingFiles.isEmpty()) return@mapNotNull null

              folder.copy(
                videos = queryMatchingFiles.filter { it.type == MediaStoreItemType.VIDEO },
                audioFiles = queryMatchingFiles.filter { it.type == MediaStoreItemType.AUDIO },
                images = queryMatchingFiles.filter { it.type == MediaStoreItemType.IMAGE },
                allFiles = queryMatchingFiles,
                totalSizeBytes = queryMatchingFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) },
                totalDurationMs = queryMatchingFiles.sumOf { it.durationMs.coerceAtLeast(0L) },
              )
            }

        val activeFolder = bucketId?.let { id -> visibleFolders.firstOrNull { it.bucketId == id } }
        val folderFiles = activeFolder?.allFiles.orEmpty()

        MediaStoreUiState(
          loadState = currentLoadState,
          folders = visibleFolders,
          selectedFolderBucketId = activeFolder?.bucketId,
          selectedFolder = activeFolder,
          selectedFolderFiles = folderFiles,
          filter = currentFilter,
          searchQuery = query,
          totalVideoCount = totalVideos,
          totalImageCount = totalImages,
          totalAudioCount = totalAudio,
        )
      }
      .flowOn(computeDispatcher)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MediaStoreUiState(),
      )

  fun refresh() {
    viewModelScope.launch {
      loadState.value = MediaStoreLoadState.Loading
      try {
        val folders = repository.queryCategorizedMediaFolders()
        loadState.value = MediaStoreLoadState.Success(folders)
      } catch (e: Exception) {
        loadState.value =
          MediaStoreLoadState.Error(e.localizedMessage ?: "Failed to scan MediaStore")
      }
    }
  }

  fun selectFolder(bucketId: String?) {
    selectedFolderBucketId.value = bucketId
  }

  fun setFilter(newFilter: MediaStoreFilter) {
    filter.value = newFilter
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  class Factory(
    private val repository: MediaStoreRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MediaStoreViewModel(repository) as T
    }
  }
}
