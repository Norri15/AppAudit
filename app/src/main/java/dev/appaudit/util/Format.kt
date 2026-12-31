package dev.appaudit.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KiB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MiB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.US, "%.2f GiB", bytes / (1024.0 * 1024 * 1024))
}

fun formatDuration(millis: Long): String {
    if (millis <= 0) return "0s"
    val totalSec = millis / 1000
    val d = totalSec / 86400
    val h = (totalSec % 86400) / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

fun relativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - timestamp
    if (diff < 60_000) return "just now"
    val min = diff / 60_000
    if (min < 60) return "${min}m ago"
    val h = min / 60
    if (h < 24) return "${h}h ${min % 60}m ago"
    val d = h / 24
    if (d < 7) return "${d}d ago"
    return SimpleDateFormat("MMM d", Locale.US).format(Date(timestamp))
}

fun formatDateRange(since: Long, until: Long): String {
    val fmt = SimpleDateFormat("MMM d", Locale.US)
    return "${fmt.format(Date(since))} – ${fmt.format(Date(until))}"
}
