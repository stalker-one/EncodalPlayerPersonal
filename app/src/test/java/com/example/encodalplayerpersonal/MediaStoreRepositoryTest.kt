package com.example.encodalplayerpersonal

import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFolder
import com.example.encodalplayerpersonal.data.repository.MediaStoreItemType
import com.example.encodalplayerpersonal.data.repository.MediaStoreRepository
import com.example.encodalplayerpersonal.ui.components.PlayerGestureMath
import com.example.encodalplayerpersonal.ui.components.PlayerGestureMode
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreFilter
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreLoadState
import com.example.encodalplayerpersonal.ui.viewmodel.MediaStoreViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MediaStoreRepositoryTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `categorizeIntoFolders groups videos, images, and audio into sorted folders`() {
    val files =
      listOf(
        DeviceMediaFile(
          id = 1L,
          contentUri = "content://media/external/video/media/1",
          title = "Clip One",
          displayName = "clip_one.mp4",
          mimeType = "video/mp4",
          durationMs = 12_000L,
          sizeBytes = 2_000_000L,
          width = 1920,
          height = 1080,
          dateAddedSeconds = 200L,
          bucketId = "bucket_movies",
          folderName = "Movies",
          relativePath = "Movies/",
          type = MediaStoreItemType.VIDEO,
        ),
        DeviceMediaFile(
          id = 2L,
          contentUri = "content://media/external/audio/media/2",
          title = "Track One",
          displayName = "track_one.mp3",
          mimeType = "audio/mpeg",
          durationMs = 180_000L,
          sizeBytes = 3_500_000L,
          width = 0,
          height = 0,
          dateAddedSeconds = 150L,
          bucketId = "bucket_movies",
          folderName = "Movies",
          relativePath = "Movies/",
          type = MediaStoreItemType.AUDIO,
        ),
        DeviceMediaFile(
          id = 4L,
          contentUri = "content://media/external/images/media/4",
          title = "Poster",
          displayName = "poster.jpg",
          mimeType = "image/jpeg",
          durationMs = 0L,
          sizeBytes = 500_000L,
          width = 1080,
          height = 1920,
          dateAddedSeconds = 250L,
          bucketId = "bucket_movies",
          folderName = "Movies",
          relativePath = "Movies/",
          type = MediaStoreItemType.IMAGE,
        ),
        DeviceMediaFile(
          id = 3L,
          contentUri = "content://media/external/audio/media/3",
          title = "Podcast",
          displayName = "podcast.mp3",
          mimeType = "audio/mpeg",
          durationMs = 600_000L,
          sizeBytes = 5_000_000L,
          width = 0,
          height = 0,
          dateAddedSeconds = 300L,
          bucketId = "bucket_downloads",
          folderName = "Download",
          relativePath = "Download/",
          type = MediaStoreItemType.AUDIO,
        ),
      )

    val folders = MediaStoreRepository.categorizeIntoFolders(files)
    assertEquals(2, folders.size)
    assertEquals("Movies", folders[0].folderName)
    assertEquals(1, folders[0].videoCount)
    assertEquals(1, folders[0].audioCount)
    assertEquals(1, folders[0].imageCount)
    assertEquals(3, folders[0].totalCount)
    assertEquals(6_000_000L, folders[0].totalSizeBytes)
    assertEquals("Download", folders[1].folderName)
    assertEquals(0, folders[1].videoCount)
    assertEquals(1, folders[1].audioCount)
  }

  @Test
  fun `resolveFolderName extracts from bucket display name, relative path, or legacy path`() {
    assertEquals(
      "Camera",
      MediaStoreRepository.resolveFolderName("Camera", "DCIM/Camera/", "", "Movies"),
    )
    assertEquals(
      "WhatsApp Video",
      MediaStoreRepository.resolveFolderName("", "Movies/WhatsApp Video/", "", "Movies"),
    )
    assertEquals(
      "Downloads",
      MediaStoreRepository.resolveFolderName("", "", "/storage/emulated/0/Downloads/a.mp4", "Movies"),
    )
  }

  @Test
  fun `MediaStoreViewModel exposes categorized folders, supports filtering and folder selection`() =
    runTest(testDispatcher) {
      val sampleFiles =
        listOf(
          DeviceMediaFile(
            id = 10L,
            contentUri = "content://media/external/video/media/10",
            title = "Sunset",
            displayName = "sunset.mp4",
            mimeType = "video/mp4",
            durationMs = 45_000L,
            sizeBytes = 10_000_000L,
            width = 1920,
            height = 1080,
            dateAddedSeconds = 1000L,
            bucketId = "b_cam",
            folderName = "Camera",
            relativePath = "DCIM/Camera/",
            type = MediaStoreItemType.VIDEO,
          ),
          DeviceMediaFile(
            id = 11L,
            contentUri = "content://media/external/images/media/11",
            title = "Beach Photo",
            displayName = "beach.jpg",
            mimeType = "image/jpeg",
            durationMs = 0L,
            sizeBytes = 2_000_000L,
            width = 1280,
            height = 720,
            dateAddedSeconds = 900L,
            bucketId = "b_cam",
            folderName = "Camera",
            relativePath = "DCIM/Camera/",
            type = MediaStoreItemType.IMAGE,
          ),
          DeviceMediaFile(
            id = 20L,
            contentUri = "content://media/external/audio/media/20",
            title = "Song",
            displayName = "song.mp3",
            mimeType = "audio/mpeg",
            durationMs = 210_000L,
            sizeBytes = 4_500_000L,
            width = 0,
            height = 0,
            dateAddedSeconds = 800L,
            bucketId = "b_music",
            folderName = "Music",
            relativePath = "Music/",
            type = MediaStoreItemType.AUDIO,
          ),
        )
      val categorized = MediaStoreRepository.categorizeIntoFolders(sampleFiles)
      val fakeRepo =
        object : MediaStoreRepository(null, testDispatcher) {
          private val flow = MutableStateFlow(categorized)

          override suspend fun queryCategorizedMediaFolders(): List<DeviceMediaFolder> = categorized

          override fun observeCategorizedMediaFolders(): Flow<List<DeviceMediaFolder>> = flow
        }

      val viewModel = MediaStoreViewModel(fakeRepo, testDispatcher)
      advanceUntilIdle()

      val state = viewModel.uiState.value
      assertTrue(state.loadState is MediaStoreLoadState.Success)
      assertEquals(2, state.folders.size)
      assertEquals(1, state.totalVideoCount)
      assertEquals(1, state.totalImageCount)
      assertEquals(1, state.totalAudioCount)

      viewModel.setFilter(MediaStoreFilter.AUDIO)
      advanceUntilIdle()
      val audioFiltered = viewModel.uiState.value
      assertEquals(1, audioFiltered.folders.size)
      assertEquals("Music", audioFiltered.folders.first().folderName)

      viewModel.setFilter(MediaStoreFilter.IMAGE)
      advanceUntilIdle()
      val imageFiltered = viewModel.uiState.value
      assertEquals(1, imageFiltered.folders.size)
      assertEquals("Camera", imageFiltered.folders.first().folderName)

      viewModel.setFilter(MediaStoreFilter.ALL)
      viewModel.selectFolder("b_cam")
      advanceUntilIdle()
      val selectedState = viewModel.uiState.value
      assertEquals("Camera", selectedState.selectedFolder?.folderName)
      assertEquals(2, selectedState.selectedFolderFiles.size)

      viewModel.setSearchQuery("Sunset")
      advanceUntilIdle()
      val searched = viewModel.uiState.value
      assertEquals(1, searched.selectedFolderFiles.size)
      assertEquals("Sunset", searched.selectedFolderFiles.first().title)
    }

  @Test
  fun `PlayerGestureMath classifies left brightness and right volume and clamps updates`() {
    val containerW = 1000f
    val containerH = 1000f

    // Below touch slop -> NONE
    assertEquals(
      PlayerGestureMode.NONE,
      PlayerGestureMath.classifyDragGesture(2f, 4f, 200f, containerW, true, true, true),
    )
    // Left half vertical drag -> BRIGHTNESS
    assertEquals(
      PlayerGestureMode.BRIGHTNESS,
      PlayerGestureMath.classifyDragGesture(2f, -30f, 250f, containerW, true, true, true),
    )
    // Right half vertical drag -> VOLUME
    assertEquals(
      PlayerGestureMode.VOLUME,
      PlayerGestureMath.classifyDragGesture(2f, -30f, 750f, containerW, true, true, true),
    )
    // Horizontal drag -> SEEK
    assertEquals(
      PlayerGestureMode.SEEK,
      PlayerGestureMath.classifyDragGesture(40f, 5f, 500f, containerW, true, true, true),
    )

    // Brightness increases on upward drag (negative deltaY) and clamps to [0.02f, 1.0f]
    val brighter = PlayerGestureMath.computeUpdatedBrightness(0.5f, -325f, containerH)
    assertEquals(1.0f, brighter, 0.001f)
    val dimmer = PlayerGestureMath.computeUpdatedBrightness(0.1f, 325f, containerH)
    assertEquals(0.02f, dimmer, 0.001f)

    // Volume adjusts smoothly from initial ratio and rounds to nearest step
    val (nextRatio, step) = PlayerGestureMath.computeUpdatedVolume(0.5f, -130f, containerH, maxVolume = 15)
    assertEquals(0.7f, nextRatio, 0.01f)
    assertEquals(11, step)
  }
}
