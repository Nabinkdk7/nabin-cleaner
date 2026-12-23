package com.nabincleaner.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nabincleaner.app.data.AppSecurityReport
import com.nabincleaner.app.data.RiskLevel
import com.nabincleaner.app.ui.components.*
import com.nabincleaner.app.ui.theme.*
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    reports: List<AppSecurityReport>,
    onBack: () -> Unit,
    onRunScanHint: () -> Unit
) {
    val context = LocalContext.current
    val sorted = remember(reports) {
        reports.sortedWith(compareByDescending<AppSecurityReport> { it.dangerousPermissions.size }.thenBy { it.label.lowercase() })
    }
    val top = sorted.filter { it.dangerousPermissions.isNotEmpty() }.take(30)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Protection", fontWeight = FontWeight.SemiBold) },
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
                        IconBadge(Icons.Rounded.PrivacyTip, Color(0xFF0891B2), Color(0xFFECFEFF))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Permission review", style = MaterialTheme.typography.titleMedium)
                            Text("See which installed apps have sensitive permissions and jump straight to Android settings to adjust them.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryActionButton("Permission manager", onClick = {
                            val intents = listOf(
                                Intent("android.settings.PERMISSION_USAGE_REVIEW"),
                                Intent(Settings.ACTION_PRIVACY_SETTINGS),
                                Intent(Settings.ACTION_SETTINGS)
                            )
                            for (i in intents) { if (runCatching { context.startActivity(i) }.isSuccess) break }
                        })
                        SecondaryActionButton("Privacy settings", onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_PRIVACY_SETTINGS)) }
                                .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
                        })
                    }
                }
            }

            if (reports.isEmpty()) {
                item {
                    PremiumCard {
                        EmptyState(
                            Icons.Rounded.PrivacyTip,
                            "No permission data yet",
                            "Run a Security Scan first. Nabin Cleaner will then list apps with sensitive permissions here."
                        )
                        Spacer(Modifier.height(8.dp))
                        PrimaryActionButton("Go to Security Scan", onClick = onRunScanHint, modifier = Modifier.fillMaxWidth())
                    }
                }
            } else {
                item {
                    val counts = remember(reports) {
                        reports.flatMap { it.dangerousPermissions }
                            .groupingBy { it.label }
                            .eachCount()
                            .entries
                            .sortedByDescending { it.value }
                            .take(6)
                    }
                    PremiumCard {
                        Text("Most requested permissions", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("Sensitive permissions used by the most apps on this device.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Spacer(Modifier.height(10.dp))
                        counts.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(entry.key, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                                StatusPill("${entry.value} apps", if (entry.value >= 10) Warning else BluePrimary, if (entry.value >= 10) WarningSoft else BlueSoft)
                            }
                        }
                    }
                }
                item { SectionTitle("Apps with sensitive permissions", "Review and keep only what each app truly needs") }
                items(top, key = { it.packageName }) { report ->
                    PrivacyAppRow(report = report, onOpen = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${report.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                    })
                }
                item {
                    Text(
                        "Tip: A sensitive permission isn't always bad — but it should match the app's purpose. When in doubt, deny it and see if the app still works.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacyAppRow(report: AppSecurityReport, onOpen: () -> Unit) {
    val count = report.dangerousPermissions.size
    val (color, bg) = when {
        count >= 6 -> Danger to DangerSoft
        count >= 3 -> Warning to WarningSoft
        else -> BluePrimary to BlueSoft
    }
    Surface(shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 0.5.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(report.label, style = MaterialTheme.typography.titleMedium)
                    Text(report.packageName, style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                }
                StatusPill("$count sensitive", color, bg)
            }
            Spacer(Modifier.height(8.dp))
            val preview = report.dangerousPermissions.take(3).joinToString(", ") { it.label }
            val more = (count - min(count, 3))
            Text(
                if (more > 0) "$preview, +$more more" else preview,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) {
                Text("Manage permissions")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}
