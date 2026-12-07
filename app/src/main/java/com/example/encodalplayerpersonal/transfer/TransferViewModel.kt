package com.example.encodalplayerpersonal.transfer

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TransferMode { SEND, RECEIVE, HISTORY }

enum class IncomingStatus { RECEIVING, DONE, FAILED }

data class IncomingFile(
  val id: Long,
  val name: String,
  val totalBytes: Long,
  val receivedBytes: Long = 0L,
  val status: IncomingStatus = IncomingStatus.RECEIVING,
  val error: String? = null,
)

data class TransferUiState(
  val mode: TransferMode = TransferMode.SEND,
  // Receive side
  val receiving: Boolean = false,
  val receiveAddress: String? = null,
  val pin: String = "",
  val incoming: List<IncomingFile> = emptyList(),
  // Send side
  val peers: List<Peer> = emptyList(),
  val scanning: Boolean = false,
  val selectedPeer: Peer? = null,
  val manualAddress: String = "",
  val pinInput: String = "",
  val selectedFiles: List<SendItem> = emptyList(),
  val sending: Boolean = false,
  val sentBytes: Long = 0L,
  val totalBytes: Long = 0L,
  // Shared
  val speedBytesPerSecond: Long = 0L,
  val message: String? = null,
  val deviceName: String = "",
  val history: List<HistoryEntry> = emptyList(),
  /** Set when the screen should open the file picker (e.g. after tapping a nearby device). */
  val pendingPick: Boolean = false,
)

class TransferViewModel(private val app: Application) : ViewModel() {
  private val _state = MutableStateFlow(TransferUiState())
  val uiState: StateFlow<TransferUiState> = _state.asStateFlow()

  private val sender = FileSender(app)
  private val historyStore = TransferHistoryStore(app)
  private val receiveMeta = ConcurrentHashMap<Long, Pair<String, Long>>() // id -> (sender host, start ms)
  /** Start sending as soon as files are picked (set when a device was chosen before any files). */
  private var autoSendAfterPick = false

  init {
    _state.update { it.copy(deviceName = Build.MODEL ?: "This device", history = historyStore.load()) }
  }

  private fun nameForHost(host: String): String =
    _state.value.peers.firstOrNull { it.host == host }?.name
      ?: _state.value.history.firstOrNull { it.deviceAddress == host }?.deviceName
      ?: host.ifBlank { "Unknown device" }

  private fun record(entry: HistoryEntry) {
    val updated = historyStore.add(entry)
    _state.update { it.copy(history = updated) }
  }

  fun clearHistory(deviceKey: String? = null) {
    val updated = historyStore.clear(deviceKey)
    _state.update { it.copy(history = updated) }
  }
  private var receiver: FileReceiver? = null
  private var sendJob: Job? = null
  private var scanJob: Job? = null
  private var speedJob: Job? = null
  private val bytesCounter = AtomicLong(0L)

  private val receiveListener =
    object : FileReceiver.Listener {
      override fun onFileStarted(id: Long, name: String, totalBytes: Long, senderHost: String) {
        receiveMeta[id] = senderHost to System.currentTimeMillis()
        _state.update { it.copy(incoming = it.incoming + IncomingFile(id, name, totalBytes)) }
        viewModelScope.launch { ensureSpeedTicker() }
      }

      override fun onBytesReceived(id: Long, bytes: Long) {
        bytesCounter.addAndGet(bytes)
        _state.update { state ->
          state.copy(
            incoming =
              state.incoming.map {
                if (it.id == id) it.copy(receivedBytes = it.receivedBytes + bytes) else it
              }
          )
        }
      }

      override fun onFileCompleted(id: Long, savedUri: Uri?) {
        logIncoming(id, success = true)
        _state.update { state ->
          state.copy(
            incoming =
              state.incoming.map {
                if (it.id == id) it.copy(receivedBytes = it.totalBytes, status = IncomingStatus.DONE)
                else it
              }
          )
        }
      }

      override fun onFileFailed(id: Long, reason: String) {
        logIncoming(id, success = false)
        _state.update { state ->
          state.copy(
            incoming =
              state.incoming.map {
                if (it.id == id) it.copy(status = IncomingStatus.FAILED, error = reason) else it
              }
          )
        }
      }
    }

  private fun logIncoming(id: Long, success: Boolean) {
    val file = _state.value.incoming.firstOrNull { it.id == id } ?: return
    val (host, startedAt) = receiveMeta.remove(id) ?: ("" to System.currentTimeMillis())
    val seconds = ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.001)
    record(
      HistoryEntry(
        deviceName = nameForHost(host),
        deviceAddress = host,
        direction = HistoryDirection.RECEIVED,
        fileName = file.name,
        sizeBytes = file.totalBytes,
        timestamp = System.currentTimeMillis(),
        success = success,
        avgSpeedBytesPerSecond = if (success) (file.totalBytes / seconds).toLong() else 0L,
      )
    )
  }

  fun setMode(mode: TransferMode) {
    _state.update { it.copy(mode = mode) }
  }

  fun clearMessage() {
    _state.update { it.copy(message = null) }
  }

  fun reportMessage(text: String) {
    _state.update { it.copy(message = text) }
  }

  /**
   * Handles the text of a scanned QR code. Fills in address and PIN so the sender is connected
   * immediately; if files are already chosen the transfer starts right away.
   * Returns true when the code was a valid Encodal code.
   */
  fun onQrScanned(text: String): Boolean {
    val target = QrCodes.parse(text)
    if (target == null) {
      _state.update { it.copy(message = "That QR code isn't from Encodal Player") }
      return false
    }
    _state.update {
      it.copy(
        mode = TransferMode.SEND,
        selectedPeer = null,
        manualAddress = "${target.host}:${target.port}",
        pinInput = target.pin,
        message =
          if (it.selectedFiles.isEmpty()) "Connected to ${target.host}. Choose files to send."
          else null,
      )
    }
    if (_state.value.selectedFiles.isNotEmpty() && !_state.value.sending) startSending()
    else autoSendAfterPick = true
    return true
  }

  // ---- Receiving -------------------------------------------------------------------------------

  fun startReceiving() {
    if (receiver != null) return
    val pin = String.format("%04d", SecureRandom().nextInt(10_000))
    val candidate = FileReceiver(app, pin, receiveListener)
    receiver = candidate
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val port = candidate.start(Build.MODEL ?: "Android")
        val address = PeerDiscovery.localIpv4()?.let { "$it:$port" } ?: "port $port"
        _state.update { it.copy(receiving = true, pin = pin, receiveAddress = address) }
      } catch (e: Exception) {
        receiver = null
        _state.update { it.copy(message = "Could not start receiving: ${e.message}") }
      }
    }
  }

  fun stopReceiving() {
    receiver?.stop()
    receiver = null
    _state.update { it.copy(receiving = false, receiveAddress = null, pin = "") }
  }

  // ---- Sending ---------------------------------------------------------------------------------

  fun onFilesPicked(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      val items = withContext(Dispatchers.IO) { uris.map { FileSender.describe(app, it) } }
      _state.update { state ->
        val known = state.selectedFiles.map { it.uri }.toSet()
        state.copy(selectedFiles = state.selectedFiles + items.filter { it.uri !in known })
      }
      if (autoSendAfterPick) {
        autoSendAfterPick = false
        if (!_state.value.sending) startSending()
      }
    }
  }

  fun consumePendingPick() {
    _state.update { it.copy(pendingPick = false) }
  }

  /**
   * A nearby device was tapped: its address and PIN (announced by the receiver) are filled in, and
   * the transfer starts right away if files are already chosen; otherwise the picker opens first.
   */
  fun onPeerTapped(peer: Peer) {
    if (_state.value.sending) return
    _state.update {
      it.copy(selectedPeer = peer, manualAddress = "", pinInput = peer.pin.filter(Char::isDigit).take(4))
    }
    if (_state.value.selectedFiles.isNotEmpty()) {
      startSending()
    } else {
      autoSendAfterPick = true
      _state.update { it.copy(pendingPick = true) }
    }
  }

  fun removeFile(item: SendItem) {
    _state.update { it.copy(selectedFiles = it.selectedFiles - item) }
  }

  fun scanForDevices() {
    scanJob?.cancel()
    scanJob =
      viewModelScope.launch {
        _state.update { it.copy(scanning = true) }
        val own = PeerDiscovery.localIpv4()
        val peers =
          runCatching { PeerDiscovery.scan() }.getOrDefault(emptyList()).filter { it.host != own }
        _state.update { state ->
          // Keep the selection on the same device and refresh its PIN (it changes per receive session).
          val selected =
            peers.firstOrNull { sel -> state.selectedPeer?.let { it.host == sel.host && it.port == sel.port } == true }
              ?: peers.singleOrNull()
          state.copy(
            scanning = false,
            peers = peers,
            selectedPeer = selected,
            pinInput = selected?.pin?.filter(Char::isDigit)?.take(4)?.ifEmpty { null } ?: state.pinInput,
          )
        }
      }
  }

  fun selectPeer(peer: Peer?) {
    _state.update {
      it.copy(selectedPeer = peer, pinInput = peer?.pin?.filter(Char::isDigit)?.take(4) ?: it.pinInput)
    }
  }

  /** Files currently chosen, for handing to a system share sheet (e.g. Bluetooth). */
  fun selectedUris(): List<Uri> = _state.value.selectedFiles.map { it.uri }

  fun setManualAddress(value: String) {
    _state.update { it.copy(manualAddress = value, selectedPeer = null) }
  }

  fun setPinInput(value: String) {
    _state.update { it.copy(pinInput = value.filter(Char::isDigit).take(4)) }
  }

  fun startSending() {
    val state = _state.value
    if (state.sending) return
    if (state.selectedFiles.isEmpty()) {
      _state.update { it.copy(message = "Pick at least one file first") }
      return
    }
    val target = resolveTarget(state)
    if (target == null) {
      _state.update { it.copy(message = "Choose a nearby device or enter its address") }
      return
    }
    if (state.pinInput.length != 4) {
      _state.update { it.copy(message = "Enter the 4-digit PIN shown on the receiving device") }
      return
    }
    val files = state.selectedFiles
    val pin = state.pinInput
    val deviceName = state.selectedPeer?.name ?: nameForHost(target.first)
    val startedAt = System.currentTimeMillis()
    val done = java.util.Collections.newSetFromMap(ConcurrentHashMap<Uri, Boolean>())
    sendJob =
      viewModelScope.launch {
        bytesCounter.set(0L)
        _state.update {
          it.copy(
            sending = true,
            sentBytes = 0L,
            totalBytes = files.sumOf { f -> f.sizeBytes },
            message = null,
          )
        }
        ensureSpeedTicker()
        try {
          sender.send(
            target.first,
            target.second,
            pin,
            files,
            onItemDone = { item ->
              done.add(item.uri)
              val seconds = ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.001)
              record(
                HistoryEntry(
                  deviceName, target.first, HistoryDirection.SENT, item.name, item.sizeBytes,
                  System.currentTimeMillis(), true, (bytesCounter.get() / seconds).toLong(),
                )
              )
            },
          ) { delta ->
            bytesCounter.addAndGet(delta)
            _state.update { it.copy(sentBytes = it.sentBytes + delta) }
          }
          _state.update {
            it.copy(
              sending = false,
              selectedFiles = emptyList(),
              message = "Sent ${files.size} file${if (files.size == 1) "" else "s"}",
            )
          }
        } catch (e: CancellationException) {
          sender.cancel()
          _state.update { it.copy(sending = false) }
          throw e
        } catch (e: Exception) {
          // Files that did not finish are logged as failed so the history shows what went wrong.
          files.filter { it.uri !in done }.forEach { item ->
            record(
              HistoryEntry(
                deviceName, target.first, HistoryDirection.SENT, item.name, item.sizeBytes,
                System.currentTimeMillis(), false, 0L,
              )
            )
          }
          _state.update { it.copy(sending = false, message = e.message ?: "Transfer failed") }
        }
      }
  }

  fun cancelSending() {
    sender.cancel()
    sendJob?.cancel()
    _state.update { it.copy(sending = false, message = "Transfer cancelled") }
  }

  private fun resolveTarget(state: TransferUiState): Pair<String, Int>? {
    state.selectedPeer?.let { return it.host to it.port }
    val raw = state.manualAddress.trim()
    if (raw.isEmpty()) return null
    val host = raw.substringBefore(':')
    val port = raw.substringAfter(':', "").toIntOrNull() ?: TransferProtocol.TCP_PORT
    return if (host.isNotEmpty()) host to port else null
  }

  // ---- Speed -----------------------------------------------------------------------------------

  private fun ensureSpeedTicker() {
    if (speedJob?.isActive == true) return
    speedJob =
      viewModelScope.launch {
        var last = bytesCounter.get()
        var idleTicks = 0
        while (true) {
          delay(500L)
          val now = bytesCounter.get()
          val perSecond = (now - last) * 2L
          last = now
          _state.update { it.copy(speedBytesPerSecond = perSecond) }
          val busy =
            _state.value.sending || _state.value.incoming.any { it.status == IncomingStatus.RECEIVING }
          if (perSecond == 0L && !busy) {
            idleTicks++
            if (idleTicks >= 2) break
          } else {
            idleTicks = 0
          }
        }
        _state.update { it.copy(speedBytesPerSecond = 0L) }
      }
  }

  override fun onCleared() {
    receiver?.stop()
    receiver = null
    sender.cancel()
    super.onCleared()
  }

  class Factory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = TransferViewModel(application) as T
  }
}
