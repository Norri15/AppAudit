package dev.appaudit.core

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import com.topjohnwu.superuser.Shell

/**
 * Single place where capabilities are probed.
 * UI must render "requires root" hints from these flags instead of
 * showing failing actions to non-root users.
 */
class CapabilityDetector(private val context: Context) {

    data class Capabilities(
        val hasUsageAccess: Boolean,
        val hasRoot: Boolean,
    )

    fun detect(): Capabilities = Capabilities(
        hasUsageAccess = hasUsageAccess(),
        hasRoot = Shell.getShell().isRoot,
    )

    @Suppress("DEPRECATION")
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (android.os.Build.VERSION.SDK_INT >= 29) {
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
}
