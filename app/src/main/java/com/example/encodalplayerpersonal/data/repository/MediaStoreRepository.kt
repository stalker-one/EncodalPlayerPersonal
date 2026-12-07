package com.example.encodalplayerpersonal.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.ui.viewmodel.FolderSummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MediaStoreItemType {
  VIDEO,
  AUDIO,
  IMAGE,
}

data class DeviceMediaFile(
  val id: Long,
  val contentUri: String,
  val title: String,
  val displayName: String,
  val mimeType: String,
  val durationMs: Long,
  val sizeBytes: Long,
  val width: Int,
  val height: Int,
  val dateAddedSeconds: Long,
  val bucketId: String,
  val folderName: String,
  val relativePath: String,
  val type: MediaStoreItemType,
  val artist: String = "",
  val album: String = "",
) {
  fun toUri(): Uri = Uri.parse(contentUri)

  fun toMediaEntryEntity(): MediaEntryEntity =
    MediaEntryEntity(
      id =
        -((id * 10L) +
          when (type) {
            MediaStoreItemType.VIDEO -> 1L
            MediaStoreItemType.AUDIO -> 2L
            MediaStoreItemType.IMAGE -> 3L
          }),
      uri = contentUri,
      title = title.ifBlank { displayName.substringBeforeLast('.').ifBlank { "Media" } },
      folderName = folderName,
      mimeType = mimeType,
      durationMs = durationMs,
      fileSizeBytes = sizeBytes,
      width = width,
      height = height,
      isStream = false,
      isAudioOnly = type == MediaStoreItemType.AUDIO,
      isImage = type == MediaStoreItemType.IMAGE,
      addedAt = dateAddedSeconds * 1000L,
    )
}

data class DeviceMediaFolder(
  val bucketId: String,
  val folderName: String,
  val relativePath: String,
  val videos: List<DeviceMediaFile>,
  val audioFiles: List<DeviceMediaFile>,
  val images: List<DeviceMediaFile> = emptyList(),
  val allFiles: List<DeviceMediaFile>,
  val totalSizeBytes: Long,
  val totalDurationMs: Long,
) {
  val videoCount: Int
    get() = videos.size

  val audioCount: Int
    get() = audioFiles.size

  val imageCount: Int
    get() = images.size

  val totalCount: Int
    get() = allFiles.size

  fun toFolderSummary(): FolderSummary =
    FolderSummary(
      name = folderName,
      fileCount = totalCount,
      videoCount = videoCount,
      imageCount = imageCount,
      audioCount = audioCount,
      totalSizeBytes = totalSizeBytes,
    )
}

open class MediaStoreRepository(
  private val contentResolver: ContentResolver?,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
  constructor(context: Context) : this(context.contentResolver, Dispatchers.IO)

  open suspend fun queryCategorizedMediaFolders(): List<DeviceMediaFolder> =
    withContext(ioDispatcher) {
      val videos = queryVideoFiles()
      val audio = queryAudioFiles()
      val images = queryImageFiles()
      val knownIds =
        (videos.asSequence() + audio.asSequence() + images.asSequence()).map { it.id }.toHashSet()
      val extra = queryOtherMediaFiles(knownIds)
      categorizeIntoFolders(videos + audio + images + extra)
    }

  open fun observeCategorizedMediaFolders(): Flow<List<DeviceMediaFolder>> =
    callbackFlow {
      val resolver = contentResolver
      if (resolver == null) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }
      val scope = this
      val mainHandler = Handler(Looper.getMainLooper())
      // MediaStore can emit several notifications for one copy/import operation.
      // Coalesce bursts so we don't launch overlapping full-library scans.
      val refreshRunnable = Runnable {
        scope.launch { trySend(queryCategorizedMediaFolders()) }
      }
      val observer =
        object : ContentObserver(mainHandler) {
          override fun onChange(selfChange: Boolean) {
            mainHandler.removeCallbacks(refreshRunnable)
            mainHandler.postDelayed(refreshRunnable, 250L)
          }
        }

      try {
        resolver.registerContentObserver(
          MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
          true,
          observer,
        )
        resolver.registerContentObserver(
          MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
          true,
          observer,
        )
        resolver.registerContentObserver(
          MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
          true,
          observer,
        )
      } catch (_: SecurityException) {
      } catch (_: Exception) {}

      trySend(queryCategorizedMediaFolders())

      awaitClose {
        mainHandler.removeCallbacks(refreshRunnable)
        try {
          resolver.unregisterContentObserver(observer)
        } catch (_: Exception) {}
      }
    }.conflate()

  internal fun queryVideoFiles(): List<DeviceMediaFile> {
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = buildList {
      add(MediaStore.Video.Media._ID)
      add(MediaStore.Video.Media.DISPLAY_NAME)
      add(MediaStore.Video.Media.TITLE)
      add(MediaStore.Video.Media.DURATION)
      add(MediaStore.Video.Media.SIZE)
      add(MediaStore.Video.Media.MIME_TYPE)
      add(MediaStore.Video.Media.DATE_ADDED)
      add(MediaStore.Video.Media.WIDTH)
      add(MediaStore.Video.Media.HEIGHT)
      add(MediaStore.Video.Media.BUCKET_ID)
      add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.MediaColumns.RELATIVE_PATH)
      } else {
        @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
      }
    }.toTypedArray()

    val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"
    val results = mutableListOf<DeviceMediaFile>()
    val resolver = contentResolver ?: return emptyList()

    try {
      resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
        val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
        val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
        val durationCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
        val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
        val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
        val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
        val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
        val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
        val bucketIdCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
        val bucketNameCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        val relPathCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
          } else {
            -1
          }
        @Suppress("DEPRECATION")
        val dataCol =
          if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
          } else {
            -1
          }

        if (idCol < 0) return@use
        while (cursor.moveToNext()) {
          val id = cursor.getLong(idCol)
          val displayName = cursor.safeString(nameCol).ifBlank { "Video_$id" }
          val rawTitle = cursor.safeString(titleCol)
          val title = rawTitle.ifBlank { displayName.substringBeforeLast('.').ifBlank { displayName } }
          val durationMs = cursor.safeLong(durationCol).coerceAtLeast(0L)
          val sizeBytes = cursor.safeLong(sizeCol).coerceAtLeast(0L)
          val mimeType = cursor.safeString(mimeCol).ifBlank { "video/mp4" }
          val dateAdded = cursor.safeLong(dateCol).coerceAtLeast(0L)
          val width = cursor.safeInt(widthCol).coerceAtLeast(0)
          val height = cursor.safeInt(heightCol).coerceAtLeast(0)
          val relPath = cursor.safeString(relPathCol)
          val legacyPath = cursor.safeString(dataCol)
          val rawBucketName = cursor.safeString(bucketNameCol)
          val folderName =
            resolveFolderName(
              bucketDisplayName = rawBucketName,
              relativePath = relPath,
              legacyFilePath = legacyPath,
              fallback = "Movies",
            )
          val bucketId = cursor.safeString(bucketIdCol).ifBlank { folderName.lowercase() }

          results +=
            DeviceMediaFile(
              id = id,
              contentUri = ContentUris.withAppendedId(collection, id).toString(),
              title = title,
              displayName = displayName,
              mimeType = mimeType,
              durationMs = durationMs,
              sizeBytes = sizeBytes,
              width = width,
              height = height,
              dateAddedSeconds = dateAdded,
              bucketId = bucketId,
              folderName = folderName,
              relativePath = relPath,
              type = MediaStoreItemType.VIDEO,
            )
        }
      }
    } catch (_: SecurityException) {
    } catch (_: Exception) {}

    return results
  }

  internal fun queryAudioFiles(): List<DeviceMediaFile> {
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = buildList {
      add(MediaStore.Audio.Media._ID)
      add(MediaStore.Audio.Media.DISPLAY_NAME)
      add(MediaStore.Audio.Media.TITLE)
      add(MediaStore.Audio.Media.DURATION)
      add(MediaStore.Audio.Media.SIZE)
      add(MediaStore.Audio.Media.MIME_TYPE)
      add(MediaStore.Audio.Media.DATE_ADDED)
      add(MediaStore.Audio.Media.ARTIST)
      add(MediaStore.Audio.Media.ALBUM)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.Audio.Media.BUCKET_ID)
        add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
        add(MediaStore.MediaColumns.RELATIVE_PATH)
      } else {
        @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
      }
    }.toTypedArray()

    val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
    val results = mutableListOf<DeviceMediaFile>()
    val resolver = contentResolver ?: return emptyList()

    try {
      resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
        val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
        val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
        val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
        val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
        val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
        val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
        val bucketIdCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_ID)
          } else {
            -1
          }
        val bucketNameCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
          } else {
            -1
          }
        val relPathCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
          } else {
            -1
          }
        @Suppress("DEPRECATION")
        val dataCol =
          if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
          } else {
            -1
          }

        val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
        val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)

        if (idCol < 0) return@use
        while (cursor.moveToNext()) {
          val id = cursor.getLong(idCol)
          val displayName = cursor.safeString(nameCol).ifBlank { "Audio_$id" }
          val rawTitle = cursor.safeString(titleCol)
          val title = rawTitle.ifBlank { displayName.substringBeforeLast('.').ifBlank { displayName } }
          val durationMs = cursor.safeLong(durationCol).coerceAtLeast(0L)
          val sizeBytes = cursor.safeLong(sizeCol).coerceAtLeast(0L)
          val mimeType = cursor.safeString(mimeCol).ifBlank { "audio/mpeg" }
          val dateAdded = cursor.safeLong(dateCol).coerceAtLeast(0L)
          val relPath = cursor.safeString(relPathCol)
          val legacyPath = cursor.safeString(dataCol)
          val rawBucketName = cursor.safeString(bucketNameCol)
          val folderName =
            resolveFolderName(
              bucketDisplayName = rawBucketName,
              relativePath = relPath,
              legacyFilePath = legacyPath,
              fallback = "Music",
            )
          val bucketId = cursor.safeString(bucketIdCol).ifBlank { folderName.lowercase() }

          results +=
            DeviceMediaFile(
              id = id,
              contentUri = ContentUris.withAppendedId(collection, id).toString(),
              title = title,
              displayName = displayName,
              mimeType = mimeType,
              durationMs = durationMs,
              sizeBytes = sizeBytes,
              width = 0,
              height = 0,
              dateAddedSeconds = dateAdded,
              bucketId = bucketId,
              folderName = folderName,
              relativePath = relPath,
              type = MediaStoreItemType.AUDIO,
              artist = cursor.safeString(artistCol).let { if (it.isBlank() || it == "<unknown>") "Unknown" else it },
              album = cursor.safeString(albumCol).let { if (it.isBlank() || it == "<unknown>") "Unknown" else it },
            )
        }
      }
    } catch (_: SecurityException) {
    } catch (_: Exception) {}

    return results
  }

  internal fun queryImageFiles(): List<DeviceMediaFile> {
    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = buildList {
      add(MediaStore.Images.Media._ID)
      add(MediaStore.Images.Media.DISPLAY_NAME)
      add(MediaStore.Images.Media.TITLE)
      add(MediaStore.Images.Media.SIZE)
      add(MediaStore.Images.Media.MIME_TYPE)
      add(MediaStore.Images.Media.DATE_ADDED)
      add(MediaStore.Images.Media.WIDTH)
      add(MediaStore.Images.Media.HEIGHT)
      add(MediaStore.Images.Media.BUCKET_ID)
      add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.MediaColumns.RELATIVE_PATH)
      } else {
        @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
      }
    }.toTypedArray()

    val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
    val results = mutableListOf<DeviceMediaFile>()
    val resolver = contentResolver ?: return emptyList()

    try {
      resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
        val idCol = cursor.getColumnIndex(MediaStore.Images.Media._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
        val titleCol = cursor.getColumnIndex(MediaStore.Images.Media.TITLE)
        val sizeCol = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
        val mimeCol = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
        val dateCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
        val widthCol = cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
        val heightCol = cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)
        val bucketIdCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_ID)
        val bucketNameCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val relPathCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
          } else {
            -1
          }
        @Suppress("DEPRECATION")
        val dataCol =
          if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
          } else {
            -1
          }

        if (idCol < 0) return@use
        while (cursor.moveToNext()) {
          val id = cursor.getLong(idCol)
          val displayName = cursor.safeString(nameCol).ifBlank { "Image_$id" }
          val rawTitle = cursor.safeString(titleCol)
          val title = rawTitle.ifBlank { displayName.substringBeforeLast('.').ifBlank { displayName } }
          val sizeBytes = cursor.safeLong(sizeCol).coerceAtLeast(0L)
          val mimeType = cursor.safeString(mimeCol).ifBlank { "image/jpeg" }
          val dateAdded = cursor.safeLong(dateCol).coerceAtLeast(0L)
          val width = cursor.safeInt(widthCol).coerceAtLeast(0)
          val height = cursor.safeInt(heightCol).coerceAtLeast(0)
          val relPath = cursor.safeString(relPathCol)
          val legacyPath = cursor.safeString(dataCol)
          val rawBucketName = cursor.safeString(bucketNameCol)
          val folderName =
            resolveFolderName(
              bucketDisplayName = rawBucketName,
              relativePath = relPath,
              legacyFilePath = legacyPath,
              fallback = "Pictures",
            )
          val bucketId = cursor.safeString(bucketIdCol).ifBlank { folderName.lowercase() }

          results +=
            DeviceMediaFile(
              id = id,
              contentUri = ContentUris.withAppendedId(collection, id).toString(),
              title = title,
              displayName = displayName,
              mimeType = mimeType,
              durationMs = 0L,
              sizeBytes = sizeBytes,
              width = width,
              height = height,
              dateAddedSeconds = dateAdded,
              bucketId = bucketId,
              folderName = folderName,
              relativePath = relPath,
              type = MediaStoreItemType.IMAGE,
            )
        }
      }
    } catch (_: SecurityException) {
    } catch (_: Exception) {}

    return results
  }

  /**
   * Discovers non-standard containers (.rmvb, .flv, .vob, .wmv, .avi, .ac3, .dts, .opus, etc.)
   * that older MediaStore scanners leave under MediaStore.Files rather than Video/Audio.
   */
  internal fun queryOtherMediaFiles(knownIds: Set<Long>): List<DeviceMediaFile> {
    val resolver = contentResolver ?: return emptyList()
    val collection = MediaStore.Files.getContentUri("external")
    val projection = buildList {
      add(MediaStore.Files.FileColumns._ID)
      add(MediaStore.MediaColumns.DISPLAY_NAME)
      add(MediaStore.MediaColumns.TITLE)
      add(MediaStore.MediaColumns.SIZE)
      add(MediaStore.MediaColumns.MIME_TYPE)
      add(MediaStore.MediaColumns.DATE_ADDED)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        add(MediaStore.MediaColumns.BUCKET_ID)
        add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
        add(MediaStore.MediaColumns.RELATIVE_PATH)
      } else {
        @Suppress("DEPRECATION") add(MediaStore.MediaColumns.DATA)
      }
    }.toTypedArray()

    val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
    val results = mutableListOf<DeviceMediaFile>()
    try {
      resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
        val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val titleCol = cursor.getColumnIndex(MediaStore.MediaColumns.TITLE)
        val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
        val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
        val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
        val bucketIdCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
          } else {
            -1
          }
        val bucketNameCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
          } else {
            -1
          }
        val relPathCol =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
          } else {
            -1
          }
        @Suppress("DEPRECATION")
        val dataCol =
          if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
          } else {
            -1
          }

        if (idCol < 0) return@use
        while (cursor.moveToNext()) {
          val id = cursor.getLong(idCol)
          if (id in knownIds) continue
          val displayName = cursor.safeString(nameCol)
          if (displayName.isBlank()) continue
          val lowerName = displayName.lowercase()
          val mimeType = cursor.safeString(mimeCol)
          val isExtraVideo =
            EXTRA_VIDEO_EXTENSIONS.any { lowerName.endsWith(it) } ||
              mimeType.startsWith("video/", ignoreCase = true)
          val isExtraAudio =
            !isExtraVideo &&
              (EXTRA_AUDIO_EXTENSIONS.any { lowerName.endsWith(it) } ||
                mimeType.startsWith("audio/", ignoreCase = true))
          if (!isExtraVideo && !isExtraAudio) continue

          val sizeBytes = cursor.safeLong(sizeCol).coerceAtLeast(0L)
          if (sizeBytes <= 0L) continue
          val rawTitle = cursor.safeString(titleCol)
          val title = rawTitle.ifBlank { displayName.substringBeforeLast('.').ifBlank { displayName } }
          val dateAdded = cursor.safeLong(dateCol).coerceAtLeast(0L)
          val relPath = cursor.safeString(relPathCol)
          val legacyPath = cursor.safeString(dataCol)
          val rawBucketName = cursor.safeString(bucketNameCol)
          val folderName =
            resolveFolderName(
              bucketDisplayName = rawBucketName,
              relativePath = relPath,
              legacyFilePath = legacyPath,
              fallback = if (isExtraAudio) "Music" else "Downloads",
            )
          val bucketId = cursor.safeString(bucketIdCol).ifBlank { folderName.lowercase() }

          results +=
            DeviceMediaFile(
              id = id,
              contentUri = ContentUris.withAppendedId(collection, id).toString(),
              title = title,
              displayName = displayName,
              mimeType =
                mimeType.ifBlank { if (isExtraAudio) "audio/*" else "video/*" },
              durationMs = 0L,
              sizeBytes = sizeBytes,
              width = 0,
              height = 0,
              dateAddedSeconds = dateAdded,
              bucketId = bucketId,
              folderName = folderName,
              relativePath = relPath,
              type = if (isExtraAudio) MediaStoreItemType.AUDIO else MediaStoreItemType.VIDEO,
            )
        }
      }
    } catch (_: SecurityException) {
    } catch (_: Exception) {}
    return results
  }

  private fun android.database.Cursor.safeString(colIndex: Int): String {
    if (colIndex < 0 || isNull(colIndex)) return ""
    return getString(colIndex)?.trim().orEmpty()
  }

  private fun android.database.Cursor.safeLong(colIndex: Int): Long {
    if (colIndex < 0 || isNull(colIndex)) return 0L
    return getLong(colIndex)
  }

  private fun android.database.Cursor.safeInt(colIndex: Int): Int {
    if (colIndex < 0 || isNull(colIndex)) return 0
    return getInt(colIndex)
  }

  companion object {
    private val EXTRA_VIDEO_EXTENSIONS =
      listOf(
        ".mkv",
        ".avi",
        ".wmv",
        ".asf",
        ".rm",
        ".rmvb",
        ".vob",
        ".mpg",
        ".mpeg",
        ".m2ts",
        ".mts",
        ".ts",
        ".flv",
        ".f4v",
        ".divx",
        ".ogv",
        ".webm",
        ".mov",
        ".m4v",
        ".3gp",
        ".3g2",
        ".mxf",
      )

    private val EXTRA_AUDIO_EXTENSIONS =
      listOf(
        ".ac3",
        ".eac3",
        ".dts",
        ".wma",
        ".alac",
        ".flac",
        ".opus",
        ".ogg",
        ".oga",
        ".amr",
        ".mka",
        ".aiff",
        ".m4b",
        ".aac",
        ".m4a",
        ".wav",
        ".mp3",
      )

    fun resolveFolderName(
      bucketDisplayName: String,
      relativePath: String,
      legacyFilePath: String,
      fallback: String,
    ): String {
      if (bucketDisplayName.isNotBlank()) return bucketDisplayName.trim()
      val fromRelative =
        relativePath.trim().trim('/').substringAfterLast('/', "").trim()
      if (fromRelative.isNotBlank()) return fromRelative
      val fromLegacy =
        legacyFilePath.trim().substringBeforeLast('/', "").substringAfterLast('/', "").trim()
      if (fromLegacy.isNotBlank()) return fromLegacy
      return fallback
    }

    fun categorizeIntoFolders(files: List<DeviceMediaFile>): List<DeviceMediaFolder> {
      if (files.isEmpty()) return emptyList()
      return files
        .groupBy { file -> file.bucketId.ifBlank { file.folderName.lowercase() } }
        .entries
        .map { (bucketId, groupedFiles) ->
          val sortedAll =
            groupedFiles.sortedWith(
              compareByDescending<DeviceMediaFile> { it.dateAddedSeconds }
                .thenBy { it.title.lowercase() }
            )
          val videos = sortedAll.filter { it.type == MediaStoreItemType.VIDEO }
          val audio = sortedAll.filter { it.type == MediaStoreItemType.AUDIO }
          val images = sortedAll.filter { it.type == MediaStoreItemType.IMAGE }
          val representative = sortedAll.first()
          DeviceMediaFolder(
            bucketId = bucketId,
            folderName = representative.folderName,
            relativePath = representative.relativePath,
            videos = videos,
            audioFiles = audio,
            images = images,
            allFiles = sortedAll,
            totalSizeBytes = sortedAll.sumOf { it.sizeBytes.coerceAtLeast(0L) },
            totalDurationMs = sortedAll.sumOf { it.durationMs.coerceAtLeast(0L) },
          )
        }
        .sortedWith(
          compareByDescending<DeviceMediaFolder> { it.totalCount }
            .thenBy { it.folderName.lowercase() }
        )
    }
  }
}
