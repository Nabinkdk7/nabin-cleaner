package com.nabincleaner.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nabincleaner.app.ui.components.*
import com.nabincleaner.app.ui.theme.*
import com.nabincleaner.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintenanceScreen(
    autoMaintenance: Boolean,
    autoCleanCache: Boolean,
    remindersEnabled: Boolean,
    lastRiskyApps: Int,
    lastScanTime: Long,
    lastCleanBytes: Long,
    onBack: () -> Unit,
    onAutoMaintenance: (Boolean) -> Unit,
    onAutoCleanCache: (Boolean) -> Unit,
    onReminders: (Boolean) -> Unit,
    onRunNow: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Automatic Maintenance", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceLight)
            )
        },
        containerColor = SurfaceLight
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Schedule, BluePrimary, BlueSoft)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Scheduled maintenance", style = MaterialTheme.typography.titleMedium)
                            Text("Runs a background storage and app analysis every 12 hours when your device isn't low on battery.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = "Enable automatic maintenance",
                        subtitle = "Schedule background scans",
                        checked = autoMaintenance,
                        onCheckedChange = {
                            onAutoMaintenance(it)
                            if (it) requestNotificationsIfNeeded()
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    ToggleRow(
                        title = "Auto-clear Nabin Cleaner's own cache",
                        subtitle = "Only clears files owned by this app",
                        checked = autoCleanCache,
                        onCheckedChange = onAutoCleanCache
                    )
                    Spacer(Modifier.height(4.dp))
                    ToggleRow(
                        title = "Maintenance reminders",
                        subtitle = "Notify when something needs attention",
                        checked = remindersEnabled,
                        onCheckedChange = {
                            onReminders(it)
                            if (it) requestNotificationsIfNeeded()
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryActionButton("Run maintenance now", onClick = onRunNow, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow)
                }
            }

            item { SectionTitle("Last results", "Information from the most recent scans") }
            item {
                PremiumCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Last security scan", color = TextSecondary)
                        Text(
                            if (lastScanTime == 0L) "Never" else java.text.SimpleDateFormat("MMM d • h:mm a", java.util.Locale.getDefault()).format(java.util.Date(lastScanTime)),
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Apps needing review", color = TextSecondary)
                        Text("$lastRiskyApps", fontWeight = FontWeight.SemiBold, color = if (lastRiskyApps > 0) Warning else Success)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Last cleanup", color = TextSecondary)
                        Text(FormatUtils.bytesShort(lastCleanBytes), fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    }
                }
            }

            item { SectionTitle("Explore features") }
            item {
                SecondaryActionButton("Device health & optimizer", onClick = onOpenHealth, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryActionButton("Security scanner", onClick = onOpenSecurity, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryActionButton("Privacy protection", onClick = onOpenPrivacy, modifier = Modifier.fillMaxWidth())
            }

            item {
                Text(
                    "Automatic mode never deletes personal files. It only analyzes storage/apps and, if you enable it, clears this app's own cache. All other cleanup requires your confirmation.",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
