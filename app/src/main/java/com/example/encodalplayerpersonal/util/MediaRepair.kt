package com.example.encodalplayerpersonal.util

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer

/**
 * Re-muxes a video into a clean, properly interleaved MP4 with the clock starting at 0.
 *
 * Downloaded/converted files (HLS -> MP4 joins, bad edit lists, audio stored after all the video)
 * can make ExoPlayer wait forever for audio while the first video frame is already on screen.
 * Each track is read with its own extractor and written in timestamp order, which fixes all of it.
 */
object MediaRepair {
  fun repair(
    context: Context,
    uri: Uri,
    outFile: File,
    onProgress: (Float) -> Unit,
  ): Boolean {
    val probe = MediaExtractor()
    val extractors = mutableListOf<MediaExtractor>()
    var muxer: MediaMuxer? = null
    try {
      probe.setDataSource(context, uri, null)
      val wanted = mutableListOf<Pair<Int, MediaFormat>>()
      var durationUs = 0L
      for (i in 0 until probe.trackCount) {
        val f = probe.getTrackFormat(i)
        val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
        if (mime.startsWith("video/") || mime.startsWith("audio/")) {
          wanted += i to f
          if (f.containsKey(MediaFormat.KEY_DURATION)) durationUs = maxOf(durationUs, f.getLong(MediaFormat.KEY_DURATION))
        }
      }
      if (wanted.isEmpty()) return false
      outFile.parentFile?.mkdirs()
      if (outFile.exists()) outFile.delete()
      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val muxIndex = mutableListOf<Int>()
      var maxSampleSize = 4 * 1024 * 1024
      for ((trackIndex, format) in wanted) {
        val addedTrack = runCatching { muxer.addTrack(format) }.getOrNull() ?: continue
        val ex = MediaExtractor()
        ex.setDataSource(context, uri, null)
        ex.selectTrack(trackIndex)
        extractors += ex
        muxIndex += addedTrack
        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
          maxSampleSize = maxOf(maxSampleSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
        }
      }
      if (extractors.isEmpty()) return false
      muxer.start()
      // Common zero point so audio and video stay in sync while the clock starts at 0.
      val base = extractors.map { it.sampleTime }.filter { it >= 0 }.minOrNull() ?: 0L
      val lastPts = LongArray(extractors.size) { -1L }
      var buffer = ByteBuffer.allocateDirect(maxSampleSize)
      val info = MediaCodec.BufferInfo()
      var lastReport = 0L
      while (true) {
        var best = -1
        var bestTime = Long.MAX_VALUE
        for (i in extractors.indices) {
          val t = extractors[i].sampleTime
          if (t in 0 until bestTime) {
            bestTime = t
            best = i
          }
        }
        if (best < 0) break
        val ex = extractors[best]
        buffer.clear()
        val size =
          try {
            ex.readSampleData(buffer, 0)
          } catch (_: IllegalArgumentException) {
            buffer = ByteBuffer.allocateDirect(buffer.capacity() * 2)
            ex.readSampleData(buffer, 0)
          }
        if (size <= 0) {
          ex.advance()
          continue
        }
        val rawPts = (bestTime - base).coerceAtLeast(0L)
        val pts = if (lastPts[best] >= 0L && rawPts <= lastPts[best]) lastPts[best] + 1L else rawPts
        lastPts[best] = pts
        info.set(
          0,
          size,
          pts,
          if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0,
        )
        muxer.writeSampleData(muxIndex[best], buffer, info)
        ex.advance()
        if (durationUs > 0 && bestTime - lastReport > 500_000L) {
          lastReport = bestTime
          onProgress((bestTime.toFloat() / durationUs).coerceIn(0f, 1f))
        }
      }
      muxer.stop()
      muxer.release()
      muxer = null
      return outFile.length() > 0
    } catch (_: Exception) {
      runCatching { outFile.delete() }
      return false
    } finally {
      runCatching { muxer?.release() }
      extractors.forEach { runCatching { it.release() } }
      runCatching { probe.release() }
    }
  }
}
