package com.example.encodalplayerpersonal.data.repository

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.encodalplayerpersonal.data.local.MediaDao
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.local.PlaylistEntity
import com.example.encodalplayerpersonal.data.local.PlaylistMediaCrossRef
import com.example.encodalplayerpersonal.data.local.PlaylistWithItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private data class ScannedDocument(
  val uri: Uri,
  val displayName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val folderName: String,
)

class MediaRepository(
  private val context: Context,
  private val mediaDao: MediaDao,
) {
  val allMedia: Flow<List<MediaEntryEntity>> = mediaDao.observeAllMedia()
  val streams: Flow<List<MediaEntryEntity>> = mediaDao.observeStreams()
  val recentlyPlayed: Flow<List<MediaEntryEntity>> = mediaDao.observeRecentlyPlayed()
  val lastPlayed: Flow<MediaEntryEntity?> = mediaDao.observeLastPlayed()
  val playlistsWithItems: Flow<List<PlaylistWithItems>> = mediaDao.observePlaylistsWithItems()

  suspend fun getMediaById(id: Long): MediaEntryEntity? = mediaDao.getMediaById(id)

  suspend fun getMediaByUri(uri: String): MediaEntryEntity? = mediaDao.getMediaByUri(uri)

  suspend fun importPickedUris(uris: List<Uri>, folderName: String = "Device Media"): List<MediaEntryEntity> =
    withContext(Dispatchers.IO) {
      if (uris.isEmpty()) return@withContext emptyList()

      for (uri in uris) {
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: SecurityException) {
        } catch (_: IllegalArgumentException) {}
      }

      val existingUriSet = mediaDao.getAllMediaUris().toHashSet()
      val newUris = mutableListOf<Uri>()
      val alreadyStored = mutableListOf<MediaEntryEntity>()

      for (uri in uris) {
        val uriStr = uri.toString()
        if (existingUriSet.contains(uriStr)) {
          mediaDao.getMediaByUri(uriStr)?.let { alreadyStored += it }
        } else {
          newUris += uri
        }
      }

      val newEntries =
        if (newUris.isEmpty()) {
          emptyList()
        } else {
          val limiter = Semaphore(4)
          coroutineScope {
            newUris
              .map { uri ->
                async {
                  limiter.withPermit { extractEntryFromUri(uri, folderName) }
                }
              }
              .awaitAll()
              .filterNotNull()
          }
        }

      val inserted = mutableListOf<MediaEntryEntity>()
      if (newEntries.isNotEmpty()) {
        val rowIds = mediaDao.insertMediaAll(newEntries)
        newEntries.forEachIndexed { idx, entry ->
          val rowId = rowIds.getOrNull(idx) ?: -1L
          if (rowId > 0L) inserted += entry.copy(id = rowId)
        }
      }
      alreadyStored + inserted
    }

  suspend fun rescanLinkedFolders(folderUris: Set<String>): Int =
    withContext(Dispatchers.IO) {
      if (folderUris.isEmpty()) return@withContext 0
      val persisted = context.contentResolver.persistedUriPermissions
      var totalAdded = 0
      for (uriStr in folderUris) {
        val treeUri = Uri.parse(uriStr)
        val hasPermission = persisted.any { it.uri == treeUri && it.isReadPermission }
        if (hasPermission) {
          totalAdded += importFolderTree(treeUri)
        }
      }
      totalAdded
    }

  suspend fun importFolderTree(treeUri: Uri): Int =
    withContext(Dispatchers.IO) {
      try {
        context.contentResolver.takePersistableUriPermission(
          treeUri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      } catch (_: Exception) {}

      val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
      val folderTitle =
        queryDocumentDisplayName(treeUri, rootDocId)
          ?: rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Folder" }

      val foundDocs = mutableListOf<ScannedDocument>()
      scanDocumentDirectory(treeUri, rootDocId, folderTitle, foundDocs, depth = 0)
      if (foundDocs.isEmpty()) return@withContext 0

      // O(1) skip for already-indexed URIs BEFORE opening MediaMetadataRetriever
      val existingUriSet = mediaDao.getAllMediaUris().toHashSet()
      val newDocs = foundDocs.filter { !existingUriSet.contains(it.uri.toString()) }
      if (newDocs.isEmpty()) return@withContext 0

      val limiter = Semaphore(4)
      val newEntries =
        coroutineScope {
          newDocs
            .map { doc ->
              async {
                limiter.withPermit {
                  extractEntryFromUri(
                    uri = doc.uri,
                    folderName = doc.folderName,
                    knownName = doc.displayName.takeIf { it.isNotBlank() },
                    knownMime = doc.mimeType.takeIf { it.isNotBlank() },
                    knownSize = doc.sizeBytes,
                  )
                }
              }
            }
            .awaitAll()
            .filterNotNull()
        }

      if (newEntries.isEmpty()) return@withContext 0
      val rowIds = mediaDao.insertMediaAll(newEntries)
      rowIds.count { it > 0L }
    }

  private fun scanDocumentDirectory(
    treeUri: Uri,
    parentDocId: String,
    currentFolderName: String,
    outDocs: MutableList<ScannedDocument>,
    depth: Int,
  ) {
    if (depth > 4 || outDocs.size >= 500) return
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
    val projection =
      arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_SIZE,
      )
    try {
      context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
        while (cursor.moveToNext() && outDocs.size < 500) {
          val docId = cursor.getString(idCol)
          val mime = cursor.getString(mimeCol) ?: ""
          val displayName = if (nameCol >= 0 && !cursor.isNull(nameCol)) cursor.getString(nameCol) ?: "" else ""
          val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
          if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
            val subFolderName = displayName.ifBlank { currentFolderName }
            scanDocumentDirectory(treeUri, docId, subFolderName, outDocs, depth + 1)
          } else if (isSupportedMediaFile(mime, displayName)) {
            outDocs +=
              ScannedDocument(
                uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId),
                displayName = displayName,
                mimeType = mime,
                sizeBytes = sizeBytes,
                folderName = currentFolderName,
              )
          }
        }
      }
    } catch (_: Exception) {}
  }

  private fun isSupportedMediaFile(mime: String, displayName: String): Boolean {
    if (mime.startsWith("video/") || mime.startsWith("audio/") || mime.startsWith("image/")) {
      return true
    }
    val lower = displayName.lowercase()
    return SUPPORTED_MEDIA_EXTENSIONS.any { lower.endsWith(it) }
  }

  private fun queryDocumentDisplayName(treeUri: Uri, docId: String): String? {
    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    return try {
      context.contentResolver
        .query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
      null
    }
  }

  private fun extractEntryFromUri(
    uri: Uri,
    folderName: String,
    knownName: String? = null,
    knownMime: String? = null,
    knownSize: Long = 0L,
  ): MediaEntryEntity? {
    val resolver = context.contentResolver
    var displayName = knownName ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Media File"
    var sizeBytes = knownSize
    val mimeType = knownMime ?: resolver.getType(uri) ?: "video/mp4"

    if (knownName == null || knownSize <= 0L) {
      try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
          cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (knownName == null && nameIdx >= 0 && !cursor.isNull(nameIdx)) {
              displayName = cursor.getString(nameIdx)
            }
            if (knownSize <= 0L && sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
              sizeBytes = cursor.getLong(sizeIdx)
            }
          }
        }
      } catch (_: Exception) {}
    }

    val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
    val isImage =
      mimeType.startsWith("image/") ||
        IMAGE_EXTENSIONS.any { displayName.endsWith(it, ignoreCase = true) }
    val isAudio =
      !isImage &&
        (mimeType.startsWith("audio/") ||
          AUDIO_EXTENSIONS.any { displayName.endsWith(it, ignoreCase = true) })

    var durationMs = 0L
    var width = 0
    var height = 0

    if (isImage) {
      try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, opts)
        }
        width = opts.outWidth.coerceAtLeast(0)
        height = opts.outHeight.coerceAtLeast(0)
      } catch (_: Exception) {}
    } else {
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(context, uri)
        durationMs =
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?: 0L
        if (!isAudio) {
          width =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
              ?: 0
          height =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
              ?: 0
        }
      } catch (_: Exception) {} finally {
        try {
          retriever.release()
        } catch (_: Exception) {}
      }
    }

    return MediaEntryEntity(
      uri = uri.toString(),
      title = cleanTitle,
      folderName = folderName,
      mimeType = mimeType,
      durationMs = durationMs,
      fileSizeBytes = sizeBytes,
      width = width,
      height = height,
      isStream = false,
      isAudioOnly = isAudio,
      isImage = isImage,
    )
  }

  suspend fun addStream(url: String, customTitle: String? = null): MediaEntryEntity =
    withContext(Dispatchers.IO) {
      val trimmed = url.trim()
      val existing = mediaDao.getMediaByUri(trimmed)
      if (existing != null) return@withContext existing

      val parsedUri = Uri.parse(trimmed)
      val inferredName =
        parsedUri.lastPathSegment?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
          ?: parsedUri.host
          ?: "Network Stream"
      val title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: inferredName
      val lower = trimmed.lowercase()
      val mimeType =
        when {
          lower.contains(".m3u8") -> "application/x-mpegURL"
          lower.contains(".mpd") -> "application/dash+xml"
          lower.contains(".mp3") -> "audio/mpeg"
          else -> "video/mp4"
        }
      val entry =
        MediaEntryEntity(
          uri = trimmed,
          title = title,
          folderName = "Network Streams",
          mimeType = mimeType,
          isStream = true,
          isAudioOnly = mimeType.startsWith("audio/"),
        )
      val id = mediaDao.upsertMedia(entry)
      entry.copy(id = id)
    }

  suspend fun loadPublicSampleStreams() {
    val samples =
      listOf(
        "Big Buck Bunny (1080p MP4)" to
          "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
        "Elephant Dream (HD MP4)" to
          "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
        "Tears of Steel (HLS Adaptive)" to
          "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
      )
    samples.forEach { (title, url) -> addStream(url, title) }
  }

  suspend fun ensureDirectUriEntry(uriString: String, titleHint: String?): MediaEntryEntity {
    val existing = mediaDao.getMediaByUri(uriString)
    if (existing != null) return existing
    val parsed = Uri.parse(uriString)
    val isStream =
      parsed.scheme.equals("http", true) ||
        parsed.scheme.equals("https", true) ||
        parsed.scheme.equals("rtsp", true)
    return if (isStream) {
      addStream(uriString, titleHint)
    } else {
      val imported = importPickedUris(listOf(parsed), "Opened Files")
      imported.firstOrNull()
        ?: MediaEntryEntity(
          uri = uriString,
          title = titleHint ?: parsed.lastPathSegment ?: "Media",
          isStream = false,
        )
    }
  }

  suspend fun updatePlaybackProgress(id: Long, positionMs: Long, durationMs: Long) {
    if (id <= 0L) return
    mediaDao.updatePlaybackProgress(id, positionMs.coerceAtLeast(0L), durationMs.coerceAtLeast(0L))
  }

  suspend fun toggleFavorite(id: Long, current: Boolean) {
    mediaDao.setFavorite(id, !current)
  }

  suspend fun setExternalSubtitle(id: Long, subtitleUri: String?, label: String?) {
    if (id <= 0L) return
    mediaDao.setExternalSubtitle(id, subtitleUri, label)
  }

  suspend fun deleteMedia(id: Long) {
    mediaDao.deleteMediaById(id)
  }

  suspend fun createPlaylist(name: String): Long {
    return mediaDao.insertPlaylist(PlaylistEntity(name = name.trim()))
  }

  suspend fun deletePlaylist(playlistId: Long) {
    mediaDao.deletePlaylistById(playlistId)
  }

  suspend fun addMediaToPlaylist(playlistId: Long, mediaId: Long) {
    mediaDao.addMediaToPlaylist(PlaylistMediaCrossRef(playlistId = playlistId, mediaId = mediaId))
  }

  suspend fun removeMediaFromPlaylist(playlistId: Long, mediaId: Long) {
    mediaDao.removeMediaFromPlaylist(playlistId = playlistId, mediaId = mediaId)
  }

  companion object {
    private val IMAGE_EXTENSIONS =
      listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic", ".heif", ".bmp")

    private val AUDIO_EXTENSIONS =
      listOf(
        ".mp3",
        ".m4a",
        ".m4b",
        ".aac",
        ".flac",
        ".alac",
        ".wav",
        ".aiff",
        ".ogg",
        ".oga",
        ".opus",
        ".wma",
        ".ac3",
        ".eac3",
        ".dts",
        ".amr",
        ".mka",
        ".wv",
        ".ape",
        ".tta",
      )

    private val VIDEO_EXTENSIONS =
      listOf(
        ".mp4",
        ".mkv",
        ".webm",
        ".avi",
        ".mov",
        ".m4v",
        ".3gp",
        ".3g2",
        ".ts",
        ".mts",
        ".m2ts",
        ".flv",
        ".f4v",
        ".wmv",
        ".asf",
        ".rm",
        ".rmvb",
        ".vob",
        ".mpg",
        ".mpeg",
        ".divx",
        ".ogv",
        ".mxf",
      )

    private val SUPPORTED_MEDIA_EXTENSIONS = VIDEO_EXTENSIONS + AUDIO_EXTENSIONS + IMAGE_EXTENSIONS
  }
}
