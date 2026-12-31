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

@Composable
fun AppDetailScreen(row: AppRow?, hasRoot: Boolean, onBack: () -> Unit) {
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

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("Behavior timeline", fontWeight = FontWeight.SemiBold)
                Text(
                    if (hasRoot)
                        "Root detected. Live connections & full AppOps history arrive in v0.5."
                    else
                        "Sampling runs hourly. Timeline & weekly report arrive in v0.3. " +
                        "Live connections require root.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
