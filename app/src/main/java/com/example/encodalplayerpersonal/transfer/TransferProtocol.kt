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
 * Wire format for Encodal ultra-fast file transfer (Wi-Fi / Hotspot / P2P).
 *
 * V2 adds:
 * - Versioned frame opcodes (`OP_SEND_PART`, `OP_QUERY_RESUME`, `OP_CANCEL_TRANSFER`) while keeping
 *   V1 (`ENC1`) receive compatibility.
 * - Sender identity & part-index tracking so receivers persist partial bytes across pauses or
 *   transient Wi-Fi drops and report exact byte offsets on resume.
 * - Larger 2 MiB transfer buffers, 4 MiB TCP windows, and 15s socket timeouts to eliminate silent
 *   Wi-Fi stalls.
 */
object TransferProtocol {
  const val MAGIC = 0x454E4331 // Legacy "ENC1"
  const val MAGIC_V2 = 0x454E4332 // Current "ENC2"
  const val PROTOCOL_VERSION: Byte = 2

  const val TCP_PORT = 48555
  const val DISCOVERY_PORT = 48556

  /** 2 MiB buffers saturate Wi-Fi 5/6 links while keeping per-stream memory modest. */
  const val CHUNK_BYTES = 2 shl 20

  /** 4 MiB socket buffers allow a wide TCP window on high-bandwidth links. */
  const val SOCKET_BUFFER_BYTES = 4 shl 20

  const val MAX_PARALLEL_STREAMS = 3
  const val SPLIT_THRESHOLD_BYTES = 8L shl 20

  const val CONNECT_TIMEOUT_MS = 5_000
  const val SOCKET_TIMEOUT_MS = 15_000

  const val OP_SEND_PART: Byte = 1
  const val OP_QUERY_RESUME: Byte = 2
  const val OP_CANCEL_TRANSFER: Byte = 3

  const val RESP_OK: Byte = 1
  const val RESP_BAD_PIN: Byte = 2
  const val RESP_ERROR: Byte = 3
  const val RESP_RESUME_INFO: Byte = 4

  const val DISCOVERY_QUERY = "ENCODAL_DISCOVER_V1"
  const val DISCOVERY_REPLY_PREFIX = "ENCODAL_HERE_V1"

  private const val MAX_HEADER_BYTES = 16 * 1024

  data class PartRange(val partIndex: Int, val offset: Long, val length: Long)

  data class PartHeader(
    val transferId: Long,
    val name: String,
    val mimeType: String,
    val totalSize: Long,
    val offset: Long,
    val length: Long,
    val pin: String,
    val senderId: String = "",
    val senderName: String = "",
    val partIndex: Int = 0,
    val partBaseOffset: Long = offset,
    val partTotalLength: Long = length,
    val partCount: Int = 1,
    val isLegacyV1: Boolean = false,
  )

  data class ResumeQuery(
    val senderId: String,
    val senderName: String,
    val transferId: Long,
    val name: String,
    val totalSize: Long,
    val pin: String,
    val parts: List<PartRange>,
  )

  data class ResumeResponse(
    val alreadyCompleted: Boolean,
    val receivedByPart: LongArray,
  ) {
    override fun equals(other: Any?): Boolean {
      if (this === other) return true
      if (other !is ResumeResponse) return false
      return alreadyCompleted == other.alreadyCompleted && receivedByPart.contentEquals(other.receivedByPart)
    }

    override fun hashCode(): Int = 31 * alreadyCompleted.hashCode() + receivedByPart.contentHashCode()
  }

  data class CancelRequest(
    val senderId: String,
    val transferId: Long,
    val pin: String,
  )

  sealed interface IncomingFrame {
    data class SendPart(val header: PartHeader) : IncomingFrame

    data class QueryResume(val query: ResumeQuery) : IncomingFrame

    data class CancelTransfer(val cancel: CancelRequest) : IncomingFrame
  }

  /** Deterministically splits [totalSize] into 1 or [MAX_PARALLEL_STREAMS] contiguous parts. */
  fun computeParts(totalSize: Long): List<PartRange> {
    if (totalSize <= 0L) return listOf(PartRange(0, 0L, 0L))
    if (totalSize < SPLIT_THRESHOLD_BYTES) return listOf(PartRange(0, 0L, totalSize))
    val count = MAX_PARALLEL_STREAMS
    val chunk = (totalSize + count - 1) / count
    return (0 until count).mapNotNull { index ->
      val offset = index * chunk
      val length = minOf(chunk, totalSize - offset)
      if (length > 0L) PartRange(index, offset, length) else null
    }
  }

  /** Encodes a legacy V1 part header (useful for tests/backward-compat). */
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

  fun encodePartHeaderV2(header: PartHeader): ByteArray {
    val body = ByteArrayOutputStream()
    DataOutputStream(body).use { out ->
      out.writeUTF(header.senderId.take(64))
      out.writeUTF(header.senderName.take(64))
      out.writeLong(header.transferId)
      out.writeUTF(header.name.take(200))
      out.writeUTF(header.mimeType.take(100))
      out.writeLong(header.totalSize)
      out.writeInt(header.partCount)
      out.writeInt(header.partIndex)
      out.writeLong(header.partBaseOffset)
      out.writeLong(header.partTotalLength)
      out.writeLong(header.offset)
      out.writeLong(header.length)
      out.writeUTF(header.pin.take(16))
    }
    return wrapV2(OP_SEND_PART, body.toByteArray())
  }

  fun encodeResumeQuery(query: ResumeQuery): ByteArray {
    val body = ByteArrayOutputStream()
    DataOutputStream(body).use { out ->
      out.writeUTF(query.senderId.take(64))
      out.writeUTF(query.senderName.take(64))
      out.writeLong(query.transferId)
      out.writeUTF(query.name.take(200))
      out.writeLong(query.totalSize)
      out.writeUTF(query.pin.take(16))
      out.writeInt(query.parts.size)
      query.parts.forEach { p ->
        out.writeInt(p.partIndex)
        out.writeLong(p.offset)
        out.writeLong(p.length)
      }
    }
    return wrapV2(OP_QUERY_RESUME, body.toByteArray())
  }

  fun encodeResumeResponse(response: ResumeResponse): ByteArray {
    val body = ByteArrayOutputStream()
    DataOutputStream(body).use { out ->
      out.writeByte(RESP_RESUME_INFO.toInt())
      out.writeBoolean(response.alreadyCompleted)
      out.writeInt(response.receivedByPart.size)
      response.receivedByPart.forEach { out.writeLong(it) }
    }
    val payload = body.toByteArray()
    return ByteBuffer.allocate(4 + payload.size).putInt(payload.size).put(payload).array()
  }

  fun readResumeResponse(channel: SocketChannel): Pair<Byte, ResumeResponse?> {
    val first = ByteBuffer.allocate(1)
    channel.readFully(first)
    first.flip()
    val statusOrLenHigh = first.get()
    if (statusOrLenHigh == RESP_BAD_PIN || statusOrLenHigh == RESP_ERROR) {
      return statusOrLenHigh to null
    }
    val rest = ByteBuffer.allocate(3)
    channel.readFully(rest)
    rest.flip()
    val length =
      ((statusOrLenHigh.toInt() and 0xFF) shl 24) or
        ((rest.get().toInt() and 0xFF) shl 16) or
        ((rest.get().toInt() and 0xFF) shl 8) or
        (rest.get().toInt() and 0xFF)
    if (length <= 0 || length > MAX_HEADER_BYTES) throw IOException("Bad resume payload")
    val body = ByteBuffer.allocate(length)
    channel.readFully(body)
    DataInputStream(ByteArrayInputStream(body.array())).use { input ->
      val status = input.readByte()
      if (status != RESP_RESUME_INFO) return status to null
      val completed = input.readBoolean()
      val count = input.readInt().coerceIn(0, 64)
      val received = LongArray(count) { input.readLong().coerceAtLeast(0L) }
      return status to ResumeResponse(completed, received)
    }
  }

  fun encodeCancelRequest(cancel: CancelRequest): ByteArray {
    val body = ByteArrayOutputStream()
    DataOutputStream(body).use { out ->
      out.writeUTF(cancel.senderId.take(64))
      out.writeLong(cancel.transferId)
      out.writeUTF(cancel.pin.take(16))
    }
    return wrapV2(OP_CANCEL_TRANSFER, body.toByteArray())
  }

  private fun wrapV2(opcode: Byte, body: ByteArray): ByteArray =
    ByteBuffer.allocate(10 + body.size)
      .putInt(MAGIC_V2)
      .put(PROTOCOL_VERSION)
      .put(opcode)
      .putInt(body.size)
      .put(body)
      .array()

  fun readIncomingFrame(channel: SocketChannel): IncomingFrame {
    val magicBuf = ByteBuffer.allocate(4)
    channel.readFully(magicBuf)
    magicBuf.flip()
    return when (magicBuf.getInt()) {
      MAGIC -> {
        val lenBuf = ByteBuffer.allocate(4)
        channel.readFully(lenBuf)
        lenBuf.flip()
        val length = lenBuf.getInt()
        if (length <= 0 || length > MAX_HEADER_BYTES) throw IOException("Bad header")
        val body = ByteBuffer.allocate(length)
        channel.readFully(body)
        DataInputStream(ByteArrayInputStream(body.array())).use { input ->
          val id = input.readLong()
          val name = input.readUTF()
          val mime = input.readUTF()
          val total = input.readLong()
          val offset = input.readLong()
          val partLen = input.readLong()
          val pin = input.readUTF()
          IncomingFrame.SendPart(
            PartHeader(
              transferId = id,
              name = name,
              mimeType = mime,
              totalSize = total,
              offset = offset,
              length = partLen,
              pin = pin,
              isLegacyV1 = true,
            )
          )
        }
      }
      MAGIC_V2 -> {
        val meta = ByteBuffer.allocate(6)
        channel.readFully(meta)
        meta.flip()
        val version = meta.get()
        if (version.toInt() < 1) throw IOException("Unsupported protocol version $version")
        val opcode = meta.get()
        val length = meta.getInt()
        if (length <= 0 || length > MAX_HEADER_BYTES) throw IOException("Bad header")
        val body = ByteBuffer.allocate(length)
        channel.readFully(body)
        DataInputStream(ByteArrayInputStream(body.array())).use { input ->
          when (opcode) {
            OP_SEND_PART -> {
              val senderId = input.readUTF()
              val senderName = input.readUTF()
              val transferId = input.readLong()
              val name = input.readUTF()
              val mime = input.readUTF()
              val total = input.readLong()
              val partCount = input.readInt().coerceIn(1, 64)
              val partIndex = input.readInt().coerceIn(0, partCount - 1)
              val partBaseOffset = input.readLong()
              val partTotalLength = input.readLong()
              val sendOffset = input.readLong()
              val sendLength = input.readLong()
              val pin = input.readUTF()
              IncomingFrame.SendPart(
                PartHeader(
                  transferId = transferId,
                  name = name,
                  mimeType = mime,
                  totalSize = total,
                  offset = sendOffset,
                  length = sendLength,
                  pin = pin,
                  senderId = senderId,
                  senderName = senderName,
                  partIndex = partIndex,
                  partBaseOffset = partBaseOffset,
                  partTotalLength = partTotalLength,
                  partCount = partCount,
                  isLegacyV1 = false,
                )
              )
            }
            OP_QUERY_RESUME -> {
              val senderId = input.readUTF()
              val senderName = input.readUTF()
              val transferId = input.readLong()
              val name = input.readUTF()
              val totalSize = input.readLong()
              val pin = input.readUTF()
              val partCount = input.readInt().coerceIn(1, 64)
              val parts =
                List(partCount) {
                  PartRange(
                    partIndex = input.readInt(),
                    offset = input.readLong(),
                    length = input.readLong(),
                  )
                }
              IncomingFrame.QueryResume(
                ResumeQuery(senderId, senderName, transferId, name, totalSize, pin, parts)
              )
            }
            OP_CANCEL_TRANSFER -> {
              val senderId = input.readUTF()
              val transferId = input.readLong()
              val pin = input.readUTF()
              IncomingFrame.CancelTransfer(CancelRequest(senderId, transferId, pin))
            }
            else -> throw IOException("Unknown opcode $opcode")
          }
        }
      }
      else -> throw IOException("Not an Encodal transfer")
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
