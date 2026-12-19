package ai.jarvis.commands

import android.content.Context
import ai.jarvis.device.DeviceCapabilitiesProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** TEMP-BISECT B: only time/date/battery. */
object PhoneCommands {

    fun currentTimeText(): String {
        val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Calendar.getInstance().time)
        return "Abhi ka waqt $time hai"
    }

    fun currentDateText(): String {
        val date = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Calendar.getInstance().time)
        return "Aaj ki tareekh: $date"
    }

    fun batteryText(context: Context): String {
        val percent = DeviceCapabilitiesProvider(context).read().batteryPercent
        return percent?.let { "Battery $it% hai" } ?: "Battery maloom nahi ho saki"
    }
}
