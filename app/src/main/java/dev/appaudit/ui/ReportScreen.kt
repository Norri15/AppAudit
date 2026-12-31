package dev.appaudit.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.appaudit.report.AppWeeklyStat
import dev.appaudit.report.ReportCardRenderer
import dev.appaudit.util.formatBytes
import dev.appaudit.util.formatDateRange
import dev.appaudit.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReportScreen(
    state: UiState,
    report: ReportState,
    onLoad: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var sharing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onLoad() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Weekly report",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        val r = report.report
        if (r == null) {
            Text("Loading…", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        Text(
            "${formatDateRange(r.since, r.until)} · last 7 days · local data only",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Summary", fontWeight = FontWeight.SemiBold)
                StatLine("Background data", formatBytes(r.totalBackgroundBytes))
                StatLine("Apps using data while never opened", "${r.appsWithBackgroundTraffic}")
                StatLine("Background-data alerts", "${r.backgroundEvents}")
                StatLine(
                    "Sampling coverage",
                    "${r.bucketsCollected} / ${r.expectedBuckets} hourly buckets (${r.coveragePercent}%)",
                )
                if (r.samplingGaps > 0) {
                    StatLine("Sampling gaps", "${r.samplingGaps} · battery optimizer killed the worker?")
                }
                if (!state.caps.hasUsageAccess) {
                    Text(
                        "Usage Access is off — background traffic cannot be told apart from foreground traffic.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Text("Who was noisiest", fontWeight = FontWeight.SemiBold)
        if (r.topNoisy.isEmpty()) {
            Text(
                "Not enough samples yet. Sampling runs hourly; you can also tap “Run sample now” on the Timeline tab to capture the last hour.",
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            r.topNoisy.forEachIndexed { index, stat ->
                NoisyRow(index + 1, state.labels[stat.packageName] ?: stat.packageName, stat)
            }
            Text(
                "Noise score = background traffic (2 pts per MiB, max 60) + background alerts (10 pts each, max 40). Open formula.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            onClick = {
                if (sharing) return@Button
                sharing = true
                scope.launch {
                    try {
                        val bmp = withContext(Dispatchers.Default) {
                            ReportCardRenderer.render(context, r, state.labels)
                        }
                        card = bmp
                        ReportCardRenderer.share(context, bmp)
                    } catch (_: Exception) {
                    } finally {
                        sharing = false
                    }
                }
            },
            enabled = !sharing,
        ) { Text(if (sharing) "Rendering…" else "Generate & share card") }

        card?.let { bmp ->
            Text("Card preview", fontWeight = FontWeight.SemiBold)
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Weekly report share card",
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NoisyRow(rank: Int, label: String, stat: AppWeeklyStat) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$rank",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (rank == 1) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = FontWeight.SemiBold)
                Text(
                    buildString {
                        append(formatBytes(stat.backgroundBytes)).append(" background")
                        if (stat.backgroundEvents > 0) append(" · ${stat.backgroundEvents} alerts")
                        if (stat.foregroundMillis > 0) append(" · ${formatDuration(stat.foregroundMillis)} foreground")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${stat.noiseScore}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "noise",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
