package dev.appaudit

import dev.appaudit.core.PermissionEntry
import dev.appaudit.core.RiskBand
import dev.appaudit.core.RiskScorer
import dev.appaudit.core.ScannedApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskScorerTest {

    private fun app(
        perms: List<PermissionEntry> = emptyList(),
        targetSdk: Int = 34,
    ) = ScannedApp(
        packageName = "test.app", label = "Test", isSystem = false,
        versionName = "1.0", firstInstallTime = 0, lastUpdateTime = 0,
        dangerousPermissions = perms, normalPermissionCount = 0, targetSdk = targetSdk,
    )

    private fun granted(group: String) =
        PermissionEntry("android.permission.X_${group.hashCode()}", true, group)

    @Test
    fun cleanAppScoresZero() {
        val b = RiskScorer.score(app())
        assertEquals(0, b.total)
        assertEquals(RiskBand.LOW, RiskScorer.band(b.total))
    }

    @Test
    fun deniedPermissionsDoNotScore() {
        val denied = PermissionEntry("android.permission.CAMERA", false,
            "android.permission-group.CAMERA")
        assertEquals(0, RiskScorer.score(app(listOf(denied))).total)
    }

    @Test
    fun smsWeighsMoreThanStorage() {
        val sms = RiskScorer.score(app(listOf(granted("android.permission-group.SMS"))))
        val storage = RiskScorer.score(app(listOf(granted("android.permission-group.STORAGE"))))
        assertTrue(sms.total > storage.total)
    }

    @Test
    fun breadthAddsPoints() {
        val groups = listOf("SMS", "CAMERA", "LOCATION", "CONTACTS", "MICROPHONE")
            .map { granted("android.permission-group.$it") }
        val b = RiskScorer.score(app(groups))
        // 8 (SMS) + 6 + 6 + 6 + 6 = 32 permission points, breadth (5 - 2) * 5 = 15.
        assertEquals(32, b.permissionPoints)
        assertEquals(15, b.breadthPoints)
        assertEquals(47, b.total)
        assertEquals(RiskBand.MEDIUM, RiskScorer.band(b.total))
    }

    @Test
    fun legacySdkPushesBreadthIntoHighBand() {
        val groups = listOf("SMS", "CAMERA", "LOCATION", "CONTACTS", "MICROPHONE")
            .map { granted("android.permission-group.$it") }
        val b = RiskScorer.score(app(groups, targetSdk = 22))
        // 32 + 15 + 15 = 62 -> HIGH
        assertEquals(62, b.total)
        assertEquals(RiskBand.HIGH, RiskScorer.band(b.total))
    }

    @Test
    fun legacySdkAddsPoints() {
        assertEquals(15, RiskScorer.score(app(targetSdk = 22)).legacySdkPoints)
        assertEquals(0, RiskScorer.score(app(targetSdk = 34)).legacySdkPoints)
    }

    @Test
    fun scoreIsCappedAt100() {
        val many = (1..30).map { granted("android.permission-group.SMS") }
        assertTrue(RiskScorer.score(app(many, targetSdk = 22)).total <= 100)
    }
}
