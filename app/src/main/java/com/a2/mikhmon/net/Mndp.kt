package com.a2.mikhmon.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface

/** A router that answered the MikroTik neighbour discovery broadcast. */
data class MndpDevice(
    val identity: String,
    val version: String,
    val board: String,
    val platform: String,
    val mac: String,
    val addresses: List<String>
) {
    /** Best address to connect to: first IPv4, else the first one we got. */
    val host: String get() = addresses.firstOrNull { it.count { c -> c == '.' } == 3 }
        ?: addresses.firstOrNull().orEmpty()

    val summary: String
        get() = listOf(identity.ifBlank { "راوتر مايكروتك" }, version, board)
            .filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * MNDP discovery, the same broadcast Winbox uses: an empty UDP packet to port
 * 5678 on the broadcast address, then the routers answer with identity, model,
 * version, MAC and IP addresses.
 */
object Mndp {

    const val PORT = 5678

    private val REQUEST = byteArrayOf(0, 0, 0, 0)

    fun parse(payload: ByteArray): MndpDevice? {
        var identity = ""
        var version = ""
        var board = ""
        var platform = ""
        var mac = ""
        val addresses = ArrayList<String>()
        var i = 0
        while (i + 4 <= payload.size) {
            val type = u16(payload, i)
            val len = u16(payload, i + 2)
            i += 4
            if (len < 0 || i + len > payload.size) break
            val value = payload.copyOfRange(i, i + len)
            i += len
            when (type) {
                1 -> if (len == 6) mac = value.joinToString(":") { "%02X".format(it) }
                2 -> identity = String(value, Charsets.UTF_8).trim('\u0000')
                3 -> version = String(value, Charsets.UTF_8).trim('\u0000')
                4 -> platform = String(value, Charsets.UTF_8).trim('\u0000')
                6 -> if (board.isBlank()) board = String(value, Charsets.UTF_8).trim('\u0000')
                7 -> if (board.isBlank()) board = String(value, Charsets.UTF_8).trim('\u0000')
                11, 12 -> if (len == 4) addresses.add(ipv4(value))
                9, 10 -> if (len == 16) addresses.add(ipv6(value))
            }
        }
        if (identity.isBlank() && mac.isBlank() && addresses.isEmpty()) return null
        return MndpDevice(identity, version, board, platform, mac, addresses.distinct())
    }

    /** Broadcast on every interface and collect answers until the timeout. */
    fun discover(timeoutMs: Int = 2500): List<MndpDevice> {
        val found = LinkedHashMap<String, MndpDevice>()
        val socket = DatagramSocket()
        try {
            socket.broadcast = true
            socket.soTimeout = 300
            val targets = ArrayList<InetAddress>()
            targets.add(InetAddress.getByName("255.255.255.255"))
            try {
                for (nif in NetworkInterface.getNetworkInterfaces()) {
                    if (!nif.isUp || nif.isLoopback) continue
                    for (addr in nif.interfaceAddresses) {
                        addr.broadcast?.let { targets.add(it) }
                    }
                }
            } catch (_: Exception) {
            }
            for (t in targets) {
                try {
                    socket.send(DatagramPacket(REQUEST, REQUEST.size, t, PORT))
                } catch (_: Exception) {
                }
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(4096)
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(packet)
                } catch (_: Exception) {
                    continue
                }
                val device = parse(packet.data.copyOfRange(0, packet.length)) ?: continue
                val key = device.mac.ifBlank { device.host }
                if (key.isNotBlank() && !found.containsKey(key)) found[key] = device
            }
        } finally {
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
        return found.values.toList()
    }

    /** Shown in demo mode so the flow can be tried without a router. */
    fun demoDevice() = MndpDevice(
        identity = "2A-Demo",
        version = "6.49.7",
        board = "hAP lite",
        platform = "MikroTik",
        mac = "4C:5E:0C:11:22:33",
        addresses = listOf("192.168.88.1")
    )

    private fun u16(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 8) or (b[at + 1].toInt() and 0xFF)

    private fun ipv4(b: ByteArray): String =
        "${b[0].toInt() and 0xFF}.${b[1].toInt() and 0xFF}.${b[2].toInt() and 0xFF}.${b[3].toInt() and 0xFF}"

    private fun ipv6(b: ByteArray): String {
        val parts = ArrayList<String>()
        var i = 0
        while (i < 16) {
            parts.add("%02x%02x".format(b[i], b[i + 1]))
            i += 2
        }
        return parts.joinToString(":")
    }
}
