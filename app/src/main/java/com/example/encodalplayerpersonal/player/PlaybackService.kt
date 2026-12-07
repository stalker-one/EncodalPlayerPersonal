package com.example.encodalplayerpersonal.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.encodalplayerpersonal.EncodalApplication
import com.example.encodalplayerpersonal.MainActivity
import com.example.encodalplayerpersonal.data.local.DecoderMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Lets the player switch to software decoding for the current session after a decoder failure. */
object DecoderOverride {
  @Volatile var mode: DecoderMode? = null
}

/** Some phones hang on their hardware AAC decoder; this switches audio to the software one. */
object AudioDecoderOverride {
  @Volatile var softwareFirst: Boolean = false
}

object PlayerSessionBridge {
  private val _audioSessionId = MutableStateFlow(0)
  val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

  private val _videoDecoderName = MutableStateFlow("HW")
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

    val codecSelector =
      MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val all =
          MediaCodecSelector.DEFAULT.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder,
          )
        if (mimeType.startsWith("audio/") && AudioDecoderOverride.softwareFirst) {
          return@MediaCodecSelector all.sortedBy { if (it.softwareOnly) 0 else 1 }
        }
        when (DecoderOverride.mode ?: decoderMode) {
          DecoderMode.HW -> all.filter { !it.softwareOnly }.ifEmpty { all }
          DecoderMode.SW -> all.sortedBy { if (it.softwareOnly) 0 else 1 }
          DecoderMode.HW_PLUS -> all
        }
      }

    val renderersFactory =
      DefaultRenderersFactory(this)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
        .setMediaCodecSelector(codecSelector)
        .setEnableDecoderFallback(true)

    // Faster start and quicker recovery after seeks, with enough buffer for network streams.
    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          /* minBufferMs = */ 20_000,
          /* maxBufferMs = */ 600_000,
          // 4K / high-bitrate streams need a real cushion before starting, or they stall right away.
          /* bufferForPlaybackMs = */ 1_000,
          /* bufferForPlaybackAfterRebufferMs = */ 2_500,
        )
        // Byte-bound instead of time-bound so far-interleaved audio is still reached.
        .setTargetBufferBytes(96 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

    val audioAttributes =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()

    // Network access like a desktop player: follow http<->https redirects, generous timeouts and a
    // VLC-style user agent (some HLS/CDN hosts reject unknown agents).
    val httpFactory =
      DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)
        .setUserAgent("VLC/3.0.20 LibVLC/3.0.20 (EncodalPlayer)")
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
    val mediaSourceFactory =
      DefaultMediaSourceFactory(DefaultDataSource.Factory(this, httpFactory), extractors)

    // Let adaptive streams (HLS/DASH) use the best quality the device can actually decode, and fall
    // back to a lower rendition rather than failing when a codec profile is not supported.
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
        // Slow codec init / surface changes on some phones used to trip the default 2s timeouts.
        .setReleaseTimeoutMs(15_000)
        .setDetachSurfaceTimeoutMs(15_000)
        .build()
        // Snap seeks to the nearest keyframe: scrubbing and double-tap seeks respond instantly.
        .also {
          it.setSeekParameters(SeekParameters.CLOSEST_SYNC)
          it.skipSilenceEnabled = startupSettings?.skipSilence == true
        }

    // If Android refuses audio focus when playback starts, the player silently stays paused.
    // Play anyway (like VLC) by switching focus handling off for that session.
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

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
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
          val badge =
            if (decoderName.contains("c2.android", ignoreCase = true) ||
                decoderName.contains("OMX.google", ignoreCase = true)) {
              "SW"
            } else {
              "HW+"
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
