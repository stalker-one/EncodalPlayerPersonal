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
data class Peer(
  val host: String,
  val port: Int,
  val name: String,
  val pin: String = "",
  val transport: String = transportForHost(host),
) {
  val key: String
    get() = "$host:$port"
}

/**
 * Finds Encodal receivers on the same Wi-Fi network, mobile hotspot, or Wi-Fi Direct group using
 * subnet broadcasts plus direct `.1` gateway unicasts.
 */
object PeerDiscovery {

  suspend fun scan(timeoutMs: Long = 1600L): List<Peer> =
    withContext(Dispatchers.IO) {
      val found = LinkedHashMap<String, Peer>()
      val socket = DatagramSocket().apply { broadcast = true; soTimeout = 200 }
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
        var pulsesSent = 1
        val buffer = ByteArray(512)
        while (isActive && System.currentTimeMillis() - start < timeoutMs) {
          val elapsed = System.currentTimeMillis() - start
          if (pulsesSent == 1 && elapsed > 380L) {
            broadcast()
            pulsesSent = 2
          } else if (pulsesSent == 2 && elapsed > 900L) {
            broadcast()
            pulsesSent = 3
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
            found["$host:$port"] =
              Peer(
                host = host,
                port = port,
                name = name.ifBlank { host },
                pin = pin,
                transport = transportForHost(host),
              )
          }
        }
      } finally {
        socket.close()
      }
      found.values.toList()
    }

  /**
   * The device's own site-local IPv4 address (Wi-Fi, hotspot, or P2P), preferring Wi-Fi/AP/P2P
   * interfaces over carrier/VPN tunnels.
   */
  fun localIpv4(): String? =
    runCatching {
        val candidates =
          NetworkInterface.getNetworkInterfaces()
            ?.toList()
            .orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { iface ->
              val ifaceName = iface.name.lowercase()
              val score =
                when {
                  ifaceName.startsWith("wlan") || ifaceName.startsWith("ap") || ifaceName.startsWith("swlan") -> 0
                  ifaceName.startsWith("p2p") || ifaceName.startsWith("eth") -> 1
                  ifaceName.startsWith("rmnet") || ifaceName.startsWith("ccmni") || ifaceName.startsWith("tun") || ifaceName.startsWith("ppp") -> 9
                  else -> 3
                }
              iface.inetAddresses
                .toList()
                .filterIsInstance<Inet4Address>()
                .filter { it.isSiteLocalAddress }
                .map { score to it.hostAddress }
            }
            .sortedBy { it.first }
        candidates.firstOrNull()?.second
      }
      .getOrNull()

  fun localTransportLabel(): String = transportForHost(localIpv4().orEmpty())

  private fun broadcastTargets(): List<InetAddress> {
    val targets = LinkedHashSet<InetAddress>()
    runCatching {
      NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().forEach { network ->
        if (network.isUp && !network.isLoopback) {
          network.interfaceAddresses.forEach { addr ->
            addr.broadcast?.let { targets += it }
            val ipv4 = addr.address as? Inet4Address
            if (ipv4 != null && ipv4.isSiteLocalAddress) {
              val raw = ipv4.address
              if (raw.size == 4) {
                raw[3] = 1
                runCatching { targets += InetAddress.getByAddress(raw) }
              }
            }
          }
        }
      }
    }
    // Common mobile hotspot & Wi-Fi Direct group owner IPs in case subnet broadcasts are blocked.
    listOf("255.255.255.255", "192.168.43.1", "192.168.49.1", "192.168.137.1").forEach { ip ->
      runCatching { targets += InetAddress.getByName(ip) }
    }
    return targets.toList()
  }
}

private fun transportForHost(host: String): String =
  when {
    host.startsWith("192.168.43.") ||
      host.startsWith("192.168.137.") ||
      host.startsWith("172.20.10.") -> "Hotspot"
    host.startsWith("192.168.49.") -> "Wi-Fi Direct"
    else -> "Wi-Fi"
  }
