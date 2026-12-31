package dev.appaudit.data

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Process
import android.os.RemoteException

/**
 * Per-UID traffic via NetworkStatsManager (public API, no extra permission).
 * UID -> package mapping is done with PackageManager.
 */
class NetworkStatsSource(private val context: Context) : DataSource {

    override val id = "network_stats"

    override fun isAvailable(): Boolean = true

    data class Traffic(val rxBytes: Long, val txBytes: Long) {
        val total: Long get() = rxBytes + txBytes
    }

    /** Traffic per UID across WiFi + cellular in [start, end]. */
    fun trafficByUid(start: Long, end: Long): Map<Int, Traffic> {
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val result = mutableMapOf<Int, Traffic>()
        for (type in listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
            try {
                val stats = nsm.querySummary(type, null, start, end)
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val uid = bucket.uid
                    if (uid == Process.SYSTEM_UID || uid < Process.FIRST_APPLICATION_UID) continue
                    val prev = result[uid] ?: Traffic(0, 0)
                    result[uid] = Traffic(
                        prev.rxBytes + bucket.rxBytes,
                        prev.txBytes + bucket.txBytes
                    )
                }
                stats.close()
            } catch (_: RemoteException) {
                // Some OEM builds restrict summary queries; degrade gracefully.
            } catch (_: SecurityException) {
            }
        }
        return result
    }

    fun packagesForUid(uid: Int): Array<String> =
        context.packageManager.getPackagesForUid(uid) ?: emptyArray()
}
