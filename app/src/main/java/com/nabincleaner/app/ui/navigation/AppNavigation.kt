package com.nabincleaner.app.ui.navigation

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nabincleaner.app.ui.MainViewModel
import com.nabincleaner.app.ui.components.AppScaffold
import com.nabincleaner.app.ui.screens.*

object Routes {
    const val DASHBOARD = "dashboard"
    const val CLEANER = "cleaner"
    const val SECURITY = "security"
    const val OPTIMIZER = "optimizer"
    const val PRIVACY = "privacy"
    const val MAINTENANCE = "maintenance"
}

@Composable
fun AppNavigation(viewModel: MainViewModel = viewModel()) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.DASHBOARD

    val dashboard by viewModel.dashboard.collectAsState()
    val cleaner by viewModel.cleanerState.collectAsState()
    val dupes by viewModel.duplicatesState.collectAsState()
    val large by viewModel.largeFilesState.collectAsState()
    val security by viewModel.securityState.collectAsState()
    val appCache by viewModel.appCacheState.collectAsState()
    val grantedFolders by viewModel.grantedFolders.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val autoMaintenance by viewModel.autoMaintenance.collectAsState()
    val autoCleanCache by viewModel.autoCleanCache.collectAsState()
    val remindersEnabled by viewModel.remindersEnabled.collectAsState()
    val lastScanTime by viewModel.lastScanTime.collectAsState()
    val lastCleanBytes by viewModel.lastCleanBytes.collectAsState()
    val lastRiskyApps by viewModel.lastRiskyApps.collectAsState()

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val taken = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }.isSuccess
            if (!taken) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.addGrantedFolder(uri)
        }
    }

    AppScaffold(currentRoute = currentRoute, navController = nav) {
        NavHost(navController = nav, startDestination = Routes.DASHBOARD) {

            composable(Routes.DASHBOARD) {
                LaunchedEffect(Unit) { viewModel.refreshDashboard() }
                DashboardScreen(
                    state = dashboard,
                    update = if (updateState.dismissed) null else updateState.update,
                    onQuickScan = { viewModel.quickScan() },
                    onOpenCleaner = { nav.navigate(Routes.CLEANER) },
                    onOpenSecurity = { nav.navigate(Routes.SECURITY) },
                    onOpenOptimizer = { nav.navigate(Routes.OPTIMIZER) },
                    onOpenPrivacy = { nav.navigate(Routes.PRIVACY) },
                    onDownloadUpdate = {
                        updateState.update?.let { info ->
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, android.net.Uri.parse(info.releaseUrl))
                                )
                            }
                        }
                    },
                    onDismissUpdate = { viewModel.dismissUpdate() }
                )
            }

            composable(Routes.CLEANER) {
                CleanerScreen(
                    state = cleaner,
                    dupes = dupes,
                    large = large,
                    appCacheState = appCache,
                    onBack = { nav.popBackStack() },
                    onScan = { viewModel.scanJunk() },
                    onToggle = { viewModel.toggleJunkItem(it) },
                    onSelectAll = { viewModel.setAllJunkSelected(it) },
                    onClean = { viewModel.cleanSelected() },
                    onCleanCacheOnly = { viewModel.cleanOwnCacheOnly() },
                    onScanDupes = { viewModel.scanDuplicates() },
                    onToggleDupe = { h, p -> viewModel.toggleDuplicate(h, p) },
                    onDeleteDupes = { viewModel.deleteSelectedDuplicates() },
                    onScanLarge = { viewModel.scanLargeFiles() },
                    onToggleLarge = { viewModel.toggleLargeFile(it) },
                    onDeleteLarge = { viewModel.deleteSelectedLargeFiles() },
                    onScanAppCaches = { viewModel.scanAppCaches() },
                    grantedFolderNames = grantedFolders.map { uri ->
                        val treeId = runCatching {
                            android.provider.DocumentsContract.getTreeDocumentId(uri)
                        }.getOrNull()
                        treeId?.substringAfter(':')?.ifBlank { treeId } ?: (uri.lastPathSegment ?: "Folder")
                    },
                    onPickFolder = { folderPicker.launch(null) },
                    onClearFolders = { viewModel.clearGrantedFolders() }
                )
            }

            composable(Routes.SECURITY) {
                SecurityScreen(
                    state = security,
                    onBack = { nav.popBackStack() },
                    onScan = { viewModel.runSecurityScan() },
                    onSelect = { viewModel.selectSecurityReport(it) }
                )
            }

            composable(Routes.OPTIMIZER) {
                LaunchedEffect(Unit) { viewModel.refreshDashboard() }
                OptimizerScreen(
                    health = dashboard.health,
                    onBack = { nav.popBackStack() },
                    onRefresh = { viewModel.refreshDashboard() }
                )
            }

            composable(Routes.PRIVACY) {
                PrivacyScreen(
                    reports = security.reports,
                    onBack = { nav.popBackStack() },
                    onRunScanHint = { nav.navigate(Routes.SECURITY) }
                )
            }

            composable(Routes.MAINTENANCE) {
                MaintenanceScreen(
                    autoMaintenance = autoMaintenance,
                    autoCleanCache = autoCleanCache,
                    remindersEnabled = remindersEnabled,
                    lastRiskyApps = lastRiskyApps,
                    lastScanTime = lastScanTime,
                    lastCleanBytes = lastCleanBytes,
                    onBack = { nav.popBackStack() },
                    onAutoMaintenance = { viewModel.setAutoMaintenance(it) },
                    onAutoCleanCache = { viewModel.setAutoCleanCache(it) },
                    onReminders = { viewModel.setRemindersEnabled(it) },
                    onRunNow = { viewModel.runMaintenanceNow() },
                    onOpenHealth = { nav.navigate(Routes.OPTIMIZER) },
                    onOpenSecurity = { nav.navigate(Routes.SECURITY) },
                    onOpenPrivacy = { nav.navigate(Routes.PRIVACY) }
                )
            }
        }
    }
}
