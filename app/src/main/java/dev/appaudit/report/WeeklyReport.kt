package dev.appaudit.report

import dev.appaudit.data.db.AuditEvent
import dev.appaudit.data.db.PackageWeeklyTotals
import dev.appaudit.work.Sampler

/** One app's aggregated behavior during the weekly report window. */
data class AppWeeklyStat(
    val packageName: String,
    val foregroundMillis: Long,
    val foregroundCount: Int,
    val backgroundBytes: Long,
    val foregroundBytes: Long,
    val activeBuckets: Int,
    val backgroundEvents: Int,
    val noiseScore: Int,
) {
    val totalBytes: Long get() = backgroundBytes + foregroundBytes
}

data class WeeklyReport(
    val since: Long,
    val until: Long,
    val apps: List<AppWeeklyStat>, // sorted by noiseScore desc, then backgroundBytes desc
    val totalBackgroundBytes: Long,
    val appsWithBackgroundTraffic: Int,
    val backgroundEvents: Int,
    val samplingGaps: Int,
    val bucketsCollected: Int,
    val expectedBuckets: Int,
) {
    val coveragePercent: Int
        get() = if (expectedBuckets <= 0) 0
        else ((bucketsCollected * 100.0) / expectedBuckets).toInt().coerceIn(0, 100)

    /** Apps that actually did something noisy, noisiest first. */
    val topNoisy: List<AppWeeklyStat> get() = apps.filter { it.noiseScore > 0 }.take(5)
}

/**
 * Builds the weekly "who was noisiest" report from local samples only.
 * Pure Kotlin, unit-tested.
 */
object WeeklyReportCalculator {

    const val WINDOW_MILLIS = 7L * 24 * 60 * 60 * 1000
    const val EXPECTED_BUCKETS = 7 * 24 // hourly sampling

    /**
     * Explainable 0..100 noise score (formula v1):
     *   background traffic: 2 points per MiB, capped at 60
     *   background alerts: 10 points each, capped at 40
     */
    fun noiseScore(stat: PackageWeeklyTotals, backgroundEvents: Int): Int {
        val trafficPoints = (stat.backgroundBytes / (512 * 1024)).toInt().coerceAtMost(60)
        val eventPoints = (backgroundEvents * 10).coerceAtMost(40)
        return trafficPoints + eventPoints
    }

    fun build(
        now: Long,
        totals: List<PackageWeeklyTotals>,
        events: List<AuditEvent>,
        bucketsCollected: Int,
    ): WeeklyReport {
        val since = now - WINDOW_MILLIS
        val bgEventsByPackage = events
            .filter { it.kind == Sampler.KIND_BACKGROUND_TRAFFIC }
            .groupingBy { it.packageName }
            .eachCount()

        val apps = totals.map { t ->
            val bgEvents = bgEventsByPackage[t.packageName] ?: 0
            AppWeeklyStat(
                packageName = t.packageName,
                foregroundMillis = t.foregroundMillis,
                foregroundCount = t.foregroundCount,
                backgroundBytes = t.backgroundBytes,
                foregroundBytes = t.foregroundBytes,
                activeBuckets = t.activeBuckets,
                backgroundEvents = bgEvents,
                noiseScore = noiseScore(t, bgEvents),
            )
        }.sortedWith(
            compareByDescending<AppWeeklyStat> { it.noiseScore }
                .thenByDescending { it.backgroundBytes }
                .thenByDescending { it.foregroundMillis }
        )

        return WeeklyReport(
            since = since,
            until = now,
            apps = apps,
            totalBackgroundBytes = apps.sumOf { it.backgroundBytes },
            appsWithBackgroundTraffic = apps.count { it.backgroundBytes > 0 },
            backgroundEvents = events.count { it.kind == Sampler.KIND_BACKGROUND_TRAFFIC },
            samplingGaps = events.count { it.kind == Sampler.KIND_SAMPLING_GAP },
            bucketsCollected = bucketsCollected,
            expectedBuckets = EXPECTED_BUCKETS,
        )
    }
}
