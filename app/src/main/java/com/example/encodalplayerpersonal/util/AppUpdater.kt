package com.example.encodalplayerpersonal.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UpdateDownload {
  data object Idle : UpdateDownload
  /** [progress] is 0..1, or -1 when the server did not report a size. */
  data class Downloading(val progress: Float, val bytes: Long) : UpdateDownload
  data class Ready(val file: File) : UpdateDownload
  data class Failed(val message: String) : UpdateDownload
}

/** Downloads a release APK inside the app and hands it to the system installer. */
object AppUpdater {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var job: Job? = null
  private val _state = MutableStateFlow<UpdateDownload>(UpdateDownload.Idle)
  val state: StateFlow<UpdateDownload> = _state.asStateFlow()

  @Volatile private var autoLaunchedPath: String? = null

  /** Opens the system installer once per downloaded file, so "Update" is a single tap. */
  fun autoInstall(context: Context, file: File) {
    if (autoLaunchedPath == file.path + file.length()) return
    autoLaunchedPath = file.path + file.length()
    install(context, file)
  }

  fun reset() {
    job?.cancel()
    _state.value = UpdateDownload.Idle
  }

  fun download(context: Context, apkUrl: String) {
    if (_state.value is UpdateDownload.Downloading) return
    autoLaunchedPath = null
    val app = context.applicationContext
    job =
      scope.launch {
        _state.value = UpdateDownload.Downloading(0f, 0L)
        var conn: HttpURLConnection? = null
        try {
          val dir = File(app.cacheDir, "updates").apply { mkdirs() }
          dir.listFiles()?.forEach { it.delete() }
          val target = File(dir, "EncodalPlayer-update.apk")
          var url = URL(apkUrl)
          // GitHub answers with redirects (sometimes http->https); follow them by hand.
          var hops = 0
          while (true) {
            conn =
              (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "EncodalPlayer-Updater")
                setRequestProperty("Accept-Encoding", "identity")
              }
            val code = conn.responseCode
            if (code in 300..399 && hops < 6) {
              val next = conn.getHeaderField("Location") ?: break
              url = URL(url, next)
              conn.disconnect()
              hops++
              continue
            }
            if (code !in 200..299) {
              _state.value = UpdateDownload.Failed("Server returned HTTP $code")
              return@launch
            }
            break
          }
          val total =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
              conn!!.contentLengthLong
            } else {
              conn!!.getHeaderField("Content-Length")?.toLongOrNull() ?: conn.contentLength.toLong()
            }
          var done = 0L
          conn.inputStream.use { input ->
            target.outputStream().use { out ->
              val buf = ByteArray(64 * 1024)
              while (isActive) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                done += n
                _state.value =
                  UpdateDownload.Downloading(
                    if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else -1f,
                    done,
                  )
              }
            }
          }
          if (!isActive) {
            target.delete()
            return@launch
          }
          if (total > 0 && target.length() != total) {
            target.delete()
            _state.value = UpdateDownload.Failed("Download was incomplete. Please retry.")
            return@launch
          }
          val info =
            app.packageManager.getPackageArchiveInfo(target.absolutePath, 0)
          if (info == null || info.packageName != app.packageName) {
            target.delete()
            _state.value = UpdateDownload.Failed("Downloaded file is not a valid Encodal Player APK. Please retry.")
            return@launch
          }
          _state.value = UpdateDownload.Ready(target)
        } catch (e: Exception) {
          _state.value = UpdateDownload.Failed(e.localizedMessage ?: "Download failed")
        } finally {
          conn?.disconnect()
        }
      }
  }

  /** Opens the system installer. Returns false when the user must first allow installs from Encodal. */
  fun install(context: Context, file: File): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
      context.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
      return false
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    context.startActivity(
      Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    return true
  }
}
