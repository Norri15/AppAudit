# AppAudit

**你的设备上，谁在背地里干了什么？** 一款开源、100% 离线运行的 Android 权限与行为审计应用。

AppAudit 把系统里零散的信号翻译成一份看得懂的报告：哪些应用拿了敏感权限、哪些应用在后台偷偷活跃、哪些应用在你从未打开它的情况下搬运了流量。**完全无需 root 即可使用**；有 Shizuku 或 root 时会自动解锁只读的增强采集能力。

> AppAudit 自身**不申请任何网络权限**。所有数据只保存在本机。审计工具自己就应当经得起审计——评分公式开源、可解释、带版本号。

## 能力分档

AppAudit 按设备环境提供三档能力，**高一档包含低一档的全部功能**：

| 档位 | 开启条件 | 能做什么 |
|---|---|---|
| 标准模式（无需 root） | 安装即用，授予「使用情况访问」权限 | 权限清单与风险评分 · 每小时行为采样 · 时间线 · 周报卡片 |
| Shizuku 增强（无需 root） | 安装 Shizuku，通过无线调试启动一次并授权 | 标准模式全部 + `appops get` 真实操作历史 + 实时 TCP 连接（全部只读） |
| Root 增强 | 检测到 root（libsu） | Shizuku 档全部 + root 权限下的只读采集 |

## 功能

### 标准模式（免 root）

| 功能 | 状态 | 数据来源 |
|---|---|---|
| 已安装应用权限清单 | ✅ v0.1 | `PackageManager` |
| 可解释的 0–100 风险评分 | ✅ v0.1 | 开源公式 v1（有单元测试） |
| 应用详情：已授予 / 未授予的危险权限 | ✅ v0.1 | `PackageManager` |
| 每小时行为采样（本地时间线数据库） | ✅ v0.3 | `UsageStats`、`NetworkStats` |
| 「没打开过却在耗流量」标记 | ✅ v0.3 | `NetworkStatsManager` |
| 行为时间线页面 | ✅ v0.3 | 本地采样记录 |
| 每周「本周谁最吵」分享卡片 | ✅ v0.3 | 本地采样记录（纯本地 Canvas 绘制） |

### 增强模式（Shizuku 或 root，只读）

| 功能 | 状态 | 说明 |
|---|---|---|
| Shizuku 无线调试授权 | ✅ v0.3 | 全程手机操作，无需电脑；授权结果即时生效 |
| 真实 AppOps 操作历史（`appops get`） | ✅ v0.3 | 详情页展示，只读 |
| 实时 TCP 连接（`/proc/net/tcp{,6}` → UID → 应用） | ✅ v0.3 | 详情页展示，只读 |
| 应用唤醒关系图 | 🔜 v0.5 | 只读 |
| 实验性 AppOps 撤销 | 🔜 v1.0 | 逐项确认，可恢复 |

非增强模式下，界面显示「需要 Shizuku / root」的说明卡片，而不是不可用的按钮。

### Shizuku 授权流程（无需 root、无需电脑）

1. 安装 [Shizuku](https://shizuku.rikka.app/download/) 应用；
2. 在开发者选项中打开「无线调试」，按 Shizuku 内指引「通过无线调试启动」配对；
3. 回到 AppAudit →「Set up Shizuku」→「Grant access」授权。

- 授权结果与 Shizuku binder 状态监听会自动刷新档位徽章；
- 重启手机后 Shizuku 服务会停止，按步骤 2 再次启动即可，AppAudit 会自动识别；
- 采集器**只读**：只执行 `appops get <包名>` 与 `cat /proc/net/tcp{,6}`，包名先经正则校验，防止命令注入。

## 诚实的限制

- **AppOps 历史**：完整 `getHistoricalOps` 需要系统权限。没有 Shizuku / root 时，时间线完全来自 AppAudit **自己的每小时采样**，不是平台的完整历史；有 Shizuku / root 时读到的是 `appops get` 的真实记录。
- **使用情况访问（Usage Access）**必须在系统设置中手动授予，应用会引导跳转；未授予时不会猜测前后台归属，也不会生成「后台流量」事件。
- **国产 ROM 省电策略**可能杀掉采样任务：请把 AppAudit 加入电池白名单；采样中断会以 `SAMPLING GAP` 事件如实展示，而不是隐藏。
- 风险评分是**启发式摘要，不是病毒判定**。
- 应用刻意**不使用** AccessibilityService。
- 风险评分 v1 只使用静态权限数据；行为数据（后台活跃、流量）暂不计入评分。

## 风险评分（公式 v1）

```
score = min(60, Σ weight(granted dangerous permission group))
      + min(25, 5 × max(0, distinct sensitive groups − 2))
      + 15 if targetSdk < 28
```

分组权重：SMS 8 · CALL_LOG 7 · CONTACTS/MIC/CAMERA/LOCATION 6 · PHONE 5 ·
CALENDAR/STORAGE/ACTIVITY_RECOGNITION/NEARBY_DEVICES 3 · 其他 2。
分档：0–29 低 · 30–59 中 · 60–100 高。
实现见 [`RiskScorer.kt`](app/src/main/java/dev/appaudit/core/RiskScorer.kt)，附单元测试。

## 周报「噪音分」（公式 v1）

噪音分 = 后台流量分 + 后台告警分（0–100）：

- 后台流量：每 MiB 2 分，上限 60 分；
- 后台数据告警：每条 10 分，上限 40 分。

周报页面展示最近 7 天的：后台数据总量、未打开却耗流的应用数、后台告警数、采样覆盖率（已采集小时桶 / 168）、采样中断次数，并生成可分享的卡片图。

## 构建

需要 JDK 17、Android SDK 35（或者直接 push 到 GitHub，由 CI 构建）：

```bash
./gradlew :app:assembleDebug        # APK 输出到 app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # 单元测试（18 个用例）
```

GitHub Actions 每次 push 自动跑单测并构建 debug APK；打 `v*` 标签自动创建 GitHub Release 并附上 APK。

## 架构

```
ui/          Compose 页面（应用列表 / 详情 / 时间线 / 周报 / Shizuku 引导）+ ViewModel
core/        PermissionScanner · RiskScorer · CapabilityDetector · AppOpsParser · ProcNetParser
data/        DataSource 契约 · UsageStatsSource · NetworkStatsSource
data/shizuku ShizukuSource（无线调试试 shell，只读）
data/db/     Room（behavior_sample + audit_event），SampleDao
work/        Sampler（单次采样逻辑）· SampleWorker（WorkManager 每小时）
report/      WeeklyReportCalculator（纯逻辑）· ReportCardRenderer（Canvas 画分享卡片）
root/        RootSource（libsu，只读）
util/        字节 / 时长 / 相对时间格式化
```

`CapabilityDetector` 是**唯一**探测权限 / Shizuku / root 的地方；所有采集器实现同一套 `DataSource` 契约；`AppOpsParser`、`ProcNetParser`、`WeeklyReportCalculator` 均为纯 Kotlin，可脱离设备做单元测试。

## 路线图

- **v0.1** — 权限清单、风险评分、详情页、采样基础设施 ✅
- **v0.2** — Shizuku 无线调试授权、三档能力架构（已并入 v0.3.0）✅
- **v0.3** — 时间线页面、周报卡片、Shizuku 数据展示（AppOps 历史 + 实时连接）✅
- **v0.5** — 应用唤醒关系图
- **v1.0** — 实验性 AppOps 撤销、F-Droid 上架

## 许可证

Apache-2.0。无遥测、无网络、无广告。
