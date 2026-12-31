package dev.appaudit

import dev.appaudit.data.db.AuditEvent
import dev.appaudit.data.db.PackageWeeklyTotals
import dev.appaudit.report.WeeklyReportCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyReportCalculatorTest {

    private val mib = 1024L * 1024

    @Test
    fun noiseScoreIsExplainableAndCapped() {
        val small = PackageWeeklyTotals("a", 0, 0, 1 * mib, 0, 1)
        assertEquals(2, WeeklyReportCalculator.noiseScore(small, 0))   // 2 pts per MiB
        assertEquals(12, WeeklyReportCalculator.noiseScore(small, 1))  // + 10 pts per alert

        val huge = PackageWeeklyTotals("b", 0, 0, 500 * mib, 0, 24)
        assertEquals(100, WeeklyReportCalculator.noiseScore(huge, 9))  // 60 + 40, capped
    }

    @Test
    fun ranksByNoiseAndAggregatesTotals() {
        val now = 1_000_000_000L
        val totals = listOf(
            PackageWeeklyTotals("quiet", 600_000, 3, 0, 5 * mib, 4),
            PackageWeeklyTotals("chatty", 60_000, 1, 3 * mib, 1 * mib, 12),
            PackageWeeklyTotals("medium", 0, 0, 1 * mib, 0, 6),
        )
        val events = listOf(
            AuditEvent(packageName = "chatty", timestamp = now - 1000, kind = "BACKGROUND_TRAFFIC", detail = "x"),
            AuditEvent(packageName = "", timestamp = now - 5000, kind = "SAMPLING_GAP", detail = "y"),
        )
        val report = WeeklyReportCalculator.build(now, totals, events, bucketsCollected = 100)

        assertEquals("chatty", report.apps.first().packageName)
        assertEquals(16, report.apps.first().noiseScore) // 3 MiB -> 6 pts + 1 alert -> 10 pts
        assertEquals(4 * mib, report.totalBackgroundBytes)
        assertEquals(2, report.appsWithBackgroundTraffic)
        assertEquals(1, report.backgroundEvents)
        assertEquals(1, report.samplingGaps)
        assertEquals(59, report.coveragePercent) // 100 / 168 = 59.5% -> 59
        assertEquals(2, report.topNoisy.size)    // "quiet" has noise score 0
        assertTrue(report.topNoisy.none { it.packageName == "quiet" })
    }

    @Test
    fun emptyDataProducesZeroReport() {
        val report = WeeklyReportCalculator.build(0L, emptyList(), emptyList(), bucketsCollected = 0)
        assertTrue(report.apps.isEmpty())
        assertTrue(report.topNoisy.isEmpty())
        assertEquals(0, report.coveragePercent)
        assertEquals(0L, report.totalBackgroundBytes)
    }
}
