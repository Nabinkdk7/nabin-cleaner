package com.nabincleaner.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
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
import com.nabincleaner.app.data.CleanCategory
import com.nabincleaner.app.data.JunkItem
import com.nabincleaner.app.ui.CleanerUiState
import com.nabincleaner.app.ui.DuplicatesUiState
import com.nabincleaner.app.ui.LargeFilesUiState
import com.nabincleaner.app.ui.components.*
import com.nabincleaner.app.ui.theme.*
import com.nabincleaner.app.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanerScreen(
    state: CleanerUiState,
    dupes: DuplicatesUiState,
    large: LargeFilesUiState,
    appCacheState: com.nabincleaner.app.ui.AppCacheUiState,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onToggle: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onClean: () -> Unit,
    onCleanCacheOnly: () -> Unit,
    onScanDupes: () -> Unit,
    onToggleDupe: (String, String) -> Unit,
    onDeleteDupes: () -> Unit,
    onScanLarge: () -> Unit,
    onToggleLarge: (String) -> Unit,
    onDeleteLarge: () -> Unit,
    onScanAppCaches: () -> Unit,
    grantedFolderNames: List<String>,
    onPickFolder: () -> Unit,
    onClearFolders: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Junk", "App cache", "Duplicates", "Large")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smart Cleaner", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceLight)
            )
        },
        containerColor = SurfaceLight
    ) { pad ->
        Column(modifier = Modifier.padding(pad).fillMaxSize()) {
            Surface(
                color = if (grantedFolderNames.isEmpty()) BlueSoft else SuccessSoft,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = if (grantedFolderNames.isEmpty()) BluePrimary else Success
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (grantedFolderNames.isEmpty()) "Grant a folder to scan public storage" else "${grantedFolderNames.size} folder(s) granted",
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (grantedFolderNames.isNotEmpty()) {
                            Text(
                                grantedFolderNames.joinToString(", "),
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(onClick = onPickFolder) { Text("Add") }
                    if (grantedFolderNames.isNotEmpty()) {
                        IconButton(onClick = onClearFolders) {
                            Icon(Icons.Rounded.Close, "Remove folders", tint = Danger)
                        }
                    }
                }
            }

            TabRow(
                selectedTabIndex = tab,
                containerColor = SurfaceLight,
                contentColor = BluePrimary
            ) {
                tabs.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, maxLines = 1) })
                }
            }
            when (tab) {
                0 -> JunkTab(state, onScan, onToggle, onSelectAll, onClean, onCleanCacheOnly)
                1 -> AppCacheTab(appCacheState, onScanAppCaches)
                2 -> DuplicatesTab(dupes, onScanDupes, onToggleDupe, onDeleteDupes)
                3 -> LargeFilesTab(large, onScanLarge, onToggleLarge, onDeleteLarge)
            }
        }
    }
}

@Composable
private fun JunkTab(
    state: CleanerUiState,
    onScan: () -> Unit,
    onToggle: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onClean: () -> Unit,
    onCleanCacheOnly: () -> Unit
) {
    val context = LocalContext.current
    val result = state.result
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PremiumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.CleaningServices, BluePrimary, BlueSoft)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Scan for cleanable files", style = MaterialTheme.typography.titleMedium)
                        Text("Finds app cache, temp files, logs, thumbnails and empty folders you can safely review.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (state.scanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(6.dp), color = BluePrimary, trackColor = BlueSoft)
                    Spacer(Modifier.height(10.dp))
                    Text(state.progress.ifBlank { "Scanning…" }, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryActionButton("Scan now", onClick = onScan, modifier = Modifier.weight(1f), icon = Icons.Rounded.Search)
                        SecondaryActionButton("Clear Nabin cache", onClick = onCleanCacheOnly, enabled = !state.cleaning)
                    }
                }
                if (state.lastCleanedBytes > 0 && !state.scanning) {
                    Spacer(Modifier.height(10.dp))
                    Text("Last cleanup freed ${FormatUtils.bytesShort(state.lastCleanedBytes)}.", color = Success, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (result != null) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Found ${result.items.size} items", "${FormatUtils.bytesShort(result.totalBytes)} total • ${FormatUtils.bytesShort(result.selectedBytes)} selected")
                    TextButton(onClick = { onSelectAll(result.selectedCount != result.items.size) }) {
                        Text(if (result.selectedCount == result.items.size) "Unselect all" else "Select all")
                    }
                }
            }

            val grouped = result.items.groupBy { it.category }
            grouped.forEach { (category, categoryItems) ->
                item {
                    Text(category.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(top = 4.dp))
                    Text("${categoryItems.size} items • ${FormatUtils.bytesShort(categoryItems.sumOf { it.sizeBytes })}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                items(categoryItems, key = { it.id }) { item ->
                    JunkRow(item = item, onToggle = { onToggle(item.id) })
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                PrimaryActionButton(
                    text = if (state.cleaning) "Cleaning…" else "Clean selected (${FormatUtils.bytesShort(result.selectedBytes)})",
                    onClick = onClean,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.cleaning && result.selectedCount > 0,
                    icon = Icons.Rounded.DeleteSweep
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Only selected files will be deleted. System and personal files are not touched without your choice.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                SecondaryActionButton(
                    text = "Open system storage settings",
                    onClick = {
                        val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (!state.scanning) {
            item {
                PremiumCard {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "Ready to scan",
                        message = "Run a scan to see cleanable files. You'll review everything before anything is deleted."
                    )
                }
            }
        }
    }
}

private fun prettyPath(path: String): String =
    if (path.startsWith("content://")) {
        val decoded = Uri.decode(path)
        decoded.substringAfterLast("document/").ifBlank { decoded }
    } else path

@Composable
private fun JunkRow(item: JunkItem, onToggle: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 0.5.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = item.selected, onCheckedChange = { onToggle() })
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(prettyPath(item.path), style = MaterialTheme.typography.labelMedium, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Text(FormatUtils.bytesShort(item.sizeBytes), style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AppCacheTab(
    state: com.nabincleaner.app.ui.AppCacheUiState,
    onScan: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PremiumCard {
                Text("App cache analysis", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Reads real cache sizes reported by Android for apps you installed. Clearing another app's cache requires Android's own storage settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                if (!state.hasUsageAccess) {
                    Text(
                        "Grant Usage access to read app cache sizes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Warning
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryActionButton("Open Usage access settings", onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                                .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
                        }, modifier = Modifier.weight(1f))
                        SecondaryActionButton("Check again", onClick = onScan)
                    }
                } else {
                    PrimaryActionButton("Scan app caches", onClick = onScan, icon = Icons.Rounded.Analytics)
                }
                if (state.scanning) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = BluePrimary, trackColor = BlueSoft)
                }
                state.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Danger, style = MaterialTheme.typography.bodyMedium)
                }
                if (state.totalBytes > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text("Total reported cache: ${FormatUtils.bytesShort(state.totalBytes)}", color = BluePrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        items(state.apps, key = { it.packageName }) { app ->
            Surface(shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 0.5.dp) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, color = TextTertiary, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(FormatUtils.bytesShort(app.cacheBytes), color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = {
                            val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package:${app.packageName}")
                            }
                            runCatching { context.startActivity(i) }
                        }) { Text("Clear in settings") }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicatesTab(
    state: DuplicatesUiState,
    onScan: () -> Unit,
    onToggle: (String, String) -> Unit,
    onDelete: () -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PremiumCard {
                Text("Duplicate files", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Finds files with identical content in your accessible folders (Downloads, Pictures, Documents, etc.). You choose which copies to remove.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(14.dp))
                if (state.scanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = BluePrimary, trackColor = BlueSoft)
                    Spacer(Modifier.height(8.dp))
                    Text(state.progress, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                } else {
                    PrimaryActionButton("Scan for duplicates", onClick = onScan, icon = Icons.Rounded.ContentCopy)
                }
                if (state.reclaimedBytes > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text("Freed ${FormatUtils.bytesShort(state.reclaimedBytes)}.", color = Success, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (!state.scanning && state.groups.isEmpty()) {
            item { PremiumCard { EmptyState(Icons.Rounded.ContentCopy, "No duplicates scanned yet", "Scan to find duplicate files. Original files are kept unless you select them.") } }
        }

        state.groups.forEach { group ->
            item {
                PremiumCard {
                    Text("${group.files.size} identical files • ${FormatUtils.bytesShort(group.sizeBytes)} each", style = MaterialTheme.typography.titleMedium)
                    Text("Reclaimable: ${FormatUtils.bytesShort(group.reclaimableBytes)}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    group.files.forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Checkbox(checked = f.selected, onCheckedChange = { onToggle(group.hash, f.path) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = TextPrimary)
                                Text(prettyPath(f.path), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                            }
                        }
                    }
                }
            }
        }

        if (state.groups.isNotEmpty()) {
            val selectedCount = state.groups.sumOf { g -> g.files.count { it.selected } }
            item {
                PrimaryActionButton(
                    text = if (state.cleaning) "Deleting…" else "Delete selected copies ($selectedCount)",
                    onClick = onDelete,
                    enabled = !state.cleaning && selectedCount > 0,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Delete
                )
            }
        }
    }
}

@Composable
private fun LargeFilesTab(
    state: LargeFilesUiState,
    onScan: () -> Unit,
    onToggle: (String) -> Unit,
    onDelete: () -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PremiumCard {
                Text("Large files", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Finds files over 25 MB in accessible folders so you can decide what to keep.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(14.dp))
                if (state.scanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = BluePrimary, trackColor = BlueSoft)
                    Spacer(Modifier.height(8.dp))
                    Text(state.progress, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                } else {
                    PrimaryActionButton("Scan for large files", onClick = onScan, icon = Icons.Rounded.FolderOpen)
                }
                if (state.reclaimedBytes > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text("Freed ${FormatUtils.bytesShort(state.reclaimedBytes)}.", color = Success, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (!state.scanning && state.files.isEmpty()) {
            item { PremiumCard { EmptyState(Icons.Rounded.InsertDriveFile, "No large files scanned yet", "Scan to find large files. Nothing is deleted until you confirm.") } }
        }
        items(state.files, key = { it.path }) { f ->
            Surface(shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 0.5.dp) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = f.selected, onCheckedChange = { onToggle(f.path) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(f.name, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(prettyPath(f.path), color = TextTertiary, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(FormatUtils.bytesShort(f.sizeBytes), fontWeight = FontWeight.SemiBold, color = TextPrimary)
                }
            }
        }
        if (state.files.any { it.selected }) {
            item {
                val count = state.files.count { it.selected }
                val size = state.files.filter { it.selected }.sumOf { it.sizeBytes }
                PrimaryActionButton(
                    text = if (state.deleting) "Deleting…" else "Delete selected ($count • ${FormatUtils.bytesShort(size)})",
                    onClick = onDelete,
                    enabled = !state.deleting,
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Delete
                )
            }
        }
    }
}
