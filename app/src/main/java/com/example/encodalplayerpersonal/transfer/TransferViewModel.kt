package com.example.encodalplayerpersonal.transfer

import android.app.Application
import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.security.SecureRandom
import java.util.UUID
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TransferMode { SEND, RECEIVE, HISTORY }

enum class IncomingStatus { RECEIVING, PAUSED, DONE, FAILED }

enum class ItemTransferStatus { QUEUED, SENDING, PAUSED, DONE, FAILED, CANCELLED }

data class IncomingFile(
  val key: String,
  val id: Long,
  val name: String,
  val totalBytes: Long,
  val receivedBytes: Long = 0L,
  val speedBytesPerSecond: Long = 0L,
  val senderName: String = "",
  val senderHost: String = "",
  val status: IncomingStatus = IncomingStatus.RECEIVING,
  val error: String? = null,
)

data class OutgoingItemState(
  val transferId: Long,
  val name: String,
  val mimeType: String,
  val totalBytes: Long,
  val sentBytes: Long = 0L,
  val speedBytesPerSecond: Long = 0L,
  val status: ItemTransferStatus = ItemTransferStatus.QUEUED,
  val error: String? = null,
)

data class OutgoingTargetState(
  val targetKey: String,
  val deviceName: String,
  val host: String,
  val port: Int,
  val pin: String,
  val transport: String = "Wi-Fi",
  val items: List<OutgoingItemState> = emptyList(),
  val speedBytesPerSecond: Long = 0L,
) {
  val totalBytes: Long
    get() = items.filter { it.status != ItemTransferStatus.CANCELLED }.sumOf { it.totalBytes }

  val sentBytes: Long
    get() =
      items
        .filter { it.status != ItemTransferStatus.CANCELLED }
        .sumOf {
          if (it.status == ItemTransferStatus.DONE) it.totalBytes
          else it.sentBytes.coerceIn(0L, it.totalBytes)
        }

  val isActive: Boolean
    get() =
      items.any {
        it.status == ItemTransferStatus.SENDING || it.status == ItemTransferStatus.QUEUED
      }

  val hasPausedOrFailed: Boolean
    get() =
      items.any {
        it.status == ItemTransferStatus.PAUSED || it.status == ItemTransferStatus.FAILED
      }

  val allDone: Boolean
    get() =
      items.isNotEmpty() &&
        items.all {
          it.status == ItemTransferStatus.DONE || it.status == ItemTransferStatus.CANCELLED
        }
}

data class TransferUiState(
  val mode: TransferMode = TransferMode.SEND,
  // Receive side
  val receiving: Boolean = false,
  val receiveAddress: String? = null,
  val receiveTransport: String = "Wi-Fi",
  val pin: String = "",
  val incoming: List<IncomingFile> = emptyList(),
  // Send side
  val peers: List<Peer> = emptyList(),
  val scanning: Boolean = false,
  val selectedPeers: List<Peer> = emptyList(),
  val selectedPeer: Peer? = null,
  val manualAddress: String = "",
  val pinInput: String = "",
  val selectedFiles: List<SendItem> = emptyList(),
  val targetSessions: List<OutgoingTargetState> = emptyList(),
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

  private val historyStore = TransferHistoryStore(app)
  private val senderId: String = loadOrCreateSenderId(app)
  private val deviceNameValue: String = Build.MODEL?.takeIf { it.isNotBlank() } ?: "This device"

  private val receiveMeta = ConcurrentHashMap<String, ReceiveMeta>() // sinkKey -> meta
  private val incomingBytes = ConcurrentHashMap<String, AtomicLong>()
  private val incomingSpeedPrev = ConcurrentHashMap<String, Pair<Long, Long>>() // bytes, smoothedSpeed

  private val targetSenders = ConcurrentHashMap<String, FileSender>()
  private val activeSendItems = ConcurrentHashMap<String, SendItem>() // itemKey -> SendItem
  private val itemJobs = ConcurrentHashMap<String, Job>()
  private val outgoingBytes = ConcurrentHashMap<String, AtomicLong>()
  private val outgoingSpeedPrev = ConcurrentHashMap<String, Pair<Long, Long>>() // bytes, smoothedSpeed
  private val outgoingStartedAt = ConcurrentHashMap<String, Long>()

  private val totalTrafficCounter = AtomicLong(0L)
  private var autoSendAfterPick = false
  private var receiver: FileReceiver? = null
  private var scanJob: Job? = null
  private var tickerJob: Job? = null
  private var wifiLock: WifiManager.WifiLock? = null
  private var wakeLock: PowerManager.WakeLock? = null
  private val random = SecureRandom()

  private data class ReceiveMeta(val host: String, val senderName: String, val startedAt: Long)

  init {
    _state.update {
      it.copy(
        deviceName = deviceNameValue,
        receiveTransport = PeerDiscovery.localTransportLabel(),
        history = historyStore.load(),
      )
    }
  }

  private fun itemKey(targetKey: String, transferId: Long): String = "$targetKey#$transferId"

  private fun nameForHost(host: String, fallback: String = ""): String =
    fallback.ifBlank {
      _state.value.peers.firstOrNull { it.host == host }?.name
        ?: _state.value.history.firstOrNull { it.deviceAddress == host }?.deviceName
        ?: host.ifBlank { "Unknown device" }
    }

  private fun record(entry: HistoryEntry) {
    val updated = historyStore.add(entry)
    _state.update { it.copy(history = updated) }
  }

  fun clearHistory(deviceKey: String? = null) {
    val updated = historyStore.clear(deviceKey)
    _state.update { it.copy(history = updated) }
  }

  private val receiveListener =
    object : FileReceiver.Listener {
      override fun onFileStarted(
        key: String,
        id: Long,
        name: String,
        totalBytes: Long,
        initialReceivedBytes: Long,
        senderHost: String,
        senderName: String,
      ) {
        val displaySender = nameForHost(senderHost, senderName)
        receiveMeta[key] = ReceiveMeta(senderHost, displaySender, System.currentTimeMillis())
        incomingBytes[key] = AtomicLong(initialReceivedBytes)
        incomingSpeedPrev[key] = initialReceivedBytes to 0L
        _state.update { state ->
          val existing = state.incoming.indexOfFirst { it.key == key }
          val updatedFile =
            IncomingFile(
              key = key,
              id = id,
              name = name,
              totalBytes = totalBytes,
              receivedBytes = initialReceivedBytes,
              senderName = displaySender,
              senderHost = senderHost,
              status = IncomingStatus.RECEIVING,
              error = null,
            )
          val updatedList =
            if (existing >= 0) {
              state.incoming.toMutableList().apply { this[existing] = updatedFile }
            } else {
              state.incoming + updatedFile
            }
          state.copy(incoming = updatedList)
        }
        viewModelScope.launch { ensureTicker() }
      }

      override fun onBytesReceived(
        key: String,
        id: Long,
        totalReceivedBytes: Long,
        deltaBytes: Long,
      ) {
        incomingBytes[key]?.set(totalReceivedBytes)
        if (deltaBytes > 0L) totalTrafficCounter.addAndGet(deltaBytes)
      }

      override fun onFilePaused(key: String, id: Long, receivedBytes: Long) {
        incomingBytes[key]?.set(receivedBytes)
        incomingSpeedPrev.remove(key)
        _state.update { state ->
          state.copy(
            incoming =
              state.incoming.map {
                if (it.key == key && it.status != IncomingStatus.DONE) {
                  it.copy(
                    receivedBytes = receivedBytes,
                    speedBytesPerSecond = 0L,
                    status = IncomingStatus.PAUSED,
                  )
                } else {
                  it
                }
              }
          )
        }
      }

      override fun onFileCompleted(key: String, id: Long, savedUri: Uri?) {
        val file = _state.value.incoming.firstOrNull { it.key == key }
        incomingBytes.remove(key)
        incomingSpeedPrev.remove(key)
        logIncoming(key, file, success = true)
        _state.update { state ->
          state.copy(
            incoming =
              state.incoming.map {
                if (it.key == key) {
                  it.copy(
                    receivedBytes = it.totalBytes,
                    speedBytesPerSecond = 0L,
                    status = IncomingStatus.DONE,
                    error = null,
                  )
                } else {
                  it
                }
              }
          )
        }
      }

      override fun onFileFailed(key: String, id: Long, reason: String) {
        val file = _state.value.incoming.firstOrNull { it.key == key }
        incomingBytes.remove(key)
        incomingSpeedPrev.remove(key)
        logIncoming(key, file, success = false)
        _state.update { state ->
          state.copy(
            incoming =
              state.incoming.map {
                if (it.key == key) {
                  it.copy(speedBytesPerSecond = 0L, status = IncomingStatus.FAILED, error = reason)
                } else {
                  it
                }
              }
          )
        }
      }
    }

  private fun logIncoming(key: String, file: IncomingFile?, success: Boolean) {
    val item = file ?: return
    val meta = receiveMeta.remove(key)
    val host = meta?.host ?: item.senderHost
    val senderName = meta?.senderName ?: item.senderName
    val startedAt = meta?.startedAt ?: System.currentTimeMillis()
    val seconds = ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.001)
    record(
      HistoryEntry(
        deviceName = nameForHost(host, senderName),
        deviceAddress = host,
        direction = HistoryDirection.RECEIVED,
        fileName = item.name,
        sizeBytes = item.totalBytes,
        timestamp = System.currentTimeMillis(),
        success = success,
        avgSpeedBytesPerSecond = if (success) (item.totalBytes / seconds).toLong() else 0L,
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

  fun onQrScanned(text: String): Boolean {
    val target = QrCodes.parse(text)
    if (target == null) {
      _state.update { it.copy(message = "That QR code isn't from Encodal Player") }
      return false
    }
    val qrPeer =
      Peer(
        host = target.host,
        port = target.port,
        name = _state.value.peers.firstOrNull { it.host == target.host }?.name ?: target.host,
        pin = target.pin,
      )
    _state.update { state ->
      val mergedPeers =
        if (state.peers.any { it.key == qrPeer.key }) state.peers else state.peers + qrPeer
      val selected =
        if (state.selectedPeers.any { it.key == qrPeer.key }) state.selectedPeers
        else state.selectedPeers + qrPeer
      state.copy(
        mode = TransferMode.SEND,
        peers = mergedPeers,
        selectedPeers = selected,
        selectedPeer = qrPeer,
        manualAddress = "${target.host}:${target.port}",
        pinInput = target.pin,
        message =
          if (state.selectedFiles.isEmpty()) "Connected to ${qrPeer.name}. Choose files to send."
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
    val pin = String.format("%04d", random.nextInt(10_000))
    val candidate = FileReceiver(app, pin, receiveListener)
    receiver = candidate
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val port = candidate.start(deviceNameValue)
        val localIp = PeerDiscovery.localIpv4()
        val address = localIp?.let { "$it:$port" } ?: "port $port"
        _state.update {
          it.copy(
            receiving = true,
            pin = pin,
            receiveAddress = address,
            receiveTransport = PeerDiscovery.localTransportLabel(),
          )
        }
        viewModelScope.launch { ensureTicker() }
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
    updateTransferLocks(false)
  }

  fun cancelIncoming(key: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val currentReceiver = receiver
      if (currentReceiver != null) {
        currentReceiver.cancelIncoming(key)
      } else {
        _state.update { state ->
          state.copy(incoming = state.incoming.filterNot { it.key == key })
        }
      }
    }
  }

  // ---- Sending & Group Selection ---------------------------------------------------------------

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

  fun togglePeerSelection(peer: Peer) {
    _state.update { state ->
      val exists = state.selectedPeers.any { it.key == peer.key }
      val next =
        if (exists) state.selectedPeers.filterNot { it.key == peer.key }
        else state.selectedPeers + peer
      val primary = next.lastOrNull()
      state.copy(
        selectedPeers = next,
        selectedPeer = primary,
        manualAddress = if (next.isEmpty()) state.manualAddress else "",
        pinInput = primary?.pin?.filter(Char::isDigit)?.take(4)?.ifEmpty { null } ?: state.pinInput,
      )
    }
  }

  fun selectAllPeers() {
    _state.update { state ->
      val next =
        if (state.selectedPeers.size == state.peers.size) emptyList() else state.peers
      val primary = next.lastOrNull()
      state.copy(
        selectedPeers = next,
        selectedPeer = primary,
        pinInput = primary?.pin?.filter(Char::isDigit)?.take(4)?.ifEmpty { null } ?: state.pinInput,
      )
    }
  }

  /**
   * Tapping a peer bubble on the radar:
   * - If no files are chosen yet, selects the peer and immediately opens the file picker.
   * - If files are already chosen, toggles selection for single or group sharing.
   */
  fun onPeerTapped(peer: Peer) {
    if (_state.value.selectedFiles.isEmpty()) {
      _state.update { state ->
        val next =
          if (state.selectedPeers.any { it.key == peer.key }) state.selectedPeers
          else state.selectedPeers + peer
        state.copy(
          selectedPeers = next,
          selectedPeer = peer,
          manualAddress = "",
          pinInput = peer.pin.filter(Char::isDigit).take(4),
          pendingPick = true,
        )
      }
      autoSendAfterPick = true
    } else {
      togglePeerSelection(peer)
    }
  }

  fun removeFile(item: SendItem) {
    _state.update { it.copy(selectedFiles = it.selectedFiles - item) }
  }

  /** Files currently chosen, for handing to a system share sheet (e.g. Bluetooth). */
  fun selectedUris(): List<Uri> = _state.value.selectedFiles.map { it.uri }

  fun scanForDevices() {
    scanJob?.cancel()
    scanJob =
      viewModelScope.launch {
        _state.update { it.copy(scanning = true) }
        val own = PeerDiscovery.localIpv4()
        val discovered =
          runCatching { PeerDiscovery.scan() }.getOrDefault(emptyList()).filter { it.host != own }
        _state.update { state ->
          val refreshedSelection =
            state.selectedPeers.mapNotNull { prev ->
              discovered.firstOrNull { it.key == prev.key }
            }
          val fallbackSingle =
            if (refreshedSelection.isEmpty()) discovered.singleOrNull()?.let(::listOf) ?: emptyList()
            else refreshedSelection
          val primary = fallbackSingle.lastOrNull()
          state.copy(
            scanning = false,
            peers = discovered,
            selectedPeers = fallbackSingle,
            selectedPeer = primary,
            pinInput =
              primary?.pin?.filter(Char::isDigit)?.take(4)?.ifEmpty { null } ?: state.pinInput,
          )
        }
      }
  }

  fun setManualAddress(value: String) {
    _state.update {
      it.copy(
        manualAddress = value,
        selectedPeer = if (value.isNotBlank()) null else it.selectedPeer,
        selectedPeers = if (value.isNotBlank()) emptyList() else it.selectedPeers,
      )
    }
  }

  fun setPinInput(value: String) {
    _state.update { it.copy(pinInput = value.filter(Char::isDigit).take(4)) }
  }

  fun startSending() {
    val state = _state.value
    if (state.selectedFiles.isEmpty()) {
      _state.update { it.copy(message = "Pick at least one file first") }
      return
    }
    val targets = resolveTargets(state)
    if (targets.isEmpty()) {
      _state.update { it.copy(message = "Select at least one nearby device or enter its IP & PIN") }
      return
    }
    val invalidPin = targets.firstOrNull { it.pin.length != 4 }
    if (invalidPin != null) {
      _state.update {
        it.copy(message = "Enter the 4-digit PIN shown on ${invalidPin.name}")
      }
      return
    }

    val files = state.selectedFiles
    val newSessions = mutableListOf<OutgoingTargetState>()
    val launchPairs = mutableListOf<Pair<OutgoingTargetState, SendItem>>()

    targets.forEach { target ->
      val targetKey = target.key
      targetSenders.putIfAbsent(targetKey, FileSender(app))
      val sessionItems =
        files.map { raw ->
          val transferId = nextTransferId()
          val stamped = raw.copy(transferId = transferId)
          val ik = itemKey(targetKey, transferId)
          activeSendItems[ik] = stamped
          outgoingBytes[ik] = AtomicLong(0L)
          outgoingSpeedPrev[ik] = 0L to 0L
          launchPairs +=
            OutgoingTargetState(
              targetKey = targetKey,
              deviceName = target.name,
              host = target.host,
              port = target.port,
              pin = target.pin,
              transport = target.transport,
            ) to stamped
          OutgoingItemState(
            transferId = transferId,
            name = stamped.name,
            mimeType = stamped.mimeType,
            totalBytes = stamped.sizeBytes,
            status = ItemTransferStatus.SENDING,
          )
        }
      newSessions +=
        OutgoingTargetState(
          targetKey = targetKey,
          deviceName = target.name,
          host = target.host,
          port = target.port,
          pin = target.pin,
          transport = target.transport,
          items = sessionItems,
        )
    }

    _state.update { current ->
      // Keep unfinished/paused sessions visible and merge or replace finished ones for same target.
      val existingFiltered =
        current.targetSessions.filterNot { old ->
          old.allDone && newSessions.any { it.targetKey == old.targetKey }
        }
      val merged =
        existingFiltered.toMutableList().apply {
          newSessions.forEach { fresh ->
            val idx = indexOfFirst { it.targetKey == fresh.targetKey }
            if (idx >= 0) {
              val prev = this[idx]
              val combined =
                prev.items.filterNot { it.status == ItemTransferStatus.DONE || it.status == ItemTransferStatus.CANCELLED } +
                  fresh.items
              this[idx] = fresh.copy(items = combined)
            } else {
              add(fresh)
            }
          }
        }
      current.copy(
        targetSessions = merged,
        selectedFiles = emptyList(),
        sending = true,
        message = null,
      )
    }

    ensureTicker()
    launchPairs.forEach { (target, item) ->
      launchSendItem(
        targetKey = target.targetKey,
        deviceName = target.deviceName,
        host = target.host,
        port = target.port,
        pin = target.pin,
        item = item,
      )
    }
  }

  private fun launchSendItem(
    targetKey: String,
    deviceName: String,
    host: String,
    port: Int,
    pin: String,
    item: SendItem,
  ) {
    val ik = itemKey(targetKey, item.transferId)
    val sender = targetSenders.getOrPut(targetKey) { FileSender(app) }
    outgoingStartedAt.putIfAbsent(ik, System.currentTimeMillis())
    val job =
      viewModelScope.launch {
        try {
          sender.sendItem(
            host = host,
            port = port,
            pin = pin,
            senderId = senderId,
            senderName = deviceNameValue,
            item = item,
            onProgressSynced = { synced ->
              outgoingBytes[ik]?.set(synced)
              val prev = outgoingSpeedPrev[ik]
              if (prev != null && prev.first < synced) {
                outgoingSpeedPrev[ik] = synced to prev.second
              }
            },
            onBytesSent = { delta ->
              outgoingBytes[ik]?.addAndGet(delta)
              totalTrafficCounter.addAndGet(delta)
            },
          )
          val startedAt = outgoingStartedAt.remove(ik) ?: System.currentTimeMillis()
          val seconds = ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.001)
          outgoingBytes.remove(ik)
          outgoingSpeedPrev.remove(ik)
          activeSendItems.remove(ik)
          sender.clearControl(item.transferId)
          record(
            HistoryEntry(
              deviceName = deviceName,
              deviceAddress = host,
              direction = HistoryDirection.SENT,
              fileName = item.name,
              sizeBytes = item.sizeBytes,
              timestamp = System.currentTimeMillis(),
              success = true,
              avgSpeedBytesPerSecond = (item.sizeBytes / seconds).toLong(),
            )
          )
          updateItemState(targetKey, item.transferId) {
            it.copy(
              sentBytes = it.totalBytes,
              speedBytesPerSecond = 0L,
              status = ItemTransferStatus.DONE,
              error = null,
            )
          }
        } catch (_: TransferPausedException) {
          outgoingSpeedPrev.remove(ik)
          updateItemState(targetKey, item.transferId) {
            it.copy(speedBytesPerSecond = 0L, status = ItemTransferStatus.PAUSED, error = null)
          }
        } catch (_: TransferCancelledException) {
          cleanupItemTracking(targetKey, item.transferId)
          updateItemState(targetKey, item.transferId) {
            it.copy(
              speedBytesPerSecond = 0L,
              status = ItemTransferStatus.CANCELLED,
              error = "Cancelled",
            )
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          outgoingSpeedPrev.remove(ik)
          val reason = e.message ?: "Connection interrupted"
          record(
            HistoryEntry(
              deviceName = deviceName,
              deviceAddress = host,
              direction = HistoryDirection.SENT,
              fileName = item.name,
              sizeBytes = item.sizeBytes,
              timestamp = System.currentTimeMillis(),
              success = false,
              avgSpeedBytesPerSecond = 0L,
            )
          )
          updateItemState(targetKey, item.transferId) {
            it.copy(
              speedBytesPerSecond = 0L,
              status = ItemTransferStatus.FAILED,
              error = reason,
            )
          }
          if (e is BadPinException) {
            _state.update { it.copy(message = "Wrong PIN for $deviceName") }
          }
        } finally {
          itemJobs.remove(ik)
          refreshAggregateStatus()
        }
      }
    itemJobs[ik] = job
  }

  fun pauseItem(targetKey: String, transferId: Long) {
    targetSenders[targetKey]?.pauseItem(transferId)
    updateItemState(targetKey, transferId) {
      if (it.status == ItemTransferStatus.SENDING || it.status == ItemTransferStatus.QUEUED) {
        it.copy(speedBytesPerSecond = 0L, status = ItemTransferStatus.PAUSED)
      } else {
        it
      }
    }
    refreshAggregateStatus()
  }

  fun resumeItem(targetKey: String, transferId: Long) {
    val session = _state.value.targetSessions.firstOrNull { it.targetKey == targetKey } ?: return
    val itemState = session.items.firstOrNull { it.transferId == transferId } ?: return
    if (itemState.status != ItemTransferStatus.PAUSED && itemState.status != ItemTransferStatus.FAILED) return
    val item = activeSendItems[itemKey(targetKey, transferId)] ?: return
    val ik = itemKey(targetKey, transferId)
    outgoingBytes[ik] = AtomicLong(itemState.sentBytes)
    outgoingSpeedPrev[ik] = itemState.sentBytes to 0L
    updateItemState(targetKey, transferId) {
      it.copy(status = ItemTransferStatus.SENDING, error = null)
    }
    ensureTicker()
    launchSendItem(session.targetKey, session.deviceName, session.host, session.port, session.pin, item)
  }

  fun cancelItem(targetKey: String, transferId: Long) {
    val session = _state.value.targetSessions.firstOrNull { it.targetKey == targetKey }
    targetSenders[targetKey]?.cancelItem(
      transferId = transferId,
      host = session?.host,
      port = session?.port ?: 0,
      pin = session?.pin.orEmpty(),
      senderId = senderId,
    )
    val ik = itemKey(targetKey, transferId)
    itemJobs.remove(ik)?.cancel()
    cleanupItemTracking(targetKey, transferId)
    updateItemState(targetKey, transferId) {
      it.copy(speedBytesPerSecond = 0L, status = ItemTransferStatus.CANCELLED, error = "Cancelled")
    }
    refreshAggregateStatus()
  }

  fun pauseTarget(targetKey: String) {
    val session = _state.value.targetSessions.firstOrNull { it.targetKey == targetKey } ?: return
    session.items
      .filter { it.status == ItemTransferStatus.SENDING || it.status == ItemTransferStatus.QUEUED }
      .forEach { pauseItem(targetKey, it.transferId) }
  }

  fun resumeTarget(targetKey: String) {
    val session = _state.value.targetSessions.firstOrNull { it.targetKey == targetKey } ?: return
    session.items
      .filter { it.status == ItemTransferStatus.PAUSED || it.status == ItemTransferStatus.FAILED }
      .forEach { resumeItem(targetKey, it.transferId) }
  }

  fun cancelTarget(targetKey: String) {
    val session = _state.value.targetSessions.firstOrNull { it.targetKey == targetKey } ?: return
    session.items
      .filter { it.status != ItemTransferStatus.DONE && it.status != ItemTransferStatus.CANCELLED }
      .forEach { cancelItem(targetKey, it.transferId) }
  }

  fun pauseAll() {
    _state.value.targetSessions.forEach { pauseTarget(it.targetKey) }
  }

  fun resumeAll() {
    _state.value.targetSessions.forEach { resumeTarget(it.targetKey) }
  }

  fun cancelSending() {
    _state.value.targetSessions.forEach { cancelTarget(it.targetKey) }
    _state.update { it.copy(sending = false, message = "Transfers cancelled") }
  }

  fun clearFinishedSessions() {
    _state.update { state ->
      state.copy(targetSessions = state.targetSessions.filterNot { it.allDone })
    }
  }

  private fun updateItemState(
    targetKey: String,
    transferId: Long,
    transform: (OutgoingItemState) -> OutgoingItemState,
  ) {
    _state.update { state ->
      val updatedSessions =
        state.targetSessions.map { target ->
          if (target.targetKey != targetKey) target
          else {
            target.copy(
              items =
                target.items.map { item ->
                  if (item.transferId == transferId) transform(item) else item
                }
            )
          }
        }
      recomputeTotals(state.copy(targetSessions = updatedSessions))
    }
  }

  private fun refreshAggregateStatus() {
    _state.update { recomputeTotals(it) }
  }

  private fun recomputeTotals(state: TransferUiState): TransferUiState {
    val activeSending = state.targetSessions.any { it.isActive }
    val total = state.targetSessions.sumOf { it.totalBytes }
    val sent = state.targetSessions.sumOf { it.sentBytes }
    return state.copy(sending = activeSending, sentBytes = sent, totalBytes = total)
  }

  private fun cleanupItemTracking(targetKey: String, transferId: Long) {
    val ik = itemKey(targetKey, transferId)
    outgoingBytes.remove(ik)
    outgoingSpeedPrev.remove(ik)
    outgoingStartedAt.remove(ik)
    activeSendItems.remove(ik)
    targetSenders[targetKey]?.clearControl(transferId)
  }

  private fun resolveTargets(state: TransferUiState): List<Peer> {
    if (state.selectedPeers.isNotEmpty()) {
      return state.selectedPeers.map { peer ->
        val effectivePin =
          peer.pin.filter(Char::isDigit).take(4).ifEmpty { state.pinInput }
        peer.copy(pin = effectivePin)
      }
    }
    val raw = state.manualAddress.trim()
    if (raw.isEmpty()) return emptyList()
    val host = raw.substringBefore(':')
    val port = raw.substringAfter(':', "").toIntOrNull() ?: TransferProtocol.TCP_PORT
    if (host.isEmpty()) return emptyList()
    return listOf(Peer(host = host, port = port, name = host, pin = state.pinInput))
  }

  private fun nextTransferId(): Long {
    var id = 0L
    while (id == 0L) id = random.nextLong()
    return id
  }

  // ---- Throttled 150ms Progress & Speed Loop + Wi-Fi High-Perf Lock ---------------------------

  private fun ensureTicker() {
    if (tickerJob?.isActive == true) return
    tickerJob =
      viewModelScope.launch {
        var lastTickAt = System.currentTimeMillis()
        var lastTotalTraffic = totalTrafficCounter.get()
        var smoothedGlobalSpeed = 0L
        var idleTicks = 0

        while (isActive) {
          delay(REFRESH_INTERVAL_MS)
          val now = System.currentTimeMillis()
          val elapsedMs = (now - lastTickAt).coerceAtLeast(1L)
          lastTickAt = now

          val currentTraffic = totalTrafficCounter.get()
          val rawGlobalSpeed = ((currentTraffic - lastTotalTraffic).coerceAtLeast(0L) * 1000L) / elapsedMs
          lastTotalTraffic = currentTraffic
          smoothedGlobalSpeed =
            if (smoothedGlobalSpeed == 0L) rawGlobalSpeed
            else (smoothedGlobalSpeed * 4 + rawGlobalSpeed * 6) / 10

          var anyBusy = false
          _state.update { state ->
            val updatedSessions =
              state.targetSessions.map { target ->
                var targetSpeed = 0L
                val updatedItems =
                  target.items.map { item ->
                    if (item.status == ItemTransferStatus.SENDING) {
                      anyBusy = true
                      val ik = itemKey(target.targetKey, item.transferId)
                      val currentBytes = (outgoingBytes[ik]?.get() ?: item.sentBytes).coerceIn(0L, item.totalBytes)
                      val (prevBytes, prevSpeed) = outgoingSpeedPrev[ik] ?: (currentBytes to 0L)
                      val delta = (currentBytes - prevBytes).coerceAtLeast(0L)
                      val instantSpeed = (delta * 1000L) / elapsedMs
                      val smoothItemSpeed =
                        if (prevSpeed == 0L) instantSpeed else (prevSpeed * 4 + instantSpeed * 6) / 10
                      outgoingSpeedPrev[ik] = currentBytes to smoothItemSpeed
                      targetSpeed += smoothItemSpeed
                      item.copy(sentBytes = currentBytes, speedBytesPerSecond = smoothItemSpeed)
                    } else {
                      if (item.status == ItemTransferStatus.QUEUED) anyBusy = true
                      item
                    }
                  }
                target.copy(items = updatedItems, speedBytesPerSecond = targetSpeed)
              }

            val updatedIncoming =
              state.incoming.map { inc ->
                if (inc.status == IncomingStatus.RECEIVING) {
                  anyBusy = true
                  val currentBytes = (incomingBytes[inc.key]?.get() ?: inc.receivedBytes).coerceIn(0L, inc.totalBytes)
                  val (prevBytes, prevSpeed) = incomingSpeedPrev[inc.key] ?: (currentBytes to 0L)
                  val delta = (currentBytes - prevBytes).coerceAtLeast(0L)
                  val instantSpeed = (delta * 1000L) / elapsedMs
                  val smoothSpeed =
                    if (prevSpeed == 0L) instantSpeed else (prevSpeed * 4 + instantSpeed * 6) / 10
                  incomingSpeedPrev[inc.key] = currentBytes to smoothSpeed
                  inc.copy(receivedBytes = currentBytes, speedBytesPerSecond = smoothSpeed)
                } else {
                  inc
                }
              }

            val next =
              recomputeTotals(
                state.copy(
                  targetSessions = updatedSessions,
                  incoming = updatedIncoming,
                  speedBytesPerSecond = smoothedGlobalSpeed,
                )
              )
            next
          }

          val keepLocks = anyBusy || _state.value.receiving
          updateTransferLocks(keepLocks)

          if (!anyBusy && rawGlobalSpeed == 0L) {
            idleTicks++
            if (idleTicks >= 6 && !_state.value.receiving) break
          } else {
            idleTicks = 0
          }
        }
        _state.update { it.copy(speedBytesPerSecond = 0L) }
        updateTransferLocks(_state.value.receiving)
      }
  }

  private fun updateTransferLocks(active: Boolean) {
    runCatching {
      if (active) {
        if (wifiLock == null) {
          val wm = app.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
          val mode =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            else @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
          wifiLock = wm?.createWifiLock(mode, "Encodal:TransferWifiLock")?.apply {
            setReferenceCounted(false)
          }
        }
        if (wifiLock?.isHeld == false) wifiLock?.acquire()

        if (wakeLock == null) {
          val pm = app.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
          wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Encodal:TransferWakeLock")?.apply {
            setReferenceCounted(false)
          }
        }
        if (wakeLock?.isHeld == false) wakeLock?.acquire(60 * 60 * 1000L)
      } else {
        if (wifiLock?.isHeld == true) wifiLock?.release()
        if (wakeLock?.isHeld == true) wakeLock?.release()
      }
    }
  }

  override fun onCleared() {
    receiver?.stop()
    receiver = null
    targetSenders.values.forEach { it.cancelAll() }
    updateTransferLocks(false)
    super.onCleared()
  }

  class Factory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = TransferViewModel(application) as T
  }

  companion object {
    private const val REFRESH_INTERVAL_MS = 150L

    private fun loadOrCreateSenderId(context: Context): String {
      val prefs = context.applicationContext.getSharedPreferences("transfer_prefs", Context.MODE_PRIVATE)
      val existing = prefs.getString("sender_id", null)
      if (!existing.isNullOrBlank()) return existing
      val fresh = UUID.randomUUID().toString()
      prefs.edit().putString("sender_id", fresh).apply()
      return fresh
    }
  }
}
