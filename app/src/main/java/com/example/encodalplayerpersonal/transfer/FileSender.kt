package com.example.encodalplayerpersonal.transfer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.SocketChannel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class SendItem(
  val uri: Uri,
  val name: String,
  val mimeType: String,
  val sizeBytes: Long,
  val transferId: Long = 0L,
)

class TransferPausedException : IOException("Paused")

class TransferCancelledException : IOException("Cancelled")

class BadPinException : IOException("Wrong PIN")

/**
 * High-speed resumable sender for Encodal V2 transfers.
 *
 * - Supports parallel streams per file (`FileChannel.transferTo` zero-copy with 2 MiB direct buffer fallback).
 * - Supports per-item pause, resume (via `OP_QUERY_RESUME` byte-offset negotiation), and cancel.
 * - Survives transient Wi-Fi hiccups by automatically querying saved offsets on the receiver and
 *   resuming from the exact missing byte ranges.
 */
class FileSender(private val context: Context) {

  private class ItemControl {
    val paused = AtomicBoolean(false)
    val cancelled = AtomicBoolean(false)
    val channels = java.util.Collections.newSetFromMap(ConcurrentHashMap<SocketChannel, Boolean>())

    fun closeSockets() {
      channels.forEach { runCatching { it.close() } }
    }
  }

  private data class PendingSlice(
    val partIndex: Int,
    val partBaseOffset: Long,
    val partTotalLength: Long,
    val sendOffset: Long,
    val sendLength: Long,
  )

  private val controls = ConcurrentHashMap<Long, ItemControl>()
  private val streamGate = Semaphore(TransferProtocol.MAX_PARALLEL_STREAMS)

  fun pauseItem(transferId: Long) {
    controls[transferId]?.let { ctrl ->
      ctrl.paused.set(true)
      ctrl.closeSockets()
    }
  }

  fun cancelItem(
    transferId: Long,
    host: String? = null,
    port: Int = 0,
    pin: String = "",
    senderId: String = "",
  ) {
    val ctrl = controls.getOrPut(transferId) { ItemControl() }
    ctrl.cancelled.set(true)
    ctrl.closeSockets()
    if (!host.isNullOrBlank() && port > 0 && pin.length == 4) {
      Thread {
          runCatching {
            SocketChannel.open().use { ch ->
              ch.socket().apply {
                tcpNoDelay = true
                soTimeout = 3_000
                connect(InetSocketAddress(host, port), 3_000)
              }
              val req =
                TransferProtocol.encodeCancelRequest(
                  TransferProtocol.CancelRequest(senderId, transferId, pin)
                )
              ch.writeFully(ByteBuffer.wrap(req))
              val ack = ByteBuffer.allocate(1)
              ch.readFully(ack)
            }
          }
        }
        .start()
    }
  }

  fun pauseAll() {
    controls.values.forEach { ctrl ->
      ctrl.paused.set(true)
      ctrl.closeSockets()
    }
  }

  fun cancelAll() {
    controls.values.forEach { ctrl ->
      ctrl.cancelled.set(true)
      ctrl.closeSockets()
    }
  }

  fun clearControl(transferId: Long) {
    controls.remove(transferId)
  }

  suspend fun sendItem(
    host: String,
    port: Int,
    pin: String,
    senderId: String,
    senderName: String,
    item: SendItem,
    onProgressSynced: (Long) -> Unit,
    onBytesSent: (Long) -> Unit,
  ) =
    withContext(Dispatchers.IO) {
      require(item.transferId != 0L) { "SendItem must have a non-zero transferId" }
      val ctrl =
        controls.getOrPut(item.transferId) { ItemControl() }.apply {
          paused.set(false)
          cancelled.set(false)
        }
      val baseParts = TransferProtocol.computeParts(item.sizeBytes)
      var attempt = 0
      val maxAutoRetries = 4
      var lastError: Exception? = null

      while (attempt <= maxAutoRetries) {
        if (ctrl.cancelled.get()) throw TransferCancelledException()
        if (ctrl.paused.get()) throw TransferPausedException()
        try {
          val resume =
            queryResume(
              host = host,
              port = port,
              pin = pin,
              senderId = senderId,
              senderName = senderName,
              item = item,
              parts = baseParts,
              ctrl = ctrl,
            )
          if (resume.alreadyCompleted) {
            onProgressSynced(item.sizeBytes)
            return@withContext
          }
          var initialAckBytes = 0L
          val slices = mutableListOf<PendingSlice>()
          baseParts.forEachIndexed { idx, part ->
            val already = resume.receivedByPart.getOrElse(idx) { 0L }.coerceIn(0L, part.length)
            initialAckBytes += already
            val remaining = part.length - already
            if (remaining > 0L || item.sizeBytes == 0L) {
              slices +=
                PendingSlice(
                  partIndex = part.partIndex,
                  partBaseOffset = part.offset,
                  partTotalLength = part.length,
                  sendOffset = part.offset + already,
                  sendLength = remaining,
                )
            }
          }
          onProgressSynced(initialAckBytes)

          if (slices.isNotEmpty()) {
            coroutineScope {
              slices
                .map { slice ->
                  async {
                    streamGate.withPermit {
                      sendSlice(
                        host = host,
                        port = port,
                        pin = pin,
                        senderId = senderId,
                        senderName = senderName,
                        item = item,
                        partCount = baseParts.size,
                        slice = slice,
                        ctrl = ctrl,
                        onBytesSent = onBytesSent,
                      )
                    }
                  }
                }
                .awaitAll()
            }
          }
          onProgressSynced(item.sizeBytes)
          return@withContext
        } catch (e: TransferPausedException) {
          throw e
        } catch (e: TransferCancelledException) {
          throw e
        } catch (e: BadPinException) {
          throw e
        } catch (e: Exception) {
          if (ctrl.cancelled.get()) throw TransferCancelledException()
          if (ctrl.paused.get()) throw TransferPausedException()
          lastError = e
          attempt++
          if (attempt > maxAutoRetries) break
          delay(700L * attempt)
        }
      }
      throw lastError ?: IOException("Transfer failed for ${item.name}")
    }

  private fun queryResume(
    host: String,
    port: Int,
    pin: String,
    senderId: String,
    senderName: String,
    item: SendItem,
    parts: List<TransferProtocol.PartRange>,
    ctrl: ItemControl,
  ): TransferProtocol.ResumeResponse {
    val channel = SocketChannel.open()
    ctrl.channels.add(channel)
    try {
      if (ctrl.cancelled.get()) throw TransferCancelledException()
      if (ctrl.paused.get()) throw TransferPausedException()
      configureSocket(channel, host, port)
      val req =
        TransferProtocol.encodeResumeQuery(
          TransferProtocol.ResumeQuery(
            senderId = senderId,
            senderName = senderName,
            transferId = item.transferId,
            name = item.name,
            totalSize = item.sizeBytes,
            pin = pin,
            parts = parts,
          )
        )
      channel.writeFully(ByteBuffer.wrap(req))
      val (status, resp) = TransferProtocol.readResumeResponse(channel)
      when (status) {
        TransferProtocol.RESP_BAD_PIN -> throw BadPinException()
        TransferProtocol.RESP_RESUME_INFO ->
          return resp ?: TransferProtocol.ResumeResponse(false, LongArray(parts.size))
        else -> throw IOException("Receiver rejected resume query")
      }
    } finally {
      ctrl.channels.remove(channel)
      runCatching { channel.close() }
    }
  }

  private fun sendSlice(
    host: String,
    port: Int,
    pin: String,
    senderId: String,
    senderName: String,
    item: SendItem,
    partCount: Int,
    slice: PendingSlice,
    ctrl: ItemControl,
    onBytesSent: (Long) -> Unit,
  ) {
    val channel = SocketChannel.open()
    ctrl.channels.add(channel)
    try {
      if (ctrl.cancelled.get()) throw TransferCancelledException()
      if (ctrl.paused.get()) throw TransferPausedException()
      configureSocket(channel, host, port)

      val header =
        TransferProtocol.PartHeader(
          transferId = item.transferId,
          name = item.name,
          mimeType = item.mimeType,
          totalSize = item.sizeBytes,
          offset = slice.sendOffset,
          length = slice.sendLength,
          pin = pin,
          senderId = senderId,
          senderName = senderName,
          partIndex = slice.partIndex,
          partBaseOffset = slice.partBaseOffset,
          partTotalLength = slice.partTotalLength,
          partCount = partCount,
        )
      channel.writeFully(ByteBuffer.wrap(TransferProtocol.encodePartHeaderV2(header)))

      openReadableChannel(item.uri, item.name) { source ->
        var position = slice.sendOffset
        var remaining = slice.sendLength
        var useZeroCopy = true
        var directBuffer: ByteBuffer? = null

        while (remaining > 0L) {
          if (ctrl.cancelled.get()) throw TransferCancelledException()
          if (ctrl.paused.get()) throw TransferPausedException()

          val burst = minOf(TransferProtocol.CHUNK_BYTES.toLong(), remaining)
          if (useZeroCopy) {
            val sent =
              try {
                source.transferTo(position, burst, channel)
              } catch (_: Exception) {
                useZeroCopy = false
                0L
              }
            if (sent > 0L) {
              position += sent
              remaining -= sent
              onBytesSent(sent)
              continue
            } else {
              // Kernel sendfile may refuse virtual SAF descriptors; switch cleanly to 2 MiB buffer.
              useZeroCopy = false
            }
          }

          val buf = directBuffer ?: ByteBuffer.allocateDirect(TransferProtocol.CHUNK_BYTES).also { directBuffer = it }
          buf.clear()
          if (remaining < buf.capacity()) buf.limit(remaining.toInt())
          val read = source.read(buf, position)
          if (read < 0) throw IOException("${item.name} ended unexpectedly")
          if (read == 0) continue
          buf.flip()
          channel.writeFully(buf)
          position += read
          remaining -= read
          onBytesSent(read.toLong())
        }
      }

      val response = ByteBuffer.allocate(1)
      channel.readFully(response)
      response.flip()
      when (response.get()) {
        TransferProtocol.RESP_OK -> Unit
        TransferProtocol.RESP_BAD_PIN -> throw BadPinException()
        else -> throw IOException("Receiver could not save ${item.name}")
      }
    } catch (e: Exception) {
      if (ctrl.cancelled.get()) throw TransferCancelledException()
      if (ctrl.paused.get()) throw TransferPausedException()
      // Unblock sibling streams of THIS item so retry/resume queries fresh offsets cleanly.
      ctrl.closeSockets()
      throw e
    } finally {
      ctrl.channels.remove(channel)
      runCatching { channel.close() }
    }
  }

  private fun configureSocket(channel: SocketChannel, host: String, port: Int) {
    channel.socket().apply {
      sendBufferSize = TransferProtocol.SOCKET_BUFFER_BYTES
      tcpNoDelay = true
      keepAlive = true
      soTimeout = TransferProtocol.SOCKET_TIMEOUT_MS
      connect(InetSocketAddress(host, port), TransferProtocol.CONNECT_TIMEOUT_MS)
    }
  }

  private inline fun openReadableChannel(uri: Uri, name: String, block: (FileChannel) -> Unit) {
    if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
      RandomAccessFile(File(uri.path!!), "r").use { raf -> block(raf.channel) }
      return
    }
    val pfd =
      context.contentResolver.openFileDescriptor(uri, "r")
        ?: throw IOException("Cannot open $name")
    pfd.use { fd -> FileInputStream(fd.fileDescriptor).use { fis -> block(fis.channel) } }
  }

  companion object {
    fun describe(context: Context, uri: Uri): SendItem {
      if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
        val file = File(uri.path!!)
        return SendItem(
          uri = uri,
          name = file.name.ifBlank { "file" },
          mimeType = "application/octet-stream",
          sizeBytes = if (file.exists()) file.length() else 0L,
        )
      }
      val resolver = context.contentResolver
      var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
      var size = -1L
      runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) {
              cursor.getString(0)?.let { name = it }
              if (!cursor.isNull(1)) size = cursor.getLong(1)
            }
          }
      }
      if (size < 0) {
        size = runCatching { resolver.openFileDescriptor(uri, "r")?.use { it.statSize } }.getOrNull() ?: 0L
      }
      return SendItem(uri, name, resolver.getType(uri) ?: "application/octet-stream", size.coerceAtLeast(0L))
    }
  }
}
