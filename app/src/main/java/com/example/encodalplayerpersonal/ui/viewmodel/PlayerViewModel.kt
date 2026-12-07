package com.example.encodalplayerpersonal.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.encodalplayerpersonal.data.local.AspectMode
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.data.local.PlayerPreferences
import com.example.encodalplayerpersonal.data.local.PlayerSettings
import com.example.encodalplayerpersonal.data.repository.MediaRepository
import com.example.encodalplayerpersonal.player.EqualizerManager
import com.example.encodalplayerpersonal.player.EqualizerUiState
import com.example.encodalplayerpersonal.player.PlaybackService
import com.example.encodalplayerpersonal.player.PlayerSessionBridge
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrackOption(
  val groupIndex: Int,
  val trackIndex: Int,
  val label: String,
  val language: String?,
  val isSelected: Boolean,
  val tracksGroup: Tracks.Group,
)

data class PlayerUiState(
  val currentEntry: MediaEntryEntity? = null,
  val queue: List<MediaEntryEntity> = emptyList(),
  val currentIndex: Int = 0,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val stalled: Boolean = false,
  val audioBlocked: Boolean = false,
  val stallInfo: String = "",
  val repairing: Boolean = false,
  val repairProgress: Float = 0f,
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val bufferedPositionMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val repeatMode: Int = Player.REPEAT_MODE_OFF,
  val shuffleEnabled: Boolean = false,
  /** A–B repeat: both set = looping that span; only A set = waiting for B. */
  val abLoopStartMs: Long? = null,
  val abLoopEndMs: Long? = null,
  val aspectMode: AspectMode = AspectMode.FIT,
  val isLocked: Boolean = false,
  val isLandscape: Boolean = false,
  val showControls: Boolean = true,
  val showRemainingTime: Boolean = false,
  val backgroundPlayEnabled: Boolean = false,
  val subtitleTexts: List<String> = emptyList(),
  val subtitlesEnabled: Boolean = true,
  val audioTracks: List<TrackOption> = emptyList(),
  val subtitleTracks: List<TrackOption> = emptyList(),
  val decoderBadge: String = "HW+",
  val videoResolution: String = "",
  val videoCodec: String = "",
  val audioCodec: String = "",
  val frameRate: Float = 0f,
  val sleepTimerMinutes: Int? = null,
  val sleepTimerSecondsLeft: Int = 0,
  val sleepAtEndOfMedia: Boolean = false,
  val equalizerState: EqualizerUiState = EqualizerUiState(),
  val settings: PlayerSettings = PlayerSettings.Default,
  val errorMessage: String? = null,
  val statusToast: String? = null,
)

/**
 * Playback progress lives in its own flow so the 4x/second position tick only recomposes the seek
 * bar, not the whole player screen (the main source of UI lag during playback).
 */
data class PlaybackPosition(
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val bufferedMs: Long = 0L,
)

@OptIn(UnstableApi::class)
class PlayerViewModel(
  private val application: Application,
  private val repository: MediaRepository,
  private val preferences: PlayerPreferences,
) : ViewModel() {

  private val _uiState = MutableStateFlow(PlayerUiState())
  val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

  private val _playerFlow = MutableStateFlow<Player?>(null)
  val playerFlow: StateFlow<Player?> = _playerFlow.asStateFlow()

  private val _position = MutableStateFlow(PlaybackPosition())
  val positionFlow: StateFlow<PlaybackPosition> = _position.asStateFlow()

  /** Bumped on every loadPlayback so a slow queue build never overwrites a newer request. */
  private var loadGeneration = 0

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var controller: MediaController? = null
  private val equalizerManager = EqualizerManager()

  private var pendingLoadRequest: (() -> Unit)? = null
  private var progressJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var statusToastJob: Job? = null
  private var bufferingWatchdogJob: Job? = null

  private val ffmpegDemuxFallbackTried = mutableSetOf<String>()
  private val swFallbackTried = mutableSetOf<String>()
  private val videoOnlyTried = mutableSetOf<String>()

  private val playerListener =
    object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) bufferingWatchdogJob?.cancel()
        _uiState.update {
          it.copy(
            isPlaying = isPlaying,
            stalled = if (isPlaying) false else it.stalled,
          )
        }
        if (!isPlaying) persistCurrentProgress()
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        _uiState.update {
          it.copy(
            isBuffering = playbackState == Player.STATE_BUFFERING,
            durationMs = controller?.duration?.coerceAtLeast(0L) ?: it.durationMs,
          )
        }
        if (playbackState == Player.STATE_BUFFERING && controller?.playWhenReady == true) {
          scheduleBufferingWatchdog()
        } else {
          bufferingWatchdogJob?.cancel()
        }
        if (playbackState == Player.STATE_ENDED) {
          persistCurrentProgress(resetToStart = true)
          if (_uiState.value.sleepAtEndOfMedia) {
            controller?.pause()
            cancelSleepTimer()
            showToast("Sleep timer paused playback")
          }
        }
      }

      override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (playWhenReady && controller?.playbackState == Player.STATE_BUFFERING) {
          scheduleBufferingWatchdog()
        } else if (!playWhenReady) {
          bufferingWatchdogJob?.cancel()
        }
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        bufferingWatchdogJob?.cancel()
        val idx = controller?.currentMediaItemIndex ?: 0
        val queue = _uiState.value.queue
        val entry = queue.getOrNull(idx)
        // Never carry a video-only mute from a prior item into the newly selected media.
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
          enableAudioTrack()
          _uiState.update {
            it.copy(
              currentIndex = idx,
              currentEntry = entry ?: it.currentEntry,
              durationMs = controller?.duration?.coerceAtLeast(0L) ?: 0L,
              errorMessage = null,
              stalled = false,
              audioBlocked = false,
              stallInfo = "",
            )
          }
        } else {
          _uiState.update {
            it.copy(
              currentIndex = idx,
              currentEntry = entry ?: it.currentEntry,
              durationMs = controller?.duration?.coerceAtLeast(0L) ?: 0L,
              errorMessage = null,
            )
          }
        }
        if (controller?.playbackState == Player.STATE_BUFFERING && controller?.playWhenReady == true) {
          scheduleBufferingWatchdog()
        }
        if (_uiState.value.sleepAtEndOfMedia && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
          controller?.pause()
          cancelSleepTimer()
          showToast("Sleep timer paused playback")
        }
      }

      override fun onTracksChanged(tracks: Tracks) {
        parseTracks(tracks)
      }

      override fun onCues(cueGroup: CueGroup) {
        val texts = cueGroup.cues.mapNotNull { it.text?.toString()?.trim() }.filter { it.isNotEmpty() }
        _uiState.update { it.copy(subtitleTexts = texts) }
      }

      override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
          _uiState.update { it.copy(videoResolution = "${videoSize.width} × ${videoSize.height}") }
        }
      }

      override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        _uiState.update { it.copy(playbackSpeed = playbackParameters.speed) }
      }

      override fun onRepeatModeChanged(repeatMode: Int) {
        _uiState.update { it.copy(repeatMode = repeatMode) }
      }

      override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
      }

      override fun onPlayerError(error: PlaybackException) {
        bufferingWatchdogJob?.cancel()
        if (retryTimeoutOnce(error)) return
        if (retryWithFfmpegSource(error)) return
        if (retryWithSoftwareDecoder(error)) return
        if (retryWithOtherFormat(error)) return
        _uiState.update {
          it.copy(isBuffering = false, errorMessage = friendlyError(error))
        }
      }
    }

  init {
    observePreferences()
    observeDecoderAndAudioSession()
    startProgressTicker()
    // Pre-warm: bind to the playback service at app start so the first play has no cold-start wait.
    ensureControllerConnected()
  }

  private fun ensureControllerConnected() {
    if (controller != null || controllerFuture != null) return
    val sessionToken =
      SessionToken(application, ComponentName(application, PlaybackService::class.java))
    val future = MediaController.Builder(application, sessionToken).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        try {
          val mc = future.get()
          controller = mc
          _playerFlow.value = mc
          mc.addListener(playerListener)
          pendingLoadRequest?.invoke()
          pendingLoadRequest = null
        } catch (e: Exception) {
          controllerFuture = null
          _uiState.update {
            it.copy(errorMessage = "Playback service unavailable: ${e.localizedMessage}")
          }
        }
      },
      ContextCompat.getMainExecutor(application),
    )
  }

  private fun observePreferences() {
    viewModelScope.launch {
      preferences.settingsFlow.collect { settings ->
        _uiState.update { state ->
          state.copy(
            settings = settings,
            backgroundPlayEnabled = settings.backgroundPlayEnabled,
            aspectMode =
              if (state.currentEntry == null) settings.defaultAspectMode else state.aspectMode,
          )
        }
      }
    }
  }

  private var pendingEqSession = 0

  fun prepareEqualizer() = attachPendingEqualizer()

  private fun attachPendingEqualizer() {
    val sessionId = pendingEqSession
    if (sessionId <= 0) return
    val eqState = equalizerManager.attachToAudioSession(sessionId)
    _uiState.update { it.copy(equalizerState = eqState) }
  }

  private fun observeDecoderAndAudioSession() {
    viewModelScope.launch {
      PlayerSessionBridge.videoDecoderName.collect { badge ->
        _uiState.update { it.copy(decoderBadge = badge) }
      }
    }
    viewModelScope.launch {
      PlayerSessionBridge.audioSessionId.collect { sessionId ->
        pendingEqSession = sessionId
        // Audio effects are attached on demand (when the equalizer is opened), never during start-up.
      }
    }
  }

  private fun startProgressTicker() {
    progressJob?.cancel()
    progressJob =
      viewModelScope.launch {
        var tickCount = 0
        while (true) {
          val mc = controller
          if (mc == null || !mc.isPlaying) {
            delay(500L)
            continue
          }
          delay(250L)
          val pos = mc.currentPosition.coerceAtLeast(0L)
          val dur = mc.duration.coerceAtLeast(0L)
          val buf = mc.bufferedPosition.coerceAtLeast(0L)
          val loopEnd = _uiState.value.abLoopEndMs
          val loopStart = _uiState.value.abLoopStartMs
          if (loopEnd != null && loopStart != null && pos >= loopEnd) {
            mc.seekTo(loopStart)
          }
          val next = PlaybackPosition(pos, dur, buf)
          if (_position.value != next) _position.value = next
          tickCount++
          if (tickCount % 16 == 0 && mc.isPlaying) {
            persistCurrentProgress()
          }
        }
      }
  }

  private fun enableAudioTrack() {
    val mc = controller ?: return
    if (mc.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO)) {
      mc.trackSelectionParameters =
        mc.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false).build()
    }
  }

  private fun isAdaptiveStreamItem(item: MediaItem): Boolean {
    val uriStr = item.localConfiguration?.uri?.toString()?.lowercase().orEmpty()
    val mime = item.localConfiguration?.mimeType?.lowercase().orEmpty()
    return uriStr.startsWith("rtsp://") ||
      uriStr.contains(".m3u8") ||
      uriStr.contains(".mpd") ||
      uriStr.contains(".ism") ||
      mime.contains("mpegurl") ||
      mime.contains("dash+xml") ||
      mime.contains("ms-sstr")
  }

  /**
   * Watches any buffering state across initial load, Next/Prev skips, queue picks, and seeks.
   * Escalates cleanly: FFmpeg demuxer + FFmpeg audio -> SW video + FFmpeg audio -> video-only.
   */
  private fun scheduleBufferingWatchdog() {
    bufferingWatchdogJob?.cancel()
    bufferingWatchdogJob =
      viewModelScope.launch {
        val mcStart = controller ?: return@launch
        val startItem = mcStart.currentMediaItem ?: return@launch
        val itemId = startItem.mediaId.ifBlank { startItem.localConfiguration?.uri?.toString().orEmpty() }
        val isHttp =
          startItem.localConfiguration?.uri?.scheme?.let {
            it.equals("http", true) || it.equals("https", true) || it.equals("rtsp", true)
          } == true
        var lastPos = mcStart.currentPosition.coerceAtLeast(0L)
        val initialWaitMs = if (isHttp) 5500L else 3200L

        while (true) {
          delay(initialWaitMs)
          val mc = controller ?: return@launch
          val curItem = mc.currentMediaItem ?: return@launch
          val curId = curItem.mediaId.ifBlank { curItem.localConfiguration?.uri?.toString().orEmpty() }
          if (curId != itemId) return@launch
          if (_uiState.value.repairing || _uiState.value.errorMessage != null) return@launch
          if (!mc.playWhenReady || mc.playbackState != Player.STATE_BUFFERING || mc.isPlaying) {
            return@launch
          }
          val curPos = mc.currentPosition.coerceAtLeast(0L)
          if (kotlin.math.abs(curPos - lastPos) > 450L) {
            lastPos = curPos
            continue
          }

          val idx = mc.currentMediaItemIndex
          // Step 1: Switch non-adaptive files to FFmpeg libavformat demuxer + FFmpeg audio.
          if (
            !isAdaptiveStreamItem(curItem) &&
              curItem.localConfiguration?.customCacheKey != com.example.encodalplayerpersonal.player.FFMPEG_SOURCE_KEY &&
              ffmpegDemuxFallbackTried.add(itemId)
          ) {
            com.example.encodalplayerpersonal.player.AudioDecoderOverride.softwareFirst = true
            enableAudioTrack()
            mc.replaceMediaItem(
              idx,
              curItem.buildUpon()
                .setCustomCacheKey(com.example.encodalplayerpersonal.player.FFMPEG_SOURCE_KEY)
                .build(),
            )
            mc.prepare()
            mc.seekTo(idx, curPos)
            mc.play()
            showToast("Switching to FFmpeg playback")
            return@launch
          }

          // Step 2: Try software video + FFmpeg audio at the same spot.
          if (swFallbackTried.add(itemId)) {
            com.example.encodalplayerpersonal.player.AudioDecoderOverride.softwareFirst = true
            com.example.encodalplayerpersonal.player.DecoderOverride.mode =
              com.example.encodalplayerpersonal.data.local.DecoderMode.SW
            enableAudioTrack()
            mc.stop()
            mc.prepare()
            mc.seekTo(idx, curPos)
            mc.play()
            showToast("Switching to SW decoder")
            return@launch
          }

          // Step 3: Last resort — report stall diagnostic & try video-only so picture plays.
          val state =
            when (mc.playbackState) {
              Player.STATE_IDLE -> "IDLE"
              Player.STATE_BUFFERING -> "BUFFERING"
              Player.STATE_READY -> "READY"
              else -> "ENDED"
            }
          _uiState.update {
            it.copy(
              stalled = true,
              stallInfo =
                "state=$state playWhenReady=${mc.playWhenReady} suppression=${mc.playbackSuppressionReason} " +
                  "loading=${mc.isLoading} buffered=${mc.bufferedPosition} dur=${mc.duration} " +
                  "audioDec=${PlayerSessionBridge.audioDecoderName.value.ifBlank { "none" }}",
            )
          }
          if (videoOnlyTried.add(itemId)) {
            startVideoOnly()
          }
          return@launch
        }
      }
  }

  fun loadPlayback(
    mediaId: Long,
    directUri: String?,
    titleHint: String?,
    playlistId: Long,
  ) {
    val generation = ++loadGeneration
    bufferingWatchdogJob?.cancel()
    viewModelScope.launch {
      val settings = preferences.settingsFlow.first()
      val targetEntry =
        when {
          mediaId > 0L -> repository.getMediaById(mediaId)
          !directUri.isNullOrBlank() -> repository.ensureDirectUriEntry(directUri, titleHint)
          else -> null
        }
      if (generation != loadGeneration) return@launch

      if (targetEntry == null) {
        _uiState.update { it.copy(errorMessage = "Media item could not be loaded.") }
        return@launch
      }

      val resumePos =
        if (settings.resumePlayback && targetEntry.lastPositionMs > 2000L &&
            (targetEntry.durationMs <= 0L || targetEntry.lastPositionMs < targetEntry.durationMs - 4000L)) {
          targetEntry.lastPositionMs
        } else {
          0L
        }

      _uiState.update {
        it.copy(
          queue = listOf(targetEntry),
          currentIndex = 0,
          currentEntry = targetEntry,
          aspectMode = settings.defaultAspectMode,
          playbackSpeed = settings.defaultPlaybackSpeed,
          errorMessage = null,
          stalled = false,
          audioBlocked = false,
          stallInfo = "",
          repairing = false,
          showControls = true,
          abLoopStartMs = null,
          abLoopEndMs = null,
        )
      }
      _position.value = PlaybackPosition(resumePos, targetEntry.durationMs.coerceAtLeast(0L), 0L)

      val startPlayback: (MediaController) -> Unit = { mc ->
        com.example.encodalplayerpersonal.player.DecoderOverride.mode = null
        com.example.encodalplayerpersonal.player.AudioDecoderOverride.softwareFirst =
          settings.decoderMode != com.example.encodalplayerpersonal.data.local.DecoderMode.HW
        enableAudioTrack()
        mc.setMediaItems(listOf(buildMediaItem(targetEntry)), 0, resumePos)
        mc.setPlaybackSpeed(settings.defaultPlaybackSpeed)
        mc.prepare()
        mc.play()
        scheduleBufferingWatchdog()
        if (resumePos > 0L) {
          showToast("Resumed from ${com.example.encodalplayerpersonal.util.formatDuration(resumePos)}")
        }
      }

      val mc0 = controller
      if (mc0 != null) {
        startPlayback(mc0)
      } else {
        pendingLoadRequest = { controller?.let(startPlayback) }
        ensureControllerConnected()
      }

      // Step 2: build the real queue in the background, then splice the siblings in around the
      // item that is already playing (no restart, no rebuffer).
      val allMedia = repository.allMedia.first()
      val queueList: List<MediaEntryEntity> =
        if (playlistId > 0L) {
          val playlists = repository.playlistsWithItems.first()
          val playlistItems = playlists.firstOrNull { it.playlist.id == playlistId }?.items
          if (!playlistItems.isNullOrEmpty()) playlistItems else listOf(targetEntry)
        } else if (!directUri.isNullOrBlank() &&
          com.example.encodalplayerpersonal.util.PendingQueue.siblings.any { it.contentUri == directUri }) {
          val sib = com.example.encodalplayerpersonal.util.PendingQueue.siblings
          sib.map { f -> if (f.contentUri == directUri) targetEntry else f.toMediaEntryEntity() }
        } else {
          val sameGroup =
            if (targetEntry.isStream) allMedia.filter { it.isStream }
            else allMedia.filter { it.folderName == targetEntry.folderName }
          if (sameGroup.any { it.id == targetEntry.id }) sameGroup else listOf(targetEntry)
        }
      if (generation != loadGeneration || queueList.size <= 1) return@launch
      val startIndex = queueList.indexOfFirst { it.id == targetEntry.id }.coerceAtLeast(0)

      val splice: (MediaController) -> Unit = { mc ->
        if (generation == loadGeneration && mc.mediaItemCount == 1) {
          val before = queueList.take(startIndex).map { buildMediaItem(it) }
          val after = queueList.drop(startIndex + 1).map { buildMediaItem(it) }
          _uiState.update { it.copy(queue = queueList, currentIndex = startIndex) }
          if (before.isNotEmpty()) mc.addMediaItems(0, before)
          if (after.isNotEmpty()) mc.addMediaItems(after)
        }
      }
      val mc1 = controller
      if (mc1 != null) {
        splice(mc1)
      } else {
        val previous = pendingLoadRequest
        pendingLoadRequest = {
          previous?.invoke()
          controller?.let(splice)
        }
      }
    }
  }

  /** How many alternative stream formats (HLS, DASH, SmoothStreaming) were tried per media id. */
  private val formatRetries = mutableMapOf<String, Int>()

  private fun retryWithFfmpegSource(error: PlaybackException): Boolean {
    val mc = controller ?: return false
    val item = mc.currentMediaItem ?: return false
    if (isAdaptiveStreamItem(item)) return false
    if (item.localConfiguration?.customCacheKey == com.example.encodalplayerpersonal.player.FFMPEG_SOURCE_KEY) {
      return false
    }
    val recoverable =
      error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
        error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
    if (!recoverable) return false
    val key = item.mediaId.ifBlank { item.localConfiguration?.uri?.toString().orEmpty() }
    if (!ffmpegDemuxFallbackTried.add(key)) return false

    com.example.encodalplayerpersonal.player.AudioDecoderOverride.softwareFirst = true
    enableAudioTrack()
    val index = mc.currentMediaItemIndex
    val position = mc.currentPosition.coerceAtLeast(0L)
    _uiState.update { it.copy(errorMessage = null, stalled = false, audioBlocked = false) }
    mc.replaceMediaItem(
      index,
      item.buildUpon()
        .setCustomCacheKey(com.example.encodalplayerpersonal.player.FFMPEG_SOURCE_KEY)
        .build(),
    )
    mc.prepare()
    mc.seekTo(index, position)
    mc.play()
    showToast("Retrying with FFmpeg engine")
    return true
  }

  /**
   * A network URL with no recognisable extension (e.g. /live/stream?id=7) may be HLS, DASH or
   * SmoothStreaming rather than a plain file. Try each in turn before giving up.
   */
  private fun retryWithOtherFormat(error: PlaybackException): Boolean {
    val mc = controller ?: return false
    val item = mc.currentMediaItem ?: return false
    val formatProblem =
      error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
        error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
        error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED
    if (!formatProblem) return false
    val uri = item.localConfiguration?.uri?.toString().orEmpty()
    if (!uri.startsWith("http", ignoreCase = true)) return false
    val candidates = listOf(MimeTypes.APPLICATION_M3U8, MimeTypes.APPLICATION_MPD, MimeTypes.APPLICATION_SS)
    val tried = formatRetries[item.mediaId] ?: 0
    if (tried >= candidates.size) return false
    formatRetries[item.mediaId] = tried + 1
    val index = mc.currentMediaItemIndex
    val position = mc.currentPosition.coerceAtLeast(0L)
    mc.replaceMediaItem(index, item.buildUpon().setMimeType(candidates[tried]).setCustomCacheKey(null).build())
    mc.prepare()
    mc.seekTo(index, position)
    mc.play()
    return true
  }

  /** Re-muxes the current file into a clean interleaved MP4 and plays that copy with FFmpeg. */
  fun repairAndPlay() {
    val mc = controller ?: return
    val item = mc.currentMediaItem ?: return
    val uri = item.localConfiguration?.uri ?: return
    if (uri.scheme == "http" || uri.scheme == "https" || uri.scheme == "rtsp") {
      showToast("Repair works on files stored on this phone")
      return
    }
    val index = mc.currentMediaItemIndex
    val position = mc.currentPosition.coerceAtLeast(0L)
    bufferingWatchdogJob?.cancel()
    _uiState.update { it.copy(repairing = true, repairProgress = 0f, stalled = false, errorMessage = null) }
    mc.pause()
    viewModelScope.launch {
      val dir = java.io.File(application.cacheDir, "repaired")
      val out = java.io.File(dir, "fix_${System.currentTimeMillis()}.mp4")
      val ok =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          com.example.encodalplayerpersonal.util.MediaRepair.repair(application, uri, out) { p ->
            _uiState.update { it.copy(repairProgress = p) }
          }
        }
      _uiState.update { it.copy(repairing = false) }
      if (!ok) {
        _uiState.update { it.copy(errorMessage = "Could not repair this file. [REPAIR_FAILED]") }
        return@launch
      }
      val c = controller ?: return@launch
      com.example.encodalplayerpersonal.player.AudioDecoderOverride.softwareFirst = true
      enableAudioTrack()
      c.replaceMediaItem(
        index,
        item.buildUpon()
          .setUri(Uri.fromFile(out))
          .setCustomCacheKey(com.example.encodalplayerpersonal.player.FFMPEG_SOURCE_KEY)
          .build(),
      )
      c.prepare()
      c.seekTo(index, position)
      c.play()
      _uiState.update { it.copy(audioBlocked = false, stalled = false) }
      delay(6000)
      val c2 = controller ?: return@launch
      if (!c2.isPlaying && c2.currentPosition <= position + 1000L && !_uiState.value.repairing) {
        c2.replaceMediaItem(index, item)
        c2.trackSelectionParameters =
          c2.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        c2.prepare()
        c2.seekTo(index, position)
        c2.play()
        _uiState.update { it.copy(audioBlocked = true) }
        showToast("Could not fix the sound for this file")
      } else {
        showToast("Playing repaired copy")
      }
    }
  }

  init {
    // Earlier builds cached repaired copies; never reuse them.
    runCatching { com.example.encodalplayerpersonal.util.RepairCache.clear(application) }
  }

  /** Video must always play: if audio can't start, play the picture without it and offer a fix. */
  private fun startVideoOnly() {
    val gen = loadGeneration
    viewModelScope.launch {
      val mc = controller ?: return@launch
      mc.trackSelectionParameters =
        mc.trackSelectionParameters.buildUpon()
          .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
          .build()
      mc.play()
      delay(3000)
      if (gen != loadGeneration) return@launch
      if (mc.isPlaying) {
        _uiState.update { it.copy(stalled = false, audioBlocked = true) }
      } else {
        enableAudioTrack()
      }
    }
  }

  private val timeoutRetries = mutableSetOf<String>()

  /** First timeout: simply prepare again (a slow codec start often succeeds the second time). */
  private fun retryTimeoutOnce(error: PlaybackException): Boolean {
    if (error.errorCode != PlaybackException.ERROR_CODE_TIMEOUT) return false
    val mc = controller ?: return false
    val item = mc.currentMediaItem ?: return false
    if (!timeoutRetries.add(item.mediaId)) return false
    val index = mc.currentMediaItemIndex
    val position = mc.currentPosition.coerceAtLeast(0L)
    mc.prepare()
    mc.seekTo(index, position)
    mc.play()
    return true
  }

  /** Lets the user pick HW / HW+ / SW decoding while a video is open; restarts at the same spot. */
  fun switchDecoder(mode: com.example.encodalplayerpersonal.data.local.DecoderMode) {
    com.example.encodalplayerpersonal.player.DecoderOverride.mode = mode
    com.example.encodalplayerpersonal.player.AudioDecoderOverride.softwareFirst =
      (mode != com.example.encodalplayerpersonal.data.local.DecoderMode.HW)
    viewModelScope.launch { preferences.setDecoderMode(mode) }
    val mc = controller ?: return
    val index = mc.currentMediaItemIndex
    val position = mc.currentPosition.coerceAtLeast(0L)
    bufferingWatchdogJob?.cancel()
    enableAudioTrack()
    _uiState.update {
      it.copy(
        errorMessage = null,
        stalled = false,
        audioBlocked = false,
        stallInfo = "",
      )
    }
    mc.stop()
    mc.prepare()
    mc.seekTo(index, position)
    mc.play()
    scheduleBufferingWatchdog()
    showToast("Decoder: ${mode.label}")
  }

  private val decoderRetries = mutableSetOf<String>()

  /** A phone decoder that rejects a file (odd profile/level) often plays fine in software/FFmpeg. */
  private fun retryWithSoftwareDecoder(error: PlaybackException): Boolean {
    val mc = controller ?: return false
    val item = mc.currentMediaItem ?: return false
    val decoderProblem =
      error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
        error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_TIMEOUT
    if (!decoderProblem || !decoderRetries.add(item.mediaId)) return false
    com.example.encodalplayerpersonal.player.DecoderOverride.mode =
      com.example.encodalplayerpersonal.data.local.DecoderMode.SW
    com.example.encodalplayerpersonal.player.AudioDecoderOverride.softwareFirst = true
    enableAudioTrack()
    val index = mc.currentMediaItemIndex
    val position = mc.currentPosition.coerceAtLeast(0L)
    _uiState.update { it.copy(errorMessage = null, stalled = false, audioBlocked = false) }
    mc.stop()
    mc.prepare()
    mc.seekTo(index, position)
    mc.play()
    showToast("Retrying with software decoder")
    return true
  }

  private fun friendlyError(error: PlaybackException): String =
    friendlyErrorBase(error) + " [" + error.errorCodeName + "]" +
      (error.cause?.message?.takeIf { it.isNotBlank() }?.let { "\n" + it.take(160) } ?: "")

  private fun friendlyErrorBase(error: PlaybackException): String =
    when (error.errorCode) {
      PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
        "This phone cannot decode this video (resolution, 10-bit or HDR profile too high). Try Settings > Decoder > SW."
      PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
      PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
      PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ->
        "No decoder is available for this video format. Try Settings > Decoder > HW+ or SW."
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
        "Could not reach the stream. Check your connection."
      PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
        "The server refused this stream (it may need a login or has expired)."
      PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
      PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
        "This file or stream format is not supported."
      else -> error.localizedMessage ?: "Unable to play this media stream or file"
    }

  private fun isFfmpegPreferredMime(mimeType: String): Boolean {
    val mime = mimeType.lowercase()
    return mime == "video/x-msvideo" ||
      mime == "video/avi" ||
      mime == "video/msvideo" ||
      mime == "video/x-ms-wmv" ||
      mime == "video/x-ms-asf" ||
      mime == "application/vnd.ms-asf" ||
      mime == "application/vnd.rn-realmedia" ||
      mime == "application/vnd.rn-realmedia-vbr" ||
      mime == "video/mpeg" ||
      mime == "video/mp2p" ||
      mime == "video/x-flv" ||
      mime == "video/divx" ||
      mime == "audio/x-ms-wma" ||
      mime == "audio/ac3" ||
      mime == "audio/eac3" ||
      mime == "audio/vnd.dts" ||
      mime == "audio/vnd.dts.hd"
  }

  private fun buildMediaItem(entry: MediaEntryEntity, forceFfmpegSource: Boolean = false): MediaItem {
    val builder =
      MediaItem.Builder()
        .setMediaId(entry.id.toString())
        .setUri(Uri.parse(entry.uri))
        .setMediaMetadata(
          MediaMetadata.Builder()
            .setTitle(entry.title)
            .setAlbumTitle(entry.folderName)
            .build()
        )
    if (forceFfmpegSource || (!entry.isStream && isFfmpegPreferredMime(entry.mimeType))) {
      builder.setCustomCacheKey(com.example.encodalplayerpersonal.player.FFMPEG_SOURCE_KEY)
    }
    // Only force a MIME type when it is certain (HLS/DASH/audio). A guessed "video/mp4" for a
    // network URL would stop HLS streams without a .m3u8 extension from being detected.
    val guessedStream = entry.isStream && entry.mimeType == "video/mp4"
    if (entry.mimeType.isNotBlank() && !entry.uri.startsWith("content://") && !guessedStream) {
      builder.setMimeType(entry.mimeType)
    }
    val subUri = entry.subtitleUri
    if (!subUri.isNullOrBlank()) {
      val subMime = inferSubtitleMime(subUri, entry.subtitleLabel)
      val subConfig =
        MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUri))
          .setMimeType(subMime)
          .setLabel(entry.subtitleLabel ?: "External Subtitle")
          .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
          .build()
      builder.setSubtitleConfigurations(listOf(subConfig))
    }
    return builder.build()
  }

  private fun inferSubtitleMime(uriString: String, label: String?): String {
    val target = (label ?: uriString).lowercase()
    return when {
      target.endsWith(".vtt") -> MimeTypes.TEXT_VTT
      target.endsWith(".ass") || target.endsWith(".ssa") -> MimeTypes.TEXT_SSA
      target.endsWith(".ttml") || target.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
      else -> MimeTypes.APPLICATION_SUBRIP
    }
  }

  fun attachExternalSubtitle(uri: Uri) {
    val entry = _uiState.value.currentEntry ?: return
    val mc = controller ?: return
    val currentPos = mc.currentPosition
    val wasPlaying = mc.isPlaying
    val label =
      try {
        application.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
          if (it.moveToFirst()) it.getString(0) else null
        }
      } catch (_: Exception) {
        null
      } ?: "External Subtitle"

    viewModelScope.launch {
      repository.setExternalSubtitle(entry.id, uri.toString(), label)
      val updatedEntry = entry.copy(subtitleUri = uri.toString(), subtitleLabel = label)
      val updatedQueue =
        _uiState.value.queue.map { if (it.id == updatedEntry.id) updatedEntry else it }
      _uiState.update {
        it.copy(
          currentEntry = updatedEntry,
          queue = updatedQueue,
          subtitlesEnabled = true,
        )
      }
      val idx = mc.currentMediaItemIndex
      mc.replaceMediaItem(idx, buildMediaItem(updatedEntry))
      mc.seekTo(idx, currentPos)
      mc.trackSelectionParameters =
        mc.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
      if (wasPlaying) mc.play()
      showToast("Loaded subtitle: $label")
    }
  }

  private fun parseTracks(tracks: Tracks) {
    val audio = mutableListOf<TrackOption>()
    val subs = mutableListOf<TrackOption>()
    var vCodec = ""
    var aCodec = ""
    var fps = 0f

    tracks.groups.forEachIndexed { groupIdx, group ->
      when (group.type) {
        C.TRACK_TYPE_VIDEO -> {
          for (i in 0 until group.length) {
            if (group.isTrackSelected(i)) {
              val fmt = group.getTrackFormat(i)
              vCodec = fmt.sampleMimeType?.substringAfter('/')?.uppercase() ?: ""
              if (fmt.frameRate > 0f) fps = fmt.frameRate
            }
          }
        }
        C.TRACK_TYPE_AUDIO -> {
          for (i in 0 until group.length) {
            val fmt = group.getTrackFormat(i)
            val selected = group.isTrackSelected(i)
            if (selected) {
              aCodec = fmt.sampleMimeType?.substringAfter('/')?.uppercase() ?: ""
            }
            val lang = fmt.language?.uppercase()
            val channels =
              if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
            val label =
              listOfNotNull(
                fmt.label ?: "Audio Track ${audio.size + 1}",
                lang,
                channels.ifBlank { null },
              ).joinToString(" • ")
            audio += TrackOption(groupIdx, i, label, fmt.language, selected, group)
          }
        }
        C.TRACK_TYPE_TEXT -> {
          for (i in 0 until group.length) {
            val fmt = group.getTrackFormat(i)
            val selected = group.isTrackSelected(i)
            val label =
              listOfNotNull(
                fmt.label ?: "Subtitle ${subs.size + 1}",
                fmt.language?.uppercase(),
              ).joinToString(" • ")
            subs += TrackOption(groupIdx, i, label, fmt.language, selected, group)
          }
        }
      }
    }

    _uiState.update {
      it.copy(
        audioTracks = audio,
        subtitleTracks = subs,
        videoCodec = vCodec.ifBlank { it.videoCodec },
        audioCodec = aCodec.ifBlank { it.audioCodec },
        frameRate = if (fps > 0f) fps else it.frameRate,
      )
    }
  }

  fun selectAudioTrack(option: TrackOption) {
    val mc = controller ?: return
    val params =
      mc.trackSelectionParameters
        .buildUpon()
        .setOverrideForType(TrackSelectionOverride(option.tracksGroup.mediaTrackGroup, option.trackIndex))
        .build()
    mc.trackSelectionParameters = params
    showToast("Audio: ${option.label}")
  }

  fun selectSubtitleTrack(option: TrackOption?) {
    val mc = controller ?: return
    if (option == null) {
      mc.trackSelectionParameters =
        mc.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
      _uiState.update { it.copy(subtitlesEnabled = false, subtitleTexts = emptyList()) }
      showToast("Subtitles Off")
    } else {
      mc.trackSelectionParameters =
        mc.trackSelectionParameters
          .buildUpon()
          .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
          .setOverrideForType(TrackSelectionOverride(option.tracksGroup.mediaTrackGroup, option.trackIndex))
          .build()
      _uiState.update { it.copy(subtitlesEnabled = true) }
      showToast("Subtitles: ${option.label}")
    }
  }

  fun togglePlayPause() {
    val mc = controller ?: return
    if (mc.playWhenReady && mc.playbackState != Player.STATE_ENDED) mc.pause() else mc.play()
  }

  fun seekTo(positionMs: Long) {
    val mc = controller ?: return
    val clamped = positionMs.coerceIn(0L, mc.duration.coerceAtLeast(0L))
    mc.seekTo(clamped)
    _position.update { it.copy(positionMs = clamped) }
  }

  fun seekBy(deltaMs: Long) {
    val mc = controller ?: return
    val target = (mc.currentPosition + deltaMs).coerceIn(0L, mc.duration.coerceAtLeast(0L))
    mc.seekTo(target)
    _position.update { it.copy(positionMs = target) }
  }

  fun playNext() {
    val mc = controller ?: return
    if (mc.hasNextMediaItem()) {
      persistCurrentProgress()
      mc.seekToNextMediaItem()
      mc.play()
    }
  }

  fun playPrevious() {
    val mc = controller ?: return
    if (mc.currentPosition > 5000L || !mc.hasPreviousMediaItem()) {
      mc.seekTo(0L)
    } else {
      persistCurrentProgress()
      mc.seekToPreviousMediaItem()
      mc.play()
    }
  }

  fun playQueueIndex(index: Int) {
    val mc = controller ?: return
    if (index in 0 until mc.mediaItemCount) {
      persistCurrentProgress()
      mc.seekToDefaultPosition(index)
      mc.play()
    }
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.25f, 4.0f)
    controller?.setPlaybackSpeed(clamped)
    _uiState.update { it.copy(playbackSpeed = clamped) }
    showToast(String.format(java.util.Locale.US, "Speed %.2fx", clamped))
  }

  fun cycleAspectMode() {
    val all = AspectMode.entries
    val next = all[(all.indexOf(_uiState.value.aspectMode) + 1) % all.size]
    _uiState.update { it.copy(aspectMode = next) }
    showToast("Aspect: ${next.label}")
  }

  fun toggleShuffle() {
    val mc = controller ?: return
    mc.shuffleModeEnabled = !mc.shuffleModeEnabled
    showToast(if (mc.shuffleModeEnabled) "Shuffle on" else "Shuffle off")
  }

  /** First tap marks A, second marks B and starts looping, third clears the loop. */
  fun cycleAbLoop() {
    val mc = controller ?: return
    val cur = _uiState.value
    when {
      cur.abLoopStartMs == null -> {
        _uiState.update { it.copy(abLoopStartMs = mc.currentPosition, abLoopEndMs = null) }
        showToast("A set")
      }
      cur.abLoopEndMs == null -> {
        val a = cur.abLoopStartMs
        val b = mc.currentPosition
        if (b > a + 500L) {
          _uiState.update { it.copy(abLoopEndMs = b) }
          showToast("Looping A–B")
        } else {
          showToast("Pick B later than A")
        }
      }
      else -> {
        _uiState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
        showToast("A–B loop off")
      }
    }
  }

  fun cycleRepeatMode() {
    val mc = controller ?: return
    val next =
      when (mc.repeatMode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
        Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
        else -> Player.REPEAT_MODE_OFF
      }
    mc.repeatMode = next
    val label =
      when (next) {
        Player.REPEAT_MODE_ONE -> "Repeat One"
        Player.REPEAT_MODE_ALL -> "Repeat All"
        else -> "Repeat Off"
      }
    showToast(label)
  }

  fun toggleLock() {
    _uiState.update {
      val locked = !it.isLocked
      it.copy(isLocked = locked, showControls = !locked)
    }
  }

  fun toggleControls() {
    _uiState.update {
      if (it.isLocked) it else it.copy(showControls = !it.showControls)
    }
  }

  fun setControlsVisible(visible: Boolean) {
    _uiState.update {
      if (it.isLocked) it else it.copy(showControls = visible)
    }
  }

  fun toggleOrientationFlag() {
    _uiState.update { it.copy(isLandscape = !it.isLandscape) }
  }

  fun toggleRemainingTime() {
    _uiState.update { it.copy(showRemainingTime = !it.showRemainingTime) }
  }

  fun toggleBackgroundPlay() {
    val next = !_uiState.value.backgroundPlayEnabled
    viewModelScope.launch { preferences.setBackgroundPlay(next) }
    _uiState.update { it.copy(backgroundPlayEnabled = next) }
    showToast(if (next) "Background Audio On" else "Background Audio Off")
  }

  fun startSleepTimer(minutes: Int) {
    sleepTimerJob?.cancel()
    _uiState.update {
      it.copy(
        sleepTimerMinutes = minutes,
        sleepTimerSecondsLeft = minutes * 60,
        sleepAtEndOfMedia = false,
      )
    }
    showToast("Sleep timer: $minutes min")
    sleepTimerJob =
      viewModelScope.launch {
        while (_uiState.value.sleepTimerSecondsLeft > 0) {
          delay(1000L)
          _uiState.update { it.copy(sleepTimerSecondsLeft = (it.sleepTimerSecondsLeft - 1).coerceAtLeast(0)) }
        }
        controller?.pause()
        _uiState.update { it.copy(sleepTimerMinutes = null, sleepTimerSecondsLeft = 0) }
        showToast("Sleep timer paused playback")
      }
  }

  fun setSleepAtEndOfMedia() {
    sleepTimerJob?.cancel()
    _uiState.update {
      it.copy(sleepTimerMinutes = null, sleepTimerSecondsLeft = 0, sleepAtEndOfMedia = true)
    }
    showToast("Will pause after current video")
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    _uiState.update {
      it.copy(sleepTimerMinutes = null, sleepTimerSecondsLeft = 0, sleepAtEndOfMedia = false)
    }
  }

  fun setEqualizerEnabled(enabled: Boolean) {
    _uiState.update { it.copy(equalizerState = equalizerManager.setEnabled(enabled)) }
  }

  fun setEqualizerBand(bandIndex: Int, levelMb: Int) {
    _uiState.update { it.copy(equalizerState = equalizerManager.setBandLevel(bandIndex, levelMb)) }
  }

  fun selectEqualizerPreset(index: Int) {
    _uiState.update { it.copy(equalizerState = equalizerManager.selectPreset(index)) }
  }

  fun retryCurrentMedia() {
    val mc = controller ?: return
    val key =
      mc.currentMediaItem?.let {
        it.mediaId.ifBlank { it.localConfiguration?.uri?.toString().orEmpty() }
      }.orEmpty()
    if (key.isNotBlank()) {
      ffmpegDemuxFallbackTried.remove(key)
      swFallbackTried.remove(key)
      videoOnlyTried.remove(key)
      decoderRetries.remove(key)
      timeoutRetries.remove(key)
    }
    enableAudioTrack()
    _uiState.update {
      it.copy(errorMessage = null, stalled = false, audioBlocked = false, stallInfo = "")
    }
    mc.prepare()
    mc.play()
    scheduleBufferingWatchdog()
  }

  fun showToast(text: String) {
    statusToastJob?.cancel()
    _uiState.update { it.copy(statusToast = text) }
    statusToastJob =
      viewModelScope.launch {
        delay(1800L)
        _uiState.update { it.copy(statusToast = null) }
      }
  }

  fun persistCurrentProgress(resetToStart: Boolean = false) {
    val entry = _uiState.value.currentEntry ?: return
    val mc = controller ?: return
    val pos = if (resetToStart) 0L else mc.currentPosition.coerceAtLeast(0L)
    val dur = mc.duration.coerceAtLeast(entry.durationMs)
    viewModelScope.launch { repository.updatePlaybackProgress(entry.id, pos, dur) }
  }

  fun onExitPlayerScreen() {
    persistCurrentProgress()
    if (!_uiState.value.backgroundPlayEnabled) {
      controller?.pause()
    }
  }

  override fun onCleared() {
    bufferingWatchdogJob?.cancel()
    progressJob?.cancel()
    sleepTimerJob?.cancel()
    statusToastJob?.cancel()
    persistCurrentProgress()
    if (!_uiState.value.backgroundPlayEnabled) {
      controller?.pause()
    }
    controller?.removeListener(playerListener)
    controllerFuture?.let { MediaController.releaseFuture(it) }
    equalizerManager.release()
    super.onCleared()
  }

  class Factory(
    private val application: Application,
    private val repository: MediaRepository,
    private val preferences: PlayerPreferences,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return PlayerViewModel(application, repository, preferences) as T
    }
  }
}
