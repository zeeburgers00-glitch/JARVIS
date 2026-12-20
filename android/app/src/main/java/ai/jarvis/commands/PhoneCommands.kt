package ai.jarvis.commands

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import ai.jarvis.device.DeviceActionController
import ai.jarvis.accessibility.JarvisAccessibilityService
import ai.jarvis.device.DeviceCapabilitiesProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Executes Phase 2 local commands with plain Android APIs. Every function
 *  returns a short, clear English result string. */
object PhoneCommands {
    private val knownApps = mapOf(
        "youtube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "facebook" to "com.facebook.katana",
        "instagram" to "com.instagram.android",
        "chrome" to "com.android.chrome",
        "camera" to "com.android.camera2",
        "gallery" to "com.google.android.apps.photos",
        "photos" to "com.google.android.apps.photos",
        "maps" to "com.google.android.maps",
        "gmail" to "com.google.android.gm",
        "play store" to "com.android.vending",
        "clock" to "com.google.android.deskclock",
        "alarm" to "com.google.android.deskclock",
        "settings" to "com.android.settings",
        "contacts" to "com.android.contacts",
        "messages" to "com.google.android.apps.messaging",
        "messaging" to "com.google.android.apps.messaging",
        "calculator" to "com.google.android.calculator",
        "drive" to "com.google.android.apps.docs",
        "telegram" to "org.telegram.messenger",
        "spotify" to "com.spotify.music",
        "tiktok" to "com.zhiliaoapp.musically"
    )

    fun openApp(context: Context, query: String): String {
        val q = query.trim().lowercase()
        when (q) {
            "wifi settings", "wi-fi settings" -> {
                val ok = DeviceActionController(context).openWifiSettings()
                return if (ok) "Opened Wi-Fi settings" else "Could not open Wi-Fi settings"
            }
            "bluetooth settings" -> {
                val ok = DeviceActionController(context).openBluetoothSettings()
                return if (ok) "Opened Bluetooth settings" else "Could not open Bluetooth settings"
            }
        }
        val packageName = knownApps[q]
        val launchIntent = packageName?.let {
            context.packageManager.getLaunchIntentForPackage(it)
        } ?: findLaunchIntentByLabel(context, q)
        if (launchIntent == null) {
            return "Could not find the '$query' app. Please check the app name."
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return "Opening: $query"
    }

    private fun findLaunchIntentByLabel(context: Context, query: String): Intent? {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(mainIntent, 0).firstOrNull { info ->
            info.loadLabel(pm).toString().lowercase().contains(query)
        }?.let { info ->
            pm.getLaunchIntentForPackage(info.activityInfo.packageName)
        }
    }

    fun searchWeb(context: Context, query: String): String {
        return try {
            val searchUri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
            context.startActivity(
                Intent(Intent.ACTION_VIEW, searchUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "Opened web search for: $query"
        } catch (exception: Exception) {
            "Could not open web search: ${exception.message?.take(100) ?: "unknown error"}"
        }
    }

    fun navigateTo(context: Context, destination: String): String {
        return try {
            val mapsUri = Uri.parse(
                "https://www.google.com/maps/search/?api=1&query=${Uri.encode(destination)}"
            )
            context.startActivity(
                Intent(Intent.ACTION_VIEW, mapsUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "Opened map results for: $destination"
        } catch (exception: Exception) {
            "Could not open map results: ${exception.message?.take(100) ?: "unknown error"}"
        }
    }

    @SuppressLint("MissingPermission")
    fun setTorch(context: Context, on: Boolean): String {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "No flashlight is available on this phone"
            manager.setTorchMode(cameraId, on)
            if (on) "Flashlight turned on" else "Flashlight turned off"
        } catch (exception: Exception) {
            "Could not control flashlight: ${exception.message?.take(80) ?: "camera is busy"}"
        }
    }

    fun adjustVolume(context: Context, mode: VolumeMode): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val message = when (mode) {
            VolumeMode.Up -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "Volume increased"
            }
            VolumeMode.Down -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "Volume decreased"
            }
            VolumeMode.Mute -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                "Muted audio"
            }
            VolumeMode.Full -> {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
                "Volume set to maximum"
            }
        }
        return "$message (current level ${audio.getStreamVolume(AudioManager.STREAM_MUSIC)}/$max)"
    }

    fun setAlarm(context: Context, hour: Int, minute: Int): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "JARVIS alarm")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
            "Alarm set for $formatted"
        } catch (exception: Exception) {
            "Could not set alarm: ${exception.message?.take(80) ?: "unknown error"}"
        }
    }

    /** Returns (display name, number) for the first contact matching [name]. */
    @SuppressLint("MissingPermission")
    fun findContact(context: Context, name: String): Pair<String, String>? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val display = cursor.getString(0) ?: ""
                val number = cursor.getString(1) ?: ""
                if (display.isNotBlank() && number.isNotBlank()) {
                    return display to number
                }
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    fun dial(context: Context, number: String) {
        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$number"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    // Accessibility-backed controls are OFF until the user enables
    // JARVIS Accessibility in system Settings; sensitive tap targets
    // (pay/buy/send/delete/...) are always refused here.
    private val sensitiveTapWords = listOf(
        "pay", "payment", "buy", "khareed", "send", "bhejo", "delete",
        "mitao", "install", "password", "otp", "bank", "transfer"
    )

    fun openAccessibilitySettings(context: Context): String {
        return try {
            context.startActivity(JarvisAccessibilityService.settingsIntent())
            "Accessibility settings khol raha hoon. Wahan JARVIS Accessibility ON karo."
        } catch (exception: Exception) {
            "Accessibility settings nahi khul saki: ${exception.message?.take(60) ?: "unknown error"}"
        }
    }

    private fun accessibilityOffMessage(): String =
        "Accessibility ON nahi hai. Bolo: Accessibility ON karo — phir wahan JARVIS Accessibility ON karna hoga."

    fun tapText(context: Context, query: String): String {
        val q = query.trim()
        if (q.isBlank()) return "Tap ke liye button ka naam bolo."
        val lowered = q.lowercase(Locale.ROOT)
        if (sensitiveTapWords.any { lowered.contains(it) }) {
            return "Ye sensitive button lagta hai ($q). Safety ke liye tum khud screen par tap karo."
        }
        val service = JarvisAccessibilityService.current() ?: return accessibilityOffMessage()
        return if (service.tapByText(q)) {
            "Tap kar diya: $q"
        } else {
            "Screen par '$q' nahi mila. Pehle woh screen kholo, phir dobara bolo."
        }
    }

    fun typeText(context: Context, text: String): String {
        val service = JarvisAccessibilityService.current() ?: return accessibilityOffMessage()
        return if (service.typeText(text)) {
            "Likha diya: ${text.take(60)}"
        } else {
            "Likha nahi gaya. Pehle text box par tap karke focus karo."
        }
    }

    fun scrollPhone(context: Context, down: Boolean): String {
        val service = JarvisAccessibilityService.current() ?: return accessibilityOffMessage()
        return when {
            service.scroll(down) -> "Scroll kar diya."
            service.swipe(down) -> "Swipe kar diya."
            else -> "Is screen par scroll nahi ho raha."
        }
    }

    fun pressBack(context: Context): String {
        val service = JarvisAccessibilityService.current() ?: return accessibilityOffMessage()
        return if (service.pressBack()) "Wapas gaya hoon." else "Back nahi ho saka."
    }

    fun pressHome(context: Context): String {
        val service = JarvisAccessibilityService.current() ?: return accessibilityOffMessage()
        return if (service.pressHome()) "Home par gaya hoon." else "Home nahi ja saka."
    }

    fun readScreen(context: Context): String {
        val service = JarvisAccessibilityService.current() ?: return accessibilityOffMessage()
        val text = service.readScreen()
        return if (text.isBlank()) {
            "Screen par parhne ko kuch nahi mila."
        } else {
            "Screen par hai: ${text.take(600)}"
        }
    }

    fun currentTimeText(): String {
        val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Calendar.getInstance().time)
        return "The current time is $time"
    }

    fun currentDateText(): String {
        val date = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Calendar.getInstance().time)
        return "Today is $date"
    }

    fun batteryText(context: Context): String {
        val percent = DeviceCapabilitiesProvider(context).read().batteryPercent
        return percent?.let { "Battery is at $it%" } ?: "Battery status is unavailable"
    }
}
