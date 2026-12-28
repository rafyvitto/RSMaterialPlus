package com.rafyvitto.rsmaterialplus.remote.network

import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom

/**
 * Default RustDesk server constants matching `github.com/rustdesk/hbb_common/src/config.rs`,
 * plus Direct LAN (port 21118) helpers for sub-20ms same-network connections.
 */
object RustDeskConfig {
    const val DEFAULT_ID_SERVER = "rs-ny.rustdesk.com"
    const val DEFAULT_RELAY_SERVER = "rs-ny.rustdesk.com"
    const val DEFAULT_PUBLIC_KEY = "OeVuKk5nlHiXp+APNn0Y3pC1Iwpwn44JGqrQCsWqmBw="
    const val DEFAULT_RENDEZVOUS_PORT = 21116
    const val DEFAULT_RELAY_PORT = 21117
    const val DEFAULT_DIRECT_LAN_PORT = 21118
    const val PROTOCOL_VERSION = "1.4.0"

    private val random = SecureRandom()
    private val PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"
    private val IPV4_REGEX = Regex("""^\d{1,3}(\.\d{1,3}){3}(:\d{1,5})?$""")

    data class ServerConfig(
        val useCustomServer: Boolean = false,
        val customIdServer: String = "",
        val customRelayServer: String = "",
        val customPublicKey: String = "",
    ) {
        val effectiveIdServer: String
            get() = if (useCustomServer && customIdServer.isNotBlank()) customIdServer.trim() else DEFAULT_ID_SERVER

        val effectiveRelayServer: String
            get() = when {
                useCustomServer && customRelayServer.isNotBlank() -> customRelayServer.trim()
                useCustomServer && customIdServer.isNotBlank() -> customIdServer.trim().substringBefore(':')
                else -> DEFAULT_RELAY_SERVER
            }

        val effectivePublicKey: String
            get() = if (useCustomServer) customPublicKey.trim() else DEFAULT_PUBLIC_KEY
    }

    /** True when the user entered an IPv4 address (e.g. `192.168.1.42` or `192.168.1.42:21118`) or `host:port`. */
    fun isDirectAddress(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return IPV4_REGEX.matches(trimmed) || (trimmed.contains(':') && trimmed.substringAfterLast(':').toIntOrNull() != null)
    }

    fun parseHostPort(address: String, defaultPort: Int): Pair<String, Int> {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return DEFAULT_ID_SERVER to defaultPort
        val colonIdx = trimmed.lastIndexOf(':')
        return if (colonIdx > 0 && !trimmed.endsWith(']')) {
            val host = trimmed.substring(0, colonIdx).trim('[', ']')
            val port = trimmed.substring(colonIdx + 1).toIntOrNull() ?: defaultPort
            host to port
        } else {
            trimmed.trim('[', ']') to defaultPort
        }
    }

    /** Returns the device's active non-loopback IPv4 address (Wi-Fi/LAN) if available. */
    fun localLanIpv4(): String? = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        val candidates = mutableListOf<Pair<String, String>>()
        while (interfaces.hasMoreElements()) {
            val nif = interfaces.nextElement()
            if (!nif.isUp || nif.isLoopback) continue
            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    addr.hostAddress?.let { ip -> candidates.add(nif.name to ip) }
                }
            }
        }
        candidates.firstOrNull { it.first.startsWith("wlan", ignoreCase = true) }?.second
            ?: candidates.firstOrNull { it.second.startsWith("192.168.") || it.second.startsWith("10.") }?.second
            ?: candidates.firstOrNull()?.second
    }.getOrNull()

    fun generateDeviceId(): String {
        val value = 100_000_000L + (random.nextLong().and(Long.MAX_VALUE) % 900_000_000L)
        return value.toString()
    }

    fun generateOneTimePassword(length: Int = 6): String = buildString(length) {
        repeat(length) {
            append(PASSWORD_CHARS[random.nextInt(PASSWORD_CHARS.length)])
        }
    }

    fun sanitizeId(raw: String): String =
        if (isDirectAddress(raw)) raw.trim()
        else raw.filter { it.isDigit() || it.isLetter() || it == '-' || it == '_' }

    fun formatIdForDisplay(id: String): String {
        if (isDirectAddress(id)) return id
        val digits = id.filter { it.isDigit() }
        if (digits.length != 9 || digits.length != id.length) return id
        return "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6, 9)}"
    }
}
