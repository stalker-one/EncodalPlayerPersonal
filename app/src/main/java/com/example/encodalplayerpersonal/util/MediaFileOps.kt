package com.example.encodalplayerpersonal.util

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * File operations behind the ⋮ menu. Rename and delete on files the app does not own need the
 * user's consent on Android 10+, so those return a [Needs.Consent] with an IntentSender for the
 * caller to launch, then retry.
 */
object MediaFileOps {

  sealed interface Result {
    data class Done(val message: String, val uri: Uri? = null) : Result

    data class Failed(val message: String) : Result

    /** Launch [sender]; when the user agrees, call the operation again. */
    data class Needs(val sender: IntentSender) : Result
  }

  fun share(context: Context, uri: String, title: String, mimeType: String) {
    val parsed = Uri.parse(uri)
    val send =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType.ifBlank { "*/*" }
        putExtra(Intent.EXTRA_STREAM, parsed)
        putExtra(Intent.EXTRA_TITLE, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(
      Intent.createChooser(send, "Share $title").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
  }

  fun shareMany(context: Context, uris: List<String>) {
    if (uris.isEmpty()) return
    val send =
      Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = "*/*"
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris.map { Uri.parse(it) }))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(
      Intent.createChooser(send, "Share ${uris.size} items").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
  }

  fun rename(context: Context, uri: String, newBaseName: String, consentGranted: Boolean = false): Result {
    val target = Uri.parse(uri)
    val resolver = context.contentResolver
    val cleaned = newBaseName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
    if (cleaned.isEmpty()) return Result.Failed("Name can't be empty")

    val currentName =
      resolver.query(target, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
      } ?: return Result.Failed("File not found")
    val ext = currentName.substringAfterLast('.', "")
    val newName = if (ext.isEmpty()) cleaned else "$cleaned.$ext"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !consentGranted) {
      return Result.Needs(MediaStore.createWriteRequest(resolver, listOf(target)).intentSender)
    }
    return try {
      val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newName) }
      val rows = resolver.update(target, values, null, null)
      if (rows > 0) Result.Done("Renamed to $newName", target) else Result.Failed("Rename failed")
    } catch (e: RecoverableSecurityException) {
      Result.Needs(e.userAction.actionIntent.intentSender)
    } catch (e: Exception) {
      Result.Failed(e.message ?: "Rename failed")
    }
  }

  /** Copies a file into Download/Encodal so it can be used outside the library. Android 10+. */
  suspend fun copyToDownloads(context: Context, uri: String, name: String, mime: String): Result =
    withContext(Dispatchers.IO) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return@withContext Result.Failed("Copying to Downloads needs Android 10 or newer")
      }
      runCatching {
          val resolver = context.contentResolver
          val ext = mime.substringAfter('/', "").substringBefore(';').takeIf { it.isNotBlank() && it != "*" }
          val fileName = if (name.contains('.')) name else if (ext != null) "$name.$ext" else name
          val values =
            ContentValues().apply {
              put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
              if (mime.isNotBlank()) put(MediaStore.MediaColumns.MIME_TYPE, mime)
              put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/Encodal")
            }
          val item = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("Could not create file")
          resolver.openInputStream(Uri.parse(uri))?.use { input ->
            resolver.openOutputStream(item)?.use { out -> input.copyTo(out, 1 shl 20) }
          } ?: error("Could not read the source file")
          Result.Done("Copied to Download/Encodal", item)
        }
        .getOrElse { Result.Failed(it.message ?: "Copy failed") }
    }

  fun delete(context: Context, uri: String, consentGranted: Boolean = false): Result {
    val target = Uri.parse(uri)
    val resolver = context.contentResolver
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      // The system sheet performs the delete itself once the user confirms.
      return if (consentGranted) {
        Result.Done("Deleted")
      } else {
        Result.Needs(MediaStore.createDeleteRequest(resolver, listOf(target)).intentSender)
      }
    }
    return try {
      val rows = resolver.delete(target, null, null)
      if (rows > 0) Result.Done("Deleted") else Result.Failed("Delete failed")
    } catch (e: Exception) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
        Result.Needs(e.userAction.actionIntent.intentSender)
      } else {
        Result.Failed(e.message ?: "Delete failed")
      }
    }
  }

  /**
   * Copies the audio track of a video into an .m4a without re-encoding (instant, lossless). Works
   * when the source audio is AAC; other codecs can't go into an MP4 muxer on every phone.
   */
  suspend fun extractAudio(context: Context, uri: String, title: String): Result =
    withContext(Dispatchers.IO) {
      val extractor = MediaExtractor()
      try {
        extractor.setDataSource(context, Uri.parse(uri), null)
        val audioTrack =
          (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
          } ?: return@withContext Result.Failed("This video has no audio track")
        val format = extractor.getTrackFormat(audioTrack)
        if (format.getString(MediaFormat.KEY_MIME) != MediaFormat.MIMETYPE_AUDIO_AAC) {
          return@withContext Result.Failed(
            "Audio is ${format.getString(MediaFormat.KEY_MIME)}, not AAC. Fast extraction supports AAC only."
          )
        }
        extractor.selectTrack(audioTrack)
        val out =
          writeToMediaStore(
            context,
            displayName = sanitize(title) + ".m4a",
            mime = "audio/mp4",
            collection = audioCollection(),
            relativePath = Environment.DIRECTORY_MUSIC + "/Encodal",
          ) { fileForMuxer ->
            val muxer = MediaMuxer(fileForMuxer.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
              val dst = muxer.addTrack(format)
              muxer.start()
              copySamples(extractor, muxer, mapOf(audioTrack to dst), 0L, Long.MAX_VALUE)
            } finally {
              runCatching { muxer.stop() }
              muxer.release()
            }
          }
        Result.Done("Audio saved to Music/Encodal", out)
      } catch (e: Exception) {
        Result.Failed(e.message ?: "Could not extract audio")
      } finally {
        extractor.release()
      }
    }

  /**
   * Lossless cut between [startMs] and [endMs]. The start snaps back to the previous keyframe, so
   * the result can begin slightly earlier than requested.
   */
  suspend fun trim(context: Context, uri: String, title: String, startMs: Long, endMs: Long): Result =
    withContext(Dispatchers.IO) {
      val extractor = MediaExtractor()
      try {
        extractor.setDataSource(context, Uri.parse(uri), null)
        val mapping = mutableMapOf<Int, Int>()
        val out =
          writeToMediaStore(
            context,
            displayName = sanitize(title) + "_cut.mp4",
            mime = "video/mp4",
            collection = videoCollection(),
            relativePath = Environment.DIRECTORY_MOVIES + "/Encodal",
          ) { fileForMuxer ->
            val muxer = MediaMuxer(fileForMuxer.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
              for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                  mapping[i] = muxer.addTrack(fmt)
                  extractor.selectTrack(i)
                }
              }
              require(mapping.isNotEmpty()) { "No playable tracks" }
              muxer.start()
              extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
              copySamples(extractor, muxer, mapping, startMs * 1000L, endMs * 1000L)
            } finally {
              runCatching { muxer.stop() }
              muxer.release()
            }
          }
        Result.Done("Saved to Movies/Encodal", out)
      } catch (e: Exception) {
        Result.Failed(
          (e.message ?: "Could not cut this file") + ". Cutting works for MP4/M4V with H.264/H.265 video."
        )
      } finally {
        extractor.release()
      }
    }

  // ---- helpers ---------------------------------------------------------------------------------

  private fun copySamples(
    extractor: MediaExtractor,
    muxer: MediaMuxer,
    trackMap: Map<Int, Int>,
    startUs: Long,
    endUs: Long,
  ) {
    val buffer = ByteBuffer.allocate(2 * 1024 * 1024)
    val info = MediaCodec.BufferInfo()
    var firstTimeUs = -1L
    while (true) {
      val size = extractor.readSampleData(buffer, 0)
      if (size < 0) break
      val timeUs = extractor.sampleTime
      if (timeUs > endUs) break
      val dst = trackMap[extractor.sampleTrackIndex]
      if (dst != null) {
        if (firstTimeUs < 0) firstTimeUs = timeUs
        info.offset = 0
        info.size = size
        info.presentationTimeUs = (timeUs - firstTimeUs).coerceAtLeast(0L)
        info.flags =
          if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
            MediaCodec.BUFFER_FLAG_KEY_FRAME
          } else {
            0
          }
        muxer.writeSampleData(dst, buffer, info)
      }
      extractor.advance()
    }
    // startUs is only used for seeking by the caller; samples are re-based to zero above.
    @Suppress("UNUSED_VARIABLE") val unused = startUs
  }

  /** Writes via a cache file (MediaMuxer needs a path on every API level), then publishes it. */
  private fun writeToMediaStore(
    context: Context,
    displayName: String,
    mime: String,
    collection: Uri,
    relativePath: String,
    produce: (File) -> Unit,
  ): Uri {
    val temp = File(context.cacheDir, "encodal_${System.nanoTime()}_$displayName")
    try {
      produce(temp)
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
          put(MediaStore.MediaColumns.MIME_TYPE, mime)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
          }
        }
      val item = resolver.insert(collection, values) ?: error("Could not create output file")
      resolver.openOutputStream(item)?.use { out -> temp.inputStream().use { it.copyTo(out, 1 shl 20) } }
        ?: error("Could not open output file")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        resolver.update(item, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
      }
      return item
    } finally {
      temp.delete()
    }
  }

  private fun audioCollection(): Uri =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
      MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }

  private fun videoCollection(): Uri =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
      MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }

  private fun sanitize(name: String): String =
    name.substringBeforeLast('.').replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "media" }

  @Suppress("unused") private fun idOf(uri: Uri): Long = ContentUris.parseId(uri)
}
