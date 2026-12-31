package dev.appaudit.root

import com.topjohnwu.superuser.Shell
import dev.appaudit.core.AppOpRecord
import dev.appaudit.core.AppOpsParser
import dev.appaudit.core.ProcNetParser
import dev.appaudit.data.DataSource

/**
 * Root-enhanced collector. Read-only by default.
 * Live TCP connections + real AppOps history (`appops get`), mapped to apps via UID.
 * Write operations (appops set) will live in a separate, explicitly confirmed
 * "experimental" module — never here.
 */
class RootSource : DataSource {

    override val id = "root"

    override fun isAvailable(): Boolean = runCatching { Shell.getShell().isRoot }.getOrDefault(false)

    /** Parse /proc/net/tcp and tcp6. Returns empty list on any failure. */
    fun liveConnections(): List<ProcNetParser.Connection> {
        if (!isAvailable()) return emptyList()
        val result = Shell.cmd("cat /proc/net/tcp /proc/net/tcp6").exec()
        if (!result.isSuccess) return emptyList()
        return ProcNetParser.parse(result.out)
    }

    /** Real AppOps history for one package. Package name is validated first. */
    fun appOpsHistory(packageName: String): List<AppOpRecord> {
        if (!isAvailable() || !PACKAGE_NAME.matches(packageName)) return emptyList()
        val result = Shell.cmd("appops get $packageName").exec()
        if (!result.isSuccess) return emptyList()
        return AppOpsParser.parse(result.out)
    }

    companion object {
        val PACKAGE_NAME = Regex("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*$")
    }
}
