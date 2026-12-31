package dev.appaudit.core

/**
 * One entry from `appops get <package>` (AOSP AppOpsCommand output).
 *
 * Typical line:
 *   CAMERA: allow; time=+1h2m ago; duration=+3s
 *   android:read_clipboard: allow; time=+2d ago; rejectTime=+5h30m ago
 *   RECORD_AUDIO: ignore
 */
data class AppOpRecord(
    val op: String,
    val mode: String,
    val lastTimeAgoMillis: Long?,
    val rejectTimeAgoMillis: Long?,
    val durationMillis: Long?,
) {
    val displayName: String
        get() = op.removePrefix("android:").removePrefix("android.permission.").uppercase()

    val isAllowed: Boolean
        get() = mode == AppOpsParser.MODE_ALLOWED || mode == AppOpsParser.MODE_FOREGROUND
}

/**
 * Parser for `appops get <package>` output. Pure Kotlin so it can be unit-tested
 * without a device. Header lines ("Package ...:", "Uid 10123:", "Uid mode:") and
 * "No operations." are ignored.
 */
object AppOpsParser {
    const val MODE_ALLOWED = "allow"
    const val MODE_FOREGROUND = "foreground"

    private val knownModes =
        setOf("allow", "ignore", "deny", "default", "foreground", "ask", "unknown")

    fun parse(lines: List<String>): List<AppOpRecord> = lines.mapNotNull(::parseLine)

    internal fun parseLine(raw: String): AppOpRecord? {
        val line = raw.trim()
        if (line.isEmpty()) return null
        if (line == "No operations.") return null
        if (line.startsWith("Package ") || line.startsWith("Uid ")) return null
        val sep = line.lastIndexOf(": ")
        if (sep <= 0) return null
        val op = line.substring(0, sep).trim()
        if (op.isEmpty() || op.contains(' ')) return null
        val rest = line.substring(sep + 2).trim()
        if (rest.isEmpty()) return null
        val parts = rest.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val mode = parts[0].lowercase()
        if (mode !in knownModes && mode.toIntOrNull() == null) return null
        var time: Long? = null
        var rejectTime: Long? = null
        var duration: Long? = null
        for (part in parts.drop(1)) {
            val eq = part.indexOf('=')
            if (eq <= 0) continue
            val key = part.substring(0, eq).trim()
            val value = part.substring(eq + 1).trim()
            when (key) {
                "time" -> time = parseAgo(value)
                "rejectTime" -> rejectTime = parseAgo(value)
                "duration" -> duration = parseDuration(value)
            }
        }
        return AppOpRecord(op, mode, time, rejectTime, duration)
    }

    /** "+2h ago" / "1d2h ago" -> millis. */
    fun parseAgo(value: String): Long? {
        val v = value.trim().removePrefix("+").removeSuffix(" ago").trim()
        return parseDuration(v)
    }

    /** Parses AOSP TimeUtils.formatDuration output such as "1d2h3m4s5ms", "45s", "500ms". */
    fun parseDuration(value: String): Long? {
        val v = value.trim().removePrefix("+").trim()
        if (v.isEmpty()) return null
        var total = 0L
        var i = 0
        while (i < v.length) {
            val start = i
            while (i < v.length && v[i].isDigit()) i++
            if (i == start) return null
            val n = v.substring(start, i).toLongOrNull() ?: return null
            if (i + 1 < v.length && v[i] == 'm' && v[i + 1] == 's') {
                total += n
                i += 2
            } else if (i < v.length) {
                total += when (v[i]) {
                    'd' -> n * 86_400_000L
                    'h' -> n * 3_600_000L
                    'm' -> n * 60_000L
                    's' -> n * 1_000L
                    else -> return null
                }
                i++
            } else {
                return null
            }
        }
        return total
    }
}
