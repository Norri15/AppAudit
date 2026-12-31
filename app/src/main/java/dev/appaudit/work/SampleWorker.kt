package dev.appaudit.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.appaudit.AppAuditApp
import dev.appaudit.data.NetworkStatsSource
import dev.appaudit.data.UsageStatsSource
import dev.appaudit.data.db.AuditEvent
import dev.appaudit.data.db.BehaviorSample

/**
 * Hourly sampling. The timeline is built from OUR observations because the
 * platform does not expose full AppOps history to normal apps. If the OEM
 * kills this worker, the resulting gap is itself surfaced in the UI.
 */
class SampleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    companion object {
        const val UNIQUE_NAME = "appaudit-sample"
        private const val WINDOW_MILLIS = 60L * 60 * 1000
        private const val RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000
        private const val BACKGROUND_TRAFFIC_THRESHOLD = 512L * 1024 // 512 KiB
    }

    override suspend fun doWork(): Result {
        val db = (applicationContext as AppAuditApp).database
        val now = System.currentTimeMillis()
        val start = now - WINDOW_MILLIS

        val usage = UsageStatsSource(applicationContext)
        val network = NetworkStatsSource(applicationContext)

        val foreground = usage.foregroundMillis(start, now)
        val trafficByUid = network.trafficByUid(start, now)

        val samples = mutableListOf<BehaviorSample>()
        val events = mutableListOf<AuditEvent>()

        // Usage samples
        foreground.forEach { (pkg, millis) ->
            samples += BehaviorSample(
                packageName = pkg, bucketStart = start, bucketEnd = now,
                foregroundMillis = millis, backgroundBytes = 0, foregroundBytes = 0,
                source = usage.id,
            )
        }

        // Traffic samples; flag apps moving data while never foreground.
        trafficByUid.forEach { (uid, traffic) ->
            for (pkg in network.packagesForUid(uid)) {
                val fg = foreground[pkg] ?: 0L
                val bgBytes = if (fg == 0L) traffic.total else 0L
                samples += BehaviorSample(
                    packageName = pkg, bucketStart = start, bucketEnd = now,
                    foregroundMillis = 0,
                    backgroundBytes = bgBytes,
                    foregroundBytes = traffic.total - bgBytes,
                    source = network.id,
                )
                if (bgBytes >= BACKGROUND_TRAFFIC_THRESHOLD) {
                    events += AuditEvent(
                        packageName = pkg, timestamp = now,
                        kind = "BACKGROUND_TRAFFIC",
                        detail = "Used ${bgBytes / 1024} KiB in the last hour without being opened.",
                    )
                }
            }
        }

        val dao = db.sampleDao()
        if (samples.isNotEmpty()) dao.insertSamples(samples)
        if (events.isNotEmpty()) dao.insertEvents(events)
        dao.pruneSamples(now - RETENTION_MILLIS)
        dao.pruneEvents(now - RETENTION_MILLIS)
        return Result.success()
    }
}
