package dev.appaudit.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.appaudit.data.db.AuditEvent
import dev.appaudit.util.relativeTime

@Composable
fun TimelineScreen(
    state: UiState,
    timeline: TimelineState,
    sampling: Boolean,
    onSampleNow: () -> Unit,
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column {
                Text(
                    "Timeline",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Behavior events AppAudit recorded on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Sampling", fontWeight = FontWeight.SemiBold)
                    val last = state.lastSampleAt
                    Text(
                        if (last == null) "No samples yet — sampling runs hourly in the background."
                        else "Last sample ${relativeTime(last)} · ${state.bucketCount} hourly buckets in the last 7 days",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!state.caps.hasUsageAccess) {
                        Text(
                            "Usage Access is off: foreground activity is not collected and background traffic is not attributed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }) { Text("Open Usage Access settings") }
                    }
                    Button(onClick = onSampleNow, enabled = !sampling) {
                        Text(if (sampling) "Sampling…" else "Run sample now")
                    }
                }
            }
        }

        if (timeline.events.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("No events yet", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Events appear when an app moves data in the background without being opened, " +
                                "or when hour-level sampling was interrupted (battery optimizer).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        } else {
            items(timeline.events, key = { it.id }) { e ->
                EventCard(e, state.labels)
            }
        }
    }
}

@Composable
private fun EventCard(e: AuditEvent, labels: Map<String, String>) {
    val isGap = e.kind == "SAMPLING_GAP"
    val label = if (e.packageName.isEmpty()) "System" else labels[e.packageName] ?: e.packageName
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isGap) "SAMPLING GAP" else "BACKGROUND DATA",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isGap) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    relativeTime(e.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(label, fontWeight = FontWeight.SemiBold)
            Text(e.detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}
