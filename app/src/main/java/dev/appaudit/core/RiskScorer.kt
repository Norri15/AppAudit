package dev.appaudit.core

/**
 * Explainable 0..100 risk score. Every component is documented and open source:
 * the score is a heuristic summary, NOT a malware verdict.
 *
 * v0.1 inputs (static permission data only):
 *  - granted dangerous permissions, weighted by sensitivity of the group
 *  - breadth of distinct sensitive groups touched
 *  - outdated targetSdk (apps targeting old SDKs bypass modern runtime limits)
 *
 * v0.3 will add behavior inputs (background activity, network usage) from the
 * sampling database. Keeping the formula versioned makes scores comparable.
 */
object RiskScorer {

    const val FORMULA_VERSION = 1

    data class Breakdown(
        val total: Int,
        val permissionPoints: Int,
        val breadthPoints: Int,
        val legacySdkPoints: Int,
        val reasons: List<String>,
    )

    private val groupWeights = mapOf(
        "android.permission-group.SMS" to 8,
        "android.permission-group.CALL_LOG" to 7,
        "android.permission-group.CONTACTS" to 6,
        "android.permission-group.MICROPHONE" to 6,
        "android.permission-group.CAMERA" to 6,
        "android.permission-group.LOCATION" to 6,
        "android.permission-group.PHONE" to 5,
        "android.permission-group.CALENDAR" to 3,
        "android.permission-group.STORAGE" to 3,
        "android.permission-group.ACTIVITY_RECOGNITION" to 3,
        "android.permission-group.NEARBY_DEVICES" to 3,
    )
    private const val DEFAULT_WEIGHT = 2
    private const val PERMISSION_CAP = 60
    private const val BREADTH_CAP = 25
    private const val LEGACY_SDK_CAP = 15
    private const val LEGACY_TARGET_SDK = 28 // Android 9

    fun score(app: ScannedApp): Breakdown {
        val reasons = mutableListOf<String>()

        val granted = app.dangerousPermissions.filter { it.granted }
        val permissionPoints = granted.sumOf {
            groupWeights[it.group] ?: DEFAULT_WEIGHT
        }.coerceAtMost(PERMISSION_CAP)
        if (granted.isNotEmpty()) {
            reasons += "${granted.size} dangerous permissions granted (+$permissionPoints)"
        }

        val groups = granted.mapNotNull { it.group }.toSet()
        val breadthPoints = ((groups.size - 2).coerceAtLeast(0) * 5)
            .coerceAtMost(BREADTH_CAP)
        if (breadthPoints > 0) {
            reasons += "touches ${groups.size} distinct sensitive areas (+$breadthPoints)"
        }

        val legacySdkPoints =
            if (app.targetSdk < LEGACY_TARGET_SDK) LEGACY_SDK_CAP else 0
        if (legacySdkPoints > 0) {
            reasons += "targets legacy SDK ${app.targetSdk}, bypasses modern runtime limits (+$legacySdkPoints)"
        }

        val total = (permissionPoints + breadthPoints + legacySdkPoints).coerceIn(0, 100)
        return Breakdown(total, permissionPoints, breadthPoints, legacySdkPoints, reasons)
    }

    fun band(score: Int): RiskBand = when {
        score >= 60 -> RiskBand.HIGH
        score >= 30 -> RiskBand.MEDIUM
        else -> RiskBand.LOW
    }
}

enum class RiskBand { LOW, MEDIUM, HIGH }
