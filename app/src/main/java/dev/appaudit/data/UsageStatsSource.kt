package dev.appaudit.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process

/**
 * Standard-tier DataSource: foreground time and foreground transitions per
 * package inside a window, via the user-granted Usage Access special permission.
 */
class UsageStatsSource(private val context: Context) : DataSource {

    override val id = "usage_stats"

    /** Foreground milliseconds and foreground transitions observed in a window. */
    data class UsageWindow(
        val foregroundMillis: Map<String, Long>,
        val foregroundCount: Map<String, Int>,
    )

    @Suppress("DEPRECATION")
    override fun isAvailable(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Foreground milliseconds and the number of times each package moved to the
     * foreground (activity resumed) between [start] and [end].
     */
    fun usageInWindow(start: Long, end: Long): UsageWindow {
        if (!isAvailable()) return UsageWindow(emptyMap(), emptyMap())
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = usm.queryEvents(start, end)
        val event = UsageEvents.Event()
        val lastForeground = mutableMapOf<String, Long>()
        val totals = mutableMapOf<String, Long>()
        val transitions = mutableMapOf<String, Int>()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    lastForeground[event.packageName] = event.timeStamp
                    transitions[event.packageName] = (transitions[event.packageName] ?: 0) + 1
                }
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
        return UsageWindow(totals, transitions)
    }

    /** Foreground milliseconds per package between [start] and [end]. */
    fun foregroundMillis(start: Long, end: Long): Map<String, Long> =
        usageInWindow(start, end).foregroundMillis
}
