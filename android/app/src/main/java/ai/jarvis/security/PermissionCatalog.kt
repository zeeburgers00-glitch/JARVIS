package ai.jarvis.security

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * JARVIS permission catalogue.
 *
 * This class only reports platform permission state. It never requests a
 * permission, opens settings, or treats a declared permission as consent.
 * The UI must explain a feature and invoke the Android permission launcher
 * only after the user taps its enable control.
 */
enum class JarvisPermission(
    val title: String,
    val purpose: String,
    val platformPermissions: List<String>,
    val sensitive: Boolean = false,
) {
    MICROPHONE(
        "Microphone",
        "Push-to-talk and an explicitly started voice session.",
        listOf(Manifest.permission.RECORD_AUDIO),
        sensitive = true,
    ),
    CAMERA(
        "Camera",
        "Capture an image only after the user starts a camera feature.",
        listOf(Manifest.permission.CAMERA),
        sensitive = true,
    ),
    CONTACTS(
        "Contacts",
        "Resolve a contact name when the user asks to call or message someone.",
        listOf(Manifest.permission.READ_CONTACTS),
        sensitive = true,
    ),
    PHONE_CALL(
        "Phone calls",
        "Place a phone call only after showing the selected number for confirmation.",
        listOf(Manifest.permission.CALL_PHONE),
        sensitive = true,
    ),
    NOTIFICATIONS(
        "Notifications",
        "Show user-visible reminders and task status.",
        listOfNotNull(
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null
        ),
    ),
    LOCATION_APPROXIMATE(
        "Approximate location",
        "Provide location-based answers while the feature is in use.",
        listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
        sensitive = true,
    ),
    LOCATION_PRECISE(
        "Precise location",
        "Use exact location only for a feature that clearly needs it.",
        listOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ),
        sensitive = true,
    ),
    CALENDAR_READ(
        "Read calendar",
        "Find events when the user asks JARVIS to check their calendar.",
        listOf(Manifest.permission.READ_CALENDAR),
        sensitive = true,
    ),
    CALENDAR_WRITE(
        "Edit calendar",
        "Create or change an event after showing the event details for approval.",
        listOf(Manifest.permission.WRITE_CALENDAR),
        sensitive = true,
    );

    fun isGranted(context: Context): Boolean =
        platformPermissions.isNotEmpty() &&
            platformPermissions.all { permission ->
                ContextCompat.checkSelfPermission(context, permission) ==
                    PackageManager.PERMISSION_GRANTED
            }

    companion object {
        /** Permissions that a feature must declare before it can request them. */
        fun requestablePermissions(permission: JarvisPermission): Array<String> =
            permission.platformPermissions.toTypedArray()
    }
}

/** SAF / Android Photo Picker are preferred over broad storage permissions. */
object JarvisDataAccessPolicy {
    const val FILE_PICKER_POLICY =
        "Use the Android system document picker; do not request broad filesystem access."
    const val PHOTO_PICKER_POLICY =
        "Use the Android system Photo Picker; do not request full photo-library access."
    const val BACKGROUND_LOCATION_POLICY =
        "Background location is not supported. Location is foreground and user initiated."
    const val SMS_POLICY =
        "SMS and call-log access are not supported; use explicit user-approved intents."
    const val WHATSAPP_POLICY =
        "WhatsApp access is through the official Business Cloud API only; Android contacts or notification permissions do not grant WhatsApp chat access."
}
