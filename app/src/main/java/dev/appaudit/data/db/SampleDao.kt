package dev.appaudit.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SampleDao {
    @Insert
    suspend fun insertSamples(samples: List<BehaviorSample>)

    @Insert
    suspend fun insertEvents(events: List<AuditEvent>)

    @Query("SELECT * FROM behavior_sample WHERE packageName = :pkg AND bucketEnd >= :since ORDER BY bucketEnd DESC")
    fun samplesFor(pkg: String, since: Long): Flow<List<BehaviorSample>>

    @Query("SELECT * FROM audit_event WHERE timestamp >= :since ORDER BY timestamp DESC LIMIT :limit")
    fun recentEvents(since: Long, limit: Int = 200): Flow<List<AuditEvent>>

    @Query("SELECT * FROM audit_event WHERE packageName = :pkg ORDER BY timestamp DESC LIMIT :limit")
    fun eventsFor(pkg: String, limit: Int = 30): Flow<List<AuditEvent>>

    /** Background bytes per package over a window — feeds the weekly report. */
    @Query(
        "SELECT packageName, SUM(backgroundBytes) AS total " +
        "FROM behavior_sample WHERE bucketEnd >= :since " +
        "GROUP BY packageName ORDER BY total DESC"
    )
    suspend fun backgroundTrafficRanking(since: Long): List<PackageTotal>

    // --- v0.3 ---

    @Query("SELECT MAX(bucketEnd) FROM behavior_sample")
    suspend fun latestBucketEnd(): Long?

    /** Per-package totals over a window, used for the detail page and weekly report. */
    @Query(
        "SELECT packageName, SUM(foregroundMillis) AS foregroundMillis, " +
        "SUM(foregroundCount) AS foregroundCount, " +
        "SUM(backgroundBytes) AS backgroundBytes, SUM(foregroundBytes) AS foregroundBytes, " +
        "COUNT(DISTINCT bucketEnd) AS activeBuckets " +
        "FROM behavior_sample WHERE bucketEnd >= :since GROUP BY packageName"
    )
    suspend fun weeklyTotals(since: Long): List<PackageWeeklyTotals>

    @Query("SELECT COUNT(DISTINCT bucketEnd) FROM behavior_sample WHERE bucketEnd >= :since")
    suspend fun bucketCountSince(since: Long): Int

    @Query("SELECT * FROM audit_event WHERE timestamp >= :since ORDER BY timestamp DESC")
    suspend fun eventsSince(since: Long): List<AuditEvent>

    @Query("SELECT * FROM audit_event WHERE packageName = :pkg ORDER BY timestamp DESC LIMIT :limit")
    suspend fun eventsForPackage(pkg: String, limit: Int = 30): List<AuditEvent>

    @Query("DELETE FROM behavior_sample WHERE bucketEnd < :before")
    suspend fun pruneSamples(before: Long)

    @Query("DELETE FROM audit_event WHERE timestamp < :before")
    suspend fun pruneEvents(before: Long)
}

data class PackageTotal(
    val packageName: String,
    val total: Long,
)

data class PackageWeeklyTotals(
    val packageName: String,
    val foregroundMillis: Long,
    val foregroundCount: Int,
    val backgroundBytes: Long,
    val foregroundBytes: Long,
    val activeBuckets: Int,
)
