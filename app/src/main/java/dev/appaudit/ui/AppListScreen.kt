package dev.appaudit.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import dev.appaudit.core.Tier

@Composable
fun AppListScreen(
    state: UiState,
    onAppClick: (String) -> Unit,
    onSetupShizuku: () -> Unit,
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
                    "AppAudit",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Who did what on your device. 100% offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SuggestionChip(onClick = {}, label = { Text(state.caps.tierLabel) })
                    SuggestionChip(onClick = {}, label = { Text("Scoring v1 · open formula") })
                }
            }
        }

        if (!state.caps.hasUsageAccess) {
            item {
                Card(
                    Modifier.fillMaxWidth(),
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
        }

        when (state.caps.tier) {
            Tier.STANDARD -> item {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Enhanced mode without root (Shizuku)", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Read real AppOps history and live connections through Shizuku, " +
                                "started once via wireless debugging — no computer, no root.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = onSetupShizuku) { Text("Set up Shizuku →") }
                    }
                }
            }
            else -> item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Read-only shell collectors active · ${state.caps.tierLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onSetupShizuku) { Text("Details") }
                }
            }
        }

        if (state.loading) {
            item {
                CircularProgressIndicator(Modifier.padding(32.dp))
            }
        } else {
            items(state.rows, key = { it.app.packageName }) { row ->
                AppRowCard(row) { onAppClick(row.app.packageName) }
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
