package com.example.encodalplayerpersonal.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Listens for incoming Encodal transfers. Files are written straight to their final location
 * (Downloads/Encodal on Android 10+, app Movies folder before that) using positional writes, so the
 * parallel parts of one file can land at the same time without any temp file or merge step.
 */
class FileReceiver(
  private val context: Context,
  private val pin: String,
  private val listener: Listener,
) {
  interface Listener {
    fun onFileStarted(id: Long, name: String, totalBytes: Long, senderHost: String)

    fun onBytesReceived(id: Long, bytes: Long)

    fun onFileCompleted(id: Long, savedUri: Uri?)

    fun onFileFailed(id: Long, reason: String)
  }

  private class Sink(
    val id: Long,
    val name: String,
    val total: Long,
    val channel: FileChannel,
    val pfd: ParcelFileDescriptor?,
    val raf: RandomAccessFile?,
    val uri: Uri?,
    val file: File?,
  ) {
    val remaining = AtomicLong(total)
  }

  private val running = AtomicBoolean(false)
  private val executor = Executors.newCachedThreadPool()
  private val sinks = HashMap<Long, Sink>()
  private var server: ServerSocketChannel? = null
  private var discovery: DatagramSocket? = null

  var port: Int = 0
    private set

  /** Starts listening and returns the TCP port in use. */
  fun start(deviceName: String): Int {
    check(running.compareAndSet(false, true)) { "Receiver already running" }
    val channel =
      try {
        bindServer()
      } catch (e: IOException) {
        running.set(false)
        throw e
      }
    server = channel
    port = channel.socket().localPort

    executor.execute {
      while (running.get()) {
        val client =
          try {
            channel.accept()
          } catch (_: IOException) {
            break
          }
        executor.execute { handle(client) }
      }
    }
    startDiscoveryResponder(deviceName)
    return port
  }

  fun stop() {
    if (!running.compareAndSet(true, false)) return
    runCatching { server?.close() }
    runCatching { discovery?.close() }
    val pending = synchronized(sinks) { sinks.values.toList() }
    pending.forEach { failSink(it, "Receiver stopped") }
    executor.shutdownNow()
  }

  private fun bindServer(): ServerSocketChannel {
    fun open(port: Int): ServerSocketChannel {
      val channel = ServerSocketChannel.open()
      try {
        channel.socket().reuseAddress = true
        channel.socket().receiveBufferSize = TransferProtocol.SOCKET_BUFFER_BYTES
        channel.socket().bind(InetSocketAddress(port))
        return channel
      } catch (e: IOException) {
        runCatching { channel.close() }
        throw e
      }
    }
    return try {
      open(TransferProtocol.TCP_PORT)
    } catch (_: IOException) {
      open(0)
    }
  }

  private fun startDiscoveryResponder(deviceName: String) {
    val socket =
      try {
        DatagramSocket(null as java.net.SocketAddress?).apply {
          reuseAddress = true
          broadcast = true
          bind(InetSocketAddress(TransferProtocol.DISCOVERY_PORT))
        }
      } catch (_: IOException) {
        return // Discovery is optional: the sender can still type the address manually.
      }
    discovery = socket
    val safeName = deviceName.replace('|', ' ').take(40)
    executor.execute {
      val buffer = ByteArray(256)
      while (running.get()) {
        val packet = DatagramPacket(buffer, buffer.size)
        try {
          socket.receive(packet)
        } catch (_: IOException) {
          break
        }
        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
        if (text == TransferProtocol.DISCOVERY_QUERY) {
          // The PIN is announced to whoever asks while this receiver is running. Starting "Receive"
          // is the user's explicit consent to be found; the PIN still blocks devices that never
          // saw the announcement and stops transfers once the receiver is stopped.
          val reply = "${TransferProtocol.DISCOVERY_REPLY_PREFIX}|$port|$pin|$safeName".toByteArray()
          runCatching {
            socket.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
          }
        }
      }
    }
  }

  private fun handle(client: SocketChannel) {
    var sink: Sink? = null
    try {
      client.socket().receiveBufferSize = TransferProtocol.SOCKET_BUFFER_BYTES
      val header = TransferProtocol.readHeader(client)
      if (header.pin != pin) {
        client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_BAD_PIN)))
        return
      }
      if (header.length < 0 || header.offset < 0 || header.offset + header.length > header.totalSize) {
        throw IOException("Invalid part range")
      }
      sink = getOrCreateSink(header, client.socket().inetAddress?.hostAddress.orEmpty())

      val buffer = ByteBuffer.allocateDirect(TransferProtocol.CHUNK_BYTES)
      var position = header.offset
      var remaining = header.length
      while (remaining > 0) {
        buffer.clear()
        if (remaining < buffer.capacity()) buffer.limit(remaining.toInt())
        val read = client.read(buffer)
        if (read < 0) throw IOException("Sender disconnected")
        buffer.flip()
        while (buffer.hasRemaining()) {
          position += sink.channel.write(buffer, position)
        }
        remaining -= read
        listener.onBytesReceived(sink.id, read.toLong())
      }

      completePart(sink, header.length)
      client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_OK)))
    } catch (e: Exception) {
      sink?.let { failSink(it, e.message ?: "Transfer failed") }
      runCatching { client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_ERROR))) }
    } finally {
      runCatching { client.close() }
    }
  }

  private fun getOrCreateSink(header: TransferProtocol.PartHeader, senderHost: String): Sink {
    synchronized(sinks) {
      sinks[header.transferId]?.let { return it }
      val sink = openSink(header)
      sinks[header.transferId] = sink
      listener.onFileStarted(header.transferId, sink.name, header.totalSize, senderHost)
      return sink
    }
  }

  private fun openSink(header: TransferProtocol.PartHeader): Sink {
    val displayName = sanitizeName(header.name)
    val mime = header.mimeType.ifBlank { "application/octet-stream" }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
          put(MediaStore.MediaColumns.MIME_TYPE, mime)
          put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Encodal")
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
      val uri =
        resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
          ?: throw IOException("Cannot create $displayName")
      val pfd = resolver.openFileDescriptor(uri, "rw")
      if (pfd == null) {
        resolver.delete(uri, null, null)
        throw IOException("Cannot open $displayName for writing")
      }
      return Sink(
        id = header.transferId,
        name = displayName,
        total = header.totalSize,
        channel = FileOutputStream(pfd.fileDescriptor).channel,
        pfd = pfd,
        raf = null,
        uri = uri,
        file = null,
      )
    }
    val dir =
      File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "Encodal")
        .apply { mkdirs() }
    val file = uniqueFile(dir, displayName)
    val raf = RandomAccessFile(file, "rw")
    return Sink(
      id = header.transferId,
      name = file.name,
      total = header.totalSize,
      channel = raf.channel,
      pfd = null,
      raf = raf,
      uri = Uri.fromFile(file),
      file = file,
    )
  }

  private fun completePart(sink: Sink, partLength: Long) {
    if (sink.remaining.addAndGet(-partLength) != 0L) return
    val owned = synchronized(sinks) { sinks.remove(sink.id) != null }
    if (!owned) return
    runCatching { sink.channel.force(false) }
    closeSink(sink)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sink.uri != null && sink.file == null) {
      val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
      runCatching { context.contentResolver.update(sink.uri, values, null, null) }
    }
    listener.onFileCompleted(sink.id, sink.uri)
  }

  private fun failSink(sink: Sink, reason: String) {
    val owned = synchronized(sinks) { sinks.remove(sink.id) != null }
    if (!owned) return
    closeSink(sink)
    if (sink.file != null) {
      sink.file.delete()
    } else if (sink.uri != null) {
      runCatching { context.contentResolver.delete(sink.uri, null, null) }
    }
    listener.onFileFailed(sink.id, reason)
  }

  private fun closeSink(sink: Sink) {
    runCatching { sink.channel.close() }
    runCatching { sink.pfd?.close() }
    runCatching { sink.raf?.close() }
  }

  private fun sanitizeName(raw: String): String {
    val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.')
    return cleaned.ifBlank { "file" }
  }

  private fun uniqueFile(dir: File, name: String): File {
    var candidate = File(dir, name)
    if (!candidate.exists()) return candidate
    val base = name.substringBeforeLast('.', name)
    val ext = name.substringAfterLast('.', "")
    var index = 1
    while (candidate.exists()) {
      candidate = File(dir, if (ext.isEmpty()) "$base ($index)" else "$base ($index).$ext")
      index++
    }
    return candidate
  }
}
