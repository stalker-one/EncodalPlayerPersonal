package com.example.encodalplayerpersonal.util

import com.example.encodalplayerpersonal.data.repository.DeviceMediaFile

/** Siblings (same folder, same media type) of the device file the user just tapped. */
object PendingQueue {
  @Volatile var siblings: List<DeviceMediaFile> = emptyList()
}
