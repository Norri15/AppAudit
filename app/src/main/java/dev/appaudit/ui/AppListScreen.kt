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
                    "你的设备上，谁在背地里干了什么。100% 离线。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SuggestionChip(onClick = {}, label = { Text(state.caps.tierLabel) })
                    SuggestionChip(onClick = {}, label = { Text("评分公式 v1 · 开源可查") })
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
                        Text("开启「使用情况访问」", fontWeight = FontWeight.SemiBold)
                        Text(
                            "用于查看哪些应用在后台运行。数据不会离开你的设备。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                            )
                        }) { Text("去设置开启") }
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
                        Text("免 root 增强模式（Shizuku）", fontWeight = FontWeight.SemiBold)
                        Text(
                            "通过 Shizuku 读取真实的 AppOps 操作历史和实时连接；" +
                                "用无线调试启动一次即可，无需电脑、无需 root。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = onSetupShizuku) { Text("配置 Shizuku →") }
                    }
                }
            }
            else -> item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "只读 Shell 采集已启用 · ${state.caps.tierLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onSetupShizuku) { Text("详情") }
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
                    "${row.app.dangerousPermissions.count { it.granted }} 项危险权限已授予" +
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
    val bandLabel = when (band) {
        RiskBand.HIGH -> "高"
        RiskBand.MEDIUM -> "中"
        RiskBand.LOW -> "低"
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$score", style = MaterialTheme.typography.headlineSmall, color = color,
            fontWeight = FontWeight.Bold)
        Text(bandLabel, style = MaterialTheme.typography.labelSmall, color = color)
    }
}
