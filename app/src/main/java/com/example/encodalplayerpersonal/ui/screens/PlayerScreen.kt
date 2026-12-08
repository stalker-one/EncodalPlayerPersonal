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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.encodalplayerpersonal.data.local.DecoderMode
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.ui.components.AudioTracksBottomSheet
import com.example.encodalplayerpersonal.ui.components.EqualizerBottomSheet
import com.example.encodalplayerpersonal.ui.components.PlayerGestureLayer
import com.example.encodalplayerpersonal.ui.components.PlayerGestureMode
import com.example.encodalplayerpersonal.ui.components.QueueBottomSheet
import com.example.encodalplayerpersonal.ui.components.SleepTimerBottomSheet
import com.example.encodalplayerpersonal.ui.components.SpeedBottomSheet
import com.example.encodalplayerpersonal.ui.components.SubtitlesBottomSheet
import com.example.encodalplayerpersonal.ui.components.VideoSpecsBottomSheet
import com.example.encodalplayerpersonal.ui.theme.CobaltBlue
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.LocalBaseDensity
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg
import com.example.encodalplayerpersonal.ui.viewmodel.PlaybackPosition
import com.example.encodalplayerpersonal.ui.viewmodel.PlayerViewModel
import com.example.encodalplayerpersonal.util.MediaFileOps
import com.example.encodalplayerpersonal.util.formatDuration
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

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
  onShare: ((MediaEntryEntity) -> Unit)? = null,
  isInPipMode: Boolean = false,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val player by viewModel.playerFlow.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val view = LocalView.current
  val activity = context as? Activity

  var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
  var settingsMenuOpen by remember { mutableStateOf(false) }
  var bottomGearMenuOpen by remember { mutableStateOf(false) }
  var isGestureActive by remember { mutableStateOf(false) }
  var gestureMode by remember { mutableStateOf(PlayerGestureMode.NONE) }

  // Slider scrubbing & "only show 10s jump buttons when moving/interacting" tracking
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPositionMs by remember { mutableLongStateOf(0L) }
  var jumpButtonsVisible by remember { mutableStateOf(false) }
  var movePulse by remember { mutableLongStateOf(0L) }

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

  // Reveal 10s next/back rings when user opens HUD, scrubs seekbar, or drags seek; hide when still.
  LaunchedEffect(uiState.showControls, movePulse, isScrubbing, gestureMode) {
    if (!uiState.showControls || uiState.isLocked || isInPipMode) {
      jumpButtonsVisible = false
      return@LaunchedEffect
    }
    jumpButtonsVisible = true
    if (!isScrubbing && gestureMode != PlayerGestureMode.SEEK) {
      delay(2400L)
      jumpButtonsVisible = false
    }
  }

  // Auto-hide HUD after 3.5s while playing
  LaunchedEffect(uiState.showControls, uiState.isPlaying, activeSheet, isScrubbing, movePulse) {
    if (uiState.showControls && uiState.isPlaying && activeSheet == ActiveSheet.NONE && !isScrubbing) {
      delay(3500L)
      viewModel.setControlsVisible(false)
    }
  }

  val lockedHint = stringResource(R.string.player_locked_hint)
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

    // Gesture Touch Layer (Brightness, Volume, Seek — bars visible only while actively set)
    if (!isInPipMode) {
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
            movePulse = System.nanoTime()
            viewModel.toggleControls()
          }
        },
        onSeekBy = {
          movePulse = System.nanoTime()
          viewModel.seekBy(it)
        },
        onSeekTo = {
          movePulse = System.nanoTime()
          viewModel.seekTo(it)
        },
        onTogglePlayPause = { viewModel.togglePlayPause() },
        onGestureActiveChanged = { isGestureActive = it },
        onGestureModeChanged = {
          gestureMode = it
          if (it == PlayerGestureMode.SEEK) movePulse = System.nanoTime()
        },
      )
    }

    // Custom Compose Subtitle Overlay
    if (uiState.subtitlesEnabled && uiState.subtitleTexts.isNotEmpty()) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(
              start = 24.dp,
              end = 24.dp,
              bottom = if (uiState.showControls && !isInPipMode) 110.dp else 24.dp,
            ),
      ) {
        Surface(
          color = Color.Black.copy(alpha = uiState.settings.subtitleBackdropAlpha),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = uiState.subtitleTexts.joinToString("\n"),
            fontSize = if (isInPipMode) 11.sp else uiState.settings.subtitleFontSizeSp.sp,
            lineHeight = (if (isInPipMode) 14f else uiState.settings.subtitleFontSizeSp + 6f).sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(uiState.settings.subtitleTextColor.toInt()),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
      }
    }

    // Keep all player HUD icons at default scale regardless of user App Theme scale.
    CompositionLocalProvider(LocalDensity provides LocalBaseDensity.current) {
      if (!isInPipMode) {
        // Status Toast Pill
        AnimatedVisibility(
          visible = uiState.statusToast != null && !isGestureActive,
          enter = fadeIn(),
          exit = fadeOut(),
          modifier = Modifier.align(Alignment.TopCenter).padding(top = 68.dp),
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
            modifier = Modifier.align(Alignment.Center).size(48.dp),
          )
        }

        if (uiState.audioBlocked && !uiState.repairing) {
          Surface(
            color = ObsidianBg.copy(alpha = 0.85f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 92.dp),
          ) {
            Row(
              modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("No sound for this file", style = MaterialTheme.typography.labelMedium, color = Color.White)
              TextButton(onClick = { viewModel.repairAndPlay() }) {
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
              LinearProgressIndicator(progress = { uiState.repairProgress })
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
                OutlinedButton(
                  onClick = { viewModel.switchDecoder(DecoderMode.SW) },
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
                ) { Text("Retry", fontWeight = FontWeight.Bold) }
                Button(onClick = onBack) { Text("Back") }
              }
              OutlinedButton(onClick = { viewModel.repairAndPlay() }) {
                Text("Repair & play", color = Color.White)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { viewModel.switchDecoder(DecoderMode.SW) },
                ) { Text("Try SW", color = Color.White) }
                OutlinedButton(
                  onClick = { viewModel.switchDecoder(DecoderMode.HW) },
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
              )
              Text("Unlock", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
          }
        }

        // Main Player HUD Overlay
        AnimatedVisibility(
          visible = uiState.showControls && !uiState.isLocked,
          enter = fadeIn(),
          exit = fadeOut(),
          modifier = Modifier.fillMaxSize(),
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            // Top Bar: < | Title + HW/SW badge | CC | Share | Settings
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .align(Alignment.TopCenter)
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                    )
                  )
                  .windowInsetsPadding(WindowInsets.safeDrawing)
                  .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_btn")) {
                Icon(
                  Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = stringResource(R.string.cd_back),
                  tint = Color.White,
                )
              }

              Column(
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = uiState.currentEntry?.title ?: "Encodal Player",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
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
                      modifier =
                        Modifier.border(0.75.dp, ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                          .clickable { decoderMenu = true }
                          .testTag("player_decoder_badge"),
                    ) {
                      Text(
                        text = uiState.decoderBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                    DropdownMenu(expanded = decoderMenu, onDismissRequest = { decoderMenu = false }) {
                      DecoderMode.entries.forEach { mode ->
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
                onClick = {
                  val entry = uiState.currentEntry
                  if (entry != null) {
                    if (onShare != null) onShare(entry)
                    else MediaFileOps.share(context, entry.uri, entry.title, entry.mimeType)
                  }
                },
                modifier = Modifier.testTag("player_share_btn"),
              ) {
                Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White)
              }

              Box {
                IconButton(
                  onClick = { settingsMenuOpen = true },
                  modifier = Modifier.testTag("player_more_btn"),
                ) {
                  Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                }
                PlayerToolsMenu(
                  expanded = settingsMenuOpen,
                  backgroundPlayEnabled = uiState.backgroundPlayEnabled,
                  canPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null,
                  onDismiss = { settingsMenuOpen = false },
                  onAudio = { activeSheet = ActiveSheet.AUDIO },
                  onSubtitles = { activeSheet = ActiveSheet.SUBTITLES },
                  onEqualizer = { activeSheet = ActiveSheet.EQUALIZER },
                  onSleep = { activeSheet = ActiveSheet.SLEEP },
                  onQueue = { activeSheet = ActiveSheet.QUEUE },
                  onInfo = { activeSheet = ActiveSheet.INFO },
                  onToggleBgAudio = { viewModel.toggleBackgroundPlay() },
                  onPip = { activity?.let { enterPip(it, uiState.videoResolution) } },
                )
              }
            }

            // Center Transport Controls: 10s back (only when moving/active) | <| | Play | |> | 10s forward
            Row(
              modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(20.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              AnimatedVisibility(visible = jumpButtonsVisible, enter = fadeIn(), exit = fadeOut()) {
                SeekRingButton(
                  icon = Icons.Default.Replay10,
                  caption = "10s back",
                  contentDescription = stringResource(R.string.cd_rewind),
                  tag = "player_rewind_btn",
                  onClick = {
                    movePulse = System.nanoTime()
                    viewModel.seekBy(-uiState.settings.doubleTapSeekSeconds * 1000L)
                  },
                )
              }

              IconButton(
                onClick = {
                  movePulse = System.nanoTime()
                  viewModel.playPrevious()
                },
                modifier = Modifier.testTag("player_prev_btn"),
              ) {
                Icon(
                  Icons.Default.SkipPrevious,
                  contentDescription = stringResource(R.string.cd_previous),
                  tint = Color.White,
                )
              }

              IconButton(
                onClick = {
                  movePulse = System.nanoTime()
                  viewModel.togglePlayPause()
                },
                modifier = Modifier.size(56.dp).testTag("player_play_pause_btn"),
              ) {
                Icon(
                  imageVector = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                  contentDescription = stringResource(R.string.cd_play_pause),
                  tint = Color.White,
                  modifier = Modifier.size(44.dp),
                )
              }

              IconButton(
                onClick = {
                  movePulse = System.nanoTime()
                  viewModel.playNext()
                },
                modifier = Modifier.testTag("player_next_btn"),
              ) {
                Icon(
                  Icons.Default.SkipNext,
                  contentDescription = stringResource(R.string.cd_next),
                  tint = Color.White,
                )
              }

              AnimatedVisibility(visible = jumpButtonsVisible, enter = fadeIn(), exit = fadeOut()) {
                SeekRingButton(
                  icon = Icons.Default.Forward10,
                  caption = "10s forward",
                  contentDescription = stringResource(R.string.cd_forward),
                  tag = "player_forward_btn",
                  onClick = {
                    movePulse = System.nanoTime()
                    viewModel.seekBy(uiState.settings.doubleTapSeekSeconds * 1000L)
                  },
                )
              }
            }

            // Bottom HUD matching reference mockup: full-width cyan seekbar + clean single row below
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .align(Alignment.BottomCenter)
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                    )
                  )
                  .windowInsetsPadding(WindowInsets.safeDrawing)
                  .padding(horizontal = 14.dp, vertical = 8.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              SeekBarAndActionsRow(
                positionFlow = viewModel.positionFlow,
                fallbackDurationMs = uiState.durationMs,
                showRemaining = uiState.showRemainingTime,
                isScrubbing = isScrubbing,
                scrubPositionMs = scrubPositionMs,
                onScrub = {
                  isScrubbing = true
                  scrubPositionMs = it
                  movePulse = System.nanoTime()
                },
                onScrubFinished = {
                  viewModel.seekTo(scrubPositionMs)
                  isScrubbing = false
                  movePulse = System.nanoTime()
                },
                onToggleRemaining = { viewModel.toggleRemainingTime() },
                bottomControls = {
                  Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    TextButton(
                      onClick = { activeSheet = ActiveSheet.SUBTITLES },
                      modifier = Modifier.testTag("mx_cc_btn"),
                    ) {
                      Text(
                        "CC",
                        color = if (uiState.subtitlesEnabled) ElectricCyan else Color.White,
                        fontWeight = FontWeight.Bold,
                      )
                    }

                    Box {
                      IconButton(onClick = { bottomGearMenuOpen = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Audio & Tools", tint = Color.White)
                      }
                      PlayerToolsMenu(
                        expanded = bottomGearMenuOpen,
                        backgroundPlayEnabled = uiState.backgroundPlayEnabled,
                        canPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null,
                        onDismiss = { bottomGearMenuOpen = false },
                        onAudio = { activeSheet = ActiveSheet.AUDIO },
                        onSubtitles = { activeSheet = ActiveSheet.SUBTITLES },
                        onEqualizer = { activeSheet = ActiveSheet.EQUALIZER },
                        onSleep = { activeSheet = ActiveSheet.SLEEP },
                        onQueue = { activeSheet = ActiveSheet.QUEUE },
                        onInfo = { activeSheet = ActiveSheet.INFO },
                        onToggleBgAudio = { viewModel.toggleBackgroundPlay() },
                        onPip = { activity?.let { enterPip(it, uiState.videoResolution) } },
                      )
                    }

                    TextButton(
                      onClick = { activeSheet = ActiveSheet.SPEED },
                      modifier = Modifier.testTag("mx_speed_btn"),
                    ) {
                      Text(
                        String.format(Locale.US, "%.1fx", uiState.playbackSpeed),
                        color = if (abs(uiState.playbackSpeed - 1.0f) > 0.02f) ElectricCyan else Color.White,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }

                    IconButton(
                      onClick = { viewModel.cycleRepeatMode() },
                      modifier = Modifier.testTag("mx_repeat_btn"),
                    ) {
                      Icon(
                        imageVector =
                          if (uiState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne
                          else Icons.Default.Repeat,
                        contentDescription = "Loop",
                        tint = if (uiState.repeatMode != Player.REPEAT_MODE_OFF) ElectricCyan else Color.White,
                      )
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                      // Crisp PIP badge matching reference image
                      Box(
                        modifier =
                          Modifier.padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .border(1.2.dp, Color(0xFFA855F7), RoundedCornerShape(4.dp))
                            .background(Color(0xFF9333EA).copy(alpha = 0.25f))
                            .clickable { enterPip(activity, uiState.videoResolution) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("mx_pip_btn"),
                      ) {
                        Text(
                          "PIP",
                          color = Color.White,
                          fontSize = 11.sp,
                          fontWeight = FontWeight.ExtraBold,
                        )
                      }
                    }

                    IconButton(
                      onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                          enterPip(activity, uiState.videoResolution)
                        } else {
                          viewModel.toggleBackgroundPlay()
                        }
                      },
                      modifier = Modifier.testTag("mx_mini_screen_btn"),
                    ) {
                      Icon(
                        Icons.Default.PictureInPicture,
                        contentDescription = "Mini Screen View",
                        tint = Color.White,
                      )
                    }

                    IconButton(
                      onClick = { viewModel.cycleAspectMode() },
                      modifier = Modifier.testTag("mx_aspect_btn"),
                    ) {
                      Icon(
                        Icons.Default.Fullscreen,
                        contentDescription = uiState.aspectMode.label,
                        tint = if (uiState.aspectMode != AspectMode.FIT) ElectricCyan else Color.White,
                      )
                    }

                    IconButton(
                      onClick = { viewModel.toggleLock() },
                      modifier = Modifier.testTag("mx_lock_btn"),
                    ) {
                      Icon(Icons.Default.LockOpen, contentDescription = "Lock", tint = Color.White)
                    }

                    IconButton(
                      onClick = { viewModel.toggleOrientationFlag() },
                      modifier = Modifier.testTag("mx_rotate_btn"),
                    ) {
                      Icon(
                        Icons.Default.ScreenRotation,
                        contentDescription = "Rotate",
                        tint = if (uiState.isLandscape) ElectricCyan else Color.White,
                      )
                    }
                  }
                },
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
private fun SeekRingButton(
  icon: ImageVector,
  caption: String,
  contentDescription: String,
  tag: String,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier.clickable(onClick = onClick).testTag(tag),
  ) {
    Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 2.5.dp.toPx()
        val r = (size.minDimension - stroke) / 2f
        drawCircle(
          color = Color.Black.copy(alpha = 0.35f),
          radius = r,
        )
        drawCircle(
          brush =
            Brush.sweepGradient(
              listOf(ElectricCyan, Color(0xFF9333EA), ElectricCyan)
            ),
          radius = r,
          style = Stroke(width = stroke),
        )
      }
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = Color.White,
        modifier = Modifier.size(28.dp),
      )
    }
    Text(
      text = caption,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White.copy(alpha = 0.9f),
    )
  }
}

@Composable
private fun PlayerToolsMenu(
  expanded: Boolean,
  backgroundPlayEnabled: Boolean,
  canPip: Boolean,
  onDismiss: () -> Unit,
  onAudio: () -> Unit,
  onSubtitles: () -> Unit,
  onEqualizer: () -> Unit,
  onSleep: () -> Unit,
  onQueue: () -> Unit,
  onInfo: () -> Unit,
  onToggleBgAudio: () -> Unit,
  onPip: () -> Unit,
) {
  DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
    DropdownMenuItem(
      text = { Text("Audio Track") },
      leadingIcon = { Icon(Icons.Default.Audiotrack, null) },
      onClick = { onDismiss(); onAudio() },
    )
    DropdownMenuItem(
      text = { Text("Subtitles") },
      leadingIcon = { Icon(Icons.Default.ClosedCaption, null) },
      onClick = { onDismiss(); onSubtitles() },
    )
    DropdownMenuItem(
      text = { Text("Audio Equalizer") },
      leadingIcon = { Icon(Icons.Default.GraphicEq, null) },
      onClick = { onDismiss(); onEqualizer() },
    )
    DropdownMenuItem(
      text = { Text("Queue") },
      leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) },
      onClick = { onDismiss(); onQueue() },
    )
    DropdownMenuItem(
      text = { Text("Sleep Timer") },
      leadingIcon = { Icon(Icons.Default.Timer, null) },
      onClick = { onDismiss(); onSleep() },
    )
    DropdownMenuItem(
      text = { Text(if (backgroundPlayEnabled) "Background Audio: On" else "Background Audio: Off") },
      leadingIcon = { Icon(Icons.Default.Headphones, null) },
      onClick = { onDismiss(); onToggleBgAudio() },
    )
    DropdownMenuItem(
      text = { Text("Stream & Codec Info") },
      leadingIcon = { Icon(Icons.Default.Info, null) },
      onClick = { onDismiss(); onInfo() },
    )
    if (canPip) {
      DropdownMenuItem(
        text = { Text("Mini Screen (PiP)") },
        leadingIcon = { Icon(Icons.Default.PictureInPictureAlt, null) },
        onClick = { onDismiss(); onPip() },
      )
    }
  }
}

private fun enterPip(activity: Activity, resolution: String) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    val ratio =
      resolution
        .split('x', '×')
        .takeIf { it.size == 2 }
        ?.let { parts ->
          val w = parts[0].trim().toIntOrNull()
          val h = parts[1].trim().toIntOrNull()
          if (w != null && h != null && w > 0 && h > 0) {
            val r = w.toFloat() / h.toFloat()
            when {
              r < 0.45f -> Rational(9, 20)
              r > 2.35f -> Rational(21, 9)
              else -> Rational(w, h)
            }
          } else null
        } ?: Rational(16, 9)
    runCatching {
      activity.enterPictureInPictureMode(
        PictureInPictureParams.Builder().setAspectRatio(ratio).build()
      )
    }
  }
}

/** Slim glowing cyan seekbar with left-aligned `current / total` and right-aligned flat icon row. */
@Composable
private fun SeekBarAndActionsRow(
  positionFlow: StateFlow<PlaybackPosition>,
  fallbackDurationMs: Long,
  showRemaining: Boolean,
  isScrubbing: Boolean,
  scrubPositionMs: Long,
  onScrub: (Long) -> Unit,
  onScrubFinished: () -> Unit,
  onToggleRemaining: () -> Unit,
  bottomControls: @Composable () -> Unit,
) {
  val position by positionFlow.collectAsStateWithLifecycle()
  val durationMs = if (position.durationMs > 0L) position.durationMs else fallbackDurationMs
  val totalMs = durationMs.coerceAtLeast(1L)
  val displayedPos = if (isScrubbing) scrubPositionMs else position.positionMs
  val fraction = (displayedPos.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

  Column(modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(28.dp)
          .testTag("player_seekbar")
          .pointerInput(totalMs) {
            detectTapGestures { offset ->
              val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              onScrub((ratio * totalMs).toLong())
              onScrubFinished()
            }
          }
          .pointerInput(totalMs) {
            detectHorizontalDragGestures(
              onDragStart = { offset ->
                val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                onScrub((ratio * totalMs).toLong())
              },
              onHorizontalDrag = { change, _ ->
                change.consume()
                val ratio =
                  (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                onScrub((ratio * totalMs).toLong())
              },
              onDragEnd = { onScrubFinished() },
              onDragCancel = { onScrubFinished() },
            )
          },
      contentAlignment = Alignment.CenterStart,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cy = size.height / 2f
        val trackHeight = 3.5.dp.toPx()
        val thumbRadius = 7.dp.toPx()
        val usableWidth = (size.width - thumbRadius * 2f).coerceAtLeast(1f)
        val thumbX = thumbRadius + usableWidth * fraction

        // Inactive track
        drawRoundRect(
          color = Color.White.copy(alpha = 0.30f),
          topLeft = Offset(thumbRadius, cy - trackHeight / 2f),
          size = Size(usableWidth, trackHeight),
          cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
        )

        // Active glowing cyan track
        val activeWidth = (thumbX - thumbRadius).coerceAtLeast(0f)
        if (activeWidth > 0f) {
          drawRoundRect(
            color = ElectricCyan.copy(alpha = 0.35f),
            topLeft = Offset(thumbRadius, cy - trackHeight),
            size = Size(activeWidth, trackHeight * 2f),
            cornerRadius = CornerRadius(trackHeight, trackHeight),
          )
          drawRoundRect(
            brush = Brush.horizontalGradient(listOf(CobaltBlue, ElectricCyan, Color(0xFF9DF2FF))),
            topLeft = Offset(thumbRadius, cy - trackHeight / 2f),
            size = Size(activeWidth, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
          )
        }

        // Soft glow + bright white/cyan thumb
        drawCircle(
          color = ElectricCyan.copy(alpha = 0.45f),
          radius = thumbRadius * 1.55f,
          center = Offset(thumbX, cy),
        )
        drawCircle(
          color = Color(0xFFB5F5FF),
          radius = thumbRadius,
          center = Offset(thumbX, cy),
        )
        drawCircle(
          color = Color.White,
          radius = thumbRadius * 0.62f,
          center = Offset(thumbX, cy),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val rightTime =
        if (showRemaining && durationMs > 0L) {
          "-${formatDuration((durationMs - displayedPos).coerceAtLeast(0L))}"
        } else {
          formatDuration(durationMs)
        }
      Text(
        text = "${formatDuration(displayedPos)} / $rightTime",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = Color.White,
        modifier =
          Modifier.clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onToggleRemaining)
            .padding(vertical = 4.dp, horizontal = 2.dp),
      )

      Spacer(Modifier.width(8.dp))
      bottomControls()
    }
  }
}
