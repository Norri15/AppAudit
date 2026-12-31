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
            Text("未找到该应用")
            TextButton(onClick = onBack) { Text("返回") }
        }
        return
    }
    val app = row.app
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← 返回") }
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
                Text("评分依据", fontWeight = FontWeight.SemiBold)
                if (row.reasons.isEmpty()) {
                    Text("未授予危险权限，看起来很干净。",
                        style = MaterialTheme.typography.bodySmall)
                }
                row.reasons.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "启发式摘要，不是病毒判定。公式开源可查。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---- 行为（最近 7 天） ----
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("行为 · 最近 7 天", fontWeight = FontWeight.SemiBold)
                if (detail.loading) {
                    Text("加载中…", style = MaterialTheme.typography.bodySmall)
                } else {
                    DetailLine(
                        "前台停留",
                        "${formatDuration(detail.foregroundMillis)} · 前台切入 ${detail.foregroundCount} 次",
                    )
                    DetailLine("后台流量", formatBytes(detail.backgroundBytes))
                    DetailLine("前台流量", formatBytes(detail.foregroundBytes))
                    if (detail.foregroundMillis == 0L && detail.backgroundBytes == 0L &&
                        detail.foregroundBytes == 0L
                    ) {
                        Text(
                            "最近 7 天没有该应用的采样记录。采样每小时一次（需开启「使用情况访问」）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (detail.events.isNotEmpty()) {
            Text("最近事件", fontWeight = FontWeight.SemiBold)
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

        Text("危险权限（${app.dangerousPermissions.size}）",
            fontWeight = FontWeight.SemiBold)
        app.dangerousPermissions.forEach { entry ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.name.removePrefix("android.permission."),
                        style = MaterialTheme.typography.bodyMedium)
                    Text(entry.group?.removePrefix("android.permission-group.") ?: "其他",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (entry.granted) "已授予" else "未授予",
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
        }) { Text("在系统设置中管理权限") }

        // ---- 增强采集（Shizuku / root） ----
        if (caps.canShellAudit) {
            Text("增强 · 只读 Shell 采集", fontWeight = FontWeight.SemiBold)
            if (detail.shellError != null) {
                Text(
                    "采集出错：${detail.shellError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Text("实时连接（${detail.connections.size}）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            if (detail.connections.isEmpty()) {
                Text("当前没有活跃的外部连接。",
                    style = MaterialTheme.typography.bodySmall)
            } else {
                detail.connections.take(12).forEach { c ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${c.remoteAddress}:${c.remotePort}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f))
                        Text(stateLabel(c.state),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Text("AppOps 历史 · 真实记录（${detail.appOps.size}）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            if (detail.appOps.isEmpty()) {
                Text("Shell 没有返回该应用的 AppOps 记录。",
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
                    Text("增强采集（Shizuku 或 root）", fontWeight = FontWeight.SemiBold)
                    Text(
                        "真实 AppOps 历史与实时 TCP 连接通过只读 shell 读取。" +
                            "Shizuku 可让你在免 root 的情况下用无线调试获得这些能力。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onSetupShizuku) { Text("配置 Shizuku →") }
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
                op.lastTimeAgoMillis?.let { add("上次 ${formatAgo(it)}前") }
                op.durationMillis?.let { add("持续 ${formatDuration(it)}") }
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
            modeLabel(op.mode),
            style = MaterialTheme.typography.labelSmall,
            color = if (op.isAllowed) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun modeLabel(mode: String): String = when (mode) {
    "allow" -> "允许"
    "foreground" -> "仅前台"
    "ignore" -> "忽略"
    "deny" -> "拒绝"
    "default" -> "默认"
    "ask" -> "询问"
    else -> mode.uppercase()
}

private fun stateLabel(state: String): String = when (state) {
    "ESTABLISHED" -> "已建立"
    "SYN_SENT" -> "正在连接"
    "SYN_RECV" -> "正在连接"
    "FIN_WAIT1", "FIN_WAIT2" -> "正在关闭"
    "TIME_WAIT" -> "等待回收"
    "CLOSE_WAIT" -> "等待关闭"
    "LAST_ACK" -> "等待确认"
    "CLOSING" -> "正在关闭"
    "CLOSE" -> "已关闭"
    else -> state
}

private fun formatAgo(millis: Long): String = when {
    millis >= 86_400_000L -> "${millis / 86_400_000L} 天"
    millis >= 3_600_000L -> "${millis / 3_600_000L} 小时"
    millis >= 60_000L -> "${millis / 60_000L} 分钟"
    else -> "${millis / 1000} 秒"
}
