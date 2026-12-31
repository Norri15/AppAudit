package dev.appaudit.core

/**
 * Parser for /proc/net/tcp and /proc/net/tcp6 (read-only).
 * Shared by the root collector and the Shizuku collector; pure Kotlin so it can
 * be unit-tested without a device.
 */
object ProcNetParser {

    data class Connection(
        val uid: Int,
        val localPort: Int,
        val remoteAddress: String,
        val remotePort: Int,
        val state: String,
    ) {
        val isListening: Boolean get() = state == "LISTEN"

        /** An established/attempted connection to a real remote endpoint. */
        val isExternal: Boolean
            get() = !isListening && remotePort != 0 &&
                remoteAddress != "0.0.0.0" &&
                remoteAddress != "00000000000000000000000000000000"
    }

    fun parse(lines: List<String>): List<Connection> = lines.mapNotNull(::parseLine)

    private fun parseLine(raw: String): Connection? {
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("sl")) return null
        val parts = line.split(Regex("\\s+"))
        // sl local_address rem_address st tx_queue:rx_queue tr:tm->when retrnsmt uid timeout inode ...
        if (parts.size < 9) return null
        val uid = parts[7].toIntOrNull() ?: return null
        val local = parts[1].split(":")
        val remote = parts[2].split(":")
        if (local.size != 2 || remote.size != 2) return null
        return Connection(
            uid = uid,
            localPort = local[1].toIntOrNull(16) ?: return null,
            remoteAddress = decodeAddress(remote[0]),
            remotePort = remote[1].toIntOrNull(16) ?: return null,
            state = stateName(parts[3]),
        )
    }

    fun stateName(hex: String): String = when (hex.uppercase()) {
        "01" -> "ESTABLISHED"
        "02" -> "SYN_SENT"
        "03" -> "SYN_RECV"
        "04" -> "FIN_WAIT1"
        "05" -> "FIN_WAIT2"
        "06" -> "TIME_WAIT"
        "07" -> "CLOSE"
        "08" -> "CLOSE_WAIT"
        "09" -> "LAST_ACK"
        "0A" -> "LISTEN"
        "0B" -> "CLOSING"
        else -> hex
    }

    /** /proc stores IPv4 as little-endian hex; IPv6 as 4 little-endian 32-bit words. */
    fun decodeAddress(hex: String): String {
        if (hex.length == 8) {
            val bytes = hex.chunked(2).map { it.toInt(16) }.reversed()
            return bytes.joinToString(".")
        }
        if (hex.length == 32) {
            val bytes = hex.chunked(8).map { word ->
                word.chunked(2).map { it.toInt(16) }.reversed()
            }.flatten()
            // IPv4-mapped IPv6 address (::ffff:a.b.c.d)
            if (bytes.subList(0, 10).all { it == 0 } && bytes[10] == 0xff && bytes[11] == 0xff) {
                return bytes.subList(12, 16).joinToString(".") { it.toString() }
            }
            return bytes.chunked(2).joinToString(":") { pair ->
                "%02x%02x".format(pair[0], pair[1])
            }
        }
        return hex
    }
}
