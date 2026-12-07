package com.example.encodalplayerpersonal.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "media_entries",
  indices = [Index(value = ["uri"], unique = true)],
)
data class MediaEntryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val uri: String,
  val title: String,
  val folderName: String = "Device Media",
  val mimeType: String = "video/mp4",
  val durationMs: Long = 0L,
  val lastPositionMs: Long = 0L,
  val fileSizeBytes: Long = 0L,
  val width: Int = 0,
  val height: Int = 0,
  val isStream: Boolean = false,
  val isAudioOnly: Boolean = false,
  val isImage: Boolean = false,
  val isFavorite: Boolean = false,
  val subtitleUri: String? = null,
  val subtitleLabel: String? = null,
  val lastPlayedAt: Long = 0L,
  val addedAt: Long = System.currentTimeMillis(),
) {
  val formatBadge: String
    get() {
      val lowerUri = uri.lowercase()
      return when {
        lowerUri.contains(".m3u8") || mimeType.contains("mpegurl", ignoreCase = true) -> "HLS"
        lowerUri.contains(".mpd") || mimeType.contains("dash", ignoreCase = true) -> "DASH"
        lowerUri.startsWith("rtsp://") -> "RTSP"
        lowerUri.contains(".mkv") || mimeType.contains("matroska", ignoreCase = true) -> "MKV"
        lowerUri.contains(".webm") || mimeType.contains("webm", ignoreCase = true) -> "WEBM"
        lowerUri.contains(".flac") || mimeType.contains("flac", ignoreCase = true) -> "FLAC"
        lowerUri.contains(".mp3") || mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
        lowerUri.contains(".aac") || lowerUri.contains(".m4a") -> "AAC"
        lowerUri.contains(".png") || mimeType.contains("png", ignoreCase = true) -> "PNG"
        lowerUri.contains(".webp") || mimeType.contains("webp", ignoreCase = true) -> "WEBP"
        lowerUri.contains(".gif") || mimeType.contains("gif", ignoreCase = true) -> "GIF"
        lowerUri.contains(".heic") || mimeType.contains("heic", ignoreCase = true) -> "HEIC"
        lowerUri.contains(".jpg") || lowerUri.contains(".jpeg") || mimeType.contains("jpeg", ignoreCase = true) -> "JPG"
        isImage -> "IMG"
        isAudioOnly -> "AUDIO"
        isStream -> "STREAM"
        else -> "MP4"
      }
    }

  val resolutionLabel: String?
    get() =
      when {
        width >= 3840 || height >= 2160 -> "4K"
        width >= 1920 || height >= 1080 -> "1080p"
        width >= 1280 || height >= 720 -> "720p"
        width > 0 && height > 0 -> "${height}p"
        else -> null
      }
}
