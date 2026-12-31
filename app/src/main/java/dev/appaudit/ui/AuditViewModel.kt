package dev.appaudit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.appaudit.core.CapabilityDetector
import dev.appaudit.core.PermissionScanner
import dev.appaudit.core.RiskBand
import dev.appaudit.core.RiskScorer
import dev.appaudit.core.ScannedApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppRow(
    val app: ScannedApp,
    val score: Int,
    val band: RiskBand,
    val reasons: List<String>,
)

data class UiState(
    val loading: Boolean = true,
    val rows: List<AppRow> = emptyList(),
    val hasUsageAccess: Boolean = false,
    val hasRoot: Boolean = false,
)

class AuditViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = PermissionScanner(application)
    private val detector = CapabilityDetector(application)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            val caps = withContext(Dispatchers.IO) { detector.detect() }
            val rows = withContext(Dispatchers.IO) {
                scanner.scan().map { app ->
                    val breakdown = RiskScorer.score(app)
                    AppRow(app, breakdown.total, RiskScorer.band(breakdown.total), breakdown.reasons)
                }.sortedByDescending { it.score }
            }
            _state.value = UiState(
                loading = false,
                rows = rows,
                hasUsageAccess = caps.hasUsageAccess,
                hasRoot = caps.hasRoot,
            )
        }
    }

    fun rowFor(packageName: String): AppRow? =
        _state.value.rows.firstOrNull { it.app.packageName == packageName }
}
