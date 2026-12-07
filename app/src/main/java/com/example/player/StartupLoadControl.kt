package com.example.player

/** True once the player reached READY after the last prepare/seek. */
object PlaybackProgress {
  @Volatile var settled: Boolean = false
}

