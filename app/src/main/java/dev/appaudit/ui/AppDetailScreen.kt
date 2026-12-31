package dev.appaudit.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.appaudit.core.AppOpRecord
import dev.appaudit.core.CapabilityDetector
import dev.appaudit.util.formatBytes
import dev.appaudit.util.formatDuration
import dev.appaudit.util.relativeTime

@Composable
fun AppDetailScreen(
    row: AppRow?,
    detail: DetailState,
    caps: CapabilityDetector.Capabilities,
    onBack: () -> Unit,
    onSetupShizuku: () -> Unit,
) {
    val context = LocalContext.current
    if (row == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("App not found")
            TextButton(onClick = onBack) { Text("Back") }
        }
        return
    }
    val app = row.app
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Back") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
                Text(app.packageName, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("v${app.versionName} · targetSdk ${app.targetSdk}",
                    style = MaterialTheme.typography.bodySmall)
            }
            ScoreBadge(row.score, row.band)
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Why this score", fontWeight = FontWeight.SemiBold)
                if (row.reasons.isEmpty()) {
                    Text("No dangerous permissions granted. Looking clean.",
                        style = MaterialTheme.typography.bodySmall)
                }
                row.reasons.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Heuristic summary, not a malware verdict. Formula is open source.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---- Behavior (last 7 days) ----
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Behavior · last 7 days", fontWeight = FontWeight.SemiBold)
                if (detail.loading) {
                    Text("Loading…", style = MaterialTheme.typography.bodySmall)
                } else {
                    DetailLine(
                        "Foreground time",
                        "${formatDuration(detail.foregroundMillis)} · ${detail.foregroundCount} foreground entries",
                    )
                    DetailLine("Background traffic", formatBytes(detail.backgroundBytes))
                    DetailLine("Foreground traffic", formatBytes(detail.foregroundBytes))
                    if (detail.foregroundMillis == 0L && detail.backgroundBytes == 0L &&
                        detail.foregroundBytes == 0L
                    ) {
                        Text(
                            "No samples for this app in the last 7 days. Sampling runs hourly (needs Usage Access).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (detail.events.isNotEmpty()) {
            Text("Recent events", fontWeight = FontWeight.SemiBold)
            detail.events.take(6).forEach { e ->
                Column {
                    Text("• ${e.detail}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        relativeTime(e.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text("Dangerous permissions (${app.dangerousPermissions.size})",
            fontWeight = FontWeight.SemiBold)
        app.dangerousPermissions.forEach { entry ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.name.removePrefix("android.permission."),
                        style = MaterialTheme.typography.bodyMedium)
                    Text(entry.group?.removePrefix("android.permission-group.") ?: "other",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (entry.granted) "GRANTED" else "denied",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (entry.granted) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                )
            }
            HorizontalDivider()
        }

        TextButton(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", app.packageName, null)
                }
            )
        }) { Text("Manage permissions in system Settings") }

        // ---- Enhanced collectors (Shizuku / root) ----
        if (caps.canShellAudit) {
            Text("Enhanced · read-only shell collectors", fontWeight = FontWeight.SemiBold)
            if (detail.shellError != null) {
                Text(
                    "Collector error: ${detail.shellError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Text("Live connections (${detail.connections.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            if (detail.connections.isEmpty()) {
                Text("No active external connections right now.",
                    style = MaterialTheme.typography.bodySmall)
            } else {
                detail.connections.take(12).forEach { c ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${c.remoteAddress}:${c.remotePort}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f))
                        Text(c.state,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Text("AppOps history · real (${detail.appOps.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            if (detail.appOps.isEmpty()) {
                Text("The shell returned no AppOps records for this package.",
                    style = MaterialTheme.typography.bodySmall)
            } else {
                detail.appOps
                    .sortedBy { it.lastTimeAgoMillis ?: Long.MAX_VALUE }
                    .take(24)
                    .forEach { op -> AppOpRow(op) }
            }
        } else {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Enhanced collectors (Shizuku or root)", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Real AppOps history and live TCP connections are read through a read-only " +
                            "shell. Shizuku provides this without root via wireless debugging.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onSetupShizuku) { Text("Set up Shizuku →") }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AppOpRow(op: AppOpRecord) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(op.displayName, style = MaterialTheme.typography.bodySmall)
            val extras = buildList {
                op.lastTimeAgoMillis?.let { add("last ${formatAgo(it)} ago") }
                op.durationMillis?.let { add("for ${formatDuration(it)}") }
            }
            if (extras.isNotEmpty()) {
                Text(
                    extras.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            op.mode.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (op.isAllowed) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatAgo(millis: Long): String = when {
    millis >= 86_400_000L -> "${millis / 86_400_000L}d"
    millis >= 3_600_000L -> "${millis / 3_600_000L}h"
    millis >= 60_000L -> "${millis / 60_000L}m"
    else -> "${millis / 1000}s"
}
