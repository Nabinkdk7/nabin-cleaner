package com.nabincleaner.app.data

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class SecurityScanner(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    suspend fun scanApps(
        onProgress: (String, Int, Int) -> Unit = { _, _, _ -> }
    ): Pair<List<AppSecurityReport>, ScanSummary> = withContext(Dispatchers.IO) {
        val start = SystemClock.elapsedRealtime()
        val packages = getInstalledPackages()
        val reports = mutableListOf<AppSecurityReport>()
        val total = packages.size
        packages.forEachIndexed { index, pkg ->
            coroutineContext.ensureActive()
            val label = runCatching { pm.getApplicationLabel(pkg.applicationInfo!!).toString() }
                .getOrDefault(pkg.packageName)
            onProgress(label, index + 1, total)
            runCatching { analyzePackage(pkg) }.getOrNull()?.let { reports += it }
        }
        val sorted = reports.sortedWith(
            compareByDescending<AppSecurityReport> { it.riskScore }
                .thenBy { it.label.lowercase() }
        )
        val summary = ScanSummary(
            totalApps = sorted.size,
            riskyApps = sorted.count { it.riskLevel == RiskLevel.MEDIUM || it.riskLevel == RiskLevel.HIGH },
            highRiskApps = sorted.count { it.riskLevel == RiskLevel.HIGH },
            mediumRiskApps = sorted.count { it.riskLevel == RiskLevel.MEDIUM },
            scanDurationMs = SystemClock.elapsedRealtime() - start
        )
        sorted to summary
    }

    private fun getInstalledPackages(): List<PackageInfo> {
        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
        return try {
            pm.getInstalledPackages(flags)
        } catch (_: Exception) {
            pm.getInstalledApplications(PackageManager.GET_META_DATA).mapNotNull { app ->
                runCatching { pm.getPackageInfo(app.packageName, flags) }.getOrNull()
            }
        }
    }

    private fun analyzePackage(pkg: PackageInfo): AppSecurityReport {
        val appInfo = pkg.applicationInfo
        val label = runCatching { pm.getApplicationLabel(appInfo!!).toString() }
            .getOrDefault(pkg.packageName)
        val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isDebuggable = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val isTestOnly = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_TEST_ONLY) != 0

        val installer = installerPackage(pkg.packageName)
        val requested = pkg.requestedPermissions?.toList().orEmpty()
        val granted = requested.filterIndexed { i, _ ->
            pkg.requestedPermissionsFlags?.getOrNull(i)?.let { flag ->
                (flag and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            } ?: false
        }.toSet()

        val dangerous = requested.filter { isDangerous(it) }
        val dangerousGranted = dangerous.filter { it in granted }
        val findings = mutableListOf<SecurityFinding>()
        var score = 0

        // Sideload / unknown installer
        val trustedInstallers = setOf(
            "com.android.vending",               // Play Store
            "com.google.android.feedback",       // Google
            "com.amazon.venezia",                // Amazon
            "com.sec.android.app.samsungapps",   // Galaxy Store
            "com.huawei.appmarket",              // Huawei
            "com.xiaomi.mipicks"                 // Xiaomi
        )
        val isSideloaded = !isSystem && installer != null && installer !in trustedInstallers
        val isUnknownInstaller = !isSystem && installer == null
        if (isSideloaded) {
            findings += SecurityFinding(
                "Installed from outside a trusted store",
                "Installer: ${installerLabel(installer)}. Apps from unknown sources deserve extra review.",
                RiskLevel.MEDIUM
            )
            score += 25
        } else if (isUnknownInstaller) {
            findings += SecurityFinding(
                "Unknown install source",
                "The installer of this app could not be determined. Verify you trust this app.",
                RiskLevel.LOW
            )
            score += 10
        }

        // Debuggable / test-only (should not ship in release)
        if (isDebuggable && !isSystem) {
            findings += SecurityFinding(
                "Debuggable app",
                "This app is marked debuggable, which is unusual for a normal release app.",
                RiskLevel.MEDIUM
            )
            score += 20
        }
        if (isTestOnly) {
            findings += SecurityFinding(
                "Test-only app",
                "This app is flagged as test-only and should not be installed on a daily-use device.",
                RiskLevel.HIGH
            )
            score += 30
        }

        // Permission-based signals
        val comboRisky = hasCombo(requested, Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS) &&
                hasCombo(requested, Manifest.permission.INTERNET, null)
        if (comboRisky && hasAny(requested, SMS_PERMS) && hasAny(requested, CONTACTS_PERMS)) {
            findings += SecurityFinding(
                "Sensitive SMS & contacts access",
                "This app can read SMS and contacts. Make sure this is expected for its purpose.",
                RiskLevel.MEDIUM
            )
            score += 15
        }

        if (Manifest.permission.REQUEST_INSTALL_PACKAGES in requested) {
            findings += SecurityFinding(
                "Can request app installs",
                "This app can ask to install other apps. Only allow this for trusted sources.",
                RiskLevel.MEDIUM
            )
            score += 15
        }

        if (Manifest.permission.SYSTEM_ALERT_WINDOW in requested) {
            findings += SecurityFinding(
                "Can draw over other apps",
                "Overlay permission can be abused for phishing. Grant only if you trust the app.",
                RiskLevel.LOW
            )
            score += 8
        }

        if (Manifest.permission.BIND_ACCESSIBILITY_SERVICE in requested ||
            "android.permission.BIND_DEVICE_ADMIN" in requested) {
            findings += SecurityFinding(
                "Powerful system-level access",
                "This app requests accessibility or device-admin level access. Review carefully.",
                RiskLevel.HIGH
            )
            score += 25
        }

        val dangerousCount = dangerousGranted.size
        if (dangerousCount >= 8) {
            findings += SecurityFinding(
                "Many sensitive permissions granted",
                "$dangerousCount sensitive permissions are granted. Consider reviewing them in Settings.",
                RiskLevel.MEDIUM
            )
            score += 15
        } else if (dangerousCount >= 4) {
            findings += SecurityFinding(
                "Several sensitive permissions granted",
                "$dangerousCount sensitive permissions are granted.",
                RiskLevel.LOW
            )
            score += 5
        }

        if (Manifest.permission.RECORD_AUDIO in dangerousGranted && Manifest.permission.CAMERA in dangerousGranted && !isSystem) {
            findings += SecurityFinding(
                "Camera and microphone access",
                "This app can access camera and microphone. Confirm this matches its features.",
                RiskLevel.LOW
            )
            score += 5
        }

        if (Manifest.permission.ACCESS_FINE_LOCATION in dangerousGranted && Manifest.permission.READ_CONTACTS in dangerousGranted && isSideloaded) {
            findings += SecurityFinding(
                "Location and contacts on a sideloaded app",
                "A sideloaded app with location and contacts access warrants caution.",
                RiskLevel.HIGH
            )
            score += 20
        }

        // Cap and classify
        val finalScore = score.coerceIn(0, 100)
        val level = when {
            finalScore >= 60 -> RiskLevel.HIGH
            finalScore >= 30 -> RiskLevel.MEDIUM
            finalScore >= 10 -> RiskLevel.LOW
            else -> RiskLevel.SAFE
        }

        val permissionFindings = dangerous.map { perm ->
            PermissionFinding(
                permission = perm,
                label = prettyPermission(perm),
                dangerous = true,
                description = permissionDescription(perm)
            )
        }.sortedBy { it.label }

        val finalFindings = if (findings.isEmpty()) {
            listOf(
                SecurityFinding(
                    "No obvious risk indicators found",
                    "This scan did not find common warning signs. It cannot guarantee the app is safe.",
                    RiskLevel.SAFE
                )
            )
        } else findings

        return AppSecurityReport(
            packageName = pkg.packageName,
            label = label,
            versionName = pkg.versionName,
            isSystemApp = isSystem,
            installer = installer,
            riskLevel = level,
            riskScore = finalScore,
            findings = finalFindings,
            dangerousPermissions = permissionFindings,
            allPermissions = requested.sorted(),
            isDebuggable = isDebuggable,
            isTestOnly = isTestOnly
        )
    }

    private fun installerPackage(pkg: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkg)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun installerLabel(pkg: String?): String = when (pkg) {
        null -> "Unknown"
        "com.android.vending" -> "Google Play"
        "com.amazon.venezia" -> "Amazon Appstore"
        "com.sec.android.app.samsungapps" -> "Galaxy Store"
        else -> pkg
    }

    private fun isDangerous(permission: String): Boolean {
        return permission in DANGEROUS_PERMS || permission.startsWith("android.permission.") && runCatching {
            val info = pm.getPermissionInfo(permission, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.protection == android.content.pm.PermissionInfo.PROTECTION_DANGEROUS
            } else {
                @Suppress("DEPRECATION")
                (info.protectionLevel and android.content.pm.PermissionInfo.PROTECTION_MASK_BASE) ==
                        android.content.pm.PermissionInfo.PROTECTION_DANGEROUS
            }
        }.getOrDefault(false)
    }

    private fun hasCombo(requested: List<String>, a: String, b: String?): Boolean {
        val hasA = a in requested
        val hasB = b == null || b in requested
        return hasA && hasB
    }

    private fun hasAny(requested: List<String>, perms: Set<String>): Boolean =
        requested.any { it in perms }

    private fun prettyPermission(perm: String): String =
        perm.removePrefix("android.permission.")
            .lowercase()
            .split('_')
            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }

    private fun permissionDescription(perm: String): String = when (perm) {
        Manifest.permission.READ_CONTACTS -> "Can read your contacts."
        Manifest.permission.READ_SMS -> "Can read SMS messages."
        Manifest.permission.RECEIVE_SMS -> "Can receive SMS messages."
        Manifest.permission.SEND_SMS -> "Can send SMS messages."
        Manifest.permission.RECORD_AUDIO -> "Can record audio via microphone."
        Manifest.permission.CAMERA -> "Can access the camera."
        Manifest.permission.ACCESS_FINE_LOCATION -> "Can access precise location."
        Manifest.permission.ACCESS_COARSE_LOCATION -> "Can access approximate location."
        Manifest.permission.READ_CALL_LOG -> "Can read call history."
        Manifest.permission.READ_PHONE_STATE -> "Can read phone identity and state."
        Manifest.permission.WRITE_EXTERNAL_STORAGE -> "Can write to shared storage."
        Manifest.permission.READ_EXTERNAL_STORAGE -> "Can read shared storage."
        Manifest.permission.BODY_SENSORS -> "Can access body sensors."
        else -> "Sensitive permission that may affect your privacy."
    }

    companion object {
        private val SMS_PERMS = setOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_MMS,
            "android.permission.RECEIVE_WAP_PUSH"
        )
        private val CONTACTS_PERMS = setOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.GET_ACCOUNTS
        )
        private val DANGEROUS_PERMS = setOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_MMS,
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.BODY_SENSORS,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
    }
}
