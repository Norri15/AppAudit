package dev.appaudit.root

import com.topjohnwu.superuser.Shell
import dev.appaudit.data.DataSource

/**
 * Root-enhanced collector. Read-only by default.
 * v0.5 scope: live TCP connections mapped to UIDs via /proc/net/tcp{,6}.
 * Write operations (appops set) will live in a separate, explicitly confirmed
 * "experimental" module — never here.
 */
class RootSource : DataSource {

    override val id = "root"

    override fun isAvailable(): Boolean = Shell.getShell().isRoot

    data class Connection(
        val uid: Int,
        val localPort: Int,
        val remoteAddress: String,
        val remotePort: Int,
        val state: String,
    )

    /** Parse /proc/net/tcp and tcp6. Returns empty list on any failure. */
    fun liveConnections(): List<Connection> {
        if (!isAvailable()) return emptyList()
        val result = Shell.cmd("cat /proc/net/tcp /proc/net/tcp6").exec()
        if (!result.isSuccess) return emptyList()
        return result.out.mapNotNull(::parseLine)
    }

    private fun parseLine(line: String): Connection? {
        val parts = line.trim().split(Regex("\\s+"))
        // sl local_address rem_address st ... uid ...
        if (parts.size < 9 || parts[0] == "sl") return null
        val uid = parts.getOrNull(7)?.toIntOrNull() ?: return null
        val local = parts[1].split(":")
        val remote = parts[2].split(":")
        if (local.size != 2 || remote.size != 2) return null
        val state = when (parts[3]) {
            "01" -> "ESTABLISHED"; "02" -> "SYN_SENT"; "03" -> "SYN_RECV"
            "04" -> "FIN_WAIT1"; "05" -> "FIN_WAIT2"; "06" -> "TIME_WAIT"
            "07" -> "CLOSE"; "08" -> "CLOSE_WAIT"; "09" -> "LAST_ACK"
            "0A" -> "LISTEN"; "0B" -> "CLOSING"; else -> parts[3]
        }
        return Connection(
            uid = uid,
            localPort = local[1].toIntOrNull(16) ?: return null,
            remoteAddress = decodeAddress(remote[0]),
            remotePort = remote[1].toIntOrNull(16) ?: return null,
            state = state,
        )
    }

    /** /proc stores IPv4 as little-endian hex; IPv6 as 4 LE words. */
    private fun decodeAddress(hex: String): String {
        if (hex.length == 8) {
            val bytes = hex.chunked(2).map { it.toInt(16) }.reversed()
            return bytes.joinToString(".")
        }
        if (hex.length == 32) {
            val words = hex.chunked(8).map { word ->
                word.chunked(2).map { it.toInt(16) }.reversed()
            }.flatten()
            return words.chunked(2).joinToString(":") { pair ->
                "%02x%02x".format(pair[0], pair[1])
            }
        }
        return hex
    }
}
