package com.nabincleaner.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nabincleaner.app.data.*
import com.nabincleaner.app.util.FormatUtils
import com.nabincleaner.app.util.UpdateNotifier
import com.nabincleaner.app.worker.MaintenanceScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CleanerUiState(
    val scanning: Boolean = false,
    val progress: String = "",
    val result: JunkScanResult? = null,
    val cleaning: Boolean = false,
    val lastCleanedBytes: Long = 0L,
    val error: String? = null
)

data class DuplicatesUiState(
    val scanning: Boolean = false,
    val progress: String = "",
    val groups: List<DuplicateGroup> = emptyList(),
    val cleaning: Boolean = false,
    val reclaimedBytes: Long = 0L
)

data class LargeFilesUiState(
    val scanning: Boolean = false,
    val progress: String = "",
    val files: List<LargeFileItem> = emptyList(),
    val deleting: Boolean = false,
    val reclaimedBytes: Long = 0L
)

data class SecurityUiState(
    val scanning: Boolean = false,
    val progress: String = "",
    val reports: List<AppSecurityReport> = emptyList(),
    val summary: ScanSummary? = null,
    val selected: AppSecurityReport? = null
)

data class DashboardUiState(
    val health: DeviceHealth? = null,
    val cleanableBytes: Long = 0L,
    val lastCleanBytes: Long = 0L,
    val lastScanTime: Long = 0L,
    val lastRiskyApps: Int = 0,
    val scanningQuick: Boolean = false
)

data class AppCacheUiState(
    val hasUsageAccess: Boolean = false,
    val scanning: Boolean = false,
    val apps: List<AppCacheInfo> = emptyList(),
    val totalBytes: Long = 0L,
    val error: String? = null
)

data class UpdateUiState(
    val checking: Boolean = false,
    val update: UpdateInfo? = null,
    val dismissed: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val cleaner = CleanerRepository(app)
    private val security = SecurityScanner(app)
    private val device = DeviceRepository(app)
    private val prefs = PreferencesRepository(app)
    private val appCaches = AppCacheRepository(app)
    private val safFiles = SafFileRepository(app)
    private val updates = UpdateRepository()

    private val _dashboard = MutableStateFlow(DashboardUiState())
    val dashboard: StateFlow<DashboardUiState> = _dashboard.asStateFlow()

    private val _cleaner = MutableStateFlow(CleanerUiState())
    val cleanerState: StateFlow<CleanerUiState> = _cleaner.asStateFlow()

    private val _dupes = MutableStateFlow(DuplicatesUiState())
    val duplicatesState: StateFlow<DuplicatesUiState> = _dupes.asStateFlow()

    private val _large = MutableStateFlow(LargeFilesUiState())
    val largeFilesState: StateFlow<LargeFilesUiState> = _large.asStateFlow()

    private val _security = MutableStateFlow(SecurityUiState())
    val securityState: StateFlow<SecurityUiState> = _security.asStateFlow()

    private val _appCache = MutableStateFlow(AppCacheUiState(hasUsageAccess = appCaches.hasUsageAccess()))
    val appCacheState: StateFlow<AppCacheUiState> = _appCache.asStateFlow()

    private val _grantedFolders = MutableStateFlow<List<Uri>>(emptyList())
    val grantedFolders: StateFlow<List<Uri>> = _grantedFolders.asStateFlow()

    private val _update = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _update.asStateFlow()

    val autoMaintenance = prefs.autoMaintenance.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val autoCleanCache = prefs.autoCleanCache.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val remindersEnabled = prefs.remindersEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val lastScanTime = prefs.lastScanTime.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val lastCleanBytes = prefs.lastCleanBytes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val lastRiskyApps = prefs.lastRiskyApps.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var cleanJob: Job? = null

    init {
        refreshDashboard()
        observePrefs()
        loadGrantedFolders()
        checkForUpdate(notify = true)
    }

    /** Checks GitHub releases for a newer version; optionally notifies once per version. */
    fun checkForUpdate(notify: Boolean = false) {
        if (_update.value.checking) return
        viewModelScope.launch {
            _update.update { it.copy(checking = true) }
            val info = runCatching { updates.checkForUpdate() }.getOrNull()
            _update.update { it.copy(checking = false, update = info, dismissed = false) }
            if (notify && info != null) {
                val alreadyNotified = runCatching { prefs.lastNotifiedVersion.first() }.getOrDefault("")
                if (alreadyNotified != info.versionName) {
                    UpdateNotifier.notify(getApplication(), info)
                    prefs.setLastNotifiedVersion(info.versionName)
                }
            }
        }
    }

    fun dismissUpdate() {
        _update.update { it.copy(dismissed = true) }
    }

    private fun observePrefs() {
        viewModelScope.launch {
            combine(prefs.lastCleanBytes, prefs.lastScanTime, prefs.lastRiskyApps, prefs.lastCleanableBytes) { cb, st, risky, cleanable ->
                Quad(cb, st, risky, cleanable)
            }.collect { (cb, st, risky, cleanable) ->
                _dashboard.update { it.copy(lastCleanBytes = cb, lastScanTime = st, lastRiskyApps = risky, cleanableBytes = cleanable) }
            }
        }
    }

    private data class Quad<A,B,C,D>(val a:A,val b:B,val c:C,val d:D)

    private fun loadGrantedFolders() {
        viewModelScope.launch {
            prefs.grantedFolders.collect { saved ->
                _grantedFolders.value = saved.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
            }
        }
    }

    fun addGrantedFolder(uri: Uri) {
        val updated = (_grantedFolders.value + uri).distinct()
        _grantedFolders.value = updated
        viewModelScope.launch { prefs.saveGrantedFolders(updated.map { it.toString() }.toSet()) }
    }

    fun removeGrantedFolder(uri: Uri) {
        val updated = _grantedFolders.value - uri
        _grantedFolders.value = updated
        viewModelScope.launch { prefs.saveGrantedFolders(updated.map { it.toString() }.toSet()) }
    }

    fun clearGrantedFolders() {
        _grantedFolders.value = emptyList()
        viewModelScope.launch { prefs.saveGrantedFolders(emptySet()) }
    }

    fun refreshDashboard() {
        viewModelScope.launch {
            val health = runCatching { device.getDeviceHealth() }.getOrNull()
            _dashboard.update { it.copy(health = health) }
        }
    }

    fun quickScan() {
        if (_dashboard.value.scanningQuick) return
        viewModelScope.launch {
            _dashboard.update { it.copy(scanningQuick = true) }
            val health = runCatching { device.getDeviceHealth() }.getOrNull()
            val junk = runCatching {
                val base = cleaner.scanJunk()
                val extra = scanGrantedFoldersForJunk()
                base.copy(
                    items = (base.items + extra).sortedByDescending { it.sizeBytes },
                    totalBytes = base.totalBytes + extra.sumOf { it.sizeBytes }
                )
            }.getOrNull()
            if (junk != null) {
                prefs.recordCleanable(junk.totalBytes)
                _cleaner.update { it.copy(result = junk, progress = "", scanning = false) }
            }
            _dashboard.update { it.copy(health = health, scanningQuick = false, cleanableBytes = junk?.totalBytes ?: it.cleanableBytes) }
        }
    }

    fun scanJunk() {
        if (_cleaner.value.scanning) return
        cleanJob?.cancel()
        cleanJob = viewModelScope.launch {
            _cleaner.update { it.copy(scanning = true, progress = "Starting scan…", error = null) }
            try {
                val base = cleaner.scanJunk { msg -> _cleaner.update { s -> s.copy(progress = msg) } }
                val safJunk = scanGrantedFoldersForJunk()
                val allItems = (base.items + safJunk).sortedByDescending { it.sizeBytes }
                val result = base.copy(
                    items = allItems,
                    totalBytes = allItems.sumOf { it.sizeBytes }
                )
                prefs.recordCleanable(result.totalBytes)
                _cleaner.update { it.copy(scanning = false, result = result, progress = "") }
                _dashboard.update { it.copy(cleanableBytes = result.totalBytes) }
            } catch (e: Exception) {
                _cleaner.update { it.copy(scanning = false, error = e.message ?: "Scan failed") }
            }
        }
    }

    /**
     * Looks inside folders the user granted via SAF for temporary/log files.
     * Read/write access comes from the persisted URI permission, so no broad storage permission is needed.
     */
    private suspend fun scanGrantedFoldersForJunk(): List<JunkItem> {
        val granted = grantedFolders.value
        if (granted.isEmpty()) return emptyList()
        _cleaner.update { it.copy(progress = "Scanning granted folders…") }
        val files = safFiles.listFiles(granted, minBytes = 1) { msg ->
            _cleaner.update { it.copy(progress = msg) }
        }
        return files.filter { f ->
            val name = f.displayName.lowercase()
            com.nabincleaner.app.util.StorageUtils.isProbablyTemp(name) ||
                name.endsWith(".log") || name.endsWith(".apk.bak")
        }.map { f ->
            JunkItem(
                id = "SAF|${f.uri}",
                path = f.uri.toString(),
                name = f.displayName,
                sizeBytes = f.sizeBytes,
                category = if (f.displayName.lowercase().endsWith(".log")) CleanCategory.LOG_FILES else CleanCategory.TEMP_FILES,
                selected = true
            )
        }
    }

    fun toggleJunkItem(id: String) {
        _cleaner.update { state ->
            val r = state.result ?: return@update state
            val updated = r.items.map { if (it.id == id) it.copy(selected = !it.selected) else it }
            state.copy(result = r.copy(items = updated))
        }
    }

    fun setAllJunkSelected(selected: Boolean) {
        _cleaner.update { state ->
            val r = state.result ?: return@update state
            state.copy(result = r.copy(items = r.items.map { it.copy(selected = selected) }))
        }
    }

    fun cleanSelected() {
        val r = _cleaner.value.result ?: return
        val selected = r.items.filter { it.selected }
        if (selected.isEmpty() || _cleaner.value.cleaning) return
        viewModelScope.launch {
            _cleaner.update { it.copy(cleaning = true, progress = "Cleaning…") }
            val safSelected = selected.filter { it.path.startsWith("content://") }
            val fileSelected = selected.filterNot { it.path.startsWith("content://") }
            val (_, freedFiles) = cleaner.deleteItems(fileSelected)
            val (_, freedSaf) = safFiles.delete(
                safSelected.mapNotNull { runCatching { Uri.parse(it.path) }.getOrNull() }
            )
            val freed = freedFiles + freedSaf
            prefs.recordClean(freed)
            // Keep unselected items, and selected file items that still exist (failed deletions).
            val selectedIds = selected.map { it.id }.toSet()
            val stillThere = r.items.filter { item ->
                if (item.id in selectedIds) !item.path.startsWith("content://") && FileExists(item.path)
                else true
            }
            val newResult = r.copy(items = stillThere, totalBytes = stillThere.sumOf { it.sizeBytes })
            _cleaner.update {
                it.copy(
                    cleaning = false,
                    result = if (newResult.items.isEmpty()) null else newResult,
                    lastCleanedBytes = freed,
                    progress = ""
                )
            }
            refreshDashboard()
        }
    }

    fun refreshAppCaches() {
        _appCache.update { it.copy(hasUsageAccess = appCaches.hasUsageAccess()) }
    }

    fun scanAppCaches() {
        if (_appCache.value.scanning) return
        viewModelScope.launch {
            _appCache.update { it.copy(scanning = true, error = null) }
            try {
                val apps = appCaches.listAppCaches()
                _appCache.update {
                    it.copy(
                        scanning = false,
                        apps = apps,
                        totalBytes = apps.sumOf { a -> a.cacheBytes },
                        hasUsageAccess = appCaches.hasUsageAccess(),
                        error = if (!appCaches.hasUsageAccess()) "Usage access is needed to read app cache sizes." else null
                    )
                }
            } catch (e: Exception) {
                _appCache.update { it.copy(scanning = false, error = e.message ?: "Cache scan failed") }
            }
        }
    }

    fun cleanOwnCacheOnly() {
        if (_cleaner.value.cleaning) return
        viewModelScope.launch {
            _cleaner.update { it.copy(cleaning = true, progress = "Clearing app cache…") }
            val freed = cleaner.clearOwnCache()
            prefs.recordClean(freed)
            _cleaner.update { it.copy(cleaning = false, lastCleanedBytes = freed, progress = "") }
            refreshDashboard()
            scanJunk()
        }
    }

    private fun FileExists(path: String): Boolean = java.io.File(path).exists()

    fun scanDuplicates() {
        if (_dupes.value.scanning) return
        viewModelScope.launch {
            _dupes.update { it.copy(scanning = true, progress = "Starting…", groups = emptyList(), reclaimedBytes = 0) }
            try {
                var groups = cleaner.findDuplicates { msg -> _dupes.update { it.copy(progress = msg) } }
                val granted = grantedFolders.value
                if (granted.isNotEmpty()) {
                    val safGroups = safFiles.findDuplicates(granted) { msg -> _dupes.update { it.copy(progress = msg) } }
                    groups = (groups + safGroups.map { g ->
                        DuplicateGroup(
                            hash = g.hash,
                            sizeBytes = g.sizeBytes,
                            files = g.files.mapIndexed { idx, f ->
                                JunkItem(
                                    id = f.uri.toString(),
                                    path = f.uri.toString(),
                                    name = f.displayName,
                                    sizeBytes = f.sizeBytes,
                                    category = CleanCategory.TEMP_FILES,
                                    selected = idx > 0
                                )
                            }
                        )
                    }).distinctBy { it.hash }.sortedByDescending { it.reclaimableBytes }.take(100)
                }
                _dupes.update { it.copy(scanning = false, groups = groups, progress = "") }
            } catch (e: Exception) {
                _dupes.update { it.copy(scanning = false, progress = e.message ?: "Scan failed") }
            }
        }
    }

    fun toggleDuplicate(groupHash: String, path: String) {
        _dupes.update { state ->
            val groups = state.groups.map { g ->
                if (g.hash != groupHash) g else g.copy(files = g.files.map { f -> if (f.path == path) f.copy(selected = !f.selected) else f })
            }
            state.copy(groups = groups)
        }
    }

    fun deleteSelectedDuplicates() {
        val selected = _dupes.value.groups.flatMap { it.files }.filter { it.selected }
        if (selected.isEmpty() || _dupes.value.cleaning) return
        viewModelScope.launch {
            _dupes.update { it.copy(cleaning = true) }
            val paths = selected.map { it.path }.toSet()
            val safUris = paths.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
                .filter { it.scheme == "content" }
            val fileItems = selected.filter { !it.path.startsWith("content://") }
            val (_, freedFiles) = cleaner.deleteItems(fileItems)
            val (_, freedSaf) = safFiles.delete(safUris)
            val freed = freedFiles + freedSaf
            prefs.recordClean(freed)
            val remainingGroups = _dupes.value.groups.mapNotNull { g ->
                val left = g.files.filter { !paths.contains(it.path) }
                if (left.size > 1) g.copy(files = left) else null
            }
            _dupes.update { it.copy(cleaning = false, groups = remainingGroups, reclaimedBytes = freed) }
            refreshDashboard()
        }
    }

    fun scanLargeFiles() {
        if (_large.value.scanning) return
        viewModelScope.launch {
            _large.update { it.copy(scanning = true, progress = "Scanning…", reclaimedBytes = 0) }
            try {
                var files = cleaner.findLargeFiles { msg -> _large.update { it.copy(progress = msg) } }
                val granted = grantedFolders.value
                if (granted.isNotEmpty()) {
                    val safLarge = safFiles.listFiles(granted, 25L * 1024L * 1024L) { msg ->
                        _large.update { it.copy(progress = msg) }
                    }
                    files = (files + safLarge.map {
                        LargeFileItem(
                            path = it.uri.toString(),
                            name = it.displayName,
                            sizeBytes = it.sizeBytes
                        )
                    }).distinctBy { it.path }.sortedByDescending { it.sizeBytes }.take(300)
                }
                _large.update { it.copy(scanning = false, files = files, progress = "") }
            } catch (e: Exception) {
                _large.update { it.copy(scanning = false, progress = e.message ?: "Scan failed") }
            }
        }
    }

    fun toggleLargeFile(path: String) {
        _large.update { s -> s.copy(files = s.files.map { if (it.path == path) it.copy(selected = !it.selected) else it }) }
    }

    fun deleteSelectedLargeFiles() {
        val selected = _large.value.files.filter { it.selected }
        if (selected.isEmpty() || _large.value.deleting) return
        viewModelScope.launch {
            _large.update { it.copy(deleting = true) }
            val paths = selected.map { it.path }
            val safUris = paths.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
                .filter { it.scheme == "content" }
            val filePaths = paths.filter { !it.startsWith("content://") }
            val items = filePaths.map { JunkItem(id = it, path = it, name = it.substringAfterLast('/'), sizeBytes = 0, category = CleanCategory.TEMP_FILES) }
            val (_, freedFiles) = cleaner.deleteItems(items)
            val (_, freedSaf) = safFiles.delete(safUris)
            val freed = freedFiles + freedSaf
            prefs.recordClean(freed)
            _large.update { s ->
                s.copy(
                    deleting = false,
                    files = s.files.filter { item -> !paths.contains(item.path) },
                    reclaimedBytes = freed
                )
            }
            refreshDashboard()
        }
    }

    fun runSecurityScan() {
        if (_security.value.scanning) return
        viewModelScope.launch {
            _security.update { it.copy(scanning = true, progress = "Starting scan…", reports = emptyList(), summary = null) }
            try {
                val (reports, summary) = security.scanApps { label, idx, total ->
                    _security.update { it.copy(progress = "Scanning $idx/$total: $label") }
                }
                prefs.recordScan(summary.riskyApps)
                _security.update { it.copy(scanning = false, reports = reports, summary = summary, progress = "") }
                _dashboard.update { it.copy(lastRiskyApps = summary.riskyApps, lastScanTime = System.currentTimeMillis()) }
            } catch (e: Exception) {
                _security.update { it.copy(scanning = false, progress = e.message ?: "Scan failed") }
            }
        }
    }

    fun selectSecurityReport(report: AppSecurityReport?) {
        _security.update { it.copy(selected = report) }
    }

    fun setAutoMaintenance(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAutoMaintenance(enabled)
            if (enabled) MaintenanceScheduler.schedulePeriodic(getApplication())
            else MaintenanceScheduler.cancelPeriodic(getApplication())
        }
    }
    fun setAutoCleanCache(enabled: Boolean) { viewModelScope.launch { prefs.setAutoCleanCache(enabled) } }
    fun setRemindersEnabled(enabled: Boolean) { viewModelScope.launch { prefs.setRemindersEnabled(enabled) } }
    fun runMaintenanceNow() { MaintenanceScheduler.runOnce(getApplication()) }
}
