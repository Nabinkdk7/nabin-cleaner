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
        val channel = NotificationChannel(
            CHANNEL_MAINTENANCE,
            getString(R.string.notification_channel_maintenance),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notification_channel_maintenance_desc)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_MAINTENANCE = "maintenance"
    }
}
