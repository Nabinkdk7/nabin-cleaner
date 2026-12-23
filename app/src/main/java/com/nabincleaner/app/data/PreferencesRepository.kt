package com.nabincleaner.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nabin_prefs")

class PreferencesRepository(private val context: Context) {

    object Keys {
        val AUTO_MAINTENANCE = booleanPreferencesKey("auto_maintenance")
        val AUTO_CLEAN_CACHE = booleanPreferencesKey("auto_clean_cache")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val LAST_SCAN_TIME = longPreferencesKey("last_scan_time")
        val LAST_CLEAN_TIME = longPreferencesKey("last_clean_time")
        val LAST_CLEAN_BYTES = longPreferencesKey("last_clean_bytes")
        val LAST_RISKY_APPS = intPreferencesKey("last_risky_apps")
        val LAST_CLEANABLE_BYTES = longPreferencesKey("last_cleanable_bytes")
        val GRANTED_FOLDERS = stringSetPreferencesKey("granted_folders")
        val LAST_NOTIFIED_VERSION = stringPreferencesKey("last_notified_version")
    }

    val autoMaintenance: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_MAINTENANCE] ?: false }
    val autoCleanCache: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_CLEAN_CACHE] ?: false }
    val remindersEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.REMINDERS_ENABLED] ?: true }
    val lastScanTime: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_SCAN_TIME] ?: 0L }
    val lastCleanTime: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_CLEAN_TIME] ?: 0L }
    val lastCleanBytes: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_CLEAN_BYTES] ?: 0L }
    val lastRiskyApps: Flow<Int> = context.dataStore.data.map { it[Keys.LAST_RISKY_APPS] ?: 0 }
    val lastCleanableBytes: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_CLEANABLE_BYTES] ?: 0L }
    val grantedFolders: Flow<Set<String>> = context.dataStore.data.map { it[Keys.GRANTED_FOLDERS] ?: emptySet() }
    val lastNotifiedVersion: Flow<String> = context.dataStore.data.map { it[Keys.LAST_NOTIFIED_VERSION] ?: "" }

    suspend fun saveGrantedFolders(uris: Set<String>) {
        context.dataStore.edit { it[Keys.GRANTED_FOLDERS] = uris }
    }

    suspend fun setLastNotifiedVersion(version: String) {
        context.dataStore.edit { it[Keys.LAST_NOTIFIED_VERSION] = version }
    }

    suspend fun setAutoMaintenance(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_MAINTENANCE] = enabled }
    }
    suspend fun setAutoCleanCache(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CLEAN_CACHE] = enabled }
    }
    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }
    suspend fun recordClean(bytes: Long) {
        context.dataStore.edit {
            it[Keys.LAST_CLEAN_TIME] = System.currentTimeMillis()
            it[Keys.LAST_CLEAN_BYTES] = bytes
        }
    }
    suspend fun recordScan(riskyApps: Int) {
        context.dataStore.edit {
            it[Keys.LAST_SCAN_TIME] = System.currentTimeMillis()
            it[Keys.LAST_RISKY_APPS] = riskyApps
        }
    }
    suspend fun recordCleanable(bytes: Long) {
        context.dataStore.edit { it[Keys.LAST_CLEANABLE_BYTES] = bytes }
    }
}
