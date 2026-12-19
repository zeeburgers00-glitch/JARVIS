package ai.jarvis.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.StatFs
import java.io.File

data class DeviceCapabilities(
    val androidApiLevel: Int,
    val manufacturer: String,
    val model: String,
    val totalRamBytes: Long,
    val availableStorageBytes: Long,
    val supportedAbis: List<String>,
    val batteryPercent: Int?,
    val isCharging: Boolean?
)

class DeviceCapabilitiesProvider(context: Context) {
    private val appContext = context.applicationContext

    fun read(): DeviceCapabilities {
        val activityManager =
            appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val storagePath: File = appContext.getExternalFilesDir(null)
            ?: appContext.filesDir
        val storage = StatFs(storagePath.absolutePath)
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val batteryLevel = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val batteryScale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryStatus = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
        val batteryPercent = if (batteryLevel >= 0 && batteryScale > 0) {
            (batteryLevel * 100) / batteryScale
        } else {
            null
        }
        val isCharging = when (batteryStatus) {
            android.os.BatteryManager.BATTERY_STATUS_CHARGING,
            android.os.BatteryManager.BATTERY_STATUS_FULL -> true
            android.os.BatteryManager.BATTERY_STATUS_DISCHARGING,
            android.os.BatteryManager.BATTERY_STATUS_NOT_CHARGING -> false
            else -> null
        }

        return DeviceCapabilities(
            androidApiLevel = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            totalRamBytes = memoryInfo.totalMem,
            availableStorageBytes = storage.availableBytes,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            batteryPercent = batteryPercent,
            isCharging = isCharging
        )
    }
}
