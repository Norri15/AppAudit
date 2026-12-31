package dev.appaudit.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager

/** A single installed app plus its declared & granted permissions. */
data class ScannedApp(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val versionName: String,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val dangerousPermissions: List<PermissionEntry>,
    val normalPermissionCount: Int,
    val targetSdk: Int,
)

data class PermissionEntry(
    val name: String,          // e.g. android.permission.CAMERA
    val granted: Boolean,
    val group: String?,        // e.g. android.permission-group.LOCATION
)

class PermissionScanner(private val context: Context) {

    /** Permission groups we treat as sensitive for scoring and display. */
    val sensitiveGroups = setOf(
        "android.permission-group.LOCATION",
        "android.permission-group.CAMERA",
        "android.permission-group.MICROPHONE",
        "android.permission-group.CONTACTS",
        "android.permission-group.CALL_LOG",
        "android.permission-group.PHONE",
        "android.permission-group.SMS",
        "android.permission-group.CALENDAR",
        "android.permission-group.STORAGE",
        "android.permission-group.ACTIVITY_RECOGNITION",
        "android.permission-group.NEARBY_DEVICES",
    )

    @Suppress("DEPRECATION")
    fun scan(includeSystem: Boolean = false): List<ScannedApp> {
        val pm = context.packageManager
        // Deprecated int-flag overload works on all supported API levels (26+);
        // PackageInfoFlags.of() would require API 33.
        val packages = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        return packages.mapNotNull { info ->
            val appInfo = info.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSystem && !includeSystem) return@mapNotNull null
            toScannedApp(pm, info, appInfo, isSystem)
        }.sortedBy { it.label.lowercase() }
    }

    private fun toScannedApp(
        pm: PackageManager,
        info: PackageInfo,
        appInfo: ApplicationInfo,
        isSystem: Boolean,
    ): ScannedApp {
        val requested = info.requestedPermissions ?: emptyArray()
        val grantFlags = info.requestedPermissionsFlags ?: IntArray(0)
        val dangerous = mutableListOf<PermissionEntry>()
        var normalCount = 0
        requested.forEachIndexed { i, name ->
            val pInfo = runCatching { pm.getPermissionInfo(name, 0) }.getOrNull()
            val isDangerous = pInfo != null &&
                pInfo.protectionLevel and android.content.pm.PermissionInfo.PROTECTION_MASK_BASE ==
                android.content.pm.PermissionInfo.PROTECTION_DANGEROUS
            if (isDangerous) {
                dangerous += PermissionEntry(
                    name = name,
                    granted = i < grantFlags.size &&
                        (grantFlags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0,
                    group = pInfo.group,
                )
            } else {
                normalCount++
            }
        }
        return ScannedApp(
            packageName = info.packageName,
            label = appInfo.loadLabel(pm).toString(),
            isSystem = isSystem,
            versionName = info.versionName ?: "",
            firstInstallTime = info.firstInstallTime,
            lastUpdateTime = info.lastUpdateTime,
            dangerousPermissions = dangerous,
            normalPermissionCount = normalCount,
            targetSdk = appInfo.targetSdkVersion,
        )
    }
}
