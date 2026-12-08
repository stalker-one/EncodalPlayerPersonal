package com.example.encodalplayerpersonal.ui.screens

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.encodalplayerpersonal.transfer.HistoryDirection
import com.example.encodalplayerpersonal.transfer.HistoryEntry
import com.example.encodalplayerpersonal.transfer.IncomingFile
import com.example.encodalplayerpersonal.transfer.IncomingStatus
import com.example.encodalplayerpersonal.transfer.ItemTransferStatus
import com.example.encodalplayerpersonal.transfer.OutgoingItemState
import com.example.encodalplayerpersonal.transfer.OutgoingTargetState
import com.example.encodalplayerpersonal.transfer.Peer
import com.example.encodalplayerpersonal.transfer.QrCodes
import com.example.encodalplayerpersonal.transfer.SendItem
import com.example.encodalplayerpersonal.transfer.TransferMode
import com.example.encodalplayerpersonal.transfer.TransferUiState
import com.example.encodalplayerpersonal.transfer.TransferViewModel
import com.example.encodalplayerpersonal.ui.theme.AmberAccent
import com.example.encodalplayerpersonal.ui.theme.CobaltBlue
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.MintAccent
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg
import com.example.encodalplayerpersonal.ui.theme.RoseDanger
import com.example.encodalplayerpersonal.util.formatFileSize
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun TransferScreen(
  viewModel: TransferViewModel,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  /** When set, file picking opens the in-app Select Files screen instead of the system picker. */
  onOpenPicker: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val systemPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      viewModel.onFilesPicked(uris)
    }
  val openFilePicker: () -> Unit = { onOpenPicker?.invoke() ?: systemPicker.launch(arrayOf("*/*")) }

  // Keep the screen awake while sending or receiving so Wi-Fi stays at peak throughput.
  val view = LocalView.current
  val busy = state.sending || state.receiving || state.incoming.any { it.status == IncomingStatus.RECEIVING }
  DisposableEffect(busy) {
    view.keepScreenOn = busy
    onDispose { view.keepScreenOn = false }
  }

  // Automatic periodic discovery while browsing the Send screen.
  LaunchedEffect(state.mode) {
    if (state.mode == TransferMode.SEND) {
      viewModel.scanForDevices()
      while (true) {
        delay(5_500L)
        if (!viewModel.uiState.value.scanning && !viewModel.uiState.value.sending) {
          viewModel.scanForDevices()
        }
      }
    }
  }

  LaunchedEffect(state.pendingPick) {
    if (state.pendingPick) {
      viewModel.consumePendingPick()
      openFilePicker()
    }
  }

  val startScan: () -> Unit = {
    val options =
      GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    GmsBarcodeScanning.getClient(context, options)
      .startScan()
      .addOnSuccessListener { barcode ->
        val ok = viewModel.onQrScanned(barcode.rawValue.orEmpty())
        if (ok && viewModel.uiState.value.selectedFiles.isEmpty()) openFilePicker()
      }
      .addOnFailureListener {
        viewModel.reportMessage(
          "QR scanner unavailable (${it.message ?: "needs Google Play services"}). Enter address manually."
        )
      }
  }

  Column(modifier = modifier.fillMaxSize()) {
    ScreenTopBar(
      title = "Quick Share",
      subtitle = "Multi-stream Wi-Fi & Hotspot • Group Send",
      onBack = onBack,
      actions = {
        IconButton(onClick = startScan, modifier = Modifier.testTag("transfer_scan_qr_btn")) {
          Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan QR code")
        }
      },
    )

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.weight(1f).fillMaxWidth(),
    ) {
      item { DeviceStrip(state.deviceName, state.receiveTransport) }

      item {
        HeroModeSelector(
          mode = state.mode,
          receiving = state.receiving,
          historyCount = state.history.size,
          onSelect = viewModel::setMode,
        )
      }

      state.message?.let { message ->
        item {
          Surface(
            color = ElectricCyan.copy(alpha = 0.14f),
            shape = RoundedCornerShape(14.dp),
            modifier =
              Modifier.fillMaxWidth()
                .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
          ) {
            Row(
              modifier = Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              IconButton(onClick = viewModel::clearMessage) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss")
              }
            }
          }
        }
      }

      val showDashboard =
        state.sending ||
          state.targetSessions.any { !it.allDone } ||
          state.incoming.any { it.status == IncomingStatus.RECEIVING || it.status == IncomingStatus.PAUSED }
      if (showDashboard) {
        item {
          GlobalSpeedDashboard(
            state = state,
            onPauseAll = viewModel::pauseAll,
            onResumeAll = viewModel::resumeAll,
            onCancelAll = viewModel::cancelSending,
          )
        }
      }

      when (state.mode) {
        TransferMode.SEND ->
          sendSection(
            state = state,
            viewModel = viewModel,
            onScanQr = startScan,
            onBluetooth = { shareViaBluetooth(context, viewModel.selectedUris()) },
            onPickFiles = openFilePicker,
          )
        TransferMode.RECEIVE -> receiveSection(state, viewModel)
        TransferMode.HISTORY -> historySection(state, viewModel)
      }
    }
  }
}

@Composable
private fun DeviceStrip(name: String, transport: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(
      modifier =
        Modifier.size(42.dp)
          .clip(CircleShape)
          .background(
            Brush.linearGradient(listOf(ElectricCyan.copy(alpha = 0.25f), CobaltBlue.copy(alpha = 0.25f)))
          )
          .border(1.dp, ElectricCyan.copy(alpha = 0.45f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = ElectricCyan)
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        name.ifBlank { "This device" },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        "$transport ready • Zero mobile data • Parallel TCP streams",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun HeroModeSelector(
  mode: TransferMode,
  receiving: Boolean,
  historyCount: Int,
  onSelect: (TransferMode) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
      HeroActionCard(
        title = "Send",
        subtitle = "Files, Apps, Group",
        selected = mode == TransferMode.SEND,
        accent = ElectricCyan,
        secondary = CobaltBlue,
        icon = { Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = Color.White) },
        modifier = Modifier.weight(1f),
        onClick = { onSelect(TransferMode.SEND) },
      )
      HeroActionCard(
        title = "Receive",
        subtitle = if (receiving) "Listening now" else "Wait for files",
        selected = mode == TransferMode.RECEIVE,
        accent = MintAccent,
        secondary = Color(0xFF059669),
        icon = { Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = Color.White) },
        modifier = Modifier.weight(1f),
        onClick = { onSelect(TransferMode.RECEIVE) },
      )
    }
    Surface(
      color =
        if (mode == TransferMode.HISTORY) ElectricCyan.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
      shape = RoundedCornerShape(12.dp),
      modifier =
        Modifier.fillMaxWidth()
          .border(
            1.dp,
            if (mode == TransferMode.HISTORY) ElectricCyan else MaterialTheme.colorScheme.outlineVariant,
            RoundedCornerShape(12.dp),
          )
          .clip(RoundedCornerShape(12.dp))
          .clickable { onSelect(TransferMode.HISTORY) },
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          Icons.Default.History,
          contentDescription = null,
          tint = if (mode == TransferMode.HISTORY) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          if (historyCount > 0) "Transfer History ($historyCount)" else "Transfer History",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = if (mode == TransferMode.HISTORY) ElectricCyan else MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun HeroActionCard(
  title: String,
  subtitle: String,
  selected: Boolean,
  accent: Color,
  secondary: Color,
  icon: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val bg =
    if (selected) Brush.linearGradient(listOf(accent, secondary))
    else Brush.linearGradient(
      listOf(
        MaterialTheme.colorScheme.surfaceContainerLow,
        MaterialTheme.colorScheme.surfaceContainer,
      )
    )
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(20.dp))
        .background(bg)
        .border(
          width = if (selected) 1.5.dp else 1.dp,
          color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
          shape = RoundedCornerShape(20.dp),
        )
        .clickable(onClick = onClick)
        .padding(14.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.22f) else accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        icon()
      }
      Column {
        Text(
          title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        )
        Text(
          subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun GlobalSpeedDashboard(
  state: TransferUiState,
  onPauseAll: () -> Unit,
  onResumeAll: () -> Unit,
  onCancelAll: () -> Unit,
) {
  val hasActiveSend = state.targetSessions.any { it.isActive }
  val hasPausedSend = state.targetSessions.any { it.hasPausedOrFailed }
  val isSendingOrPaused = state.targetSessions.any { !it.allDone }
  val progress =
    if (state.totalBytes > 0L) (state.sentBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
    else 0f
  val etaSeconds =
    if (state.speedBytesPerSecond > 0L && state.totalBytes > state.sentBytes) {
      (state.totalBytes - state.sentBytes) / state.speedBytesPerSecond
    } else {
      -1L
    }

  Surface(
    color = MintAccent.copy(alpha = 0.12f),
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MintAccent.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.Speed, contentDescription = null, tint = MintAccent)
        Text(
          speedLabel(state.speedBytesPerSecond),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Black,
          color = MintAccent,
          modifier = Modifier.weight(1f),
        )
        if (state.targetSessions.size > 1) {
          Surface(
            color = ElectricCyan.copy(alpha = 0.18f),
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              "Group ×${state.targetSessions.size}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = ElectricCyan,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      if (isSendingOrPaused && state.totalBytes > 0L) {
        LinearProgressIndicator(
          progress = { progress },
          color = if (hasActiveSend) MintAccent else AmberAccent,
          trackColor = Color.White.copy(alpha = 0.12f),
          modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            buildString {
              append(formatFileSize(state.sentBytes).ifEmpty { "0 B" })
              append(" / ")
              append(formatFileSize(state.totalBytes).ifEmpty { "0 B" })
              if (etaSeconds >= 0) append(" • ${formatEta(etaSeconds)} left")
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
          if (hasActiveSend) {
            IconButton(onClick = onPauseAll, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.Pause, contentDescription = "Pause all", tint = AmberAccent)
            }
          }
          if (hasPausedSend) {
            IconButton(onClick = onResumeAll, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.PlayArrow, contentDescription = "Resume all", tint = MintAccent)
            }
          }
          IconButton(onClick = onCancelAll, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Cancel all", tint = RoseDanger)
          }
        }
      }
    }
  }
}

@Composable
private fun SectionCard(
  title: String,
  trailing: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
          title.uppercase(),
          style = MaterialTheme.typography.labelMedium,
          color = ElectricCyan,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
      }
      content()
    }
  }
}

// ---- Send Section --------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.sendSection(
  state: TransferUiState,
  viewModel: TransferViewModel,
  onScanQr: () -> Unit,
  onBluetooth: () -> Unit,
  onPickFiles: () -> Unit,
) {
  if (state.targetSessions.isNotEmpty()) {
    item {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
          "ACTIVE & RECENT QUEUE",
          style = MaterialTheme.typography.labelMedium,
          color = ElectricCyan,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        if (state.targetSessions.any { it.allDone }) {
          TextButton(onClick = viewModel::clearFinishedSessions) { Text("Clear finished") }
        }
      }
    }
    items(state.targetSessions, key = { it.targetKey }) { session ->
      OutgoingTargetCard(
        session = session,
        onPauseTarget = { viewModel.pauseTarget(session.targetKey) },
        onResumeTarget = { viewModel.resumeTarget(session.targetKey) },
        onCancelTarget = { viewModel.cancelTarget(session.targetKey) },
        onPauseItem = { id -> viewModel.pauseItem(session.targetKey, id) },
        onResumeItem = { id -> viewModel.resumeItem(session.targetKey, id) },
        onCancelItem = { id -> viewModel.cancelItem(session.targetKey, id) },
      )
    }
  }

  item {
    SectionCard(
      title = "1 · Choose files",
      trailing = {
        if (state.selectedFiles.isNotEmpty()) {
          val total = state.selectedFiles.sumOf { it.sizeBytes }
          Text(
            "${state.selectedFiles.size} • ${formatFileSize(total).ifEmpty { "0 B" }}",
            style = MaterialTheme.typography.labelMedium,
            color = MintAccent,
            fontWeight = FontWeight.Bold,
          )
        }
      },
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = onPickFiles,
          colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
          modifier = Modifier.weight(1f).testTag("transfer_pick_files_btn"),
        ) {
          Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            if (state.selectedFiles.isEmpty()) "Select Files" else "Add More Files",
            fontWeight = FontWeight.Bold,
          )
        }
        OutlinedButton(
          onClick = onBluetooth,
          enabled = state.selectedFiles.isNotEmpty(),
          modifier = Modifier.testTag("transfer_bluetooth_btn"),
        ) {
          Icon(Icons.Default.Bluetooth, contentDescription = "Bluetooth fallback", modifier = Modifier.size(18.dp))
        }
      }
      if (state.selectedFiles.isEmpty()) {
        Text(
          "Pick videos, music, photos, APKs or documents. Supports pause/resume and group sharing to multiple devices at once.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }

  if (state.selectedFiles.isNotEmpty()) {
    items(state.selectedFiles, key = { it.uri.toString() }) { file ->
      SelectedFileRow(file, enabled = true) { viewModel.removeFile(file) }
    }
  }

  item {
    SectionCard(
      title = "2 · Nearby devices radar",
      trailing = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (state.peers.size > 1) {
            TextButton(onClick = viewModel::selectAllPeers) {
              Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(
                if (state.selectedPeers.size == state.peers.size) "Unselect all" else "Select all",
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
          IconButton(onClick = viewModel::scanForDevices, enabled = !state.scanning) {
            Icon(Icons.Default.Refresh, contentDescription = "Scan nearby")
          }
        }
      },
    ) {
      RadarDiscoveryArena(
        deviceName = state.deviceName,
        scanning = state.scanning,
        peers = state.peers,
        selectedPeerKeys = state.selectedPeers.map { it.key }.toSet(),
        onPeerTap = viewModel::onPeerTapped,
      )

      if (state.peers.isNotEmpty()) {
        Text(
          if (state.selectedPeers.size > 1) {
            "Group Share active: ${state.selectedPeers.size} devices selected"
          } else {
            "Tap a device to toggle selection (select multiple for Group Share)"
          },
          style = MaterialTheme.typography.labelSmall,
          color = if (state.selectedPeers.size > 1) MintAccent else MaterialTheme.colorScheme.onSurfaceVariant,
          fontWeight = if (state.selectedPeers.size > 1) FontWeight.Bold else FontWeight.Normal,
        )
        state.peers.forEach { peer ->
          val isSelected = state.selectedPeers.any { it.key == peer.key }
          PeerRow(peer = peer, selected = isSelected, enabled = true) {
            viewModel.togglePeerSelection(peer)
          }
        }
      }

      Button(
        onClick = onScanQr,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = ElectricCyan,
          ),
        modifier = Modifier.fillMaxWidth().testTag("transfer_scan_qr_inline_btn"),
      ) {
        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Scan QR code to connect", fontWeight = FontWeight.Bold)
      }

      var manualOpen by rememberSaveable { mutableStateOf(false) }
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { manualOpen = !manualOpen }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Connect manually (IP & PIN)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Icon(if (manualOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
      }
      AnimatedVisibility(visible = manualOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = state.manualAddress,
            onValueChange = viewModel::setManualAddress,
            label = { Text("Address (e.g. 192.168.1.20)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("transfer_address_input"),
          )
          OutlinedTextField(
            value = state.pinInput,
            onValueChange = viewModel::setPinInput,
            label = { Text("PIN shown on the receiver") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth().testTag("transfer_pin_input"),
          )
        }
      }
    }
  }

  item {
    val fileCountLabel =
      state.selectedFiles.size.takeIf { it > 0 }?.let { "$it file${if (it == 1) "" else "s"}" }
        ?: "files"
    val sendLabel =
      when {
        state.selectedPeers.size > 1 ->
          "Group Send $fileCountLabel to ${state.selectedPeers.size} devices"
        state.selectedPeers.size == 1 ->
          "Send $fileCountLabel to ${state.selectedPeers.first().name}"
        else -> "Send $fileCountLabel"
      }
    Button(
      onClick = viewModel::startSending,
      colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("transfer_send_btn"),
    ) {
      Icon(
        if (state.selectedPeers.size > 1) Icons.Default.Group else Icons.Default.FileUpload,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(sendLabel, fontWeight = FontWeight.ExtraBold)
    }
  }
}

@Composable
private fun RadarDiscoveryArena(
  deviceName: String,
  scanning: Boolean,
  peers: List<Peer>,
  selectedPeerKeys: Set<String>,
  onPeerTap: (Peer) -> Unit,
) {
  val transition = rememberInfiniteTransition(label = "radarArena")
  val sweepAngle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
      label = "radarSweep",
    )
  val pulse by
    transition.animateFloat(
      initialValue = 0.35f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
      label = "radarPulse",
    )

  val arenaSize: Dp = 228.dp
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(arenaSize)
        .clip(RoundedCornerShape(16.dp))
        .background(
          Brush.radialGradient(
            listOf(ElectricCyan.copy(alpha = 0.14f), ObsidianBg.copy(alpha = 0.85f))
          )
        ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(arenaSize)) {
      val c = Offset(size.width / 2f, size.height / 2f)
      val maxR = size.minDimension * 0.45f
      listOf(0.38f, 0.68f, 1.0f).forEach { factor ->
        drawCircle(
          color = ElectricCyan.copy(alpha = 0.22f),
          radius = maxR * factor,
          center = c,
          style = Stroke(width = 1.5.dp.toPx()),
        )
      }
      if (scanning) {
        drawCircle(
          color = MintAccent.copy(alpha = (1f - pulse) * 0.45f),
          radius = maxR * pulse,
          center = c,
          style = Stroke(width = 2.dp.toPx()),
        )
        rotate(degrees = sweepAngle, pivot = c) {
          drawArc(
            brush =
              Brush.sweepGradient(
                0f to Color.Transparent,
                0.72f to Color.Transparent,
                1.0f to ElectricCyan.copy(alpha = 0.36f),
                center = c,
              ),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = true,
            topLeft = Offset(c.x - maxR, c.y - maxR),
            size = androidx.compose.ui.geometry.Size(maxR * 2f, maxR * 2f),
          )
        }
      }
    }

    // Center node: current device
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        modifier =
          Modifier.size(46.dp)
            .clip(CircleShape)
            .background(ElectricCyan.copy(alpha = 0.22f))
            .border(2.dp, ElectricCyan, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = ElectricCyan)
      }
      Spacer(Modifier.height(3.dp))
      Text(
        deviceName.take(12).ifBlank { "You" },
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.85f),
        fontWeight = FontWeight.SemiBold,
      )
    }

    // Nearby peer avatar bubbles placed around the radar
    if (peers.isEmpty()) {
      Text(
        if (scanning) "Scanning nearby Wi-Fi & Hotspot…" else "Tap refresh or open Receive on nearby devices",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 10.dp),
      )
    } else {
      val orbitRadiusDp = 76f
      peers.take(6).forEachIndexed { index, peer ->
        val angleRad = (-PI / 2.0) + (2.0 * PI * index / peers.take(6).size)
        val dx = (cos(angleRad) * orbitRadiusDp).dp
        val dy = (sin(angleRad) * orbitRadiusDp).dp
        val selected = peer.key in selectedPeerKeys
        RadarPeerBubble(
          peer = peer,
          selected = selected,
          modifier = Modifier.offset(x = dx, y = dy),
          onClick = { onPeerTap(peer) },
        )
      }
    }
  }
}

@Composable
private fun RadarPeerBubble(
  peer: Peer,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp),
  ) {
    Box {
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(CircleShape)
            .background(if (selected) MintAccent else MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
              2.dp,
              if (selected) Color.White else ElectricCyan,
              CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          peer.name.take(2).uppercase(),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Black,
          color = if (selected) ObsidianBg else ElectricCyan,
        )
      }
      if (selected) {
        Box(
          modifier =
            Modifier.size(16.dp)
              .align(Alignment.BottomEnd)
              .clip(CircleShape)
              .background(ElectricCyan)
              .border(1.5.dp, ObsidianBg, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Default.Check, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(10.dp))
        }
      }
    }
    Text(
      peer.name.take(10),
      style = MaterialTheme.typography.labelSmall,
      color = Color.White,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun OutgoingTargetCard(
  session: OutgoingTargetState,
  onPauseTarget: () -> Unit,
  onResumeTarget: () -> Unit,
  onCancelTarget: () -> Unit,
  onPauseItem: (Long) -> Unit,
  onResumeItem: (Long) -> Unit,
  onCancelItem: (Long) -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(
          1.dp,
          if (session.isActive) ElectricCyan.copy(alpha = 0.55f)
          else MaterialTheme.colorScheme.outlineVariant,
          RoundedCornerShape(18.dp),
        ),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier = Modifier.size(38.dp).clip(CircleShape).background(ElectricCyan.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = ElectricCyan)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            session.deviceName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            "${session.host} • ${session.transport} • " +
              if (session.isActive) speedLabel(session.speedBytesPerSecond)
              else if (session.allDone) "Completed"
              else if (session.hasPausedOrFailed) "Paused / Interrupted"
              else "Queued",
            style = MaterialTheme.typography.labelSmall,
            color = if (session.isActive) MintAccent else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (session.isActive) {
          IconButton(onClick = onPauseTarget, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Pause, contentDescription = "Pause device", tint = AmberAccent)
          }
        }
        if (session.hasPausedOrFailed) {
          IconButton(onClick = onResumeTarget, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Resume device", tint = MintAccent)
          }
        }
        if (!session.allDone) {
          IconButton(onClick = onCancelTarget, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Cancel device", tint = RoseDanger)
          }
        }
      }

      session.items.forEach { item ->
        OutgoingItemRow(
          item = item,
          onPause = { onPauseItem(item.transferId) },
          onResume = { onResumeItem(item.transferId) },
          onCancel = { onCancelItem(item.transferId) },
        )
      }
    }
  }
}

@Composable
private fun OutgoingItemRow(
  item: OutgoingItemState,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onCancel: () -> Unit,
) {
  val progress =
    when (item.status) {
      ItemTransferStatus.DONE -> 1f
      else ->
        if (item.totalBytes > 0L) (item.sentBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
        else 0f
    }
  val barColor =
    when (item.status) {
      ItemTransferStatus.DONE -> MintAccent
      ItemTransferStatus.SENDING, ItemTransferStatus.QUEUED -> ElectricCyan
      ItemTransferStatus.PAUSED -> AmberAccent
      ItemTransferStatus.FAILED, ItemTransferStatus.CANCELLED -> RoseDanger
    }
  val eta =
    if (item.status == ItemTransferStatus.SENDING && item.speedBytesPerSecond > 0L && item.totalBytes > item.sentBytes) {
      " • ${formatEta((item.totalBytes - item.sentBytes) / item.speedBytesPerSecond)}"
    } else {
      ""
    }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
          Icons.Default.InsertDriveFile,
          contentDescription = null,
          tint = barColor,
          modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(
            when (item.status) {
              ItemTransferStatus.DONE -> "Sent • ${formatFileSize(item.totalBytes).ifEmpty { "0 B" }}"
              ItemTransferStatus.SENDING ->
                "${formatFileSize(item.sentBytes).ifEmpty { "0 B" }} / ${formatFileSize(item.totalBytes)} • ${speedLabel(item.speedBytesPerSecond)}$eta"
              ItemTransferStatus.QUEUED -> "Waiting to send • ${formatFileSize(item.totalBytes)}"
              ItemTransferStatus.PAUSED ->
                "Paused at ${(progress * 100).toInt()}% • ${formatFileSize(item.sentBytes)} / ${formatFileSize(item.totalBytes)}"
              ItemTransferStatus.FAILED -> item.error ?: "Interrupted — tap Resume"
              ItemTransferStatus.CANCELLED -> "Cancelled"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (item.status == ItemTransferStatus.FAILED) RoseDanger else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        when (item.status) {
          ItemTransferStatus.SENDING, ItemTransferStatus.QUEUED -> {
            IconButton(onClick = onPause, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.Pause, contentDescription = "Pause", tint = AmberAccent, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.Close, contentDescription = "Cancel", tint = RoseDanger, modifier = Modifier.size(18.dp))
            }
          }
          ItemTransferStatus.PAUSED, ItemTransferStatus.FAILED -> {
            IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = MintAccent, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
              Icon(Icons.Default.Close, contentDescription = "Cancel", tint = RoseDanger, modifier = Modifier.size(18.dp))
            }
          }
          ItemTransferStatus.DONE ->
            Icon(Icons.Default.CheckCircle, contentDescription = "Sent", tint = MintAccent, modifier = Modifier.size(20.dp))
          ItemTransferStatus.CANCELLED -> Unit
        }
      }
      if (item.status != ItemTransferStatus.CANCELLED) {
        LinearProgressIndicator(
          progress = { progress },
          color = barColor,
          trackColor = Color.White.copy(alpha = 0.1f),
          strokeCap = StrokeCap.Round,
          modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
        )
      }
    }
  }
}

@Composable
private fun SelectedFileRow(file: SendItem, enabled: Boolean, onRemove: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          formatFileSize(file.sizeBytes).ifEmpty { "0 B" },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(onClick = onRemove, enabled = enabled) {
        Icon(Icons.Default.Close, contentDescription = "Remove")
      }
    }
  }
}

@Composable
private fun PeerRow(peer: Peer, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
  Surface(
    color = if (selected) MintAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, if (selected) MintAccent else Color.Transparent, RoundedCornerShape(14.dp))
        .clip(RoundedCornerShape(14.dp))
        .clickable(enabled = enabled, onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(38.dp)
            .clip(CircleShape)
            .background(if (selected) MintAccent else ElectricCyan.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          if (selected) Icons.Default.Check else Icons.Default.PhoneAndroid,
          contentDescription = null,
          tint = if (selected) ObsidianBg else ElectricCyan,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(peer.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          "${peer.host} • ${peer.transport}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        if (selected) "Selected" else "Select",
        color = if (selected) MintAccent else ElectricCyan,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelLarge,
      )
    }
  }
}

// ---- Receive Section -----------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.receiveSection(
  state: TransferUiState,
  viewModel: TransferViewModel,
) {
  item {
    SectionCard(
      title = if (state.receiving) "Ready to receive • ${state.receiveTransport}" else "Receive files",
      trailing = {
        if (state.receiving) {
          Icon(Icons.Default.Wifi, contentDescription = null, tint = MintAccent, modifier = Modifier.size(18.dp))
        }
      },
    ) {
      if (!state.receiving) {
        Text(
          "Tap Start Receiving so nearby senders find this device on the radar, or scan the generated QR code. Interrupted transfers resume automatically without losing progress.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
          onClick = viewModel::startReceiving,
          colors = ButtonDefaults.buttonColors(containerColor = MintAccent, contentColor = ObsidianBg),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("transfer_start_receiving_btn"),
        ) {
          Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Start Receiving", fontWeight = FontWeight.ExtraBold)
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("PIN", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              state.pin,
              fontSize = 36.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 6.sp,
              color = MintAccent,
            )
          }
          state.receiveAddress?.let { address ->
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Address", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(address, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
          }
        }

        QrCodes.payload(state.receiveAddress, state.pin)?.let { payload ->
          val qr = remember(payload) { QrCodes.bitmap(payload).asImageBitmap() }
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Image(
              bitmap = qr,
              contentDescription = "QR code for connecting to this device",
              modifier =
                Modifier.size(210.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color.White)
                  .padding(8.dp)
                  .testTag("transfer_qr_image"),
            )
            Text(
              "Scan this QR or tap ${state.deviceName} on the sender",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        OutlinedButton(onClick = viewModel::stopReceiving, modifier = Modifier.fillMaxWidth()) {
          Text("Stop Receiving")
        }
      }
    }
  }

  if (state.incoming.isNotEmpty()) {
    items(state.incoming.asReversed(), key = { it.key }) { file ->
      IncomingRow(file = file, onCancel = { viewModel.cancelIncoming(file.key) })
    }
  }
}

@Composable
private fun IncomingRow(file: IncomingFile, onCancel: () -> Unit) {
  val progress =
    if (file.totalBytes > 0L) (file.receivedBytes.toFloat() / file.totalBytes.toFloat()).coerceIn(0f, 1f)
    else 0f
  val accent =
    when (file.status) {
      IncomingStatus.DONE -> MintAccent
      IncomingStatus.RECEIVING -> ElectricCyan
      IncomingStatus.PAUSED -> AmberAccent
      IncomingStatus.FAILED -> RoseDanger
    }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(16.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(1f)) {
          Text(file.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          if (file.senderName.isNotBlank()) {
            Text(
              "From ${file.senderName}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        when (file.status) {
          IncomingStatus.DONE -> Icon(Icons.Default.CheckCircle, contentDescription = "Received", tint = MintAccent)
          IncomingStatus.FAILED -> Icon(Icons.Default.ErrorOutline, contentDescription = "Failed", tint = RoseDanger)
          IncomingStatus.RECEIVING, IncomingStatus.PAUSED ->
            IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
              Icon(Icons.Default.Close, contentDescription = "Cancel", tint = RoseDanger, modifier = Modifier.size(18.dp))
            }
        }
      }
      when (file.status) {
        IncomingStatus.RECEIVING -> {
          LinearProgressIndicator(
            progress = { progress },
            color = accent,
            trackColor = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
          )
          Text(
            "${formatFileSize(file.receivedBytes).ifEmpty { "0 B" }} / ${formatFileSize(file.totalBytes).ifEmpty { "0 B" }} • ${speedLabel(file.speedBytesPerSecond)}",
            style = MaterialTheme.typography.labelSmall,
            color = MintAccent,
          )
        }
        IncomingStatus.PAUSED -> {
          LinearProgressIndicator(
            progress = { progress },
            color = AmberAccent,
            trackColor = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
          )
          Text(
            "Paused at ${(progress * 100).toInt()}% • Ready to resume (${formatFileSize(file.receivedBytes)} / ${formatFileSize(file.totalBytes)})",
            style = MaterialTheme.typography.labelSmall,
            color = AmberAccent,
          )
        }
        IncomingStatus.DONE ->
          Text(
            "Saved to Downloads/Encodal • ${formatFileSize(file.totalBytes).ifEmpty { "0 B" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MintAccent,
          )
        IncomingStatus.FAILED ->
          Text(file.error ?: "Transfer failed", style = MaterialTheme.typography.labelSmall, color = RoseDanger)
      }
    }
  }
}

// ---- History Section -----------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.historySection(
  state: TransferUiState,
  viewModel: TransferViewModel,
) {
  if (state.history.isEmpty()) {
    item {
      SectionCard("History") {
        Text(
          "Files you send or receive will be listed here, grouped by device.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    return
  }
  item {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        "${state.history.size} transfers • ${state.history.map { it.deviceKey }.distinct().size} devices",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )
      OutlinedButton(onClick = { viewModel.clearHistory(null) }) {
        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Clear all")
      }
    }
  }
  val groups = state.history.groupBy { it.deviceKey }.values.toList()
  items(groups, key = { it.first().deviceKey }) { entries ->
    HistoryDeviceCard(entries) { viewModel.clearHistory(entries.first().deviceKey) }
  }
}

@Composable
private fun HistoryDeviceCard(entries: List<HistoryEntry>, onClear: () -> Unit) {
  val first = entries.first()
  val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
          modifier = Modifier.size(38.dp).clip(CircleShape).background(ElectricCyan.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = ElectricCyan)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            first.deviceName.ifBlank { first.deviceAddress },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            "${entries.size} files • ${formatFileSize(entries.sumOf { it.sizeBytes }).ifEmpty { "0 B" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onClear) {
          Icon(Icons.Default.Close, contentDescription = "Clear this device")
        }
      }
      entries.take(30).forEach { e ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(
            if (e.direction == HistoryDirection.SENT) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
            contentDescription = if (e.direction == HistoryDirection.SENT) "Sent" else "Received",
            tint = if (e.success) MintAccent else RoseDanger,
            modifier = Modifier.size(18.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(e.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              buildString {
                append(formatter.format(Date(e.timestamp)))
                append(" • ")
                append(formatFileSize(e.sizeBytes).ifEmpty { "0 B" })
                if (e.success && e.avgSpeedBytesPerSecond > 0) append(" • ${speedLabel(e.avgSpeedBytesPerSecond)}")
                if (!e.success) append(" • failed")
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

private fun shareViaBluetooth(context: android.content.Context, uris: List<Uri>) {
  if (uris.isEmpty()) return
  val base =
    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
      type = "*/*"
      putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
      clipData =
        ClipData.newRawUri("files", uris.first()).also { c ->
          uris.drop(1).forEach { c.addItem(ClipData.Item(it)) }
        }
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  val direct = Intent(base).setPackage("com.android.bluetooth")
  try {
    context.startActivity(direct)
  } catch (_: Exception) {
    try {
      context.startActivity(
        Intent.createChooser(base, "Send via Bluetooth").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
    } catch (_: Exception) {
      Toast.makeText(context, "No app available to share these files", Toast.LENGTH_SHORT).show()
    }
  }
}

private fun speedLabel(bytesPerSecond: Long): String =
  String.format(Locale.US, "%.1f MB/s", bytesPerSecond / (1024.0 * 1024.0))

private fun formatEta(seconds: Long): String =
  if (seconds >= 3600) "${seconds / 3600}h ${(seconds % 3600) / 60}m"
  else "${seconds / 60}:${"%02d".format(seconds % 60)}"
