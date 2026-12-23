package com.nabincleaner.app.worker

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.nabincleaner.app.MainActivity
import com.nabincleaner.app.NabinCleanerApp
import com.nabincleaner.app.R
import com.nabincleaner.app.data.CleanerRepository
import com.nabincleaner.app.data.DeviceRepository
import com.nabincleaner.app.data.PreferencesRepository
import com.nabincleaner.app.data.SafFileRepository
import com.nabincleaner.app.data.SecurityScanner
import com.nabincleaner.app.util.FormatUtils
import com.nabincleaner.app.util.StorageUtils
import kotlinx.coroutines.flow.first

class MaintenanceWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = PreferencesRepository(context)
        val cleaner = CleanerRepository(context)
        val security = SecurityScanner(context)
        val device = DeviceRepository(context)
        val saf = SafFileRepository(context)

        return try {
            val junk = cleaner.scanJunk()
            // Include user-granted folders so the estimate matches what the app can really see.
            val granted = prefs.grantedFolders.first().mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
            val safJunkBytes = if (granted.isEmpty()) 0L else saf.listFiles(granted, minBytes = 1)
                .filter { StorageUtils.isProbablyTemp(it.displayName) }
                .sumOf { it.sizeBytes }
            val totalCleanable = junk.totalBytes + safJunkBytes
            prefs.recordCleanable(totalCleanable)

            val autoClean = prefs.autoCleanCache.first()
            var cleanedBytes = 0L
            if (autoClean && junk.items.isNotEmpty()) {
                // Auto-clean only the app's own cache/temp (safe scope)
                cleanedBytes = cleaner.clearOwnCache()
                if (cleanedBytes > 0) prefs.recordClean(cleanedBytes)
            }

            val (_, summary) = security.scanApps()
            prefs.recordScan(summary.riskyApps)

            val health = device.getDeviceHealth()

            val reminders = prefs.remindersEnabled.first()
            if (reminders) {
                maybeNotify(context, totalCleanable, cleanedBytes, summary.riskyApps, health.storageUsedPercent)
            }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun maybeNotify(
        context: Context,
        cleanable: Long,
        cleaned: Long,
        riskyApps: Int,
        storagePercent: Int
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val message = when {
            riskyApps > 0 -> "Security scan found $riskyApps app(s) that need review."
            cleaned > 0 -> "Auto-maintenance cleaned ${FormatUtils.bytesShort(cleaned)} of cache."
            cleanable > 50L * 1024L * 1024L -> "${FormatUtils.bytesShort(cleanable)} of cleanable files found. Review in Nabin Cleaner."
            storagePercent >= 85 -> "Storage is ${storagePercent}% full. A quick clean can free up space."
            else -> return // nothing notable
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NabinCleanerApp.CHANNEL_MAINTENANCE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Nabin Cleaner")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(1001, notification)
    }
}
