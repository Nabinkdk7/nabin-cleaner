# Nabin Cleaner

A premium, lightweight Android utility for device cleaning, app security review, performance insights, privacy checks, and automatic maintenance. Built with Kotlin and Jetpack Compose using a clean light UI with blue accents.

## ⚠️ Important scope & honesty

Nabin Cleaner uses **legitimate Android APIs only**. It does **not** claim to be an antivirus engine and it cannot guarantee that every malicious app is detected. It does not use root access, does not delete personal files automatically, and never deletes anything without user confirmation.

The security scanner is an **on-device risk indicator check**: it inspects permissions, install source, and signals such as debuggable/test-only flags. It reports risk indicators and always tells the user that no guarantee is implied.

## Features

### Smart Cleaner
- Scans app-owned cache, log/temp files, thumbnails, and empty app-specific folders.
- Lets you grant specific folders (Downloads, Documents, Pictures…) through Android's Storage Access Framework. The app only ever sees the folders you grant, and permissions persist across restarts.
- Finds duplicate files by full-content SHA-256 hashing inside granted folders (size + prefix hash first, then full hash, so only truly identical files are grouped).
- Finds large files (25 MB+) in granted folders.
- Reports real per-app cache sizes via `StorageStatsManager` when Usage Access is granted, with links to Android's own cache-clear settings.
- Every item is shown in a reviewable list with checkboxes before deletion. Nothing is deleted without your selection and confirmation.
- One-tap safe clear of **Nabin Cleaner's own cache** only.

### Virus & Security Scanner
- Analyzes installed apps, requested/granted permissions, install source, debuggable/test-only flags, and permission combinations.
- Assigns a transparent risk score (0-100) and explains exactly which indicators triggered it.
- Clearly states that it cannot guarantee safety or detect all threats.
- Provides practical recommendations and links to Android settings.

### Phone Optimizer
- Reads real RAM, storage, battery level, temperature, and health via Android APIs.
- Computes an explainable device health score with visible metrics.
- Provides actionable recommendations based on actual device metrics.

### Privacy Protection
- Lists apps with sensitive permissions after a security scan.
- Links directly to Android permission manager and per-app settings.
- Explains that a permission isn't bad by itself and should match app purpose.

### Automatic Maintenance
- Uses WorkManager to run a 12-hour background storage/app scan (battery-aware).
- Optional reminders and notifications.
- Optional auto-clear limited strictly to this app's own cache.
- Manual mode available through "Run maintenance now".

## Distribution

GitHub Actions workflow: `.github/workflows/build-apk.yml`

- Builds a debug APK on push to `main`/`master`, version tags `v*`, and manual dispatch.
- Uploads the APK as a GitHub Actions artifact.
- On a version tag, attaches the APK to the GitHub Release so users can download it directly.

## Build locally

Requirements:
- JDK 17
- Android SDK (compileSdk 35)
- Android Studio Ladybug or newer (recommended)

```bash
cd nabin-cleaner
./gradlew assembleDebug
```

APK output: `nabin-cleaner/app/build/outputs/apk/debug/app-debug.apk`

## Project structure

```
app/src/main/java/com/nabincleaner/app/
  data/           Repositories, models, cleaner + security scanners
  ui/theme/       Light Material 3 theme
  ui/components/  Reusable premium UI components
  ui/screens/     Dashboard, Cleaner, Security, Optimizer, Privacy, Maintenance
  ui/navigation/  Compose Navigation host
  worker/         WorkManager maintenance + boot receiver
  util/           Formatting and file utilities
```

## Privacy & permissions

The app requests only permissions needed for its features:
- Notifications (maintenance reminders)
- RECEIVE_BOOT_COMPLETED (restore schedule after reboot)
- PACKAGE_USAGE_STATS / QUERY_ALL_PACKAGES (installed app analysis)
- Legacy storage permission only on Android 12 and below; modern Android uses SAF folder grants instead (no all-files access)

`allowBackup=false` prevents syncing app data to cloud backups.

## Disclaimer

Nabin Cleaner is a device utility, not a security guarantee. Review every item before deletion. Use Android system settings and Google Play Protect alongside it for a complete security posture.
