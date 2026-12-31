package dev.appaudit.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One observation of an app's activity in a time bucket, collected by
 * SampleWorker. Timeline & weekly report are computed from these rows only.
 */
@Entity(
    tableName = "behavior_sample",
    indices = [Index("packageName"), Index("bucketEnd")],
)
data class BehaviorSample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val bucketStart: Long,
    val bucketEnd: Long,
    val foregroundMillis: Long,
    val foregroundCount: Int = 0, // foreground transitions (activity resumed) in the bucket
    val backgroundBytes: Long,
    val foregroundBytes: Long,
    val source: String, // "usage_stats" | "network_stats" | "root"
)

/** A noteworthy event for the timeline (e.g. "background activity while idle"). */
@Entity(
    tableName = "audit_event",
    indices = [Index("packageName"), Index("timestamp")],
)
data class AuditEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String, // "" for system-level events such as SAMPLING_GAP
    val timestamp: Long,
    val kind: String,   // "BACKGROUND_TRAFFIC" | "SAMPLING_GAP"
    val detail: String, // human-readable explanation
)
