package dev.appaudit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.appaudit.AppAuditApp
import dev.appaudit.core.AppOpRecord
import dev.appaudit.core.CapabilityDetector
import dev.appaudit.core.PermissionScanner
import dev.appaudit.core.ProcNetParser
import dev.appaudit.core.RiskBand
import dev.appaudit.core.RiskScorer
import dev.appaudit.core.ScannedApp
import dev.appaudit.core.Tier
import dev.appaudit.data.db.AuditEvent
import dev.appaudit.data.shizuku.ShizukuSource
import dev.appaudit.report.WeeklyReport
import dev.appaudit.report.WeeklyReportCalculator
import dev.appaudit.root.RootSource
import dev.appaudit.work.Sampler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

data class AppRow(
    val app: ScannedApp,
    val score: Int,
    val band: RiskBand,
    val reasons: List<String>,
)

data class UiState(
    val loading: Boolean = true,
    val rows: List<AppRow> = emptyList(),
    val caps: CapabilityDetector.Capabilities = CapabilityDetector.Capabilities(),
    val labels: Map<String, String> = emptyMap(),
    val lastSampleAt: Long? = null,
    val bucketCount: Int = 0,
)

data class TimelineState(
    val events: List<AuditEvent> = emptyList(),
)

data class ReportState(
    val loading: Boolean = true,
    val report: WeeklyReport? = null,
)

data class DetailState(
    val packageName: String = "",
    val loading: Boolean = true,
    val foregroundMillis: Long = 0,
    val foregroundCount: Int = 0,
    val backgroundBytes: Long = 0,
    val foregroundBytes: Long = 0,
    val activeBuckets: Int = 0,
    val events: List<AuditEvent> = emptyList(),
    val appOps: List<AppOpRecord> = emptyList(),
    val connections: List<ProcNetParser.Connection> = emptyList(),
    val shellError: String? = null,
)

class AuditViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AppAuditApp
    private val dao = app.database.sampleDao()
    private val scanner = PermissionScanner(application)
    private val detector = CapabilityDetector(application)
    private val shizuku = ShizukuSource(application)
    private val root = RootSource()

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private val _timeline = MutableStateFlow(TimelineState())
    val timeline: StateFlow<TimelineState> = _timeline

    private val _report = MutableStateFlow(ReportState())
    val report: StateFlow<ReportState> = _report

    private val _detail = MutableStateFlow(DetailState())
    val detail: StateFlow<DetailState> = _detail

    private val _sampling = MutableStateFlow(false)
    val sampling: StateFlow<Boolean> = _sampling

    private val binderReceivedListener = object : Shizuku.OnBinderReceivedListener {
        override fun onBinderReceived() = refreshCaps()
    }
    private val binderDeadListener = object : Shizuku.OnBinderDeadListener {
        override fun onBinderDead() = refreshCaps()
    }
    private val permissionListener = object : Shizuku.OnRequestPermissionResultListener {
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) = refreshCaps()
    }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        }
        refresh()
        observeTimeline()
    }

    override fun onCleared() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        }
        super.onCleared()
    }

    private fun observeTimeline() {
        viewModelScope.launch {
            val since = System.currentTimeMillis() - 30L * 24 * 3600 * 1000
            dao.recentEvents(since, 300).collect { events ->
                _timeline.value = TimelineState(events = events)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
            val caps = withContext(Dispatchers.IO) { detector.detect() }
            val rows = withContext(Dispatchers.IO) {
                scanner.scan().map { app ->
                    val breakdown = RiskScorer.score(app)
                    AppRow(app, breakdown.total, RiskScorer.band(breakdown.total), breakdown.reasons)
                }.sortedWith(
                    compareByDescending<AppRow> { it.score }.thenBy { it.app.label.lowercase() }
                )
            }
            val lastAt = withContext(Dispatchers.IO) { dao.latestBucketEnd() }
            val buckets = withContext(Dispatchers.IO) { dao.bucketCountSince(since) }
            _state.value = UiState(
                loading = false,
                rows = rows,
                caps = caps,
                labels = rows.associate { it.app.packageName to it.app.label },
                lastSampleAt = lastAt,
                bucketCount = buckets,
            )
        }
    }

    /** Cheap capability re-probe: called on resume and on Shizuku binder events. */
    fun refreshCaps() {
        viewModelScope.launch {
            val caps = withContext(Dispatchers.IO) { detector.detect() }
            _state.update { it.copy(caps = caps) }
        }
    }

    fun requestShizukuPermission() {
        runCatching { Shizuku.requestPermission(SHIZUKU_REQUEST_CODE) }
    }

    fun sampleNow() {
        if (_sampling.value) return
        viewModelScope.launch {
            _sampling.value = true
            try {
                withContext(Dispatchers.IO) { Sampler.run(getApplication(), app.database) }
                val lastAt = withContext(Dispatchers.IO) { dao.latestBucketEnd() }
                val buckets = withContext(Dispatchers.IO) {
                    dao.bucketCountSince(System.currentTimeMillis() - 7L * 24 * 3600 * 1000)
                }
                _state.update { it.copy(lastSampleAt = lastAt, bucketCount = buckets) }
                loadReport()
            } finally {
                _sampling.value = false
            }
        }
    }

    fun loadReport() {
        viewModelScope.launch {
            _report.update { it.copy(loading = true) }
            val now = System.currentTimeMillis()
            val since = now - WeeklyReportCalculator.WINDOW_MILLIS
            val r = withContext(Dispatchers.IO) {
                val totals = dao.weeklyTotals(since)
                val events = dao.eventsSince(since)
                val buckets = dao.bucketCountSince(since)
                WeeklyReportCalculator.build(now, totals, events, buckets)
            }
            _report.value = ReportState(loading = false, report = r)
        }
    }

    fun loadDetail(pkg: String) {
        viewModelScope.launch {
            _detail.value = DetailState(packageName = pkg, loading = true)
            val since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
            val caps = _state.value.caps
            val dbData = withContext(Dispatchers.IO) {
                val totals = dao.weeklyTotals(since).firstOrNull { it.packageName == pkg }
                val events = dao.eventsForPackage(pkg, 12)
                Pair(totals, events)
            }
            var appOps: List<AppOpRecord> = emptyList()
            var connections: List<ProcNetParser.Connection> = emptyList()
            var shellError: String? = null
            if (caps.canShellAudit) {
                withContext(Dispatchers.IO) {
                    try {
                        val pm = getApplication<Application>().packageManager
                        @Suppress("DEPRECATION")
                        val uid = pm.getApplicationInfo(pkg, 0).uid
                        if (caps.tier == Tier.ROOT) {
                            appOps = root.appOpsHistory(pkg)
                            connections = root.liveConnections()
                        } else {
                            appOps = shizuku.appOpsHistory(pkg)
                            connections = shizuku.liveConnections()
                        }
                        connections = connections.filter { it.uid == uid && it.isExternal }
                    } catch (e: Exception) {
                        shellError = e.message ?: "collector failed"
                    }
                }
            }
            _detail.value = DetailState(
                packageName = pkg,
                loading = false,
                foregroundMillis = dbData.first?.foregroundMillis ?: 0L,
                foregroundCount = dbData.first?.foregroundCount ?: 0,
                backgroundBytes = dbData.first?.backgroundBytes ?: 0L,
                foregroundBytes = dbData.first?.foregroundBytes ?: 0L,
                activeBuckets = dbData.first?.activeBuckets ?: 0,
                events = dbData.second,
                appOps = appOps,
                connections = connections,
                shellError = shellError,
            )
        }
    }

    fun rowFor(packageName: String): AppRow? =
        _state.value.rows.firstOrNull { it.app.packageName == packageName }

    companion object {
        const val SHIZUKU_REQUEST_CODE = 4201
    }
}
