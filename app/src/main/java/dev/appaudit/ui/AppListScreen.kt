package dev.appaudit.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.appaudit.core.RiskBand

@Composable
fun AppListScreen(
    state: UiState,
    onAppClick: (String) -> Unit,
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "AppAudit",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Who did what on your device. 100% offline.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!state.hasUsageAccess) {
            Card(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Enable Usage Access", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Needed to see which apps run in the background. " +
                        "Data never leaves your device.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        )
                    }) { Text("Open Settings") }
                }
            }
        }

        Row(
            Modifier.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SuggestionChip(onClick = {}, label = {
                Text(if (state.hasRoot) "Root: enhanced mode" else "Standard mode")
            })
            SuggestionChip(onClick = {}, label = {
                Text("Scoring v1 · open formula")
            })
        }

        if (state.loading) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(32.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.rows, key = { it.app.packageName }) { row ->
                    AppRowCard(row) { onAppClick(row.app.packageName) }
                }
            }
        }
    }
}

@Composable
private fun AppRowCard(row: AppRow, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(row.app.label, fontWeight = FontWeight.SemiBold)
                Text(
                    "${row.app.dangerousPermissions.count { it.granted }} dangerous permissions" +
                        if (row.reasons.isNotEmpty()) " · ${row.reasons.first()}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            ScoreBadge(row.score, row.band)
        }
    }
}

@Composable
fun ScoreBadge(score: Int, band: RiskBand) {
    val color = when (band) {
        RiskBand.HIGH -> MaterialTheme.colorScheme.error
        RiskBand.MEDIUM -> MaterialTheme.colorScheme.tertiary
        RiskBand.LOW -> MaterialTheme.colorScheme.primary
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$score", style = MaterialTheme.typography.headlineSmall, color = color,
            fontWeight = FontWeight.Bold)
        Text(band.name.lowercase(), style = MaterialTheme.typography.labelSmall, color = color)
    }
}
