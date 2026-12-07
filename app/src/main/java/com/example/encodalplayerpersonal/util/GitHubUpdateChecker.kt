package com.example.encodalplayerpersonal.util

import com.example.encodalplayerpersonal.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface UpdateCheckResult {
  data object Idle : UpdateCheckResult
  data object Checking : UpdateCheckResult
  data class UpToDate(
    val currentVersion: String,
    val latestTag: String,
    val releaseUrl: String,
    val releaseNotes: String = "",
  ) : UpdateCheckResult

  data class UpdateAvailable(
    val currentVersion: String,
    val latestTag: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long = 0L,
  ) : UpdateCheckResult

  data class Error(val message: String) : UpdateCheckResult
}

object GitHubUpdateChecker {
  suspend fun checkLatestRelease(repoSlug: String): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      val cleanSlug = repoSlug.trim().removePrefix("https://github.com/").trim('/')
      if (!cleanSlug.contains("/")) {
        return@withContext UpdateCheckResult.Error("Enter repository as owner/repo")
      }

      var connection: HttpURLConnection? = null
      try {
        val url = URL("https://api.github.com/repos/$cleanSlug/releases/latest")
        connection =
          (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "EncodalPlayer-Android/${BuildConfig.VERSION_NAME}")
          }

        val status = connection.responseCode
        if (status == 404) {
          return@withContext UpdateCheckResult.Error(
            "No update information is available yet."
          )
        }
        if (status == 403 || status == 429) {
          return@withContext fallbackCheck(cleanSlug)
        }
        if (status !in 200..299) {
          return@withContext UpdateCheckResult.Error("Could not check for updates (HTTP $status).")
        }

        val body = connection.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val tagName = json.optString("tag_name", "")
        val releaseName = json.optString("name", tagName).ifBlank { tagName }
        val releaseNotes = cleanReleaseNotes(json.optString("body", ""))
        val htmlUrl =
          json.optString("html_url", "https://github.com/$cleanSlug/releases/latest")

        var apkUrl: String? = null
        var apkSize = 0L
        val assets = json.optJSONArray("assets")
        if (assets != null) {
          for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val downloadUrl = asset.optString("browser_download_url", "")
            if (downloadUrl.endsWith(".apk", ignoreCase = true)) {
              apkUrl = downloadUrl
              apkSize = asset.optLong("size", 0L)
              break
            }
          }
        }

        buildResult(tagName, releaseName, releaseNotes, htmlUrl, apkUrl, apkSize)
      } catch (e: Exception) {
        UpdateCheckResult.Error(e.localizedMessage ?: "Could not check for updates. Check your connection.")
      } finally {
        connection?.disconnect()
      }
    }

  private fun buildResult(
    tagName: String,
    releaseName: String,
    releaseNotes: String,
    htmlUrl: String,
    apkUrl: String?,
    apkSize: Long = 0L,
  ): UpdateCheckResult {
      val remoteBuild = parseBuildNumber(tagName)
      val currentBuild = BuildConfig.VERSION_CODE
      val currentVer = "v${BuildConfig.VERSION_NAME} (Build $currentBuild)"

      return if (remoteBuild != null && remoteBuild > currentBuild) {
        UpdateCheckResult.UpdateAvailable(
          currentVersion = currentVer,
          latestTag = tagName,
          releaseTitle = releaseName,
          releaseNotes = releaseNotes,
          releaseUrl = htmlUrl,
          apkDownloadUrl = apkUrl,
          apkSizeBytes = apkSize,
        )
      } else if (remoteBuild == null && tagName.isNotBlank() && tagName != "v${BuildConfig.VERSION_NAME}") {
        UpdateCheckResult.UpdateAvailable(
          currentVersion = currentVer,
          latestTag = tagName,
          releaseTitle = releaseName,
          releaseNotes = releaseNotes,
          releaseUrl = htmlUrl,
          apkDownloadUrl = apkUrl,
          apkSizeBytes = apkSize,
        )
      } else {
        UpdateCheckResult.UpToDate(
          currentVersion = currentVer,
          latestTag = tagName.ifBlank { currentVer },
          releaseUrl = htmlUrl,
          releaseNotes = releaseNotes,
        )
      }
  }

  /** Used when the REST API is rate limited: resolve the latest tag from the public releases redirect. */
  private fun fallbackCheck(slug: String): UpdateCheckResult {
    var c: HttpURLConnection? = null
    return try {
      c =
        (URL("https://github.com/$slug/releases/latest").openConnection() as HttpURLConnection).apply {
          instanceFollowRedirects = false
          connectTimeout = 10_000
          readTimeout = 10_000
          setRequestProperty("User-Agent", "EncodalPlayer-Android/${BuildConfig.VERSION_NAME}")
        }
      c.responseCode
      val location = c.getHeaderField("Location").orEmpty()
      val tag = location.substringAfter("/tag/", "").substringBefore('?').trim()
      if (tag.isBlank()) return UpdateCheckResult.Error("Could not determine the latest release")
      val build = parseBuildNumber(tag)
      val apk =
        if (build != null) "https://github.com/$slug/releases/download/$tag/EncodalPlayer-v1.0.$build.apk"
        else null
      buildResult(
        tag,
        if (build != null) "Encodal Player v1.0.$build" else tag,
        "",
        "https://github.com/$slug/releases/tag/$tag",
        apk,
        apk?.let { headSize(it) } ?: 0L,
      )
    } catch (e: Exception) {
      UpdateCheckResult.Error(e.localizedMessage ?: "Could not check for updates. Check your connection.")
    } finally {
      c?.disconnect()
    }
  }

  private fun headSize(url: String): Long =
    try {
      val c =
        (URL(url).openConnection() as HttpURLConnection).apply {
          requestMethod = "HEAD"
          instanceFollowRedirects = true
          connectTimeout = 8_000
          readTimeout = 8_000
          setRequestProperty("Accept-Encoding", "identity")
          setRequestProperty("User-Agent", "EncodalPlayer-Android/${BuildConfig.VERSION_NAME}")
        }
      val n =
        if (c.responseCode in 200..299) {
          c.getHeaderField("Content-Length")?.toLongOrNull() ?: c.contentLength.toLong()
        } else 0L
      c.disconnect()
      n.coerceAtLeast(0L)
    } catch (_: Exception) {
      0L
    }

  internal fun parseBuildNumber(tagName: String): Int? {
    val match = Regex("(\\d+)$").find(tagName.trim()) ?: return null
    return match.groupValues[1].toIntOrNull()
  }
}


/** Turns raw GitHub release notes into one plain feature per line (no links, authors or boilerplate). */
fun cleanReleaseNotes(raw: String): String {
  val urlRegex = Regex("https?://\\S+")
  return raw
    .lines()
    .map { it.trim() }
    .filterNot {
      it.isBlank() ||
        it.startsWith("#") ||
        it.startsWith("**Full Changelog", ignoreCase = true) ||
        it.startsWith("Full Changelog", ignoreCase = true) ||
        it.startsWith("Automated Android APK build", ignoreCase = true) ||
        it.contains("New Contributors", ignoreCase = true)
    }
    .map { line ->
      line
        .trimStart('*', '-', '•', ' ')
        .replace(Regex("\\s+by\\s+@\\S+(\\s+in\\s+\\S+)?"), "")
        .replace(urlRegex, "")
        .replace(Regex("@\\S+"), "")
        .replace("**", "")
        .replace("`", "")
        .trim()
    }
    .filter { it.length > 2 }
    .distinct()
    .joinToString("\n")
}
