package com.example.encodalplayerpersonal.transfer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.SocketChannel

/**
 * Wire format for Encodal fast file transfer (LAN / hotspot).
 *
 * One TCP connection carries one "part" of a file: `MAGIC | headerLen | header | raw bytes`, and the
 * receiver answers with a single status byte once the part is fully written. Large files are split
 * into several parts sent over parallel connections, which is what lets the transfer fill the Wi-Fi
 * link instead of being limited by a single TCP stream. No compression or encryption is applied
 * (media is already compressed) so the CPU never becomes the bottleneck.
 */
object TransferProtocol {
  const val MAGIC = 0x454E4331 // "ENC1"
  const val TCP_PORT = 48555
  const val DISCOVERY_PORT = 48556

  /** 1 MiB direct buffers: large enough to keep the socket saturated, small enough for low RAM. */
  const val CHUNK_BYTES = 1 shl 20

  /** 4 MiB socket buffers allow a big TCP window on fast Wi-Fi 5/6 links. */
  const val SOCKET_BUFFER_BYTES = 4 shl 20

  const val MAX_PARALLEL_STREAMS = 4
  const val SPLIT_THRESHOLD_BYTES = 16L shl 20

  const val RESP_OK: Byte = 1
  const val RESP_BAD_PIN: Byte = 2
  const val RESP_ERROR: Byte = 3

  const val DISCOVERY_QUERY = "ENCODAL_DISCOVER_V1"
  const val DISCOVERY_REPLY_PREFIX = "ENCODAL_HERE_V1"

  private const val MAX_HEADER_BYTES = 8 * 1024

  data class PartHeader(
    val transferId: Long,
    val name: String,
    val mimeType: String,
    val totalSize: Long,
    val offset: Long,
    val length: Long,
    val pin: String,
  )

  fun encodeHeader(header: PartHeader): ByteArray {
    val body = ByteArrayOutputStream()
    DataOutputStream(body).use { out ->
      out.writeLong(header.transferId)
      out.writeUTF(header.name.take(200))
      out.writeUTF(header.mimeType.take(100))
      out.writeLong(header.totalSize)
      out.writeLong(header.offset)
      out.writeLong(header.length)
      out.writeUTF(header.pin.take(16))
    }
    val bytes = body.toByteArray()
    return ByteBuffer.allocate(8 + bytes.size).putInt(MAGIC).putInt(bytes.size).put(bytes).array()
  }

  fun readHeader(channel: SocketChannel): PartHeader {
    val prefix = ByteBuffer.allocate(8)
    channel.readFully(prefix)
    prefix.flip()
    if (prefix.getInt() != MAGIC) throw IOException("Not an Encodal transfer")
    val length = prefix.getInt()
    if (length <= 0 || length > MAX_HEADER_BYTES) throw IOException("Bad header")
    val body = ByteBuffer.allocate(length)
    channel.readFully(body)
    DataInputStream(ByteArrayInputStream(body.array())).use { input ->
      return PartHeader(
        transferId = input.readLong(),
        name = input.readUTF(),
        mimeType = input.readUTF(),
        totalSize = input.readLong(),
        offset = input.readLong(),
        length = input.readLong(),
        pin = input.readUTF(),
      )
    }
  }
}

internal fun SocketChannel.readFully(buffer: ByteBuffer) {
  while (buffer.hasRemaining()) {
    if (read(buffer) < 0) throw EOFException("Connection closed")
  }
}

internal fun SocketChannel.writeFully(buffer: ByteBuffer) {
  while (buffer.hasRemaining()) {
    write(buffer)
  }
}
