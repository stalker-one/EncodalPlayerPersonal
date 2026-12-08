package com.example.encodalplayerpersonal.ui.components

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.encodalplayerpersonal.ui.theme.CobaltBlue
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.LocalBaseDensity
import com.example.encodalplayerpersonal.util.formatDuration
import com.example.encodalplayerpersonal.util.formatSignedDelta
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

enum class PlayerGestureMode {
  NONE,
  BRIGHTNESS,
  VOLUME,
  SEEK,
}

object PlayerGestureMath {
  fun classifyDragGesture(
    totalDragX: Float,
    totalDragY: Float,
    startX: Float,
    containerWidthPx: Float,
    brightnessEnabled: Boolean,
    volumeEnabled: Boolean,
    seekEnabled: Boolean,
    touchSlopPx: Float = 8f,
  ): PlayerGestureMode {
    if (abs(totalDragX) < touchSlopPx && abs(totalDragY) < touchSlopPx) {
      return PlayerGestureMode.NONE
    }
    return if (abs(totalDragX) > abs(totalDragY) * 1.15f) {
      if (seekEnabled) PlayerGestureMode.SEEK else PlayerGestureMode.NONE
    } else {
      val isLeftSide = startX < (containerWidthPx * 0.5f)
      if (isLeftSide) {
        if (brightnessEnabled) PlayerGestureMode.BRIGHTNESS else PlayerGestureMode.NONE
      } else {
        if (volumeEnabled) PlayerGestureMode.VOLUME else PlayerGestureMode.NONE
      }
    }
  }

  fun computeUpdatedBrightness(
    currentBrightness: Float,
    dragDeltaY: Float,
    containerHeightPx: Float,
  ): Float {
    val sensitivity = (containerHeightPx * 0.65f).coerceAtLeast(1f)
    val delta = -dragDeltaY / sensitivity
    return (currentBrightness + delta).coerceIn(0.02f, 1.0f)
  }

  fun computeUpdatedVolume(
    currentRatio: Float,
    dragDeltaY: Float,
    containerHeightPx: Float,
    maxVolume: Int,
  ): Pair<Float, Int> {
    val safeMax = maxVolume.coerceAtLeast(1)
    val sensitivity = (containerHeightPx * 0.65f).coerceAtLeast(1f)
    val nextRatio = (currentRatio + (-dragDeltaY / sensitivity)).coerceIn(0f, 1f)
    val step = (nextRatio * safeMax).roundToInt().coerceIn(0, safeMax)
    return nextRatio to step
  }

  fun computeSeekTarget(
    initialPosMs: Long,
    totalDragX: Float,
    durationMs: Long,
    msPerPx: Float = 90f,
  ): Pair<Long, Long> {
    val deltaMs = (totalDragX * msPerPx).toLong()
    val safeDur = durationMs.coerceAtLeast(0L)
    val target =
      if (safeDur > 0L) (initialPosMs + deltaMs).coerceIn(0L, safeDur)
      else (initialPosMs + deltaMs).coerceAtLeast(0L)
    return target to deltaMs
  }
}

@Composable
fun PlayerGestureLayer(
  containerWidthPx: Float,
  containerHeightPx: Float,
  isLocked: Boolean,
  doubleTapSeekSeconds: Int,
  brightnessGestureEnabled: Boolean,
  volumeGestureEnabled: Boolean,
  seekGestureEnabled: Boolean,
  currentPositionProvider: () -> Long,
  durationMs: Long,
  onSingleTap: () -> Unit,
  onSeekBy: (Long) -> Unit,
  onSeekTo: (Long) -> Unit,
  onTogglePlayPause: () -> Unit,
  onGestureActiveChanged: (Boolean) -> Unit,
  onGestureModeChanged: (PlayerGestureMode) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val activity = context as? Activity
  val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

  var gestureMode by remember { mutableStateOf(PlayerGestureMode.NONE) }
  var gestureBrightness by remember { mutableFloatStateOf(0.5f) }
  var gestureVolumePercent by remember { mutableFloatStateOf(0.5f) }
  var gestureSeekTargetMs by remember { mutableLongStateOf(0L) }
  var gestureSeekDeltaMs by remember { mutableLongStateOf(0L) }
  var doubleTapOverlayText by remember { mutableStateOf<String?>(null) }
  var volumeKeyFlashToken by remember { mutableLongStateOf(0L) }
  var hardwareVolumeVisible by remember { mutableStateOf(false) }

  // Show the sleek volume bar briefly when hardware volume buttons are pressed, otherwise hide.
  DisposableEffect(context, audioManager) {
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
            val stream = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", AudioManager.STREAM_MUSIC)
            if (stream == AudioManager.STREAM_MUSIC) {
              val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
              val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
              gestureVolumePercent = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
              if (gestureMode == PlayerGestureMode.NONE) {
                hardwareVolumeVisible = true
                volumeKeyFlashToken = System.nanoTime()
              }
            }
          }
        }
      }
    val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
      } else {
        @Suppress("UnspecifiedRegisterReceiverFlag")
        context.registerReceiver(receiver, filter)
      }
    }
    onDispose { runCatching { context.unregisterReceiver(receiver) } }
  }

  LaunchedEffect(volumeKeyFlashToken) {
    if (volumeKeyFlashToken > 0L) {
      delay(1100L)
      hardwareVolumeVisible = false
    }
  }

  LaunchedEffect(gestureMode) {
    onGestureActiveChanged(gestureMode != PlayerGestureMode.NONE)
    onGestureModeChanged(gestureMode)
  }

  LaunchedEffect(doubleTapOverlayText) {
    if (doubleTapOverlayText != null) {
      delay(750L)
      doubleTapOverlayText = null
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .testTag("player_gesture_surface")
          .pointerInput(isLocked, doubleTapSeekSeconds, containerWidthPx) {
            detectTapGestures(
              onTap = { onSingleTap() },
              onDoubleTap = { offset ->
                if (isLocked) return@detectTapGestures
                if (offset.x < containerWidthPx * 0.42f) {
                  onSeekBy(-doubleTapSeekSeconds * 1000L)
                  doubleTapOverlayText = "-${doubleTapSeekSeconds}s"
                } else if (offset.x > containerWidthPx * 0.58f) {
                  onSeekBy(doubleTapSeekSeconds * 1000L)
                  doubleTapOverlayText = "+${doubleTapSeekSeconds}s"
                } else {
                  onTogglePlayPause()
                }
              },
            )
          }
          .pointerInput(
            isLocked,
            brightnessGestureEnabled,
            volumeGestureEnabled,
            seekGestureEnabled,
            durationMs,
            containerWidthPx,
            containerHeightPx,
          ) {
            var activeMode = PlayerGestureMode.NONE
            var startX = 0f
            var accumulatedDx = 0f
            var accumulatedDy = 0f
            var brightnessRatio = 0.5f
            var volumeRatio = 0.5f
            var maxVolume = 15
            var lastAppliedVolume = -1
            var initialSeekPos = 0L

            detectDragGestures(
              onDragStart = { startOffset ->
                if (isLocked) return@detectDragGestures
                activeMode = PlayerGestureMode.NONE
                gestureMode = PlayerGestureMode.NONE
                hardwareVolumeVisible = false
                startX = startOffset.x
                accumulatedDx = 0f
                accumulatedDy = 0f

                brightnessRatio = resolveInitialWindowBrightness(activity, context)
                gestureBrightness = brightnessRatio

                maxVolume =
                  audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                lastAppliedVolume = currentVol
                volumeRatio = (currentVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                gestureVolumePercent = volumeRatio

                initialSeekPos = currentPositionProvider()
                gestureSeekTargetMs = initialSeekPos
                gestureSeekDeltaMs = 0L
              },
              onDrag = { change, dragAmount ->
                if (isLocked) return@detectDragGestures
                change.consume()
                accumulatedDx += dragAmount.x
                accumulatedDy += dragAmount.y

                if (activeMode == PlayerGestureMode.NONE) {
                  activeMode =
                    PlayerGestureMath.classifyDragGesture(
                      totalDragX = accumulatedDx,
                      totalDragY = accumulatedDy,
                      startX = startX,
                      containerWidthPx = containerWidthPx,
                      brightnessEnabled = brightnessGestureEnabled,
                      volumeEnabled = volumeGestureEnabled,
                      seekEnabled = seekGestureEnabled,
                    )
                  gestureMode = activeMode
                }

                when (activeMode) {
                  PlayerGestureMode.BRIGHTNESS -> {
                    brightnessRatio =
                      PlayerGestureMath.computeUpdatedBrightness(
                        currentBrightness = brightnessRatio,
                        dragDeltaY = dragAmount.y,
                        containerHeightPx = containerHeightPx,
                      )
                    gestureBrightness = brightnessRatio
                    activity?.window?.let { win ->
                      val attrs = win.attributes
                      attrs.screenBrightness = brightnessRatio
                      win.attributes = attrs
                    }
                  }
                  PlayerGestureMode.VOLUME -> {
                    val (nextRatio, targetVol) =
                      PlayerGestureMath.computeUpdatedVolume(
                        currentRatio = volumeRatio,
                        dragDeltaY = dragAmount.y,
                        containerHeightPx = containerHeightPx,
                        maxVolume = maxVolume,
                      )
                    volumeRatio = nextRatio
                    gestureVolumePercent = nextRatio
                    if (targetVol != lastAppliedVolume) {
                      lastAppliedVolume = targetVol
                      audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                    }
                  }
                  PlayerGestureMode.SEEK -> {
                    val (target, deltaMs) =
                      PlayerGestureMath.computeSeekTarget(
                        initialPosMs = initialSeekPos,
                        totalDragX = accumulatedDx,
                        durationMs = durationMs,
                      )
                    gestureSeekTargetMs = target
                    gestureSeekDeltaMs = deltaMs
                  }
                  PlayerGestureMode.NONE -> {}
                }
              },
              onDragEnd = {
                if (activeMode == PlayerGestureMode.SEEK && durationMs > 0L) {
                  onSeekTo(gestureSeekTargetMs)
                }
                activeMode = PlayerGestureMode.NONE
                gestureMode = PlayerGestureMode.NONE
              },
              onDragCancel = {
                activeMode = PlayerGestureMode.NONE
                gestureMode = PlayerGestureMode.NONE
              },
            )
          }
    )

    CompositionLocalProvider(LocalDensity provides LocalBaseDensity.current) {
      // Sleek vertical glowing Volume bar — visible ONLY while volume is being set
      val showVolumeBar = gestureMode == PlayerGestureMode.VOLUME || (hardwareVolumeVisible && !isLocked)
      AnimatedVisibility(
        visible = showVolumeBar,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp),
      ) {
        val volIcon =
          if (gestureVolumePercent <= 0.01f) Icons.AutoMirrored.Filled.VolumeOff
          else Icons.AutoMirrored.Filled.VolumeUp
        VerticalGlowingBar(
          icon = volIcon,
          contentDescription = "Volume",
          progress = gestureVolumePercent,
          modifier = Modifier.testTag("player_gesture_hud"),
        )
      }

      // Sleek vertical glowing Brightness bar — visible ONLY while brightness is being set
      val showBrightnessBar = gestureMode == PlayerGestureMode.BRIGHTNESS
      AnimatedVisibility(
        visible = showBrightnessBar,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp),
      ) {
        val brightIcon =
          when {
            gestureBrightness < 0.3f -> Icons.Default.BrightnessLow
            gestureBrightness < 0.7f -> Icons.Default.BrightnessMedium
            else -> Icons.Default.BrightnessHigh
          }
        VerticalGlowingBar(
          icon = brightIcon,
          contentDescription = "Brightness",
          progress = gestureBrightness,
          modifier = Modifier.testTag("player_gesture_hud"),
        )
      }

      // Horizontal drag Seek feedback
      if (gestureMode == PlayerGestureMode.SEEK) {
        Surface(
          color = Color.Black.copy(alpha = 0.76f),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.align(Alignment.Center)
              .border(1.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
              .testTag("player_gesture_hud"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = formatDuration(gestureSeekTargetMs),
              style = MaterialTheme.typography.headlineSmall,
              color = ElectricCyan,
            )
            Text(
              text = formatSignedDelta(gestureSeekDeltaMs),
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
            )
          }
        }
      }

      // Double-Tap Burst Pill
      AnimatedVisibility(
        visible = doubleTapOverlayText != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center),
      ) {
        Surface(
          color = Color.Black.copy(alpha = 0.76f),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.border(1.dp, ElectricCyan, RoundedCornerShape(16.dp)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val isForward = doubleTapOverlayText?.startsWith("+") == true
            Icon(
              imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
              contentDescription = null,
              tint = ElectricCyan,
            )
            Text(
              text = doubleTapOverlayText ?: "",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
          }
        }
      }
    }
  }
}

private fun resolveInitialWindowBrightness(activity: Activity?, context: Context): Float {
  val windowBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
  if (windowBrightness >= 0f) return windowBrightness.coerceIn(0.02f, 1.0f)
  return try {
    val systemVal =
      Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    (systemVal / 255f).coerceIn(0.05f, 1.0f)
  } catch (_: Exception) {
    0.5f
  }
}

/**
 * Sleek vertical glowing cyan bar with icon underneath, shown only while actively adjusting
 * volume or brightness.
 */
@Composable
private fun VerticalGlowingBar(
  icon: ImageVector,
  contentDescription: String,
  progress: Float,
  modifier: Modifier = Modifier,
) {
  val clamped = progress.coerceIn(0f, 1f)
  Column(
    modifier = modifier.padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Canvas(modifier = Modifier.width(22.dp).height(152.dp)) {
      val barWidth = 7.dp.toPx()
      val left = (size.width - barWidth) / 2f
      val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

      // Dark translucent capsule background + crisp light outline
      drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(left, 0f),
        size = Size(barWidth, size.height),
        cornerRadius = radius,
      )
      drawRoundRect(
        color = Color.White.copy(alpha = 0.65f),
        topLeft = Offset(left, 0f),
        size = Size(barWidth, size.height),
        cornerRadius = radius,
        style = Stroke(width = 1.dp.toPx()),
      )

      val fillHeight = (size.height * clamped).coerceAtLeast(if (clamped > 0f) barWidth else 0f)
      if (fillHeight > 0f) {
        val topY = size.height - fillHeight
        // Soft cyan glow halo around active fill
        drawRoundRect(
          brush =
            Brush.verticalGradient(
              colors = listOf(Color(0xFF7BE8FF).copy(alpha = 0.35f), ElectricCyan.copy(alpha = 0.25f)),
              startY = topY,
              endY = size.height,
            ),
          topLeft = Offset(left - 4.dp.toPx(), (topY - 2.dp.toPx()).coerceAtLeast(0f)),
          size = Size(barWidth + 8.dp.toPx(), (fillHeight + 4.dp.toPx()).coerceAtMost(size.height)),
          cornerRadius = CornerRadius(barWidth, barWidth),
        )
        // Bright cyan core fill
        drawRoundRect(
          brush =
            Brush.verticalGradient(
              colors = listOf(Color(0xFFB5F5FF), ElectricCyan, CobaltBlue),
              startY = topY,
              endY = size.height,
            ),
          topLeft = Offset(left, topY),
          size = Size(barWidth, fillHeight),
          cornerRadius = radius,
        )
      }
    }

    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = Color.White,
      modifier = Modifier.size(24.dp),
    )
  }
}
