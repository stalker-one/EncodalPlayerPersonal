package com.example.encodalplayerpersonal.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

object ThumbnailHelper {
  private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
  private val cacheSizeKb = (maxMemoryKb / 12).coerceIn(4 * 1024, 24 * 1024)

  private val memoryCache =
    object : LruCache<String, ImageBitmap>(cacheSizeKb) {
      override fun sizeOf(key: String, value: ImageBitmap): Int {
        return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
      }
    }

  private val extractionLimiter = Semaphore(3)

  fun getCachedThumbnail(uriString: String): ImageBitmap? = memoryCache.get(uriString)

  suspend fun getOrCreateVideoThumbnail(
    context: Context,
    uriString: String,
    isStream: Boolean,
    isAudioOnly: Boolean,
    isImage: Boolean = false,
  ): ImageBitmap? {
    if (isStream || isAudioOnly) return null
    memoryCache.get(uriString)?.let { return it }

    return withContext(Dispatchers.IO) {
      memoryCache.get(uriString)?.let { return@withContext it }

      val thumbDir = File(context.cacheDir, "video_thumbs").apply { mkdirs() }
      val key = sha256(uriString)
      val thumbFile = File(thumbDir, "$key.jpg")

      if (thumbFile.exists() && thumbFile.length() > 0L) {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
        val decoded = BitmapFactory.decodeFile(thumbFile.absolutePath, opts)
        if (decoded != null) {
          val img = decoded.asImageBitmap()
          memoryCache.put(uriString, img)
          return@withContext img
        }
      }

      if (isImage) {
        val decoded = decodeSampledImage(context, Uri.parse(uriString), 384, 384)
        if (decoded != null) {
          FileOutputStream(thumbFile).use { out ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 82, out)
          }
          val img = decoded.asImageBitmap()
          memoryCache.put(uriString, img)
          return@withContext img
        }
        return@withContext null
      }

      extractionLimiter.withPermit {
        memoryCache.get(uriString)?.let { return@withPermit it }
        val retriever = MediaMetadataRetriever()
        try {
          retriever.setDataSource(context, Uri.parse(uriString))
          val durationStr =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          val durationMs = durationStr?.toLongOrNull() ?: 0L
          val targetUs = if (durationMs > 4000L) 2_000_000L else (durationMs * 1000L) / 3L
          val bitmap =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
              retriever.getScaledFrameAtTime(
                targetUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                384,
                216,
              )
            } else {
              @Suppress("DEPRECATION")
              retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
          if (bitmap != null) {
            FileOutputStream(thumbFile).use { out ->
              bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            val img = bitmap.asImageBitmap()
            memoryCache.put(uriString, img)
            img
          } else {
            null
          }
        } catch (_: Exception) {
          null
        } finally {
          try {
            retriever.release()
          } catch (_: Exception) {}
        }
      }
    }
  }

  private fun decodeSampledImage(
    context: Context,
    uri: Uri,
    reqWidth: Int,
    reqHeight: Int,
  ): Bitmap? {
    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      var inSampleSize = 1
      if (bounds.outHeight > reqHeight || bounds.outWidth > reqWidth) {
        val halfH = bounds.outHeight / 2
        val halfW = bounds.outWidth / 2
        while (halfH / inSampleSize >= reqHeight && halfW / inSampleSize >= reqWidth) {
          inSampleSize *= 2
        }
      }
      val decodeOpts =
        BitmapFactory.Options().apply {
          this.inSampleSize = inSampleSize
          inPreferredConfig = Bitmap.Config.RGB_565
        }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun sha256(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }
  }
}
