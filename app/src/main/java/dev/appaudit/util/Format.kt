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
    if (millis <= 0) return "0 秒"
    val totalSec = millis / 1000
    val d = totalSec / 86400
    val h = (totalSec % 86400) / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return when {
        d > 0 -> "${d} 天 ${h} 小时"
        h > 0 -> "${h} 小时 ${m} 分钟"
        m > 0 -> "${m} 分 ${s} 秒"
        else -> "${s} 秒"
    }
}

fun relativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - timestamp
    if (diff < 60_000) return "刚刚"
    val min = diff / 60_000
    if (min < 60) return "${min} 分钟前"
    val h = min / 60
    if (h < 24) return "${h} 小时 ${min % 60} 分钟前"
    val d = h / 24
    if (d < 7) return "${d} 天前"
    return SimpleDateFormat("M月d日", Locale.CHINA).format(Date(timestamp))
}

fun formatDateRange(since: Long, until: Long): String {
    val fmt = SimpleDateFormat("M月d日", Locale.CHINA)
    return "${fmt.format(Date(since))} – ${fmt.format(Date(until))}"
}
