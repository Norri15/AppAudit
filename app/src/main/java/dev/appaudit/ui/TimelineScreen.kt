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
                    "时间线",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "AppAudit 在本机记录到的行为事件。",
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
                    Text("采样", fontWeight = FontWeight.SemiBold)
                    val last = state.lastSampleAt
                    Text(
                        if (last == null) "还没有采样记录——采样每小时在后台运行一次。"
                        else "上次采样：${relativeTime(last)} · 近 7 天共 ${state.bucketCount} 个小时桶",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!state.caps.hasUsageAccess) {
                        Text(
                            "未开启「使用情况访问」：不采集前台活动，也不做后台流量归属。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }) { Text("打开「使用情况访问」设置") }
                    }
                    Button(onClick = onSampleNow, enabled = !sampling) {
                        Text(if (sampling) "采样中…" else "立即采样")
                    }
                }
            }
        }

        if (timeline.events.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("还没有事件", fontWeight = FontWeight.SemiBold)
                        Text(
                            "当应用在你没打开它时搬运数据，或小时级采样被（省电策略）中断时，" +
                                "这里会出现对应事件。",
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
    val label = if (e.packageName.isEmpty()) "系统" else labels[e.packageName] ?: e.packageName
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isGap) "采样中断" else "后台数据",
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
