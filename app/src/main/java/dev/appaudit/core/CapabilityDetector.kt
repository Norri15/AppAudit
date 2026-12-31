package dev.appaudit.core

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.topjohnwu.superuser.Shell
import rikka.shizuku.Shizuku

/** Capability tier. Each tier includes everything the previous tier offers. */
enum class Tier { STANDARD, SHIZUKU, ROOT }

/**
 * Single place where capabilities are probed.
 * UI must render "requires Shizuku / root" hints from these flags instead of
 * showing failing actions to standard-mode users.
 */
class CapabilityDetector(private val context: Context) {

    data class Capabilities(
        val hasUsageAccess: Boolean = false,
        val hasRoot: Boolean = false,
        val shizukuInstalled: Boolean = false,
        val shizukuRunning: Boolean = false,
        val hasShizukuPermission: Boolean = false,
    ) {
        val tier: Tier
            get() = when {
                hasRoot -> Tier.ROOT
                shizukuRunning && hasShizukuPermission -> Tier.SHIZUKU
                else -> Tier.STANDARD
            }

        /** Read-only shell collectors (`appops get`, `/proc/net/tcp{,6}`) are usable. */
        val canShellAudit: Boolean get() = tier != Tier.STANDARD

        val tierLabel: String
            get() = when (tier) {
                Tier.ROOT -> "Root enhanced"
                Tier.SHIZUKU -> "Shizuku enhanced"
                Tier.STANDARD -> "Standard mode"
            }
    }

    fun detect(): Capabilities {
        val running = shizukuRunning()
        return Capabilities(
            hasUsageAccess = hasUsageAccess(),
            hasRoot = hasRoot(),
            shizukuInstalled = isShizukuInstalled(),
            shizukuRunning = running,
            hasShizukuPermission = running && hasShizukuPermission(),
        )
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasRoot(): Boolean = runCatching { Shell.getShell().isRoot }.getOrDefault(false)

    @Suppress("DEPRECATION")
    fun isShizukuInstalled(): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    /** Shizuku binder is alive and the service is new enough for the APIs we call. */
    fun shizukuRunning(): Boolean = runCatching {
        Shizuku.pingBinder() && !Shizuku.isPreV11()
    }.getOrDefault(false)

    fun hasShizukuPermission(): Boolean = runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }
}
