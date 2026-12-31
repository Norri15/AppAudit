package dev.appaudit.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/**
 * Standard-tier DataSource: foreground time per package inside a window,
 * via the user-granted Usage Access special permission.
 */
class UsageStatsSource(private val context: Context) : DataSource {

    override val id = "usage_stats"

    @Suppress("DEPRECATION")
    override fun isAvailable(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
        val mode = if (android.os.Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    /** Foreground milliseconds per package between [start] and [end]. */
    fun foregroundMillis(start: Long, end: Long): Map<String, Long> {
        if (!isAvailable()) return emptyMap()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = usm.queryEvents(start, end)
        val event = UsageEvents.Event()
        val lastForeground = mutableMapOf<String, Long>()
        val totals = mutableMapOf<String, Long>()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND ->
                    lastForeground[event.packageName] = event.timeStamp
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val began = lastForeground.remove(event.packageName)
                    if (began != null) {
                        totals[event.packageName] =
                            (totals[event.packageName] ?: 0L) + (event.timeStamp - began)
                    }
                }
            }
        }
        // Still-foreground apps: count up to window end.
        lastForeground.forEach { (pkg, began) ->
            totals[pkg] = (totals[pkg] ?: 0L) + (end - began)
        }
        return totals
    }
}
