package com.nabincleaner.app.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.nabincleaner.app.util.StorageUtils

class DeviceRepository(private val context: Context) {

    fun getDeviceHealth(): DeviceHealth {
        val storage = StorageUtils.internalStorage()
        val mem = memoryInfo()
        val battery = batteryInfo()

        return DeviceHealth(
            storageUsedPercent = storage.usedPercent,
            ramUsedPercent = if (mem.total > 0) ((mem.used.toDouble() / mem.total) * 100).toInt().coerceIn(0, 100) else 0,
            batteryPercent = battery.level,
            batteryTempC = battery.tempC,
            isCharging = battery.charging,
            batteryHealth = battery.health,
            totalRamBytes = mem.total,
            usedRamBytes = mem.used,
            totalStorageBytes = storage.totalBytes,
            usedStorageBytes = storage.usedBytes,
            freeStorageBytes = storage.freeBytes,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }

    private data class Mem(val total: Long, val used: Long)
    private data class Bat(val level: Int, val tempC: Float, val charging: Boolean, val health: String)

    private fun memoryInfo(): Mem {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val total = mi.totalMem
        val used = (total - mi.availMem).coerceAtLeast(0L)
        return Mem(total = total, used = used)
    }

    private fun batteryInfo(): Bat {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val temp = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val healthCode = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val health = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Needs service"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Check battery"
            else -> "Unknown"
        }
        return Bat(level = pct, tempC = temp, charging = charging, health = health)
    }
}
