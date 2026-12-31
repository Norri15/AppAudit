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
            "周报",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        val r = report.report
        if (r == null) {
            Text("加载中…", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        Text(
            "${formatDateRange(r.since, r.until)} · 最近 7 天 · 仅本机数据",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("概览", fontWeight = FontWeight.SemiBold)
                StatLine("后台流量", formatBytes(r.totalBackgroundBytes))
                StatLine("未打开却耗流的应用", "${r.appsWithBackgroundTraffic}")
                StatLine("后台流量告警", "${r.backgroundEvents}")
                StatLine(
                    "采样覆盖率",
                    "${r.bucketsCollected} / ${r.expectedBuckets} 个小时桶（${r.coveragePercent}%）",
                )
                if (r.samplingGaps > 0) {
                    StatLine("采样中断", "${r.samplingGaps} 次 · 可能被省电策略杀掉")
                }
                if (!state.caps.hasUsageAccess) {
                    Text(
                        "未开启「使用情况访问」——无法区分后台流量与前台流量。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Text("本周谁最吵", fontWeight = FontWeight.SemiBold)
        if (r.topNoisy.isEmpty()) {
            Text(
                "样本还不够。采样每小时运行一次；也可以到「时间线」点「立即采样」抓取最近 1 小时。",
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            r.topNoisy.forEachIndexed { index, stat ->
                NoisyRow(index + 1, state.labels[stat.packageName] ?: stat.packageName, stat)
            }
            Text(
                "噪音分 = 后台流量（每 MiB 2 分，上限 60）+ 后台告警（每条 10 分，上限 40），公式开源。",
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
        ) { Text(if (sharing) "生成中…" else "生成并分享卡片") }

        card?.let { bmp ->
            Text("卡片预览", fontWeight = FontWeight.SemiBold)
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "周报分享卡片",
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
                        append(formatBytes(stat.backgroundBytes)).append(" 后台")
                        if (stat.backgroundEvents > 0) append(" · ${stat.backgroundEvents} 条告警")
                        if (stat.foregroundMillis > 0) append(" · 前台 ${formatDuration(stat.foregroundMillis)}")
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
                    "噪音分",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
