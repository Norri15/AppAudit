package dev.appaudit.work

import android.content.Context
import dev.appaudit.data.NetworkStatsSource
import dev.appaudit.data.UsageStatsSource
import dev.appaudit.data.db.AppDatabase
import dev.appaudit.data.db.AuditEvent
import dev.appaudit.data.db.BehaviorSample

/**
 * One sampling pass: reads the last hour from UsageStats + NetworkStats and
 * appends rows to the local timeline database.
 *
 * - foreground time / foreground transitions come from the user-granted Usage Access;
 * - traffic comes from NetworkStatsManager; bytes are only attributed to
 *   "background" when the app was never in the foreground during the window;
 * - when Usage Access is missing we do NOT guess: traffic is stored as
 *   foreground/unknown and no BACKGROUND_TRAFFIC event is emitted;
 * - a gap between two consecutive samples (OEM battery killers) is recorded
 *   as a SAMPLING_GAP event instead of being hidden.
 */
object Sampler {

    const val WINDOW_MILLIS = 60L * 60 * 1000
    const val RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000
    const val BACKGROUND_TRAFFIC_THRESHOLD = 512L * 1024 // 512 KiB
    const val GAP_THRESHOLD = 2 * WINDOW_MILLIS

    const val KIND_BACKGROUND_TRAFFIC = "BACKGROUND_TRAFFIC"
    const val KIND_SAMPLING_GAP = "SAMPLING_GAP"

    data class Result(val samples: Int, val events: Int, val usageAccess: Boolean)

    suspend fun run(
        context: Context,
        db: AppDatabase,
        now: Long = System.currentTimeMillis(),
    ): Result {
        val start = now - WINDOW_MILLIS
        val dao = db.sampleDao()
        val usage = UsageStatsSource(context)
        val network = NetworkStatsSource(context)

        val samples = mutableListOf<BehaviorSample>()
        val events = mutableListOf<AuditEvent>()

        // 1) Detect a sampling gap left by a killed worker.
        val last = dao.latestBucketEnd()
        if (last != null && start - last > GAP_THRESHOLD) {
            val missingMin = (start - last) / 60_000
            events += AuditEvent(
                packageName = "",
                timestamp = last,
                kind = KIND_SAMPLING_GAP,
                detail = "Sampling paused for $missingMin min (battery optimizer?). " +
                    "Data in this window is missing.",
            )
        }

        // 2) Foreground activity (needs Usage Access).
        val usageOk = usage.isAvailable()
        val window = if (usageOk) {
            usage.usageInWindow(start, now)
        } else {
            UsageStatsSource.UsageWindow(emptyMap(), emptyMap())
        }
        val foreground = window.foregroundMillis
        foreground.forEach { (pkg, millis) ->
            samples += BehaviorSample(
                packageName = pkg,
                bucketStart = start,
                bucketEnd = now,
                foregroundMillis = millis,
                foregroundCount = window.foregroundCount[pkg] ?: 0,
                backgroundBytes = 0,
                foregroundBytes = 0,
                source = usage.id,
            )
        }

        // 3) Network traffic per UID (public NetworkStatsManager).
        val trafficByUid = network.trafficByUid(start, now)
        trafficByUid.forEach { (uid, traffic) ->
            for (pkg in network.packagesForUid(uid)) {
                val fgMillis = foreground[pkg] ?: 0L
                val backgroundBytes = if (usageOk && fgMillis == 0L) traffic.total else 0L
                val foregroundBytes = traffic.total - backgroundBytes
                samples += BehaviorSample(
                    packageName = pkg,
                    bucketStart = start,
                    bucketEnd = now,
                    foregroundMillis = 0,
                    foregroundCount = 0,
                    backgroundBytes = backgroundBytes,
                    foregroundBytes = foregroundBytes,
                    source = network.id,
                )
                if (backgroundBytes >= BACKGROUND_TRAFFIC_THRESHOLD) {
                    events += AuditEvent(
                        packageName = pkg,
                        timestamp = now,
                        kind = KIND_BACKGROUND_TRAFFIC,
                        detail = "Used ${backgroundBytes / 1024} KiB in the last hour without being opened.",
                    )
                }
            }
        }

        if (samples.isNotEmpty()) dao.insertSamples(samples)
        if (events.isNotEmpty()) dao.insertEvents(events)
        dao.pruneSamples(now - RETENTION_MILLIS)
        dao.pruneEvents(now - RETENTION_MILLIS)
        return Result(samples.size, events.size, usageOk)
    }
}
