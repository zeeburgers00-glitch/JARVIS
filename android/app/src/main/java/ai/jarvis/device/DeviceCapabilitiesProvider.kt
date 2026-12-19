package ai.jarvis.device

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import android.os.Environment
import java.io.File

data class DeviceCapabilities(
    val androidApiLevel: Int,
    val manufacturer: String,
    val model: String,
    val totalRamBytes: Long,
    val availableStorageBytes: Long,
    val supportedAbis: List<String>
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

        return DeviceCapabilities(
            androidApiLevel = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            totalRamBytes = memoryInfo.totalMem,
            availableStorageBytes = storage.availableBytes,
            supportedAbis = Build.SUPPORTED_ABIS.toList()
        )
    }
}
