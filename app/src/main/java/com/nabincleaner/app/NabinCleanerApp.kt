package com.nabincleaner.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.nabincleaner.app.worker.MaintenanceScheduler

class NabinCleanerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        MaintenanceScheduler.ensureScheduled(this)
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val maintenance = NotificationChannel(
            CHANNEL_MAINTENANCE,
            getString(R.string.notification_channel_maintenance),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notification_channel_maintenance_desc)
        }
        val updates = NotificationChannel(
            CHANNEL_UPDATES,
            getString(R.string.notification_channel_updates),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notification_channel_updates_desc)
        }
        manager.createNotificationChannels(listOf(maintenance, updates))
    }

    companion object {
        const val CHANNEL_MAINTENANCE = "maintenance"
        const val CHANNEL_UPDATES = "updates"
    }
}
