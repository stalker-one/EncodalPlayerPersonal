package com.example.encodalplayerpersonal.transfer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.FileInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SocketChannel
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class SendItem(
  val uri: Uri,
  val name: String,
  val mimeType: String,
  val sizeBytes: Long,
)

private class Part(val item: SendItem, val transferId: Long, val offset: Long, val length: Long)

/**
 * Sends files to a nearby [FileReceiver]. Files of 64 MiB or more are cut into up to four ranges
 * that travel over parallel TCP connections; small files are sent concurrently with each other.
 */
class FileSender(private val context: Context) {
  private val active = java.util.Collections.newSetFromMap(ConcurrentHashMap<SocketChannel, Boolean>())
  @Volatile private var cancelled = false

  fun cancel() {
    cancelled = true
    closeAll()
  }

  private fun closeAll() {
    active.forEach { runCatching { it.close() } }
  }

  suspend fun send(
    host: String,
    port: Int,
    pin: String,
    items: List<SendItem>,
    onItemDone: (SendItem) -> Unit = {},
    onBytesSent: (Long) -> Unit,
  ) =
    withContext(Dispatchers.IO) {
      cancelled = false
      val random = SecureRandom()
      val parts =
        items.flatMap { item ->
          val id = random.nextLong()
          if (item.sizeBytes >= TransferProtocol.SPLIT_THRESHOLD_BYTES) {
            val count = TransferProtocol.MAX_PARALLEL_STREAMS
            val chunk = (item.sizeBytes + count - 1) / count
            (0 until count).mapNotNull { index ->
              val offset = index * chunk
              val length = minOf(chunk, item.sizeBytes - offset)
              if (length > 0) Part(item, id, offset, length) else null
            }
          } else {
            listOf(Part(item, id, 0L, item.sizeBytes))
          }
        }

      // An item is "done" once every one of its parts has been acknowledged by the receiver.
      val pendingParts = parts.groupBy { it.transferId }.mapValues { AtomicInteger(it.value.size) }
      val gate = Semaphore(TransferProtocol.MAX_PARALLEL_STREAMS)
      coroutineScope {
        parts
          .map { part ->
            async {
              gate.withPermit { sendPart(host, port, pin, part, onBytesSent) }
              if (pendingParts.getValue(part.transferId).decrementAndGet() == 0) onItemDone(part.item)
            }
          }
          .awaitAll()
      }
    }

  private fun sendPart(host: String, port: Int, pin: String, part: Part, onBytesSent: (Long) -> Unit) {
    val channel = SocketChannel.open()
    active.add(channel)
    try {
      if (cancelled) throw IOException("Cancelled")
      channel.socket().apply {
        sendBufferSize = TransferProtocol.SOCKET_BUFFER_BYTES
        tcpNoDelay = true
        keepAlive = true
        connect(InetSocketAddress(host, port), 5_000)
      }
      val header =
        TransferProtocol.PartHeader(
          transferId = part.transferId,
          name = part.item.name,
          mimeType = part.item.mimeType,
          totalSize = part.item.sizeBytes,
          offset = part.offset,
          length = part.length,
          pin = pin,
        )
      channel.writeFully(ByteBuffer.wrap(TransferProtocol.encodeHeader(header)))

      val pfd =
        context.contentResolver.openFileDescriptor(part.item.uri, "r")
          ?: throw IOException("Cannot open ${part.item.name}")
      pfd.use {
        val source = FileInputStream(it.fileDescriptor).channel
        val buffer = ByteBuffer.allocateDirect(TransferProtocol.CHUNK_BYTES)
        var position = part.offset
        var remaining = part.length
        while (remaining > 0) {
          if (cancelled) throw IOException("Cancelled")
          buffer.clear()
          if (remaining < buffer.capacity()) buffer.limit(remaining.toInt())
          val read = source.read(buffer, position)
          if (read < 0) throw IOException("${part.item.name} ended unexpectedly")
          buffer.flip()
          channel.writeFully(buffer)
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
        TransferProtocol.RESP_BAD_PIN -> throw IOException("Wrong PIN")
        else -> throw IOException("Receiver could not save ${part.item.name}")
      }
    } catch (e: Exception) {
      // Unblock sibling streams so the whole transfer fails fast instead of hanging.
      closeAll()
      throw if (cancelled) IOException("Cancelled") else e
    } finally {
      active.remove(channel)
      runCatching { channel.close() }
    }
  }

  companion object {
    fun describe(context: Context, uri: Uri): SendItem {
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
