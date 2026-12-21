package com.nabincleaner.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nabincleaner.app.data.DeviceHealth
import com.nabincleaner.app.ui.components.*
import com.nabincleaner.app.ui.theme.*
import com.nabincleaner.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptimizerScreen(
    health: DeviceHealth?,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Phone Optimizer", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
                actions = { IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceLight)
            )
        },
        containerColor = SurfaceLight
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RingProgress(
                            progress = (health?.healthScore ?: 0) / 100f,
                            size = 96.dp,
                            stroke = 9.dp,
                            color = BluePrimary,
                            trackColor = BlueSoft
                        ) {
                            Text("${health?.healthScore ?: 0}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text("Overall health score", style = MaterialTheme.typography.titleLarge)
                            Text(
                                if (health == null) "Reading device status…" else when {
                                    health.healthScore >= 75 -> "Everything looks good. Keep it up."
                                    health.healthScore >= 50 -> "Some areas could use attention."
                                    else -> "Storage or memory pressure is high."
                                },
                                style = MaterialTheme.typography.bodyMedium, color = TextSecondary
                            )
                        }
                    }
                }
            }

            item { SectionTitle("Live metrics", "Real-time device information") }

            item {
                PremiumCard {
                    MetricBar("Storage used", if (health == null) "—" else "${health.storageUsedPercent}% • ${FormatUtils.bytesShort(health.usedStorageBytes)} of ${FormatUtils.bytesShort(health.totalStorageBytes)}", (health?.storageUsedPercent ?: 0) / 100f, BluePrimary)
                    Spacer(Modifier.height(16.dp))
                    MetricBar("RAM used", if (health == null) "—" else "${health.ramUsedPercent}% • ${FormatUtils.bytesShort(health.usedRamBytes)} of ${FormatUtils.bytesShort(health.totalRamBytes)}", (health?.ramUsedPercent ?: 0) / 100f, Color(0xFF7C3AED))
                    Spacer(Modifier.height(16.dp))
                    MetricBar("Battery level", if (health == null) "—" else "${health.batteryPercent}%${if (health.isCharging) " • Charging" else ""}", (health?.batteryPercent ?: 0) / 100f, Success)
                }
            }

            item {
                PremiumCard {
                    InfoRow(Icons.Rounded.PhoneAndroid, "Device", health?.deviceModel ?: "—")
                    InfoRow(Icons.Rounded.Info, "System", health?.androidVersion ?: "—")
                    InfoRow(Icons.Rounded.BatteryStd, "Battery health", health?.batteryHealth ?: "—")
                    InfoRow(Icons.Rounded.Thermostat, "Battery temperature", if (health == null) "—" else "${"%.1f".format(health.batteryTempC)} °C")
                    InfoRow(Icons.Rounded.Storage, "Free storage", if (health == null) "—" else FormatUtils.bytesShort(health.freeStorageBytes))
                }
            }

            item { SectionTitle("Recommendations", "Practical actions you can take") }

            item {
                PremiumCard {
                    val tips = buildTips(health)
                    tips.forEach { tip -> Recommendation(tip) }
                }
            }

            item { SectionTitle("System shortcuts") }
            item {
                PremiumCard {
                    ShortcutButton("Battery settings", Icons.Rounded.BatteryChargingFull) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
                            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
                    }
                    ShortcutButton("Storage settings", Icons.Rounded.Storage) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                    }
                    ShortcutButton("App management", Icons.Rounded.Apps) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_SETTINGS)) }
                    }
                    ShortcutButton("All system settings", Icons.Rounded.Settings) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = BluePrimary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Recommendation(text: String) {
    Row(modifier = Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = BluePrimary, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
private fun ShortcutButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Icon(icon, contentDescription = null, tint = BluePrimary)
        Spacer(Modifier.width(10.dp))
        Text(label, modifier = Modifier.weight(1f), color = TextPrimary)
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextTertiary)
    }
}

private fun buildTips(health: DeviceHealth?): List<String> {
    if (health == null) return listOf("Refresh to load device metrics and personalized tips.")
    val tips = mutableListOf<String>()
    if (health.storageUsedPercent >= 85) tips += "Storage is ${health.storageUsedPercent}% full. Remove large or duplicate files and clear cache."
    if (health.ramUsedPercent >= 85) tips += "RAM usage is high. Close unused apps and restart your device if it feels slow."
    if (health.batteryPercent <= 20 && !health.isCharging) tips += "Battery is low. Enable Battery Saver to extend usage."
    if (health.batteryTempC >= 40f) tips += "Battery temperature is warm (${String.format("%.1f", health.batteryTempC)}°C). Avoid charging while gaming and remove the case if needed."
    if (health.healthScore >= 75) tips += "Your device is in good shape. Run a smart scan weekly to keep it that way."
    tips += "Restart your phone occasionally to clear temporary system state."
    tips += "Keep Android and apps updated for performance and security fixes."
    return tips.distinct().take(5)
}
