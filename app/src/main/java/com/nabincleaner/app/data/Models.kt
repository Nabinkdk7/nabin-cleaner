package com.nabincleaner.app.data

enum class CleanCategory(val label: String) {
    APP_CACHE("App cache"),
    TEMP_FILES("Temporary files"),
    THUMBNAILS("Thumbnails"),
    LOG_FILES("Log files"),
    EMPTY_FOLDERS("Empty folders")
}

data class JunkItem(
    val id: String,
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val category: CleanCategory,
    val isDirectory: Boolean = false,
    val selectable: Boolean = true,
    var selected: Boolean = true
)

data class JunkScanResult(
    val items: List<JunkItem> = emptyList(),
    val totalBytes: Long = 0L,
    val scannedLocations: Int = 0,
    val scanDurationMs: Long = 0L
) {
    val selectedBytes: Long get() = items.filter { it.selected }.sumOf { it.sizeBytes }
    val selectedCount: Int get() = items.count { it.selected }
}

data class DuplicateGroup(
    val hash: String,
    val sizeBytes: Long,
    val files: List<JunkItem>
) {
    val reclaimableBytes: Long get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
}

data class LargeFileItem(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    var selected: Boolean = false
)

data class AppCacheInfo(
    val packageName: String,
    val label: String,
    val cacheBytes: Long,
    val isOwnApp: Boolean
)

enum class RiskLevel(val label: String) { SAFE("No flags"), LOW("Low"), MEDIUM("Medium"), HIGH("High") }

data class PermissionFinding(
    val permission: String,
    val label: String,
    val dangerous: Boolean,
    val description: String
)

data class SecurityFinding(
    val title: String,
    val detail: String,
    val severity: RiskLevel
)

data class AppSecurityReport(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val isSystemApp: Boolean,
    val installer: String?,
    val riskLevel: RiskLevel,
    val riskScore: Int,
    val findings: List<SecurityFinding>,
    val dangerousPermissions: List<PermissionFinding>,
    val allPermissions: List<String>,
    val isDebuggable: Boolean,
    val isTestOnly: Boolean
)

data class ScanSummary(
    val totalApps: Int,
    val riskyApps: Int,
    val highRiskApps: Int,
    val mediumRiskApps: Int,
    val scanDurationMs: Long
)

data class DeviceHealth(
    val storageUsedPercent: Int,
    val ramUsedPercent: Int,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val isCharging: Boolean,
    val batteryHealth: String,
    val totalRamBytes: Long,
    val usedRamBytes: Long,
    val totalStorageBytes: Long,
    val usedStorageBytes: Long,
    val freeStorageBytes: Long,
    val deviceModel: String,
    val androidVersion: String
) {
    val healthScore: Int
        get() {
            val storageScore = (100 - storageUsedPercent).coerceIn(0, 100)
            val ramScore = (100 - ramUsedPercent).coerceIn(0, 100)
            val batteryScore = batteryPercent.coerceIn(0, 100)
            val tempPenalty = when {
                batteryTempC >= 45f -> 25
                batteryTempC >= 40f -> 15
                batteryTempC >= 38f -> 5
                else -> 0
            }
            return ((storageScore * 0.35) + (ramScore * 0.35) + (batteryScore * 0.30) - tempPenalty)
                .toInt().coerceIn(0, 100)
        }
}
