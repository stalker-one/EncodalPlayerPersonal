package com.example.encodalplayerpersonal.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.encodalplayerpersonal.EncodalApplication
import com.example.encodalplayerpersonal.MainActivity
import com.example.encodalplayerpersonal.data.local.DecoderMode
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegMediaSourceFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Marks a MediaItem so PlaybackService opens it with FFmpeg's libavformat demuxer. */
const val FFMPEG_SOURCE_KEY = "encodal_ffmpeg_source"

/** Lets the player switch to software decoding for the current session after a decoder failure. */
object DecoderOverride {
  @Volatile var mode: DecoderMode? = null
}

/** Some phones hang on their hardware AAC decoder; this switches audio to the software/FFmpeg one. */
object AudioDecoderOverride {
  @Volatile var softwareFirst: Boolean = false
}

object PlayerSessionBridge {
  private val _audioSessionId = MutableStateFlow(0)
  val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

  private val _videoDecoderName = MutableStateFlow("HW+")
  val videoDecoderName: StateFlow<String> = _videoDecoderName.asStateFlow()

  private val _audioDecoderName = MutableStateFlow("")
  val audioDecoderName: StateFlow<String> = _audioDecoderName.asStateFlow()

  internal fun updateAudioSessionId(id: Int) {
    _audioSessionId.value = id
  }

  internal fun updateVideoDecoder(name: String) {
    _videoDecoderName.value = name
  }

  internal fun updateAudioDecoder(name: String) {
    _audioDecoderName.value = name
  }
}

@OptIn(UnstableApi::class)
private class EncodalMediaSourceFactory(
  private val defaultFactory: DefaultMediaSourceFactory,
  private val ffmpegFactory: FfmpegMediaSourceFactory?,
) : MediaSource.Factory {

  override fun setDrmSessionManagerProvider(
    drmSessionManagerProvider: DrmSessionManagerProvider,
  ): MediaSource.Factory {
    defaultFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
    return this
  }

  override fun setLoadErrorHandlingPolicy(
    loadErrorHandlingPolicy: LoadErrorHandlingPolicy,
  ): MediaSource.Factory {
    defaultFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
    return this
  }

  override fun getSupportedTypes(): IntArray = defaultFactory.supportedTypes

  override fun createMediaSource(mediaItem: MediaItem): MediaSource {
    val useFfmpeg = ffmpegFactory != null && shouldUseFfmpegSource(mediaItem)
    return if (useFfmpeg) {
      runCatching { ffmpegFactory!!.createMediaSource(mediaItem) }
        .getOrElse { defaultFactory.createMediaSource(mediaItem) }
    } else {
      defaultFactory.createMediaSource(mediaItem)
    }
  }

  private fun shouldUseFfmpegSource(mediaItem: MediaItem): Boolean {
    val local = mediaItem.localConfiguration ?: return false
    if (local.drmConfiguration != null) return false
    if (local.customCacheKey == FFMPEG_SOURCE_KEY) return true

    val uriStr = local.uri.toString().lowercase()
    val mime = local.mimeType.orEmpty().lowercase()
    // Adaptive streaming manifests must go through Media3's HLS / DASH / SS / RTSP factories.
    if (
      uriStr.startsWith("rtsp://") ||
        uriStr.contains(".m3u8") ||
        uriStr.contains(".mpd") ||
        uriStr.contains(".ism") ||
        mime.contains("mpegurl") ||
        mime.contains("dash+xml") ||
        mime.contains("ms-sstr")
    ) {
      return false
    }

    if (FFMPEG_CONTAINER_MIMES.any { mime == it }) return true
    val path = local.uri.path?.lowercase().orEmpty()
    val checkTarget = if (path.isNotBlank()) path else uriStr.substringBefore('?')
    return FFMPEG_CONTAINER_EXTENSIONS.any { checkTarget.endsWith(it) }
  }

  companion object {
    private val FFMPEG_CONTAINER_EXTENSIONS =
      listOf(
        ".avi",
        ".wmv",
        ".asf",
        ".rmvb",
        ".rm",
        ".vob",
        ".mpg",
        ".mpeg",
        ".m2ts",
        ".mts",
        ".divx",
        ".flv",
        ".f4v",
        ".mxf",
        ".3g2",
        ".wma",
        ".ac3",
        ".eac3",
        ".dts",
        ".mka",
        ".aiff",
      )

    private val FFMPEG_CONTAINER_MIMES =
      setOf(
        "video/x-msvideo",
        "video/avi",
        "video/msvideo",
        "video/x-ms-wmv",
        "video/x-ms-asf",
        "application/vnd.ms-asf",
        "application/vnd.rn-realmedia",
        "application/vnd.rn-realmedia-vbr",
        "video/mpeg",
        "video/mp2p",
        "video/mp2t",
        "video/x-flv",
        "video/divx",
        "audio/x-ms-wma",
        "audio/ac3",
        "audio/eac3",
        "audio/vnd.dts",
        "audio/vnd.dts.hd",
      )
  }
}

class PlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    // Decoder preference is read once when the playback service starts (cheap DataStore read).
    val startupSettings =
      runCatching {
          runBlocking {
            (application as EncodalApplication).container.playerPreferences.settingsFlow.first()
          }
        }
        .getOrNull()
    val decoderMode = startupSettings?.decoderMode ?: DecoderMode.HW_PLUS
    val ffmpegAvailable = runCatching { FfmpegLibrary.isAvailable() }.getOrDefault(false)

    val codecSelector =
      MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val all =
          MediaCodecSelector.DEFAULT.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder,
          )
        val activeMode = DecoderOverride.mode ?: decoderMode

        // Route compressed audio through FFmpeg in HW+ / SW / fallback modes so buggy OEM/c2
        // AAC decoders never hang at 0:00, and multi-channel AC3/DTS/TrueHD/ALAC play natively.
        if (mimeType.startsWith("audio/")) {
          if (
            ffmpegAvailable &&
              FfmpegLibrary.supportsFormat(mimeType) &&
              (AudioDecoderOverride.softwareFirst || activeMode != DecoderMode.HW)
          ) {
            return@MediaCodecSelector emptyList()
          }
          if (AudioDecoderOverride.softwareFirst) {
            return@MediaCodecSelector all.sortedBy { if (it.softwareOnly) 0 else 1 }
          }
          return@MediaCodecSelector when (activeMode) {
            DecoderMode.HW -> all.filter { !it.softwareOnly }.ifEmpty { all }
            DecoderMode.SW -> all.sortedBy { if (it.softwareOnly) 0 else 1 }
            DecoderMode.HW_PLUS -> all.sortedBy { if (it.softwareOnly) 1 else 0 }
          }
        }

        when (activeMode) {
          DecoderMode.HW -> all.filter { !it.softwareOnly }.ifEmpty { all }
          DecoderMode.SW -> {
            if (ffmpegAvailable && FfmpegLibrary.supportsFormat(mimeType)) {
              emptyList()
            } else {
              all.filter { it.softwareOnly }.ifEmpty { all }
            }
          }
          DecoderMode.HW_PLUS -> all.sortedBy { if (it.softwareOnly) 1 else 0 }
        }
      }

    val renderersFactory =
      (if (ffmpegAvailable) {
          NextRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        } else {
          DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
        })
        .setMediaCodecSelector(codecSelector)
        .setEnableDecoderFallback(true)

    // Prioritize time thresholds over byte size so large or poorly-interleaved MP4s never hit a
    // byte ceiling with only a few ms of audio buffered (which caused infinite BUFFERING stalls).
    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          /* minBufferMs = */ 15_000,
          /* maxBufferMs = */ 60_000,
          /* bufferForPlaybackMs = */ 500,
          /* bufferForPlaybackAfterRebufferMs = */ 1_500,
        )
        .setTargetBufferBytes(192 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    val audioAttributes =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()

    val httpFactory =
      DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)
        .setUserAgent("VLC/3.0.20 LibVLC/3.0.20 (EncodalPlayer)")
    val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
    val extractors =
      DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)
        // Converted/downloaded MP4s often carry bad edit lists that stall playback at 0:00.
        .setMp4ExtractorFlags(androidx.media3.extractor.mp4.Mp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS)
        .setFragmentedMp4ExtractorFlags(
          androidx.media3.extractor.mp4.FragmentedMp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS
        )
        .setTsExtractorFlags(
          DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS or
            DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
        )
    val defaultMediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractors)
    val ffmpegMediaSourceFactory =
      if (ffmpegAvailable) FfmpegMediaSourceFactory(dataSourceFactory) else null
    val mediaSourceFactory =
      EncodalMediaSourceFactory(defaultMediaSourceFactory, ffmpegMediaSourceFactory)

    val trackSelector =
      DefaultTrackSelector(this).apply {
        setParameters(
          buildUponParameters()
            .setExceedRendererCapabilitiesIfNecessary(true)
            .setAllowVideoMixedMimeTypeAdaptiveness(true)
            .setAllowVideoNonSeamlessAdaptiveness(true)
        )
      }

    val player =
      ExoPlayer.Builder(this, renderersFactory)
        .setMediaSourceFactory(mediaSourceFactory)
        .setTrackSelector(trackSelector)
        .setLoadControl(loadControl)
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .setReleaseTimeoutMs(15_000)
        .setDetachSurfaceTimeoutMs(15_000)
        .build()
        .also {
          it.setSeekParameters(SeekParameters.CLOSEST_SYNC)
          it.skipSilenceEnabled = startupSettings?.skipSilence == true
        }

    // If Android refuses audio focus when playback starts, the player silently stays paused.
    // Play anyway by switching focus handling off for that session.
    var startedPlaying = false
    player.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          if (isPlaying) startedPlaying = true
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          when (playbackState) {
            Player.STATE_READY -> PlaybackProgress.settled = true
            Player.STATE_IDLE -> PlaybackProgress.settled = false
            else -> {}
          }
        }

        override fun onPositionDiscontinuity(
          oldPosition: Player.PositionInfo,
          newPosition: Player.PositionInfo,
          reason: Int,
        ) {
          if (reason == Player.DISCONTINUITY_REASON_SEEK ||
              reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
            PlaybackProgress.settled = false
          }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          startedPlaying = false
          PlaybackProgress.settled = false
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS &&
              !startedPlaying) {
            player.setAudioAttributes(audioAttributes, false)
            player.play()
          }
        }
      }
    )

    PlayerSessionBridge.updateAudioSessionId(player.audioSessionId)

    player.addAnalyticsListener(
      object : AnalyticsListener {
        override fun onAudioSessionIdChanged(
          eventTime: AnalyticsListener.EventTime,
          audioSessionId: Int,
        ) {
          PlayerSessionBridge.updateAudioSessionId(audioSessionId)
        }

        override fun onVideoDecoderInitialized(
          eventTime: AnalyticsListener.EventTime,
          decoderName: String,
          initializedTimestampMs: Long,
          initializationDurationMs: Long,
        ) {
          val isSoftware =
            decoderName.startsWith("ffmpeg", ignoreCase = true) ||
              decoderName.contains("libdav1d", ignoreCase = true) ||
              decoderName.contains("c2.android", ignoreCase = true) ||
              decoderName.contains("OMX.google", ignoreCase = true)
          val activeMode = DecoderOverride.mode ?: decoderMode
          val badge =
            when {
              isSoftware -> "SW"
              activeMode == DecoderMode.HW -> "HW"
              else -> "HW+"
            }
          PlayerSessionBridge.updateVideoDecoder(badge)
        }

        override fun onAudioDecoderInitialized(
          eventTime: AnalyticsListener.EventTime,
          decoderName: String,
          initializedTimestampMs: Long,
          initializationDurationMs: Long,
        ) {
          PlayerSessionBridge.updateAudioDecoder(decoderName)
        }
      }
    )

    val sessionActivityPendingIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )

    mediaSession =
      MediaSession.Builder(this, player)
        .setSessionActivity(sessionActivityPendingIntent)
        .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
    mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }
}
