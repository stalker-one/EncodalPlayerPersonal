package com.example.encodalplayerpersonal.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import com.example.encodalplayerpersonal.R
import com.example.encodalplayerpersonal.data.local.AspectMode
import com.example.encodalplayerpersonal.ui.components.AudioTracksBottomSheet
import com.example.encodalplayerpersonal.ui.components.EqualizerBottomSheet
import com.example.encodalplayerpersonal.ui.components.PlayerGestureLayer
import com.example.encodalplayerpersonal.ui.components.QueueBottomSheet
import com.example.encodalplayerpersonal.ui.components.SleepTimerBottomSheet
import com.example.encodalplayerpersonal.ui.components.SpeedBottomSheet
import com.example.encodalplayerpersonal.ui.components.SubtitlesBottomSheet
import com.example.encodalplayerpersonal.ui.components.VideoSpecsBottomSheet
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg
import com.example.encodalplayerpersonal.ui.viewmodel.PlayerViewModel
import com.example.encodalplayerpersonal.util.formatDuration
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

private enum class ActiveSheet {
  NONE,
  SPEED,
  AUDIO,
  SUBTITLES,
  EQUALIZER,
  SLEEP,
  QUEUE,
  INFO,
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
  viewModel: PlayerViewModel,
  onPickExternalSubtitle: () -> Unit,
  onSubtitleSizeChange: (Float) -> Unit,
  onBack: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val player by viewModel.playerFlow.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val view = LocalView.current
  val activity = context as? Activity

  var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
  var overflowMenuOpen by remember { mutableStateOf(false) }
  var isGestureActive by remember { mutableStateOf(false) }

  // Slider scrubbing state
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPositionMs by remember { mutableLongStateOf(0L) }

  // Keep screen on + immersive bars + orientation handling
  DisposableEffect(activity) {
    activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    if (activity != null) {
      val controller = WindowCompat.getInsetsController(activity.window, view)
      controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
    }
    onDispose {
      viewModel.onExitPlayerScreen()
      activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      if (activity != null) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  LaunchedEffect(uiState.isLandscape) {
    activity?.requestedOrientation =
      if (uiState.isLandscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
  }

  // Auto-hide HUD after 3.5s while playing
  LaunchedEffect(uiState.showControls, uiState.isPlaying, activeSheet, isScrubbing) {
    if (uiState.showControls && uiState.isPlaying && activeSheet == ActiveSheet.NONE && !isScrubbing) {
      delay(3500L)
      viewModel.setControlsVisible(false)
    }
  }

  val lockedHint = androidx.compose.ui.res.stringResource(R.string.player_locked_hint)
  BackHandler {
    if (uiState.isLocked) {
      viewModel.showToast(lockedHint)
    } else {
      onBack()
    }
  }

  BoxWithConstraints(
    modifier = Modifier.fillMaxSize().background(Color.Black),
  ) {
    val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

    // Video Surface with MX Aspect Ratio Modes
    val videoFrameModifier =
      when (uiState.aspectMode) {
        AspectMode.FIT,
        AspectMode.FILL,
        AspectMode.STRETCH -> Modifier.fillMaxSize()
        AspectMode.RATIO_16_9 -> Modifier.fillMaxWidth().aspectRatio(16f / 9f).align(Alignment.Center)
        AspectMode.RATIO_4_3 -> Modifier.fillMaxWidth().aspectRatio(4f / 3f).align(Alignment.Center)
      }
    val contentScale =
      when (uiState.aspectMode) {
        AspectMode.FIT -> ContentScale.Fit
        AspectMode.FILL -> ContentScale.Crop
        AspectMode.STRETCH,
        AspectMode.RATIO_16_9,
        AspectMode.RATIO_4_3 -> ContentScale.FillBounds
      }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      ContentFrame(
        player = player,
        modifier = videoFrameModifier,
        surfaceType = SURFACE_TYPE_SURFACE_VIEW,
        contentScale = contentScale,
        keepContentOnReset = false,
      )
    }

    // Audio-only artwork visualization fallback when playing MP3/AAC/FLAC
    if (uiState.currentEntry?.isAudioOnly == true) {
      Column(
        modifier = Modifier.align(Alignment.Center).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier.size(110.dp)
              .clip(CircleShape)
              .background(ElectricCyan.copy(alpha = 0.14f))
              .border(2.dp, ElectricCyan.copy(alpha = 0.45f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Default.Audiotrack,
            contentDescription = null,
            tint = ElectricCyan,
            modifier = Modifier.size(52.dp),
          )
        }
        Text(
          text = uiState.currentEntry?.title ?: "",
          style = MaterialTheme.typography.titleLarge,
          color = Color.White,
          textAlign = TextAlign.Center,
        )
      }
    }

    // MX Gesture Touch Layer (Left: Brightness, Right: Volume, Horizontal: Seek)
    PlayerGestureLayer(
      containerWidthPx = containerWidthPx,
      containerHeightPx = containerHeightPx,
      isLocked = uiState.isLocked,
      doubleTapSeekSeconds = uiState.settings.doubleTapSeekSeconds,
      brightnessGestureEnabled = uiState.settings.brightnessGestureEnabled,
      volumeGestureEnabled = uiState.settings.volumeGestureEnabled,
      seekGestureEnabled = uiState.settings.seekGestureEnabled,
      currentPositionProvider = { viewModel.positionFlow.value.positionMs },
      durationMs = uiState.durationMs,
      onSingleTap = {
        if (uiState.isLocked) {
          viewModel.setControlsVisible(false)
        } else {
          viewModel.toggleControls()
        }
      },
      onSeekBy = { viewModel.seekBy(it) },
      onSeekTo = { viewModel.seekTo(it) },
      onTogglePlayPause = { viewModel.togglePlayPause() },
      onGestureActiveChanged = { isGestureActive = it },
    )

    // Custom Compose Subtitle Overlay
    if (uiState.subtitlesEnabled && uiState.subtitleTexts.isNotEmpty()) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(
              start = 24.dp,
              end = 24.dp,
              bottom = if (uiState.showControls) 140.dp else 32.dp,
            ),
      ) {
        Surface(
          color = Color.Black.copy(alpha = uiState.settings.subtitleBackdropAlpha),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = uiState.subtitleTexts.joinToString("\n"),
            fontSize = uiState.settings.subtitleFontSizeSp.sp,
            lineHeight = (uiState.settings.subtitleFontSizeSp + 6f).sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(uiState.settings.subtitleTextColor.toInt()),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }
    }

    // Status Toast Pill
    AnimatedVisibility(
      visible = uiState.statusToast != null && !isGestureActive,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp),
    ) {
      Surface(
        color = Color.Black.copy(alpha = 0.8f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.border(1.dp, ElectricCyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
      ) {
        Text(
          text = uiState.statusToast ?: "",
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }

    // Buffering Indicator
    if (uiState.isBuffering) {
      CircularProgressIndicator(
        color = ElectricCyan,
        modifier = Modifier.align(Alignment.Center).size(52.dp),
      )
    }

    if (uiState.audioBlocked && !uiState.repairing) {
      Surface(
        color = ObsidianBg.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 96.dp),
      ) {
        Row(
          modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("No sound for this file", style = MaterialTheme.typography.labelMedium, color = Color.White)
          androidx.compose.material3.TextButton(onClick = { viewModel.repairAndPlay() }) {
            Text("Fix sound", color = ElectricCyan)
          }
        }
      }
    }

    // Stalled / repairing card
    if (uiState.repairing) {
      Surface(
        color = ObsidianBg.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.align(Alignment.Center).padding(24.dp),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Repairing file for playback…", style = MaterialTheme.typography.titleMedium, color = Color.White)
          androidx.compose.material3.LinearProgressIndicator(progress = { uiState.repairProgress })
          Text("${(uiState.repairProgress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
        }
      }
    } else if (uiState.stalled && uiState.errorMessage == null) {
      Surface(
        color = ObsidianBg.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        modifier =
          Modifier.align(Alignment.Center).padding(24.dp)
            .border(1.dp, ElectricCyan, RoundedCornerShape(18.dp)),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("This video is not starting", style = MaterialTheme.typography.titleMedium, color = Color.White)
          Text(
            "The file may have a broken structure. Repair makes a clean copy and plays it.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
          )
          Text(uiState.stallInfo, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.5f))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { viewModel.repairAndPlay() },
              colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
            ) { Text("Repair & play", fontWeight = FontWeight.Bold) }
            androidx.compose.material3.OutlinedButton(
              onClick = { viewModel.switchDecoder(com.example.encodalplayerpersonal.data.local.DecoderMode.SW) },
            ) { Text("Try SW", color = Color.White) }
          }
        }
      }
    }

    // Error Card
    if (uiState.errorMessage != null) {
      Surface(
        color = ObsidianBg.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        modifier =
          Modifier.align(Alignment.Center)
            .padding(24.dp)
            .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(18.dp)),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Playback Error", style = MaterialTheme.typography.titleMedium, color = Color.White)
          Text(
            text = uiState.errorMessage ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { viewModel.retryCurrentMedia() },
              colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
            ) {
              Text("Retry", fontWeight = FontWeight.Bold)
            }
            Button(onClick = onBack) { Text("Back") }
          }
          androidx.compose.material3.OutlinedButton(onClick = { viewModel.repairAndPlay() }) {
            Text("Repair & play", color = Color.White)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.OutlinedButton(
              onClick = { viewModel.switchDecoder(com.example.encodalplayerpersonal.data.local.DecoderMode.SW) },
            ) { Text("Try SW", color = Color.White) }
            androidx.compose.material3.OutlinedButton(
              onClick = { viewModel.switchDecoder(com.example.encodalplayerpersonal.data.local.DecoderMode.HW) },
            ) { Text("Try HW", color = Color.White) }
          }
        }
      }
    }

    // Screen Locked Floating Unlock Button
    if (uiState.isLocked) {
      Surface(
        color = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(24.dp),
        modifier =
          Modifier.align(Alignment.CenterStart)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
            .border(1.dp, ElectricCyan.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .clickable { viewModel.toggleLock() }
            .testTag("unlock_screen_btn"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            Icons.Default.Lock,
            contentDescription = stringResource(R.string.cd_unlock_screen),
            tint = ElectricCyan,
            modifier = Modifier.size(20.dp),
          )
          Text("Unlock", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
      }
    }

    // Main MX Player HUD Overlay
    AnimatedVisibility(
      visible = uiState.showControls && !uiState.isLocked,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        // Top gradient + Top Bar
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.TopCenter)
              .background(
                Brush.verticalGradient(
                  colors = listOf(Color.Black.copy(alpha = 0.86f), Color.Transparent)
                )
              )
              .windowInsetsPadding(WindowInsets.safeDrawing)
              .padding(horizontal = 8.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_btn")) {
            Icon(
              Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = Color.White,
            )
          }

          Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = uiState.currentEntry?.title ?: "Encodal Player",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              var decoderMenu by remember { mutableStateOf(false) }
              Box {
                Surface(
                  color = ElectricCyan.copy(alpha = 0.22f),
                  shape = RoundedCornerShape(4.dp),
                  modifier = Modifier.clickable { decoderMenu = true },
                ) {
                  Text(
                    text = uiState.decoderBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                  )
                }
                DropdownMenu(expanded = decoderMenu, onDismissRequest = { decoderMenu = false }) {
                  com.example.encodalplayerpersonal.data.local.DecoderMode.values().forEach { mode ->
                    DropdownMenuItem(
                      text = { Text(mode.label) },
                      onClick = {
                        decoderMenu = false
                        viewModel.switchDecoder(mode)
                      },
                    )
                  }
                }
              }
            }
            if (uiState.sleepTimerSecondsLeft > 0) {
              Text(
                text = "Sleep in ${formatDuration(uiState.sleepTimerSecondsLeft * 1000L)}",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
              )
            }
          }

          IconButton(
            onClick = { activeSheet = ActiveSheet.AUDIO },
            modifier = Modifier.testTag("player_audio_btn"),
          ) {
            Icon(
              Icons.Default.Audiotrack,
              contentDescription = stringResource(R.string.cd_audio_tracks),
              tint = Color.White,
            )
          }
          IconButton(
            onClick = { activeSheet = ActiveSheet.SUBTITLES },
            modifier = Modifier.testTag("player_subtitles_btn"),
          ) {
            Icon(
              Icons.Default.ClosedCaption,
              contentDescription = stringResource(R.string.cd_subtitles),
              tint = if (uiState.subtitlesEnabled) ElectricCyan else Color.White,
            )
          }
          IconButton(
            onClick = { activeSheet = ActiveSheet.QUEUE },
            modifier = Modifier.testTag("player_queue_btn"),
          ) {
            Icon(
              Icons.AutoMirrored.Filled.QueueMusic,
              contentDescription = "Queue",
              tint = Color.White,
            )
          }

          Box {
            IconButton(
              onClick = { overflowMenuOpen = true },
              modifier = Modifier.testTag("player_more_btn"),
            ) {
              Icon(Icons.Default.MoreVert, contentDescription = "More tools", tint = Color.White)
            }
            DropdownMenu(
              expanded = overflowMenuOpen,
              onDismissRequest = { overflowMenuOpen = false },
            ) {
              DropdownMenuItem(
                text = { Text("Audio Equalizer") },
                leadingIcon = { Icon(Icons.Default.GraphicEq, null) },
                onClick = {
                  overflowMenuOpen = false
                  activeSheet = ActiveSheet.EQUALIZER
                },
              )
              DropdownMenuItem(
                text = { Text("Sleep Timer") },
                leadingIcon = { Icon(Icons.Default.Timer, null) },
                onClick = {
                  overflowMenuOpen = false
                  activeSheet = ActiveSheet.SLEEP
                },
              )
              DropdownMenuItem(
                text = { Text("Stream & Codec Info") },
                leadingIcon = { Icon(Icons.Default.Info, null) },
                onClick = {
                  overflowMenuOpen = false
                  activeSheet = ActiveSheet.INFO
                },
              )
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                DropdownMenuItem(
                  text = { Text("Picture-in-Picture") },
                  leadingIcon = { Icon(Icons.Default.PictureInPictureAlt, null) },
                  onClick = {
                    overflowMenuOpen = false
                    enterPip(activity)
                  },
                )
              }
            }
          }
        }

        // Center Transport Controls
        Row(
          modifier = Modifier.align(Alignment.Center),
          horizontalArrangement = Arrangement.spacedBy(18.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = { viewModel.playPrevious() },
            modifier = Modifier.size(48.dp).testTag("player_prev_btn"),
          ) {
            Icon(
              Icons.Default.SkipPrevious,
              contentDescription = stringResource(R.string.cd_previous),
              tint = Color.White,
              modifier = Modifier.size(34.dp),
            )
          }

          IconButton(
            onClick = { viewModel.seekBy(-uiState.settings.doubleTapSeekSeconds * 1000L) },
            modifier = Modifier.size(48.dp).testTag("player_rewind_btn"),
          ) {
            Icon(
              Icons.Default.Replay10,
              contentDescription = stringResource(R.string.cd_rewind),
              tint = Color.White,
              modifier = Modifier.size(32.dp),
            )
          }

          Surface(
            color = ElectricCyan,
            shape = CircleShape,
            modifier =
              Modifier.size(66.dp)
                .clip(CircleShape)
                .clickable { viewModel.togglePlayPause() }
                .testTag("player_play_pause_btn"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = ObsidianBg,
                modifier = Modifier.size(38.dp),
              )
            }
          }

          IconButton(
            onClick = { viewModel.seekBy(uiState.settings.doubleTapSeekSeconds * 1000L) },
            modifier = Modifier.size(48.dp).testTag("player_forward_btn"),
          ) {
            Icon(
              Icons.Default.Forward10,
              contentDescription = stringResource(R.string.cd_forward),
              tint = Color.White,
              modifier = Modifier.size(32.dp),
            )
          }

          IconButton(
            onClick = { viewModel.playNext() },
            modifier = Modifier.size(48.dp).testTag("player_next_btn"),
          ) {
            Icon(
              Icons.Default.SkipNext,
              contentDescription = stringResource(R.string.cd_next),
              tint = Color.White,
              modifier = Modifier.size(34.dp),
            )
          }
        }

        // Bottom HUD (Seekbar + MX Quick-Control Strip)
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.BottomCenter)
              .background(
                Brush.verticalGradient(
                  colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f))
                )
              )
              .windowInsetsPadding(WindowInsets.safeDrawing)
              .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
          SeekBarRow(
            positionFlow = viewModel.positionFlow,
            fallbackDurationMs = uiState.durationMs,
            showRemaining = uiState.showRemainingTime,
            isScrubbing = isScrubbing,
            scrubPositionMs = scrubPositionMs,
            onScrub = {
              isScrubbing = true
              scrubPositionMs = it
            },
            onScrubFinished = {
              viewModel.seekTo(scrubPositionMs)
              isScrubbing = false
            },
            onToggleRemaining = { viewModel.toggleRemainingTime() },
          )

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            MxQuickPill(
              icon = Icons.Default.LockOpen,
              label = "Lock",
              onClick = { viewModel.toggleLock() },
              tag = "mx_lock_btn",
            )
            MxQuickPill(
              icon = Icons.Default.Speed,
              label = String.format(Locale.US, "%.2gx", uiState.playbackSpeed),
              active = abs(uiState.playbackSpeed - 1.0f) > 0.02f,
              onClick = { activeSheet = ActiveSheet.SPEED },
              tag = "mx_speed_btn",
            )
            MxQuickPill(
              icon = Icons.Default.AspectRatio,
              label = uiState.aspectMode.label,
              active = uiState.aspectMode != AspectMode.FIT,
              onClick = { viewModel.cycleAspectMode() },
              tag = "mx_aspect_btn",
            )
            MxQuickPill(
              icon = Icons.Default.ScreenRotation,
              label = if (uiState.isLandscape) "Portrait" else "Rotate",
              active = uiState.isLandscape,
              onClick = { viewModel.toggleOrientationFlag() },
              tag = "mx_rotate_btn",
            )
            MxQuickPill(
              icon =
                if (uiState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne
                else Icons.Default.Repeat,
              label =
                when (uiState.repeatMode) {
                  Player.REPEAT_MODE_ONE -> "Loop 1"
                  Player.REPEAT_MODE_ALL -> "Loop All"
                  else -> "Loop Off"
                },
              active = uiState.repeatMode != Player.REPEAT_MODE_OFF,
              onClick = { viewModel.cycleRepeatMode() },
              tag = "mx_repeat_btn",
            )
            MxQuickPill(
              icon = Icons.Default.Headphones,
              label = if (uiState.backgroundPlayEnabled) "BG On" else "BG Audio",
              active = uiState.backgroundPlayEnabled,
              onClick = { viewModel.toggleBackgroundPlay() },
              tag = "mx_bg_audio_btn",
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
              MxQuickPill(
                icon = Icons.Default.PictureInPictureAlt,
                label = "PiP",
                onClick = { enterPip(activity) },
                tag = "mx_pip_btn",
              )
            }
          }
        }
      }
    }
  }

  // Modal Bottom Sheets
  when (activeSheet) {
    ActiveSheet.SPEED -> {
      SpeedBottomSheet(
        currentSpeed = uiState.playbackSpeed,
        onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
        onDismiss = { activeSheet = ActiveSheet.NONE },
      )
    }
    ActiveSheet.AUDIO -> {
      AudioTracksBottomSheet(
        audioTracks = uiState.audioTracks,
        onSelectTrack = { viewModel.selectAudioTrack(it) },
        onDismiss = { activeSheet = ActiveSheet.NONE },
      )
    }
    ActiveSheet.SUBTITLES -> {
      SubtitlesBottomSheet(
        subtitleTracks = uiState.subtitleTracks,
        subtitlesEnabled = uiState.subtitlesEnabled,
        subtitleFontSizeSp = uiState.settings.subtitleFontSizeSp,
        onSelectTrack = { viewModel.selectSubtitleTrack(it) },
        onPickExternalSubtitle = onPickExternalSubtitle,
        onSubtitleSizeChange = onSubtitleSizeChange,
        onDismiss = { activeSheet = ActiveSheet.NONE },
      )
    }
    ActiveSheet.EQUALIZER -> {
      LaunchedEffect(Unit) { viewModel.prepareEqualizer() }
      EqualizerBottomSheet(
        eqState = uiState.equalizerState,
        onToggleEnabled = { viewModel.setEqualizerEnabled(it) },
        onBandChange = { idx, level -> viewModel.setEqualizerBand(idx, level) },
        onSelectPreset = { viewModel.selectEqualizerPreset(it) },
        onDismiss = { activeSheet = ActiveSheet.NONE },
      )
    }
    ActiveSheet.SLEEP -> {
      SleepTimerBottomSheet(
        uiState = uiState,
        onStartTimer = { viewModel.startSleepTimer(it) },
        onEndOfMedia = { viewModel.setSleepAtEndOfMedia() },
        onCancelTimer = { viewModel.cancelSleepTimer() },
        onDismiss = { activeSheet = ActiveSheet.NONE },
      )
    }
    ActiveSheet.QUEUE -> {
      QueueBottomSheet(
        uiState = uiState,
        onSelectIndex = { viewModel.playQueueIndex(it) },
        onDismiss = { activeSheet = ActiveSheet.NONE },
      )
    }
    ActiveSheet.INFO -> {
      VideoSpecsBottomSheet(
        uiState = uiState,
        onDismiss = { activeSheet = ActiveSheet.NONE },
      )
    }
    ActiveSheet.NONE -> {}
  }
}

@Composable
private fun MxQuickPill(
  icon: ImageVector,
  label: String,
  active: Boolean = false,
  onClick: () -> Unit,
  tag: String,
) {
  Surface(
    color = if (active) ElectricCyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f),
    shape = RoundedCornerShape(12.dp),
    modifier =
      Modifier.height(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .border(
          width = 1.dp,
          color = if (active) ElectricCyan else Color.White.copy(alpha = 0.18f),
          shape = RoundedCornerShape(12.dp),
        )
        .clickable(onClick = onClick)
        .testTag(tag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) ElectricCyan else Color.White,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (active) ElectricCyan else Color.White,
      )
    }
  }
}

private fun enterPip(activity: Activity) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val params =
      PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
    activity.enterPictureInPictureMode(params)
  }
}

/** Isolated so the per-tick position updates recompose only this row, not the whole screen. */
@Composable
private fun SeekBarRow(
  positionFlow: kotlinx.coroutines.flow.StateFlow<com.example.encodalplayerpersonal.ui.viewmodel.PlaybackPosition>,
  fallbackDurationMs: Long,
  showRemaining: Boolean,
  isScrubbing: Boolean,
  scrubPositionMs: Long,
  onScrub: (Long) -> Unit,
  onScrubFinished: () -> Unit,
  onToggleRemaining: () -> Unit,
) {
  val position by positionFlow.collectAsStateWithLifecycle()
  val durationMs = if (position.durationMs > 0L) position.durationMs else fallbackDurationMs
  val totalMs = durationMs.coerceAtLeast(1L)
  val displayedPos = if (isScrubbing) scrubPositionMs else position.positionMs

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = formatDuration(displayedPos),
      style = MaterialTheme.typography.labelMedium,
      color = Color.White,
    )
    Slider(
      value = displayedPos.toFloat().coerceIn(0f, totalMs.toFloat()),
      onValueChange = { onScrub(it.toLong()) },
      onValueChangeFinished = onScrubFinished,
      valueRange = 0f..totalMs.toFloat(),
      colors =
        SliderDefaults.colors(
          thumbColor = ElectricCyan,
          activeTrackColor = ElectricCyan,
          inactiveTrackColor = Color.White.copy(alpha = 0.25f),
        ),
      modifier = Modifier.weight(1f).padding(horizontal = 10.dp).testTag("player_seekbar"),
    )
    Text(
      text =
        if (showRemaining && durationMs > 0L) {
          "-${formatDuration((durationMs - displayedPos).coerceAtLeast(0L))}"
        } else {
          formatDuration(durationMs)
        },
      style = MaterialTheme.typography.labelMedium,
      color = Color.White,
      modifier =
        Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onToggleRemaining).padding(4.dp),
    )
  }
}
