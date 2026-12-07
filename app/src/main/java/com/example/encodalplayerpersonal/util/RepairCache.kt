package com.example.encodalplayerpersonal.util

import android.content.Context
import android.net.Uri
import java.io.File

/** Remembers which files were repaired so the next play is instant (no second repair). */
object RepairCache {
  private const val PREFS = "repair_cache"
  private const val MAX_BYTES = 1_500_000_000L

  fun get(context: Context, uri: String): Uri? {
    val path = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(uri, null) ?: return null
    val f = File(path)
    return if (f.exists() && f.length() > 0) Uri.fromFile(f) else null
  }

  fun clear(context: Context) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    File(context.cacheDir, "repaired").listFiles()?.forEach { it.delete() }
  }

  fun put(context: Context, uri: String, file: File) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(uri, file.absolutePath).apply()
    trim(file.parentFile, keep = file)
  }

  private fun trim(dir: File?, keep: File) {
    val files = dir?.listFiles()?.sortedBy { it.lastModified() }?.toMutableList() ?: return
    var total = files.sumOf { it.length() }
    for (f in files) {
      if (total <= MAX_BYTES) break
      if (f == keep) continue
      total -= f.length()
      f.delete()
    }
  }
}
