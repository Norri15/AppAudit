package dev.appaudit.data

/**
 * Uniform contract for every collector. CapabilityDetector decides which
 * implementations are active; UI never calls a collector directly.
 */
interface DataSource {
    val id: String
    fun isAvailable(): Boolean
}
