package dev.appaudit.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import dev.appaudit.core.CapabilityDetector
import dev.appaudit.core.Tier

@Composable
fun ShizukuSetupScreen(
    caps: CapabilityDetector.Capabilities,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Back") }
        Text(
            "Enhanced mode (Shizuku)",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Shizuku runs a read-only shell service on the phone, started once through " +
                "wireless debugging — no computer and no root needed. AppAudit only reads.",
            style = MaterialTheme.typography.bodySmall,
        )

        StepCard(1, "Install Shizuku", caps.shizukuInstalled) {
            if (caps.shizukuInstalled) {
                Button(onClick = { openShizuku(context) }) { Text("Open Shizuku") }
            } else {
                Button(onClick = {
                    openUrl(context, "https://shizuku.rikka.app/download/")
                }) { Text("Get Shizuku") }
                Text(
                    "Install the Shizuku app (Google Play or GitHub Releases), then come back.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        StepCard(2, "Start Shizuku via wireless debugging", caps.shizukuRunning) {
            Text(
                "In Developer options enable Wireless debugging. Open Shizuku → “Start via " +
                    "Wireless debugging” → pair. Shizuku must be running for step 3.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        StepCard(3, "Grant AppAudit access", caps.hasShizukuPermission) {
            if (caps.hasShizukuPermission) {
                Text(
                    "Access granted. Real AppOps history and live connections are unlocked.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Button(onClick = onRequestPermission, enabled = caps.shizukuRunning) {
                    Text("Grant access")
                }
                if (!caps.shizukuRunning) {
                    Text(
                        "Waiting for the Shizuku service — finish step 2 first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (caps.tier == Tier.ROOT) {
            Text(
                "Root detected: the root tier already includes everything Shizuku offers.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(
            "Note: after a reboot Shizuku's service stops. Reopen Shizuku and start it again via " +
                "wireless debugging — AppAudit notices the binder and switches tiers automatically.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepCard(
    number: Int,
    title: String,
    done: Boolean,
    content: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$number", fontWeight = FontWeight.Bold)
                Text(
                    "  $title",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (done) "DONE" else "TODO",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (done) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}

private fun openShizuku(context: Context) {
    val intent = context.packageManager
        .getLaunchIntentForPackage(CapabilityDetector.SHIZUKU_PACKAGE)
    if (intent != null) context.startActivity(intent)
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
