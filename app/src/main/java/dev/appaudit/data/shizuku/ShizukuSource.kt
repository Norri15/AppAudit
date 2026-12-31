package dev.appaudit.data.shizuku

import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import dev.appaudit.core.AppOpRecord
import dev.appaudit.core.AppOpsParser
import dev.appaudit.core.ProcNetParser
import dev.appaudit.data.DataSource
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

/**
 * Shizuku-tier (no root) read-only collector.
 *
 * Shizuku runs a shell (uid 2000, adb-level) service started through wireless
 * debugging. Two strictly read-only commands are issued through it:
 *   - `appops get <pkg>`                -> real AppOps history
 *   - `cat /proc/net/tcp /proc/net/tcp6` -> live connections
 *
 * Package names are validated against [PACKAGE_NAME] before being interpolated
 * into a command so untrusted strings can never reach the shell.
 */
class ShizukuSource(private val context: Context) : DataSource {

    override val id = "shizuku"

    override fun isAvailable(): Boolean = runCatching {
        Shizuku.pingBinder() &&
            !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun appOpsHistory(packageName: String): List<AppOpRecord> {
        if (!PACKAGE_NAME.matches(packageName)) return emptyList()
        val out = shell("appops get $packageName 2>&1") ?: return emptyList()
        return AppOpsParser.parse(out)
    }

    fun liveConnections(): List<ProcNetParser.Connection> {
        val out = shell("cat /proc/net/tcp /proc/net/tcp6 2>/dev/null") ?: return emptyList()
        return ProcNetParser.parse(out)
    }

    /** Runs a read-only command as the shell user through Shizuku. Returns stdout lines or null. */
    private fun shell(command: String): List<String>? {
        if (!isAvailable()) return null
        return runCatching {
            val binder = Shizuku.getBinder() ?: return@runCatching null
            val service = IShizukuService.Stub.asInterface(binder) ?: return@runCatching null
            val process = service.newProcess(arrayOf("sh", "-c", command), null, null)
                ?: return@runCatching null
            val lines = ParcelFileDescriptor.AutoCloseInputStream(process.inputStream)
                .bufferedReader().use { it.readLines() }
            runCatching { process.errorStream.close() }
            val exit = process.waitFor()
            if (exit == 0) lines else null
        }.getOrNull()
    }

    companion object {
        /** Defensive whitelist: only package-name-shaped strings may reach a shell command. */
        val PACKAGE_NAME = Regex("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*$")
    }
}
