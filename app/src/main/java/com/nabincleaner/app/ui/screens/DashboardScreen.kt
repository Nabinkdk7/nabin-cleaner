package com.nabincleaner.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nabincleaner.app.data.DeviceHealth
import com.nabincleaner.app.ui.DashboardUiState
import com.nabincleaner.app.ui.components.*
import com.nabincleaner.app.ui.theme.*
import com.nabincleaner.app.util.FormatUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    update: com.nabincleaner.app.data.UpdateInfo?,
    onQuickScan: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenOptimizer: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: () -> Unit
) {
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceLight)
            .verticalScroll(scroll)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text("Nabin Cleaner", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text("Keep your phone clean, safe, and fast.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Spacer(Modifier.height(20.dp))

        HeroCard(state = state, onQuickScan = onQuickScan, onOpenCleaner = onOpenCleaner)

        if (update != null) {
            Spacer(Modifier.height(14.dp))
            UpdateBanner(version = update.versionName, onDownload = onDownloadUpdate, onDismiss = onDismissUpdate)
        }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Device status", "Live information from your device")
        Spacer(Modifier.height(12.dp))
        DeviceStatusGrid(state.health)

        Spacer(Modifier.height(20.dp))
        SectionTitle("Quick actions", "Everything you need in one place")
        Spacer(Modifier.height(12.dp))
        QuickActions(
            onOpenCleaner = onOpenCleaner,
            onOpenSecurity = onOpenSecurity,
            onOpenOptimizer = onOpenOptimizer,
            onOpenPrivacy = onOpenPrivacy
        )

        Spacer(Modifier.height(20.dp))
        SecuritySummaryCard(state = state, onOpenSecurity = onOpenSecurity)

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HeroCard(state: DashboardUiState, onQuickScan: () -> Unit, onOpenCleaner: () -> Unit) {
    val health = state.health
    val score = health?.healthScore ?: 0
    val scoreColor = when {
        score >= 75 -> Success
        score >= 50 -> Warning
        else -> Danger
    }
    val cleanable = state.cleanableBytes
    val cleanableText = if (cleanable > 0) FormatUtils.bytesShort(cleanable) else "—"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF2F6BFF), Color(0xFF1D4ED8))
                )
            )
            .padding(22.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Device health", color = Color(0xFFDDE8FF), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (health == null) "Checking…" else when {
                            score >= 75 -> "Your phone is in good shape"
                            score >= 50 -> "A little maintenance recommended"
                            else -> "Your phone needs attention"
                        },
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 26.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.18f))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Cleanable: $cleanableText", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                RingProgress(
                    progress = score / 100f,
                    size = 112.dp,
                    stroke = 10.dp,
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.22f)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (health == null) "—" else "$score", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("SCORE", color = Color(0xFFDDE8FF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onQuickScan,
                    enabled = !state.scanningQuick,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BlueDeep)
                ) {
                    if (state.scanningQuick) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BlueDeep)
                        Spacer(Modifier.width(8.dp))
                        Text("Scanning…", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Smart scan", fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedButton(
                    onClick = onOpenCleaner,
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))
                ) {
                    Text("Review", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun UpdateBanner(version: String, onDownload: () -> Unit, onDismiss: () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = BlueSoft) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(BluePrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Update available", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Nabin Cleaner $version is ready to install.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            TextButton(onClick = onDownload) { Text("Get", fontWeight = FontWeight.SemiBold) }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = TextTertiary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DeviceStatusGrid(health: DeviceHealth?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            StatusTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Storage,
                label = "Storage",
                value = if (health == null) "—" else "${health.storageUsedPercent}%",
                detail = if (health == null) "Reading…" else "${FormatUtils.bytesShort(health.freeStorageBytes)} free",
                color = BluePrimary,
                bg = BlueSoft
            )
            StatusTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Memory,
                label = "RAM",
                value = if (health == null) "—" else "${health.ramUsedPercent}%",
                detail = if (health == null) "Reading…" else "${FormatUtils.bytesShort(health.usedRamBytes)} used",
                color = Color(0xFF7C3AED),
                bg = Color(0xFFF5F3FF)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            StatusTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.BatteryChargingFull,
                label = "Battery",
                value = if (health == null) "—" else "${health.batteryPercent}%",
                detail = if (health == null) "Reading…" else if (health.isCharging) "Charging • ${health.batteryHealth}" else health.batteryHealth,
                color = Success,
                bg = SuccessSoft
            )
            StatusTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Thermostat,
                label = "Temperature",
                value = if (health == null) "—" else "${"%.1f".format(health.batteryTempC)}°C",
                detail = if (health == null) "Reading…" else if (health.batteryTempC >= 40f) "Warm" else "Normal range",
                color = if ((health?.batteryTempC ?: 0f) >= 40f) Warning else Color(0xFF0891B2),
                bg = if ((health?.batteryTempC ?: 0f) >= 40f) WarningSoft else Color(0xFFECFEFF)
            )
        }
    }
}

@Composable
private fun StatusTile(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    detail: String,
    color: Color,
    bg: Color
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = CardWhite,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(detail, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun QuickActions(
    onOpenCleaner: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenOptimizer: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ActionRow(
            icon = Icons.Rounded.CleaningServices,
            title = "Smart cleaner",
            subtitle = "Junk, duplicates & large files",
            color = BluePrimary, bg = BlueSoft, onClick = onOpenCleaner
        )
        ActionRow(
            icon = Icons.Rounded.Security,
            title = "Security scan",
            subtitle = "Check apps for risky behavior",
            color = Success, bg = SuccessSoft, onClick = onOpenSecurity
        )
        ActionRow(
            icon = Icons.Rounded.Speed,
            title = "Phone optimizer",
            subtitle = "RAM, storage & battery health",
            color = Color(0xFF7C3AED), bg = Color(0xFFF5F3FF), onClick = onOpenOptimizer
        )
        ActionRow(
            icon = Icons.Rounded.PrivacyTip,
            title = "Privacy protection",
            subtitle = "Review app permissions",
            color = Color(0xFF0891B2), bg = Color(0xFFECFEFF), onClick = onOpenPrivacy
        )
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    bg: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = CardWhite,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(bg),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = color) }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextTertiary)
        }
    }
}

@Composable
private fun SecuritySummaryCard(state: DashboardUiState, onOpenSecurity: () -> Unit) {
    val risky = state.lastRiskyApps
    val lastScan = state.lastScanTime
    val (pillText, pillColor, pillBg) = when {
        lastScan == 0L -> Triple("Not scanned", TextSecondary, BlueSoft)
        risky == 0 -> Triple("No risk indicators found", Success, SuccessSoft)
        risky <= 2 -> Triple("$risky app(s) to review", Warning, WarningSoft)
        else -> Triple("$risky apps need review", Danger, DangerSoft)
    }
    val timeText = if (lastScan == 0L) "Run a security scan to check installed apps."
    else "Last scan: " + SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(lastScan))

    Surface(shape = RoundedCornerShape(20.dp), color = CardWhite, shadowElevation = 1.dp) {
        Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).background(pillBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = pillColor)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Security status", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(timeText, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                StatusPill(pillText, pillColor, pillBg)
            }
        }
    }
}
