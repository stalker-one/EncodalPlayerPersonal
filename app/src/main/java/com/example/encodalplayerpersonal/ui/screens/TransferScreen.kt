package com.example.encodalplayerpersonal.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import com.example.encodalplayerpersonal.transfer.HistoryDirection
import com.example.encodalplayerpersonal.transfer.HistoryEntry
import java.text.DateFormat
import java.util.Date
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import com.example.encodalplayerpersonal.transfer.QrCodes
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.encodalplayerpersonal.transfer.IncomingFile
import com.example.encodalplayerpersonal.transfer.IncomingStatus
import com.example.encodalplayerpersonal.transfer.Peer
import com.example.encodalplayerpersonal.transfer.SendItem
import com.example.encodalplayerpersonal.transfer.TransferMode
import com.example.encodalplayerpersonal.transfer.TransferUiState
import com.example.encodalplayerpersonal.transfer.TransferViewModel
import com.example.encodalplayerpersonal.ui.theme.ElectricCyan
import com.example.encodalplayerpersonal.ui.theme.MintAccent
import com.example.encodalplayerpersonal.ui.theme.ObsidianBg
import com.example.encodalplayerpersonal.util.formatFileSize
import java.util.Locale

@Composable
fun TransferScreen(
  viewModel: TransferViewModel,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  /** When set, file picking opens the in-app Select Files screen instead of the system picker. */
  onOpenPicker: (() -> Unit)? = null,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val systemPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      viewModel.onFilesPicked(uris)
    }
  val openFilePicker: () -> Unit = { onOpenPicker?.invoke() ?: systemPicker.launch(arrayOf("*/*")) }

  // Keep the screen awake while a transfer is running so Wi-Fi stays at full speed.
  val view = LocalView.current
  val busy = state.sending || state.receiving
  DisposableEffect(busy) {
    view.keepScreenOn = busy
    onDispose { view.keepScreenOn = false }
  }
  LaunchedEffect(Unit) { viewModel.scanForDevices() }
  // A nearby device was tapped before any files were chosen: open the picker straight away.
  LaunchedEffect(state.pendingPick) {
    if (state.pendingPick) {
      viewModel.consumePendingPick()
      openFilePicker()
    }
  }

  // Google's code scanner runs in its own UI and needs no camera permission from this app.
  val startScan: () -> Unit = {
    val options =
      GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
    GmsBarcodeScanning.getClient(context, options)
      .startScan()
      .addOnSuccessListener { barcode ->
        val ok = viewModel.onQrScanned(barcode.rawValue.orEmpty())
        if (ok && viewModel.uiState.value.selectedFiles.isEmpty()) openFilePicker()
      }
      .addOnFailureListener {
        viewModel.reportMessage("QR scanner unavailable (${it.message ?: "needs Google Play services"}). Enter the address instead.")
      }
  }

  Column(modifier = modifier.fillMaxSize()) {
  ScreenTopBar(
    title = "Transfer",
    subtitle = "Send and receive files over Wi-Fi",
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
    item { DeviceHeader(state.deviceName) }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ModeButton("Send", state.mode == TransferMode.SEND, Modifier.weight(1f)) {
          viewModel.setMode(TransferMode.SEND)
        }
        ModeButton("Receive", state.mode == TransferMode.RECEIVE, Modifier.weight(1f)) {
          viewModel.setMode(TransferMode.RECEIVE)
        }
        ModeButton("History", state.mode == TransferMode.HISTORY, Modifier.weight(1f)) {
          viewModel.setMode(TransferMode.HISTORY)
        }
      }
    }

    state.message?.let { message ->
      item {
        Surface(
          color = ElectricCyan.copy(alpha = 0.14f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
        ) {
          Row(
            modifier = Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(message, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            IconButton(onClick = viewModel::clearMessage) { Icon(Icons.Default.Close, contentDescription = "Dismiss") }
          }
        }
      }
    }

    if (state.sending || state.incoming.any { it.status == IncomingStatus.RECEIVING }) {
      item { SpeedCard(state) }
    }

    when (state.mode) {
      TransferMode.SEND ->
        sendSection(
          state,
          viewModel,
          onScanQr = startScan,
          onBluetooth = { shareViaBluetooth(context, viewModel.selectedUris()) },
        ) {
          openFilePicker()
        }
      TransferMode.RECEIVE -> receiveSection(state, viewModel)
      TransferMode.HISTORY -> historySection(state, viewModel)
    }
  }
  }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
  Surface(
    color = if (selected) ElectricCyan else MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(14.dp),
    modifier =
      modifier
        .border(1.dp, if (selected) ElectricCyan else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
  ) {
    Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
      Text(
        label,
        fontWeight = FontWeight.Bold,
        color = if (selected) ObsidianBg else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = ElectricCyan, fontWeight = FontWeight.Bold)
      content()
    }
  }
}

@Composable
private fun SpeedCard(state: TransferUiState) {
  Surface(
    color = MintAccent.copy(alpha = 0.12f),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth().border(1.dp, MintAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.Wifi, contentDescription = null, tint = MintAccent)
        Text(
          speedLabel(state.speedBytesPerSecond),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.ExtraBold,
          color = MintAccent,
        )
      }
      if (state.sending && state.totalBytes > 0) {
        LinearProgressIndicator(
          progress = { (state.sentBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f) },
          color = MintAccent,
          trackColor = Color.White.copy(alpha = 0.12f),
          modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        )
        val etaSeconds =
          if (state.speedBytesPerSecond > 0) (state.totalBytes - state.sentBytes) / state.speedBytesPerSecond else -1L
        Text(
          "${formatFileSize(state.sentBytes).ifEmpty { "0 B" }} of ${formatFileSize(state.totalBytes)}" +
            (if (etaSeconds >= 0) " • ${etaSeconds / 60}:${"%02d".format(etaSeconds % 60)} left" else ""),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

// ---- Send ----------------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.sendSection(
  state: TransferUiState,
  viewModel: TransferViewModel,
  onScanQr: () -> Unit,
  onBluetooth: () -> Unit,
  onPickFiles: () -> Unit,
) {
  item {
    Section("1 · Choose files") {
      Button(
        onClick = onPickFiles,
        enabled = !state.sending,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
        modifier = Modifier.fillMaxWidth().testTag("transfer_pick_files_btn"),
      ) {
        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Select Files", fontWeight = FontWeight.Bold)
      }
      if (state.selectedFiles.isEmpty()) {
        Text(
          "Videos, music, photos or any other files. Large files are sent over several parallel streams for maximum speed.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }

  if (state.selectedFiles.isNotEmpty()) {
    items(state.selectedFiles, key = { it.uri.toString() }) { file ->
      SelectedFileRow(file, enabled = !state.sending) { viewModel.removeFile(file) }
    }
  }

  item {
    Section("2 · Nearby devices") {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RadarPulse(active = state.scanning)
        Column(modifier = Modifier.weight(1f)) {
          Text(
            if (state.scanning) "Looking for devices…" else if (state.peers.isEmpty()) "No devices found" else "Tap a device to send",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            "Open Receive on the other device. The PIN is filled in automatically.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = viewModel::scanForDevices, enabled = !state.scanning && !state.sending) {
          Icon(Icons.Default.Refresh, contentDescription = "Scan nearby")
        }
      }
      state.peers.forEach { peer ->
        PeerRow(peer, selected = state.selectedPeer == peer, enabled = !state.sending) { viewModel.onPeerTapped(peer) }
      }
      Button(
        onClick = onScanQr,
        enabled = !state.sending,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
        modifier = Modifier.fillMaxWidth().testTag("transfer_scan_qr_inline_btn"),
      ) {
        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Scan QR code to connect", fontWeight = FontWeight.Bold)
      }
      var manualOpen by rememberSaveable { mutableStateOf(false) }
      Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { manualOpen = !manualOpen }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Connect manually", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Icon(if (manualOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
      }
      AnimatedVisibility(visible = manualOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = state.manualAddress,
            onValueChange = viewModel::setManualAddress,
            label = { Text("Address (e.g. 192.168.1.20)") },
            singleLine = true,
            enabled = !state.sending,
            modifier = Modifier.fillMaxWidth().testTag("transfer_address_input"),
          )
          OutlinedTextField(
            value = state.pinInput,
            onValueChange = viewModel::setPinInput,
            label = { Text("PIN shown on the receiver") },
            singleLine = true,
            enabled = !state.sending,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth().testTag("transfer_pin_input"),
          )
        }
      }
    }
  }

  item {
    if (state.sending) {
      OutlinedButton(onClick = viewModel::cancelSending, modifier = Modifier.fillMaxWidth()) { Text("Cancel transfer") }
    } else {
      Button(
        onClick = viewModel::startSending,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
        modifier = Modifier.fillMaxWidth().testTag("transfer_send_btn"),
      ) {
        Text("Send ${state.selectedFiles.size.takeIf { it > 0 }?.let { "$it file${if (it == 1) "" else "s"}" } ?: "files"}", fontWeight = FontWeight.Bold)
      }
    }
  }

  item {
    OutlinedButton(
      onClick = onBluetooth,
      enabled = state.selectedFiles.isNotEmpty() && !state.sending,
      modifier = Modifier.fillMaxWidth().testTag("transfer_bluetooth_btn"),
    ) {
      Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text("Send via Bluetooth")
    }
    Text(
      "Wi-Fi / hotspot is used for fast transfers. Bluetooth is much slower, so it is only offered as a fallback.",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = 6.dp),
    )
  }
}

@Composable
private fun SelectedFileRow(file: SendItem, enabled: Boolean, onRemove: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          formatFileSize(file.sizeBytes).ifEmpty { "0 B" },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(onClick = onRemove, enabled = enabled) { Icon(Icons.Default.Close, contentDescription = "Remove") }
    }
  }
}

@Composable
private fun PeerRow(peer: Peer, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
  Surface(
    color = if (selected) ElectricCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, if (selected) ElectricCyan else Color.Transparent, RoundedCornerShape(14.dp))
        .clip(RoundedCornerShape(14.dp))
        .clickable(enabled = enabled, onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(ElectricCyan.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = ElectricCyan)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(peer.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${peer.host} • Wi-Fi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Text("Send", color = ElectricCyan, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun DeviceHeader(name: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(
      modifier = Modifier.size(44.dp).clip(CircleShape).background(ElectricCyan.copy(alpha = 0.18f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = ElectricCyan)
    }
    Column {
      Text(name.ifBlank { "This device" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Text(
        "Direct over Wi-Fi or hotspot • no mobile data",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** Expanding rings while scanning; a still dot otherwise. */
@Composable
private fun RadarPulse(active: Boolean) {
  val transition = rememberInfiniteTransition(label = "radar")
  val t by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
      label = "radarT",
    )
  Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
    if (active) {
      Box(
        modifier =
          Modifier.size(44.dp)
            .graphicsLayer {
              scaleX = 0.4f + 0.6f * t
              scaleY = 0.4f + 0.6f * t
              alpha = 1f - t
            }
            .border(2.dp, ElectricCyan, CircleShape)
      )
    }
    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(ElectricCyan))
  }
}

private fun shareViaBluetooth(context: android.content.Context, uris: List<Uri>) {
  if (uris.isEmpty()) return
  val base =
    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
      type = "*/*"
      putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
      clipData = ClipData.newRawUri("files", uris.first()).also { c -> uris.drop(1).forEach { c.addItem(ClipData.Item(it)) } }
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  // Try the system Bluetooth share target first; fall back to the normal share sheet.
  val direct = Intent(base).setPackage("com.android.bluetooth")
  try {
    context.startActivity(direct)
  } catch (_: Exception) {
    try {
      context.startActivity(Intent.createChooser(base, "Send via Bluetooth").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
      Toast.makeText(context, "No app available to share these files", Toast.LENGTH_SHORT).show()
    }
  }
}

// ---- History -------------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.historySection(
  state: TransferUiState,
  viewModel: TransferViewModel,
) {
  if (state.history.isEmpty()) {
    item {
      Section("History") {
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
  items(groups, key = { it.first().deviceKey }) { entries -> HistoryDeviceCard(entries) { viewModel.clearHistory(entries.first().deviceKey) } }
}

@Composable
private fun HistoryDeviceCard(entries: List<HistoryEntry>, onClear: () -> Unit) {
  val first = entries.first()
  val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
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
          Text(first.deviceName.ifBlank { first.deviceAddress }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(
            "${entries.size} files • ${formatFileSize(entries.sumOf { it.sizeBytes }).ifEmpty { "0 B" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onClear) { Icon(Icons.Default.Close, contentDescription = "Clear this device") }
      }
      entries.take(30).forEach { e ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(
            if (e.direction == HistoryDirection.SENT) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
            contentDescription = if (e.direction == HistoryDirection.SENT) "Sent" else "Received",
            tint = if (e.success) MintAccent else MaterialTheme.colorScheme.error,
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

// ---- Receive -------------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.receiveSection(
  state: TransferUiState,
  viewModel: TransferViewModel,
) {
  item {
    Section(if (state.receiving) "Ready to receive" else "Receive files") {
      if (!state.receiving) {
        Text(
          "Start receiving, then enter the PIN on the sending device. Both devices must be on the same Wi-Fi network, or one of them can share a hotspot. Files are saved to Downloads/Encodal.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
          onClick = viewModel::startReceiving,
          colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianBg),
          modifier = Modifier.fillMaxWidth().testTag("transfer_start_receiving_btn"),
        ) {
          Text("Start Receiving", fontWeight = FontWeight.Bold)
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("PIN", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            state.pin,
            fontSize = 40.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 8.sp,
            color = ElectricCyan,
          )
        }
        state.receiveAddress?.let { address ->
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Address", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(address, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                Modifier.size(220.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color.White)
                  .padding(8.dp)
                  .testTag("transfer_qr_image"),
            )
            Text(
              "Scan this with the sending device",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          "Keep this screen open while receiving.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = viewModel::stopReceiving, modifier = Modifier.fillMaxWidth()) { Text("Stop Receiving") }
      }
    }
  }

  if (state.incoming.isNotEmpty()) {
    items(state.incoming.asReversed(), key = { it.id }) { IncomingRow(it) }
  }
}

@Composable
private fun IncomingRow(file: IncomingFile) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          file.name,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        when (file.status) {
          IncomingStatus.DONE -> Icon(Icons.Default.CheckCircle, contentDescription = "Received", tint = MintAccent)
          IncomingStatus.FAILED -> Icon(Icons.Default.ErrorOutline, contentDescription = "Failed", tint = MaterialTheme.colorScheme.error)
          IncomingStatus.RECEIVING -> Unit
        }
      }
      when (file.status) {
        IncomingStatus.RECEIVING -> {
          val progress = if (file.totalBytes > 0) file.receivedBytes.toFloat() / file.totalBytes.toFloat() else 0f
          LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = ElectricCyan,
            trackColor = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
          )
          Text(
            "${formatFileSize(file.receivedBytes).ifEmpty { "0 B" }} of ${formatFileSize(file.totalBytes).ifEmpty { "0 B" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IncomingStatus.DONE ->
          Text(
            "Saved to Downloads/Encodal • ${formatFileSize(file.totalBytes).ifEmpty { "0 B" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MintAccent,
          )
        IncomingStatus.FAILED ->
          Text(file.error ?: "Transfer failed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
      }
    }
  }
}

private fun speedLabel(bytesPerSecond: Long): String =
  String.format(Locale.US, "%.1f MB/s", bytesPerSecond / (1024.0 * 1024.0))
