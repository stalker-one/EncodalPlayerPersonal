package com.example.encodalplayerpersonal.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.example.encodalplayerpersonal.data.local.MediaEntryEntity
import com.example.encodalplayerpersonal.ui.components.EqualizerBottomSheet
import com.example.encodalplayerpersonal.ui.components.QueueBottomSheet
import com.example.encodalplayerpersonal.ui.components.SleepTimerBottomSheet
import com.example.encodalplayerpersonal.ui.components.SpeedBottomSheet
import com.example.encodalplayerpersonal.ui.viewmodel.PlaybackPosition
import com.example.encodalplayerpersonal.ui.viewmodel.PlayerViewModel
import com.example.encodalplayerpersonal.util.formatDuration
import kotlinx.coroutines.flow.StateFlow

private val MusicBg = Color(0xFF5F5F5F)

private enum class MusicSheet { NONE, EQ, SPEED, SLEEP, QUEUE }

@Composable
fun MusicPlayerScreen(
  viewModel: PlayerViewModel,
  onBack: () -> Unit,
  onShare: (MediaEntryEntity) -> Unit,
  onToggleFavorite: (MediaEntryEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ui by viewModel.uiState.collectAsStateWithLifecycle()
  val entry = ui.currentEntry
  var sheet by remember { mutableStateOf(MusicSheet.NONE) }
  var menuOpen by remember { mutableStateOf(false) }
  var lyricsOpen by remember { mutableStateOf(false) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(Color(0xFF535353), MusicBg)))
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("music_player_screen"),
  ) {
    // Top bar: collapse, title + artist, share
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(30.dp))
      }
      Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = entry?.title.orEmpty(),
          color = Color.White,
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(text = entry?.folderName ?: "Unknown", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, maxLines = 1)
      }
      IconButton(onClick = { entry?.let(onShare) }) {
        Icon(Icons.Outlined.Share, contentDescription = "Share", tint = Color.White)
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
      VinylDeck(isPlaying = ui.isPlaying)
    }

    // Action row: equalizer, A-B repeat, speed, favourite, more
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = { sheet = MusicSheet.EQ }) {
        Icon(Icons.Outlined.Tune, contentDescription = "Equalizer", tint = Color.White, modifier = Modifier.size(28.dp))
      }
      val abActive = ui.abLoopStartMs != null
      IconButton(onClick = { viewModel.cycleAbLoop() }, modifier = Modifier.testTag("music_ab_loop")) {
        Text(
          text = if (ui.abLoopEndMs != null) "A⇄B" else if (abActive) "A→" else "A→\n←B",
          color = if (abActive) Color(0xFF7CC4FF) else Color.White,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
          lineHeight = 13.sp,
        )
      }
      IconButton(onClick = { sheet = MusicSheet.SPEED }) {
        Icon(Icons.Outlined.Speed, contentDescription = "Speed", tint = Color.White, modifier = Modifier.size(28.dp))
      }
      IconButton(onClick = { entry?.let(onToggleFavorite) }, modifier = Modifier.testTag("music_favorite")) {
        Icon(
          if (entry?.isFavorite == true) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
          contentDescription = "Favourite",
          tint = if (entry?.isFavorite == true) Color(0xFFFF6B8A) else Color.White,
          modifier = Modifier.size(28.dp),
        )
      }
      Box {
        IconButton(onClick = { menuOpen = true }) {
          Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.White)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          DropdownMenuItem(
            text = { Text("Sleep timer") },
            onClick = {
              menuOpen = false
              sheet = MusicSheet.SLEEP
            },
          )
          DropdownMenuItem(
            text = { Text("Share") },
            onClick = {
              menuOpen = false
              entry?.let(onShare)
            },
          )
        }
      }
    }

    MusicSeekBar(
      positionFlow = viewModel.positionFlow,
      fallbackDurationMs = ui.durationMs,
      onSeek = { viewModel.seekTo(it) },
    )

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = { viewModel.toggleShuffle() }, modifier = Modifier.testTag("music_shuffle")) {
        Icon(
          Icons.Default.Shuffle,
          contentDescription = "Shuffle",
          tint = if (ui.shuffleEnabled) Color(0xFF7CC4FF) else Color.White,
          modifier = Modifier.size(28.dp),
        )
      }
      IconButton(onClick = { viewModel.playPrevious() }) {
        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
      }
      Box(
        modifier =
          Modifier.size(84.dp)
            .clip(CircleShape)
            .border(3.dp, Color.White, CircleShape)
            .clickable { viewModel.togglePlayPause() }
            .testTag("music_play_pause"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          if (ui.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          contentDescription = if (ui.isPlaying) "Pause" else "Play",
          tint = Color.White,
          modifier = Modifier.size(48.dp),
        )
      }
      IconButton(onClick = { viewModel.playNext() }) {
        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
      }
      IconButton(onClick = { viewModel.cycleRepeatMode() }, modifier = Modifier.testTag("music_repeat")) {
        Icon(
          if (ui.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
          contentDescription = "Repeat",
          tint = if (ui.repeatMode == Player.REPEAT_MODE_OFF) Color.White else Color(0xFF7CC4FF),
          modifier = Modifier.size(28.dp),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { lyricsOpen = true }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Icon(Icons.AutoMirrored.Outlined.Notes, null, tint = Color.White)
        Text("Lyrics", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = 1.sp)
      }
      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp)).clickable { sheet = MusicSheet.QUEUE }.padding(8.dp).testTag("music_queue"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Icon(Icons.AutoMirrored.Outlined.PlaylistPlay, null, tint = Color.White)
        Text("Playing Queue", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = 1.sp)
      }
    }
    Spacer(Modifier.height(10.dp))
  }

  when (sheet) {
    MusicSheet.EQ ->
      EqualizerBottomSheet(
        eqState = ui.equalizerState,
        onToggleEnabled = { viewModel.setEqualizerEnabled(it) },
        onBandChange = { idx, level -> viewModel.setEqualizerBand(idx, level) },
        onSelectPreset = { viewModel.selectEqualizerPreset(it) },
        onDismiss = { sheet = MusicSheet.NONE },
      )
    MusicSheet.SPEED ->
      SpeedBottomSheet(
        currentSpeed = ui.playbackSpeed,
        onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
        onDismiss = { sheet = MusicSheet.NONE },
      )
    MusicSheet.SLEEP ->
      SleepTimerBottomSheet(
        uiState = ui,
        onStartTimer = { viewModel.startSleepTimer(it) },
        onEndOfMedia = { viewModel.setSleepAtEndOfMedia() },
        onCancelTimer = { viewModel.cancelSleepTimer() },
        onDismiss = { sheet = MusicSheet.NONE },
      )
    MusicSheet.QUEUE ->
      QueueBottomSheet(
        uiState = ui,
        onSelectIndex = { viewModel.playQueueIndex(it) },
        onDismiss = { sheet = MusicSheet.NONE },
      )
    MusicSheet.NONE -> Unit
  }

  if (lyricsOpen) {
    AlertDialog(
      onDismissRequest = { lyricsOpen = false },
      title = { Text("Lyrics") },
      text = { Text("No lyrics were found for this track.") },
      confirmButton = { TextButton(onClick = { lyricsOpen = false }) { Text("OK") } },
    )
  }
}

/** Spinning record with a tonearm that swings onto the disc while playing. */
@Composable
private fun VinylDeck(isPlaying: Boolean) {
  val rotation = remember { Animatable(0f) }
  LaunchedEffect(isPlaying) {
    if (isPlaying) {
      // One turn every 6 seconds, effectively forever; stops exactly where it is on pause.
      rotation.animateTo(
        targetValue = rotation.value + 360f * 5000f,
        animationSpec = tween(durationMillis = 6000 * 5000, easing = LinearEasing),
      )
    } else {
      rotation.stop()
    }
  }
  val armAngle by animateFloatAsState(targetValue = if (isPlaying) 0f else -24f, animationSpec = tween(450), label = "tonearm")

  Box(modifier = Modifier.fillMaxWidth().aspectRatio(0.95f), contentAlignment = Alignment.BottomCenter) {
    Box(
      modifier =
        Modifier.fillMaxWidth(0.84f)
          .aspectRatio(1f)
          .graphicsLayer { rotationZ = rotation.value % 360f }
          .testTag("vinyl_disc"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        drawCircle(Color(0xFF858585), radius = r)
        drawCircle(Brush.sweepGradient(listOf(Color(0xFF0A0A0A), Color(0xFF2B2B2B), Color(0xFF050505), Color(0xFF262626), Color(0xFF0A0A0A)), c), radius = r * 0.93f, center = c)
        // grooves
        var gr = r * 0.40f
        while (gr < r * 0.9f) {
          drawCircle(Color.White.copy(alpha = 0.04f), radius = gr, center = c, style = Stroke(width = 1.2f))
          gr += r * 0.045f
        }
        drawCircle(Color(0xFF111111), radius = r * 0.66f, center = c)
        drawCircle(Color(0xFF858585), radius = r * 0.62f, center = c)
      }
      Icon(
        Icons.Default.MusicNote,
        contentDescription = null,
        tint = Color(0xFF6B6D75),
        modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.34f).aspectRatio(1f),
      )
    }

    // Tonearm, pivoting at its top circle.
    Canvas(
      modifier =
        Modifier.align(Alignment.TopEnd)
          .fillMaxWidth(0.62f)
          .aspectRatio(1.2f)
          .graphicsLayer {
            transformOrigin = TransformOrigin(0.12f, 0.12f)
            rotationZ = armAngle
          },
    ) {
      val pivot = Offset(size.width * 0.12f, size.height * 0.12f)
      val path =
        Path().apply {
          moveTo(pivot.x, pivot.y)
          lineTo(size.width * 0.62f, size.height * 0.34f)
          quadraticTo(size.width * 0.78f, size.height * 0.40f, size.width * 0.86f, size.height * 0.55f)
        }
      drawPath(path, Color(0xFFEDEDED), style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
      drawCircle(Color(0xFFF5F5F5), radius = size.width * 0.075f, center = pivot)
      drawCircle(Color(0xFF9A9A9A), radius = size.width * 0.045f, center = pivot)
      drawRoundRect(
        Color(0xFFF2F2F2),
        topLeft = Offset(size.width * 0.82f, size.height * 0.52f),
        size = androidx.compose.ui.geometry.Size(size.width * 0.12f, size.height * 0.14f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
      )
    }
  }
}

/** Isolated from the screen so the position tick redraws only the slider and the two times. */
@Composable
private fun MusicSeekBar(
  positionFlow: StateFlow<PlaybackPosition>,
  fallbackDurationMs: Long,
  onSeek: (Long) -> Unit,
) {
  val position by positionFlow.collectAsStateWithLifecycle()
  var scrubbing by remember { mutableStateOf(false) }
  var scrubMs by remember { mutableLongStateOf(0L) }
  val duration = (if (position.durationMs > 0L) position.durationMs else fallbackDurationMs).coerceAtLeast(1L)
  val shown = if (scrubbing) scrubMs else position.positionMs

  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(formatDuration(shown), color = Color.White, fontSize = 15.sp)
      Text(formatDuration(duration), color = Color.White, fontSize = 15.sp)
    }
    Slider(
      value = shown.toFloat().coerceIn(0f, duration.toFloat()),
      onValueChange = {
        scrubbing = true
        scrubMs = it.toLong()
      },
      onValueChangeFinished = {
        onSeek(scrubMs)
        scrubbing = false
      },
      valueRange = 0f..duration.toFloat(),
      colors =
        SliderDefaults.colors(
          thumbColor = Color(0xFF3B8CFF),
          activeTrackColor = Color(0xFF3B8CFF),
          inactiveTrackColor = Color.White.copy(alpha = 0.45f),
        ),
      modifier = Modifier.fillMaxWidth().testTag("music_seekbar"),
    )
  }
}

/** The dark pill shown above the bottom bar while a track is loaded. */
@Composable
fun MiniPlayer(
  title: String,
  subtitle: String,
  isPlaying: Boolean,
  onTogglePlay: () -> Unit,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .height(60.dp)
        .clip(RoundedCornerShape(30.dp))
        .background(Color(0xFF2E2E2E))
        .clickable(onClick = onOpen)
        .testTag("mini_player"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(60.dp)
          .background(Color(0xFFF1E8FF), RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 30.dp, bottomEnd = 30.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFFB366FF), modifier = Modifier.size(32.dp))
    }
    Spacer(Modifier.width(14.dp))
    Text(
      text = "$title - $subtitle",
      color = Color.White,
      fontSize = 16.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Box(
      modifier = Modifier.size(42.dp).clip(CircleShape).border(2.dp, Color.White, CircleShape).clickable(onClick = onTogglePlay).testTag("mini_player_toggle"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
    }
    IconButton(onClick = onOpen) {
      Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = "Open player", tint = Color.White)
    }
  }
}
