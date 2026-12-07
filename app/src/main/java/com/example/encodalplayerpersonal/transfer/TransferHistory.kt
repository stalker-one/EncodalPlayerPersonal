package com.example.encodalplayerpersonal.transfer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class HistoryDirection { SENT, RECEIVED }

data class HistoryEntry(
  val deviceName: String,
  val deviceAddress: String,
  val direction: HistoryDirection,
  val fileName: String,
  val sizeBytes: Long,
  val timestamp: Long,
  val success: Boolean,
  val avgSpeedBytesPerSecond: Long,
) {
  /** Entries from the same device are grouped by address (names can repeat or change). */
  val deviceKey: String
    get() = deviceAddress.ifBlank { deviceName }
}

/** Persists the transfer log in SharedPreferences as a JSON array (newest first, capped). */
class TransferHistoryStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences("transfer_history", Context.MODE_PRIVATE)

  @Synchronized
  fun load(): List<HistoryEntry> {
    val raw = prefs.getString(KEY, null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
          val o = array.getJSONObject(index)
          HistoryEntry(
            deviceName = o.optString("n"),
            deviceAddress = o.optString("a"),
            direction = if (o.optString("d") == "R") HistoryDirection.RECEIVED else HistoryDirection.SENT,
            fileName = o.optString("f"),
            sizeBytes = o.optLong("s"),
            timestamp = o.optLong("t"),
            success = o.optBoolean("ok", true),
            avgSpeedBytesPerSecond = o.optLong("v"),
          )
        }
      }
      .getOrDefault(emptyList())
  }

  @Synchronized
  fun add(entry: HistoryEntry): List<HistoryEntry> {
    val updated = (listOf(entry) + load()).take(MAX_ENTRIES)
    save(updated)
    return updated
  }

  /** Removes one device's entries, or everything when [deviceKey] is null. */
  @Synchronized
  fun clear(deviceKey: String? = null): List<HistoryEntry> {
    val updated = if (deviceKey == null) emptyList() else load().filter { it.deviceKey != deviceKey }
    save(updated)
    return updated
  }

  private fun save(entries: List<HistoryEntry>) {
    val array = JSONArray()
    entries.forEach { e ->
      array.put(
        JSONObject()
          .put("n", e.deviceName)
          .put("a", e.deviceAddress)
          .put("d", if (e.direction == HistoryDirection.RECEIVED) "R" else "S")
          .put("f", e.fileName)
          .put("s", e.sizeBytes)
          .put("t", e.timestamp)
          .put("ok", e.success)
          .put("v", e.avgSpeedBytesPerSecond)
      )
    }
    prefs.edit().putString(KEY, array.toString()).apply()
  }

  private companion object {
    const val KEY = "entries"
    const val MAX_ENTRIES = 300
  }
}
