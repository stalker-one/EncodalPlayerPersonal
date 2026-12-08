package com.example.encodalplayerpersonal.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * High-speed concurrent receiver for Encodal V2 & legacy V1 transfers.
 *
 * Incoming bytes are written straight to native storage (`filesDir/transfer_partial`) via 2 MiB
 * direct buffers and positional `FileChannel.write`, bypassing Android MediaStore FUSE lock stalls
 * during parallel streams. Partial files and byte-offset checkpoints are preserved across pauses
 * and network drops, then published cleanly to `Downloads/Encodal` once 100% complete.
 */
class FileReceiver(
  private val context: Context,
  private val pin: String,
  private val listener: Listener,
  private val destinationRoot: File? = null,
) {
  interface Listener {
    fun onFileStarted(
      key: String,
      id: Long,
      name: String,
      totalBytes: Long,
      initialReceivedBytes: Long,
      senderHost: String,
      senderName: String,
    )

    fun onBytesReceived(key: String, id: Long, totalReceivedBytes: Long, deltaBytes: Long)

    fun onFilePaused(key: String, id: Long, receivedBytes: Long)

    fun onFileCompleted(key: String, id: Long, savedUri: Uri?)

    fun onFileFailed(key: String, id: Long, reason: String)
  }

  private class Sink(
    val key: String,
    val id: Long,
    val name: String,
    val mimeType: String,
    val senderHost: String,
    val senderName: String,
    val total: Long,
    val partCount: Int,
    val partProgress: LongArray,
    val partFile: File,
    val metaFile: File,
    val raf: RandomAccessFile,
    val channel: FileChannel,
    val isLegacyV1: Boolean,
  ) {
    val activeStreams = AtomicInteger(0)
    val completed = AtomicBoolean(false)
    val cancelled = AtomicBoolean(false)
    val finalizing = AtomicBoolean(false)
    val bytesSinceMetaFlush = AtomicLong(0L)
    val legacyReceived = AtomicLong(0L)

    @Synchronized
    fun updatePartProgress(partIndex: Int, newProgress: Long): Long {
      if (partIndex !in partProgress.indices) return 0L
      val prev = partProgress[partIndex]
      if (newProgress <= prev) return 0L
      partProgress[partIndex] = newProgress
      return newProgress - prev
    }

    @Synchronized
    fun snapshotTotalReceived(): Long =
      if (isLegacyV1) legacyReceived.get() else partProgress.sum().coerceAtMost(total)

    @Synchronized
    fun snapshotParts(): LongArray = partProgress.copyOf()
  }

  private val running = AtomicBoolean(false)
  private val executor = Executors.newCachedThreadPool()
  private val sinks = ConcurrentHashMap<String, Sink>()
  private val sinkLock = Any()
  private val completedTransfers = ConcurrentHashMap<String, Long>() // key -> totalSize
  private val partialDir =
    if (destinationRoot != null) File(destinationRoot, ".partial")
    else File(context.filesDir, "transfer_partial")
  private var server: ServerSocketChannel? = null
  private var discovery: DatagramSocket? = null

  var port: Int = 0
    private set

  /** Starts listening and returns the TCP port in use. */
  fun start(deviceName: String): Int {
    check(running.compareAndSet(false, true)) { "Receiver already running" }
    partialDir.mkdirs()
    pruneStalePartials()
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
    val pending = synchronized(sinkLock) { sinks.values.toList().also { sinks.clear() } }
    pending.forEach { sink ->
      if (!sink.completed.get()) {
        saveMeta(sink)
        closeSink(sink)
        listener.onFilePaused(sink.key, sink.id, sink.snapshotTotalReceived())
      }
    }
    executor.shutdownNow()
  }

  /** Explicitly cancels and deletes an incoming or paused file on this receiver. */
  fun cancelIncoming(key: String) {
    val active = synchronized(sinkLock) { sinks.remove(key) }
    if (active != null) {
      active.cancelled.set(true)
      closeSink(active)
      active.partFile.delete()
      active.metaFile.delete()
      listener.onFileFailed(active.key, active.id, "Cancelled")
      return
    }
    val partFile = partFileForKey(key)
    val metaFile = metaFileForKey(key)
    val id = loadMeta(metaFile)?.transferId ?: key.substringAfterLast('_').toLongOrNull() ?: 0L
    partFile.delete()
    metaFile.delete()
    listener.onFileFailed(key, id, "Cancelled")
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
        return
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
          val reply = "${TransferProtocol.DISCOVERY_REPLY_PREFIX}|$port|$pin|$safeName".toByteArray()
          runCatching {
            socket.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
          }
        }
      }
    }
  }

  private fun handle(client: SocketChannel) {
    var attachedSink: Sink? = null
    try {
      client.socket().apply {
        receiveBufferSize = TransferProtocol.SOCKET_BUFFER_BYTES
        tcpNoDelay = true
        soTimeout = TransferProtocol.SOCKET_TIMEOUT_MS
      }
      val senderHost = client.socket().inetAddress?.hostAddress.orEmpty()
      when (val frame = TransferProtocol.readIncomingFrame(client)) {
        is TransferProtocol.IncomingFrame.QueryResume -> handleResumeQuery(client, frame.query, senderHost)
        is TransferProtocol.IncomingFrame.CancelTransfer -> handleCancel(client, frame.cancel, senderHost)
        is TransferProtocol.IncomingFrame.SendPart -> {
          val header = frame.header
          if (header.pin != pin) {
            client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_BAD_PIN)))
            return
          }
          if (header.length < 0 || header.offset < 0 || header.offset + header.length > header.totalSize) {
            throw IOException("Invalid part range")
          }
          val sink = getOrCreateSink(header, senderHost)
          attachedSink = sink
          if (sink.cancelled.get()) {
            client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_ERROR)))
            return
          }

          val buffer = ByteBuffer.allocateDirect(TransferProtocol.CHUNK_BYTES)
          var position = header.offset
          var remaining = header.length
          while (remaining > 0) {
            if (!running.get() || sink.cancelled.get()) throw IOException("Cancelled")
            buffer.clear()
            if (remaining < buffer.capacity()) buffer.limit(remaining.toInt())
            val read = client.read(buffer)
            if (read < 0) throw IOException("Sender disconnected")
            buffer.flip()
            while (buffer.hasRemaining()) {
              position += sink.channel.write(buffer, position)
            }
            remaining -= read
            val delta =
              if (sink.isLegacyV1) {
                sink.legacyReceived.addAndGet(read.toLong())
                read.toLong()
              } else {
                val partProgressNow =
                  (position - header.partBaseOffset).coerceIn(0L, header.partTotalLength)
                sink.updatePartProgress(header.partIndex, partProgressNow)
              }
            val totalNow = sink.snapshotTotalReceived()
            listener.onBytesReceived(sink.key, sink.id, totalNow, delta)
            if (sink.bytesSinceMetaFlush.addAndGet(read.toLong()) >= META_FLUSH_INTERVAL_BYTES) {
              sink.bytesSinceMetaFlush.set(0L)
              saveMeta(sink)
            }
          }

          completeStream(sink)
          client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_OK)))
        }
      }
    } catch (e: Exception) {
      val sink = attachedSink
      if (sink != null) {
        onStreamInterrupted(sink, e)
      }
      runCatching { client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_ERROR))) }
    } finally {
      runCatching { client.close() }
    }
  }

  private fun handleResumeQuery(
    client: SocketChannel,
    query: TransferProtocol.ResumeQuery,
    senderHost: String,
  ) {
    if (query.pin != pin) {
      client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_BAD_PIN)))
      return
    }
    val key = sinkKey(query.senderId, senderHost, query.transferId)
    if (completedTransfers[key] == query.totalSize) {
      val payload =
        TransferProtocol.encodeResumeResponse(
          TransferProtocol.ResumeResponse(
            alreadyCompleted = true,
            receivedByPart = LongArray(query.parts.size) { i -> query.parts[i].length },
          )
        )
      client.writeFully(ByteBuffer.wrap(payload))
      return
    }
    val active = synchronized(sinkLock) { sinks[key] }
    if (active != null && active.total == query.totalSize && active.partCount == query.parts.size) {
      val snapshot = active.snapshotParts()
      val payload =
        TransferProtocol.encodeResumeResponse(
          TransferProtocol.ResumeResponse(alreadyCompleted = false, receivedByPart = snapshot)
        )
      client.writeFully(ByteBuffer.wrap(payload))
      return
    }
    val meta = loadMeta(metaFileForKey(key))
    val partFile = partFileForKey(key)
    val received = LongArray(query.parts.size)
    if (meta != null && meta.totalSize == query.totalSize && partFile.exists()) {
      val fileLen = partFile.length()
      for (i in query.parts.indices) {
        val part = query.parts[i]
        val recorded = meta.partProgress.getOrElse(i) { 0L }
        val maxOnDisk = (fileLen - part.offset).coerceAtLeast(0L)
        received[i] = recorded.coerceIn(0L, minOf(part.length, maxOnDisk))
      }
    }
    val payload =
      TransferProtocol.encodeResumeResponse(
        TransferProtocol.ResumeResponse(alreadyCompleted = false, receivedByPart = received)
      )
    client.writeFully(ByteBuffer.wrap(payload))
  }

  private fun handleCancel(
    client: SocketChannel,
    cancel: TransferProtocol.CancelRequest,
    senderHost: String,
  ) {
    if (cancel.pin != pin) {
      client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_BAD_PIN)))
      return
    }
    val key = sinkKey(cancel.senderId, senderHost, cancel.transferId)
    cancelIncoming(key)
    client.writeFully(ByteBuffer.wrap(byteArrayOf(TransferProtocol.RESP_OK)))
  }

  private fun getOrCreateSink(header: TransferProtocol.PartHeader, senderHost: String): Sink {
    val key = sinkKey(header.senderId, senderHost, header.transferId)
    var initialBytes = 0L
    var shouldNotifyStarted = false
    val sink =
      synchronized(sinkLock) {
        val existing = sinks[key]
        if (existing != null) {
          existing.activeStreams.incrementAndGet()
          return existing
        }
        val created = openPartialSink(key, header, senderHost)
        created.activeStreams.incrementAndGet()
        sinks[key] = created
        initialBytes = created.snapshotTotalReceived()
        shouldNotifyStarted = true
        created
      }
    if (shouldNotifyStarted) {
      listener.onFileStarted(
        key = sink.key,
        id = sink.id,
        name = sink.name,
        totalBytes = sink.total,
        initialReceivedBytes = initialBytes,
        senderHost = senderHost,
        senderName = sink.senderName,
      )
    }
    return sink
  }

  private fun openPartialSink(
    key: String,
    header: TransferProtocol.PartHeader,
    senderHost: String,
  ): Sink {
    partialDir.mkdirs()
    val displayName = sanitizeName(header.name)
    val mime = header.mimeType.ifBlank { "application/octet-stream" }
    val partFile = partFileForKey(key)
    val metaFile = metaFileForKey(key)
    val partCount = header.partCount.coerceAtLeast(1)
    val partProgress = LongArray(partCount)
    val existingMeta = if (!header.isLegacyV1) loadMeta(metaFile) else null
    if (
      existingMeta != null &&
        existingMeta.totalSize == header.totalSize &&
        existingMeta.partProgress.size == partCount &&
        partFile.exists()
    ) {
      existingMeta.partProgress.copyInto(partProgress)
    } else {
      if (partFile.exists()) partFile.delete()
      metaFile.delete()
    }
    val raf = RandomAccessFile(partFile, "rw")
    val sink =
      Sink(
        key = key,
        id = header.transferId,
        name = displayName,
        mimeType = mime,
        senderHost = senderHost,
        senderName = header.senderName.ifBlank { senderHost },
        total = header.totalSize,
        partCount = partCount,
        partProgress = partProgress,
        partFile = partFile,
        metaFile = metaFile,
        raf = raf,
        channel = raf.channel,
        isLegacyV1 = header.isLegacyV1,
      )
    if (!header.isLegacyV1) saveMeta(sink)
    return sink
  }

  private fun completeStream(sink: Sink) {
    sink.activeStreams.decrementAndGet()
    val done = sink.snapshotTotalReceived() >= sink.total
    if (!done) {
      saveMeta(sink)
      return
    }
    if (!sink.finalizing.compareAndSet(false, true)) return
    val owned = synchronized(sinkLock) { sinks.remove(sink.key) != null }
    if (!owned) return
    sink.completed.set(true)
    runCatching { sink.channel.force(false) }
    closeSink(sink)
    val savedUri =
      try {
        publishFinalFile(sink)
      } catch (e: Exception) {
        sink.partFile.delete()
        sink.metaFile.delete()
        listener.onFileFailed(sink.key, sink.id, e.message ?: "Could not save ${sink.name}")
        return
      }
    sink.metaFile.delete()
    completedTransfers[sink.key] = sink.total
    listener.onFileCompleted(sink.key, sink.id, savedUri)
  }

  private fun onStreamInterrupted(sink: Sink, error: Exception) {
    val remainingStreams = sink.activeStreams.decrementAndGet()
    if (sink.cancelled.get() || sink.completed.get()) return
    saveMeta(sink)
    if (sink.isLegacyV1) {
      val owned = synchronized(sinkLock) { sinks.remove(sink.key) != null }
      if (!owned) return
      closeSink(sink)
      sink.partFile.delete()
      sink.metaFile.delete()
      listener.onFileFailed(sink.key, sink.id, error.message ?: "Transfer failed")
      return
    }
    // Keep partial bytes and meta on disk so the sender can resume seamlessly from exact offsets.
    if (remainingStreams <= 0) {
      synchronized(sinkLock) { sinks.remove(sink.key) }
      closeSink(sink)
      if (!sink.completed.get() && !sink.cancelled.get()) {
        listener.onFilePaused(sink.key, sink.id, sink.snapshotTotalReceived())
      }
    }
  }

  private fun publishFinalFile(sink: Sink): Uri? {
    val customDest = destinationRoot
    if (customDest != null) {
      customDest.mkdirs()
      val target = uniqueFile(customDest, sink.name)
      moveOrCopy(sink.partFile, target)
      return Uri.fromFile(target)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      val values =
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, sink.name)
          put(MediaStore.MediaColumns.MIME_TYPE, sink.mimeType)
          put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Encodal")
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
      val uri =
        resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
          ?: throw IOException("Cannot create ${sink.name}")
      try {
        val outPfd = resolver.openFileDescriptor(uri, "w")
        if (outPfd != null) {
          outPfd.use { pfd ->
            FileInputStream(sink.partFile).channel.use { src ->
              java.io.FileOutputStream(pfd.fileDescriptor).channel.use { dst ->
                var pos = 0L
                val totalLen = src.size()
                while (pos < totalLen) {
                  val n = src.transferTo(pos, minOf(8L shl 20, totalLen - pos), dst)
                  if (n <= 0L) break
                  pos += n
                }
              }
            }
          }
        } else {
          val out =
            resolver.openOutputStream(uri, "w") ?: throw IOException("Cannot open ${sink.name}")
          out.use { dst ->
            FileInputStream(sink.partFile).use { src ->
              val buf = ByteArray(TransferProtocol.CHUNK_BYTES)
              while (true) {
                val n = src.read(buf)
                if (n <= 0) break
                dst.write(buf, 0, n)
              }
              dst.flush()
            }
          }
        }
        val publishValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        resolver.update(uri, publishValues, null, null)
        sink.partFile.delete()
        return uri
      } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
      }
    }
    val dir =
      File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "Encodal")
        .apply { mkdirs() }
    val target = uniqueFile(dir, sink.name)
    moveOrCopy(sink.partFile, target)
    return Uri.fromFile(target)
  }

  private fun moveOrCopy(src: File, dst: File) {
    if (src.renameTo(dst)) return
    FileInputStream(src).use { input ->
      dst.outputStream().use { output ->
        val buf = ByteArray(TransferProtocol.CHUNK_BYTES)
        while (true) {
          val n = input.read(buf)
          if (n <= 0) break
          output.write(buf, 0, n)
        }
        output.flush()
      }
    }
    src.delete()
  }

  private fun closeSink(sink: Sink) {
    runCatching { sink.channel.close() }
    runCatching { sink.raf.close() }
  }

  private fun sinkKey(senderId: String, senderHost: String, transferId: Long): String {
    val owner = senderId.ifBlank { senderHost }.replace(Regex("[^A-Za-z0-9._-]"), "_")
    return "${owner}_$transferId"
  }

  private fun partFileForKey(key: String): File =
    File(partialDir, "${key.replace(Regex("[^A-Za-z0-9._-]"), "_")}.part")

  private fun metaFileForKey(key: String): File =
    File(partialDir, "${key.replace(Regex("[^A-Za-z0-9._-]"), "_")}.meta")

  private data class MetaSnapshot(val transferId: Long, val totalSize: Long, val partProgress: LongArray)

  @Synchronized
  private fun saveMeta(sink: Sink) {
    runCatching {
      val props = Properties()
      props.setProperty("id", sink.id.toString())
      props.setProperty("total", sink.total.toString())
      props.setProperty("name", sink.name)
      props.setProperty("parts", sink.snapshotParts().joinToString(","))
      sink.metaFile.outputStream().use { props.store(it, null) }
    }
  }

  private fun loadMeta(file: File): MetaSnapshot? {
    if (!file.exists()) return null
    return runCatching {
        val props = Properties()
        file.inputStream().use { props.load(it) }
        val id = props.getProperty("id")?.toLongOrNull() ?: return null
        val total = props.getProperty("total")?.toLongOrNull() ?: return null
        val parts =
          props
            .getProperty("parts")
            .orEmpty()
            .split(',')
            .filter { it.isNotBlank() }
            .map { it.toLong().coerceAtLeast(0L) }
            .toLongArray()
        MetaSnapshot(id, total, parts)
      }
      .getOrNull()
  }

  private fun pruneStalePartials() {
    val cutoff = System.currentTimeMillis() - STALE_PARTIAL_AGE_MS
    partialDir.listFiles()?.forEach { file ->
      if (file.lastModified() in 1 until cutoff) file.delete()
    }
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

  companion object {
    private const val META_FLUSH_INTERVAL_BYTES = 4L shl 20
    private const val STALE_PARTIAL_AGE_MS = 7L * 24 * 60 * 60 * 1000
  }
}
