package com.nabincleaner.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nabincleaner.app.data.AppSecurityReport
import com.nabincleaner.app.data.RiskLevel
import com.nabincleaner.app.ui.SecurityUiState
import com.nabincleaner.app.ui.components.*
import com.nabincleaner.app.ui.theme.*
import com.nabincleaner.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityScreen(
    state: SecurityUiState,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onSelect: (AppSecurityReport?) -> Unit
) {
    val selected = state.selected
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selected == null) "Security Scan" else "App report", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = { if (selected != null) onSelect(null) else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceLight)
            )
        },
        containerColor = SurfaceLight
    ) { pad ->
        if (selected != null) {
            AppSecurityDetail(report = selected, modifier = Modifier.padding(pad))
        } else {
            SecurityList(state = state, onScan = onScan, onSelect = onSelect, modifier = Modifier.padding(pad))
        }
    }
}

@Composable
private fun SecurityList(
    state: SecurityUiState,
    onScan: () -> Unit,
    onSelect: (AppSecurityReport) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PremiumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.Security, BluePrimary, BlueSoft)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Scan installed apps", style = MaterialTheme.typography.titleMedium)
                        Text("Checks permissions, install source, and common risk indicators. This helps you spot apps that need review.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (state.scanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = BluePrimary, trackColor = BlueSoft)
                    Spacer(Modifier.height(8.dp))
                    Text(state.progress.ifBlank { "Scanning…" }, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                } else {
                    PrimaryActionButton("Run security scan", onClick = onScan, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Shield)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Note: Nabin Cleaner uses on-device checks for risk indicators. It cannot guarantee that an app is safe or detect every threat.",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary
                )
            }
        }

        state.summary?.let { s ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryMini("Scanned", s.totalApps.toString(), BluePrimary, BlueSoft, Modifier.weight(1f))
                    SummaryMini("Need review", s.riskyApps.toString(), if (s.riskyApps > 0) Warning else Success, if (s.riskyApps > 0) WarningSoft else SuccessSoft, Modifier.weight(1f))
                    SummaryMini("High risk", s.highRiskApps.toString(), if (s.highRiskApps > 0) Danger else Success, if (s.highRiskApps > 0) DangerSoft else SuccessSoft, Modifier.weight(1f))
                }
            }
        }

        if (state.reports.isNotEmpty()) {
            val risky = state.reports.filter { it.riskLevel == RiskLevel.HIGH || it.riskLevel == RiskLevel.MEDIUM }
            val safe = state.reports.filter { it.riskLevel == RiskLevel.LOW || it.riskLevel == RiskLevel.SAFE }
            if (risky.isNotEmpty()) {
                item { SectionTitle("Apps to review", "These apps have risk indicators worth checking") }
                items(risky, key = { it.packageName }) { report ->
                    AppReportRow(report = report, onClick = { onSelect(report) })
                }
            }
            if (safe.isNotEmpty()) {
                item { SectionTitle("Other apps", "No major warning signs detected by this scan") }
                items(safe, key = { it.packageName }) { report ->
                    AppReportRow(report = report, onClick = { onSelect(report) })
                }
            }
        } else if (!state.scanning) {
            item { PremiumCard { EmptyState(Icons.Rounded.Shield, "No scan yet", "Run a scan to analyze installed apps and permissions.") } }
        }
    }
}

@Composable
private fun SummaryMini(label: String, value: String, color: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}

@Composable
private fun AppReportRow(report: AppSecurityReport, onClick: () -> Unit) {
    val (color, bg) = riskColor(report.riskLevel)
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 0.5.dp) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).background(bg, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Android, contentDescription = null, tint = color) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(report.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(report.packageName, style = MaterialTheme.typography.labelMedium, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(report.riskLevel.label, color, bg)
        }
    }
}

@Composable
private fun AppSecurityDetail(report: AppSecurityReport, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val (color, bg) = riskColor(report.riskLevel)
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PremiumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).background(bg, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Android, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(report.label, style = MaterialTheme.typography.headlineSmall)
                        Text(report.packageName, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(report.riskLevel.label, color, bg)
                    if (report.isSystemApp) StatusPill("System app", TextSecondary, BlueSoft)
                }
                Spacer(Modifier.height(12.dp))
                Text("Version: ${report.versionName ?: "Unknown"}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("Installer: ${report.installer ?: "Unknown"}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("Risk score: ${report.riskScore}/100 (indicator-based)", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
        item { SectionTitle("Findings", "What this scan noticed") }
        items(report.findings) { f ->
            val (fc, fbg) = riskColor(f.severity)
            Surface(shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 0.5.dp) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusPill(f.severity.label, fc, fbg)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(f.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        }
        item { SectionTitle("Sensitive permissions", "Permissions that can affect privacy or security") }
        if (report.dangerousPermissions.isEmpty()) {
            item { PremiumCard { Text("No sensitive permissions requested.", color = TextSecondary) } }
        } else {
            items(report.dangerousPermissions) { p ->
                Surface(shape = RoundedCornerShape(14.dp), color = CardWhite, shadowElevation = 0.5.dp) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(p.label, style = MaterialTheme.typography.titleMedium)
                        Text(p.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }
        item {
            SectionTitle("Recommendations")
            Spacer(Modifier.height(8.dp))
            PremiumCard {
                Recommendation("Review permissions and disable anything the app doesn't need.")
                Recommendation("If you don't recognize this app or don't use it, uninstall it.")
                Recommendation("Prefer installing apps from trusted sources like Google Play.")
                Recommendation("Keep apps updated to receive security fixes.")
            }
            Spacer(Modifier.height(12.dp))
            PrimaryActionButton("Open app info & permissions", onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${report.packageName}")
                }
                runCatching { context.startActivity(intent) }
            }, modifier = Modifier.fillMaxWidth(), icon = Icons.Rounded.Settings)
            Spacer(Modifier.height(10.dp))
            SecondaryActionButton("Uninstall / manage app", onClick = {
                val intent = Intent(Intent.ACTION_DELETE).apply { data = Uri.parse("package:${report.packageName}") }
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { data = Uri.parse("package:${report.packageName}") }
                runCatching { context.startActivity(intent) }.onFailure { runCatching { context.startActivity(fallback) } }
            }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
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
