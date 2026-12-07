package com.example.encodalplayerpersonal

import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.util.GitHubUpdateChecker
import com.example.encodalplayerpersonal.util.formatDuration
import com.example.encodalplayerpersonal.util.formatFileSize
import com.example.encodalplayerpersonal.util.formatSignedDelta
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaModelTest {
  @Test
  fun `formatDuration formats minutes and hours properly`() {
    assertEquals("00:00", formatDuration(0L))
    assertEquals("01:05", formatDuration(65_000L))
    assertEquals("1:01:01", formatDuration(3_661_000L))
  }

  @Test
  fun `formatSignedDelta includes sign`() {
    assertEquals("+00:10", formatSignedDelta(10_000L))
    assertEquals("-00:15", formatSignedDelta(-15_000L))
  }

  @Test
  fun `formatFileSize formats MB and GB`() {
    assertEquals("512 B", formatFileSize(512L))
    assertEquals("2.0 MB", formatFileSize(2L * 1024L * 1024L))
  }

  @Test
  fun `media entry infers format and resolution badges`() {
    val hls = MediaEntryEntity(uri = "https://cdn.example.com/live/master.m3u8", title = "Live", width = 1920, height = 1080)
    assertEquals("HLS", hls.formatBadge)
    assertEquals("1080p", hls.resolutionLabel)

    val mkv4k = MediaEntryEntity(uri = "content://media/video/movie.mkv", title = "Movie", width = 3840, height = 2160)
    assertEquals("MKV", mkv4k.formatBadge)
    assertEquals("4K", mkv4k.resolutionLabel)
  }

  @Test
  fun `parseBuildNumber extracts trailing build number from release tag`() {
    assertEquals(12, GitHubUpdateChecker.parseBuildNumber("v1.0-build-12"))
    assertEquals(5, GitHubUpdateChecker.parseBuildNumber("v1.0.5"))
    assertEquals(null, GitHubUpdateChecker.parseBuildNumber("latest"))
  }
}
