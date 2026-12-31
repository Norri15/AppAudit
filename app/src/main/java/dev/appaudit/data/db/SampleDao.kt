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

    /** Background bytes per package over a window — feeds the weekly report. */
    @Query(
        "SELECT packageName, SUM(backgroundBytes) AS total " +
        "FROM behavior_sample WHERE bucketEnd >= :since " +
        "GROUP BY packageName ORDER BY total DESC"
    )
    suspend fun backgroundTrafficRanking(since: Long): List<PackageTotal>

    @Query("DELETE FROM behavior_sample WHERE bucketEnd < :before")
    suspend fun pruneSamples(before: Long)

    @Query("DELETE FROM audit_event WHERE timestamp < :before")
    suspend fun pruneEvents(before: Long)
}

data class PackageTotal(
    val packageName: String,
    val total: Long,
)
