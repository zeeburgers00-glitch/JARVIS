package ai.jarvis.device

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * A user-operated Android device console. Every action is initiated by a visible tap.
 * Third-party app sign-in remains inside that app and is completed by its owner.
 */
class DeviceControlActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val camera = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val apps = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).mapNotNull { info ->
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            if (packageName == packageNameForSelf()) null
            else LaunchableApp(
                label = info.loadLabel(packageManager).toString(),
                packageName = packageName,
                intent = packageManager.getLaunchIntentForPackage(packageName)
            )
        }.filter { it.intent != null }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }

        setContent {
            MaterialTheme {
                var torchOn by remember { mutableStateOf(false) }
                var status by remember { mutableStateOf("Ready · Actions run only when you tap") }
                var volume by remember { mutableFloatStateOf(
                    audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                ) }
                val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                var battery by remember { mutableStateOf(readBatterySummary()) }
                val torchPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        torchOn = setTorch(camera, true)
                        status = if (torchOn) "Flashlight on" else "No compatible flash found"
                    } else status = "Camera permission denied · flashlight unchanged"
                }

                Surface(modifier = Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color(0xFF07101F)) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text("JARVIS · DEVICE CONSOLE", style = MaterialTheme.typography.headlineSmall,
                                color = androidx.compose.ui.graphics.Color(0xFF8CEBFF))
                            Text("Phone actions · user-controlled · Android permission protected",
                                color = androidx.compose.ui.graphics.Color.White)
                            Text(status, color = androidx.compose.ui.graphics.Color(0xFFB8D8E8))
                        }
                        item {
                            Text("QUICK CONTROLS", color = androidx.compose.ui.graphics.Color(0xFF8CEBFF))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    if (torchOn) {
                                        torchOn = setTorch(camera, false)
                                        status = if (!torchOn) "Flashlight off" else "Could not switch flashlight off"
                                    } else if (ContextCompat.checkSelfPermission(
                                            this@DeviceControlActivity, Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        torchOn = setTorch(camera, true)
                                        status = if (torchOn) "Flashlight on" else "No compatible flash found"
                                    } else torchPermission.launch(Manifest.permission.CAMERA)
                                }) { Text(if (torchOn) "FLASHLIGHT OFF" else "FLASHLIGHT ON") }
                                Button(onClick = {
                                    startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                                    status = "Display settings opened · change system brightness there"
                                }) { Text("BRIGHTNESS") }
                            }
                            Text("Media volume · ${audio.getStreamVolume(AudioManager.STREAM_MUSIC)} / $maxVolume",
                                color = androidx.compose.ui.graphics.Color.White)
                            Slider(
                                value = volume.coerceIn(0f, maxVolume.toFloat()),
                                onValueChange = { volume = it },
                                valueRange = 0f..maxVolume.toFloat(),
                                onValueChangeFinished = {
                                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume.toInt(), 0)
                                    status = "Media volume set to ${volume.toInt()} / $maxVolume"
                                }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                                    volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                    status = "Media volume lowered"
                                }) { Text("VOL −") }
                                Button(onClick = {
                                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                                    volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                    status = "Media volume raised"
                                }) { Text("VOL +") }
                            }
                        }
                        item {
                            Text("PHONE STATUS", color = androidx.compose.ui.graphics.Color(0xFF8CEBFF))
                            Text(battery, color = androidx.compose.ui.graphics.Color.White)
                            Button(onClick = { battery = readBatterySummary(); status = "Battery status refreshed" }) {
                                Text("REFRESH BATTERY")
                            }
                        }
                        item {
                            Text("OPEN INSTALLED APPS", color = androidx.compose.ui.graphics.Color(0xFF8CEBFF))
                            Text("JARVIS can open apps. You complete sign-in, passwords, passkeys and OTPs yourself inside each app.",
                                color = androidx.compose.ui.graphics.Color(0xFFB8D8E8))
                        }
                        items(apps, key = { it.packageName }) { app ->
                            Button(
                                onClick = {
                                    try {
                                        startActivity(app.intent!!)
                                        status = "Opened ${app.label} · complete any sign-in yourself"
                                    } catch (_: Exception) { status = "Could not open ${app.label}" }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("OPEN · ${app.label}") }
                        }
                        item {
                            Text("SYSTEM SETTINGS", color = androidx.compose.ui.graphics.Color(0xFF8CEBFF))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }) { Text("WI-FI") }
                                Button(onClick = { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) { Text("BLUETOOTH") }
                                Button(onClick = { startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }) { Text("SOUND") }
                            }
                            Button(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("BACK TO JARVIS") }
                        }
                    }
                }
            }
        }
    }

    private fun packageNameForSelf() = applicationContext.packageName

    private fun readBatterySummary(): String {
        val intent = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else null
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return "Battery: ${percent?.let { "$it%" } ?: "Unavailable"} · ${if (plugged != 0) "Charging" else "Not charging"}"
    }

    private fun setTorch(camera: CameraManager, enabled: Boolean): Boolean {
        return try {
            val id = camera.cameraIdList.firstOrNull { cameraId ->
                camera.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            camera.setTorchMode(id, enabled)
            enabled
        } catch (_: Exception) { false }
    }

    private data class LaunchableApp(val label: String, val packageName: String, val intent: Intent?)
}
