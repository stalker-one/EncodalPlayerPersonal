package com.example.encodalplayerpersonal.ui.components

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.MediaItem
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.example.encodalplayerpersonal.R
import kotlinx.coroutines.delay

/** Intro video played at 2x speed on launch; tap anywhere to skip. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun StartupSplashOverlay(
  visible: Boolean,
  onFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!visible) return
  val context = LocalContext.current
  val skip = remember {
    runCatching { context.getSharedPreferences("startup", 0).getBoolean("skip_intro", false) }.getOrDefault(false)
  }
  if (skip) {
    LaunchedEffect(Unit) { onFinished() }
    return
  }
  val surface = remember { SurfaceView(context) }
  val player =
    remember {
      ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(RawResourceDataSource.buildRawResourceUri(R.raw.encodal_intro)))
        playbackParameters = PlaybackParameters(2f)
        volume = 0.8f
        setVideoSurfaceView(surface)
        prepare()
        playWhenReady = true
      }
    }
  DisposableEffect(player) {
    val listener =
      object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
          if (state == Player.STATE_ENDED) onFinished()
        }

        override fun onPlayerError(error: PlaybackException) = onFinished()
      }
    player.addListener(listener)
    onDispose {
      player.removeListener(listener)
      player.release()
    }
  }
  // Safety net: never hold the app hostage if the video cannot start.
  LaunchedEffect(Unit) {
    delay(4500)
    onFinished()
  }
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(Color(0xFF05061A))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
          onFinished()
        },
    contentAlignment = Alignment.Center,
  ) {
    AndroidView(factory = { surface }, modifier = Modifier.aspectRatio(720f / 1280f))
  }
}
