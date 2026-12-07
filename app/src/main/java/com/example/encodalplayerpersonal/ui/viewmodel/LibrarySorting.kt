package com.example.encodalplayerpersonal.ui.viewmodel

import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile

/** Direction a sort key starts in when picked: names/paths/types A→Z, everything else largest/newest first. */
fun LibrarySort.defaultAscending(): Boolean =
  this == LibrarySort.NAME || this == LibrarySort.PATH || this == LibrarySort.TYPE

/** Labels for the Oldest/Newest style direction toggle in the view options dialog. */
fun LibrarySort.directionLabels(): Pair<String, String> =
  when (this) {
    LibrarySort.RECENT,
    LibrarySort.PLAYED_TIME -> "Oldest" to "Newest"
    LibrarySort.NAME,
    LibrarySort.PATH,
    LibrarySort.TYPE -> "A → Z" to "Z → A"
    LibrarySort.DURATION -> "Shortest" to "Longest"
    LibrarySort.SIZE -> "Smallest" to "Largest"
    LibrarySort.RESOLUTION,
    LibrarySort.FRAME_RATE -> "Lowest" to "Highest"
    LibrarySort.STATUS -> "Unwatched first" to "Watched first"
  }

private fun <T> List<T>.sortedBy(ascending: Boolean, key: (T) -> Comparable<*>): List<T> {
  @Suppress("UNCHECKED_CAST") val selector = key as (T) -> Comparable<Any>
  return if (ascending) sortedBy(selector) else sortedByDescending(selector)
}

fun List<MediaEntryEntity>.sortedForLibrary(sort: LibrarySort, ascending: Boolean): List<MediaEntryEntity> =
  when (sort) {
    LibrarySort.RECENT -> sortedBy(ascending) { it.addedAt }
    LibrarySort.NAME -> sortedBy(ascending) { it.title.lowercase() }
    LibrarySort.DURATION -> sortedBy(ascending) { it.durationMs }
    LibrarySort.SIZE -> sortedBy(ascending) { it.fileSizeBytes }
    LibrarySort.PLAYED_TIME -> sortedBy(ascending) { it.lastPlayedAt }
    LibrarySort.STATUS ->
      sortedBy(ascending) {
        if (it.durationMs > 0L) (it.lastPositionMs * 1000L) / it.durationMs else 0L
      }
    LibrarySort.RESOLUTION -> sortedBy(ascending) { it.width.toLong() * it.height.toLong() }
    LibrarySort.PATH -> sortedBy(ascending) { it.folderName.lowercase() + "/" + it.title.lowercase() }
    // Frame rate isn't stored for library entries yet, so fall back to a stable title order.
    LibrarySort.FRAME_RATE -> sortedBy(ascending) { it.title.lowercase() }
    LibrarySort.TYPE -> sortedBy(ascending) { it.formatBadge }
  }

fun List<DeviceMediaFile>.sortedForDevice(sort: LibrarySort, ascending: Boolean): List<DeviceMediaFile> =
  when (sort) {
    LibrarySort.RECENT,
    LibrarySort.PLAYED_TIME -> sortedBy(ascending) { it.dateAddedSeconds }
    LibrarySort.NAME,
    LibrarySort.FRAME_RATE -> sortedBy(ascending) { it.title.lowercase() }
    LibrarySort.DURATION -> sortedBy(ascending) { it.durationMs }
    LibrarySort.SIZE -> sortedBy(ascending) { it.sizeBytes }
    LibrarySort.STATUS -> this
    LibrarySort.RESOLUTION -> sortedBy(ascending) { it.width.toLong() * it.height.toLong() }
    LibrarySort.PATH -> sortedBy(ascending) { it.relativePath.lowercase() + it.displayName.lowercase() }
    LibrarySort.TYPE -> sortedBy(ascending) { it.displayName.substringAfterLast('.', "").lowercase() }
  }
