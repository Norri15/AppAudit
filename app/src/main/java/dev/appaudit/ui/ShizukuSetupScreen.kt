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
        TextButton(onClick = onBack) { Text("← 返回") }
        Text(
            "增强模式（Shizuku）",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Shizuku 在手机上运行一个只读的 shell 服务，通过「无线调试」启动一次即可" +
                "——不需要电脑，也不需要 root。AppAudit 只读不写。",
            style = MaterialTheme.typography.bodySmall,
        )

        StepCard(1, "安装 Shizuku", caps.shizukuInstalled) {
            if (caps.shizukuInstalled) {
                Button(onClick = { openShizuku(context) }) { Text("打开 Shizuku") }
            } else {
                Button(onClick = {
                    openUrl(context, "https://shizuku.rikka.app/download/")
                }) { Text("获取 Shizuku") }
                Text(
                    "安装 Shizuku 应用（Google Play 或 GitHub Releases），装好后回来。",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        StepCard(2, "通过无线调试启动 Shizuku", caps.shizukuRunning) {
            Text(
                "在「开发者选项」中打开「无线调试」。打开 Shizuku →「通过无线调试启动」→ " +
                    "完成配对。进入第 3 步前需保持 Shizuku 运行。",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        StepCard(3, "授予 AppAudit 访问权限", caps.hasShizukuPermission) {
            if (caps.hasShizukuPermission) {
                Text(
                    "已授权。真实 AppOps 历史与实时连接已解锁。",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Button(onClick = onRequestPermission, enabled = caps.shizukuRunning) {
                    Text("授予访问")
                }
                if (!caps.shizukuRunning) {
                    Text(
                        "正在等待 Shizuku 服务——请先完成第 2 步。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (caps.tier == Tier.ROOT) {
            Text(
                "检测到 root：Root 档已包含 Shizuku 的全部能力。",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(
            "提示：重启后 Shizuku 服务会停止，重新打开 Shizuku 并通过无线调试启动即可" +
                "——AppAudit 会自动识别并切换档位。",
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
                    if (done) "已完成" else "待完成",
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
