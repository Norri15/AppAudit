# AppAudit

**Who did what on your device.** An open-source permission & behavior audit app for Android.

AppAudit turns raw system signals into a readable report: which apps hold sensitive
permissions, which ones run in the background, and which ones move data while you
never opened them. It works fully **without root**; root unlocks an optional,
read-only enhanced layer.

> AppAudit itself requests **no network permission**. Everything is computed and
> stored on your device. An audit tool should be auditable — the scoring formula
> is open source and versioned.

## Features

### Standard mode (no root required)

| Feature | Status | Data source |
|---|---|---|
| Installed-app permission inventory | ✅ v0.1 | `PackageManager` |
| Explainable 0–100 risk score | ✅ v0.1 | Open, versioned formula |
| App detail: granted/denied dangerous permissions | ✅ v0.1 | `PackageManager` |
| Hourly behavior sampling (local timeline database) | ✅ v0.1 infra | `UsageStats`, `NetworkStats` |
| Background-traffic flags ("used data without being opened") | ✅ v0.1 infra | `NetworkStatsManager` |
| Behavior timeline UI | 🔜 v0.3 | Local samples |
| Weekly "who was noisiest" share card | 🔜 v0.3 | Local samples |

### Enhanced mode (root detected via libsu)

| Feature | Status | Notes |
|---|---|---|
| Root capability detection | ✅ v0.1 | Single probe point, clean non-root UX |
| Live TCP connections per app (`/proc/net/tcp{,6}` → UID) | ✅ v0.1 collector, UI v0.5 | Read-only |
| Extended AppOps history | 🔜 v0.5 | Read-only |
| Wake-up chain graph | 🔜 v0.5 | Read-only |
| Experimental AppOps revoke | 🔜 v1.0 | Explicit per-item confirmation, reversible |

Non-root users never see failing buttons — enhanced features are shown as clear
"requires root" explanations.

## Honest limitations

- **AppOps history**: full `getHistoricalOps` requires system privileges. Without
  root, the timeline is built from AppAudit's **own hourly sampling**, not the
  platform's complete history.
- **Usage Access** must be granted manually in system settings; the app guides
  you there on first launch.
- **OEM battery killers** (Xiaomi/Huawei/etc.) may freeze the sampling worker.
  Add AppAudit to the battery whitelist; sampling gaps are surfaced as data, not
  hidden.
- The risk score is a **heuristic summary, not a malware verdict**.
- AppAudit deliberately does **not** use AccessibilityService.

## Risk scoring (formula v1)

```
score = min(60, Σ weight(granted dangerous permission group))
      + min(25, 5 × max(0, distinct sensitive groups − 2))
      + 15 if targetSdk < 28
```

Group weights: SMS 8 · CALL_LOG 7 · CONTACTS/MIC/CAMERA/LOCATION 6 · PHONE 5 ·
CALENDAR/STORAGE/ACTIVITY_RECOGNITION/NEARBY_DEVICES 3 · other 2.
Bands: 0–29 low · 30–59 medium · 60–100 high.
See [`RiskScorer.kt`](app/src/main/java/dev/appaudit/core/RiskScorer.kt) — unit-tested.

## Build

Requirements: JDK 17, Android SDK 35 (or just push to GitHub — CI builds it).

```bash
gradle :app:assembleDebug        # APK at app/build/outputs/apk/debug/
gradle :app:testDebugUnitTest    # scoring unit tests
```

GitHub Actions builds and tests every push; tagging `v*` attaches the APK to a
GitHub Release automatically.

## Architecture

```
ui/          Compose screens + ViewModel
core/        PermissionScanner · RiskScorer · CapabilityDetector
data/        DataSource contract · UsageStatsSource · NetworkStatsSource
data/db/     Room (samples + events), SampleDao
work/        SampleWorker (hourly, WorkManager)
root/        RootSource (libsu, read-only collectors)
```

`CapabilityDetector` is the **only** place root/permission availability is probed.
All collectors implement the same `DataSource` interface.

## Roadmap

- **v0.1** — permission inventory, risk score, detail pages, sampling infra ✅
- **v0.3** — timeline UI, weekly report card
- **v0.5** — root: live connections UI, wake-up graph
- **v1.0** — experimental revocation, F-Droid release

## License

Apache-2.0. No telemetry, no network, no ads.
