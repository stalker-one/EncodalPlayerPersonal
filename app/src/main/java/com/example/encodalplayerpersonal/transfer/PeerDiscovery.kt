package com.example.encodalplayerpersonal.transfer

import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** A nearby receiver. [pin] is announced by the receiver itself so the sender never types it. */
data class Peer(val host: String, val port: Int, val name: String, val pin: String = "")

/** Finds Encodal receivers on the same Wi-Fi network or hotspot using a UDP broadcast. */
object PeerDiscovery {

  suspend fun scan(timeoutMs: Long = 1800L): List<Peer> =
    withContext(Dispatchers.IO) {
      val found = LinkedHashMap<String, Peer>()
      val socket = DatagramSocket().apply { broadcast = true; soTimeout = 250 }
      try {
        val query = TransferProtocol.DISCOVERY_QUERY.toByteArray()
        val targets = broadcastTargets()
        fun broadcast() {
          targets.forEach { target ->
            try {
              socket.send(DatagramPacket(query, query.size, target, TransferProtocol.DISCOVERY_PORT))
            } catch (_: IOException) {}
          }
        }

        val start = System.currentTimeMillis()
        broadcast()
        var resent = false
        val buffer = ByteArray(512)
        while (isActive && System.currentTimeMillis() - start < timeoutMs) {
          if (!resent && System.currentTimeMillis() - start > timeoutMs / 2) {
            broadcast()
            resent = true
          }
          val packet = DatagramPacket(buffer, buffer.size)
          try {
            socket.receive(packet)
          } catch (_: SocketTimeoutException) {
            continue
          }
          // Reply: PREFIX|port|pin|name (older builds sent PREFIX|port|name without a PIN).
          val parts = String(packet.data, 0, packet.length, Charsets.UTF_8).split('|', limit = 4)
          if (parts.size >= 3 && parts[0] == TransferProtocol.DISCOVERY_REPLY_PREFIX) {
            val port = parts[1].toIntOrNull() ?: continue
            val host = packet.address.hostAddress ?: continue
            val pin = if (parts.size == 4) parts[2] else ""
            val name = if (parts.size == 4) parts[3] else parts[2]
            found["$host:$port"] = Peer(host, port, name.ifBlank { host }, pin)
          }
        }
      } finally {
        socket.close()
      }
      found.values.toList()
    }

  /** The device's own site-local IPv4 address (Wi-Fi or hotspot), if any. */
  fun localIpv4(): String? =
    runCatching {
        NetworkInterface.getNetworkInterfaces()
          ?.toList()
          .orEmpty()
          .filter { it.isUp && !it.isLoopback }
          .flatMap { it.inetAddresses.toList() }
          .filterIsInstance<Inet4Address>()
          .firstOrNull { it.isSiteLocalAddress }
          ?.hostAddress
      }
      .getOrNull()

  private fun broadcastTargets(): List<InetAddress> {
    val targets = mutableListOf<InetAddress>()
    runCatching {
      NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().forEach { network ->
        if (network.isUp && !network.isLoopback) {
          network.interfaceAddresses.mapNotNullTo(targets) { it.broadcast }
        }
      }
    }
    runCatching { targets += InetAddress.getByName("255.255.255.255") }
    return targets.distinct()
  }
}
