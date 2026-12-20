# Android device console

The Android build includes a separate **JARVIS Device Console** launcher entry.

## Available user-initiated actions

- Enumerate launchable apps visible to Android package visibility and open the selected app.
- Toggle the camera torch after Android's runtime CAMERA permission prompt.
- Adjust the media audio stream with the Android AudioManager.
- Read the battery percentage and charging state.
- Open Android-owned Wi-Fi, Bluetooth, sound, and display settings.
- Use the existing opt-in Accessibility service for explicit Back, Home, Recents, Notifications, and Quick Settings navigation.

## Sign-in boundary

JARVIS opens the selected app and leaves authentication to that app. The user enters passwords, passkeys, and one-time codes directly in the destination app. The console does not read screen contents, capture credentials, intercept OTPs, bypass MFA, or automate sign-in.

## Permissions and limitations

- CAMERA is requested only when the user taps the flashlight control. Denying it leaves the flashlight unchanged.
- Protected system settings are opened in Android Settings rather than silently modified.
- Accessibility navigation remains opt-in and requires manual enablement in Android Settings.
- App availability and visibility depend on Android package-visibility rules and the device's installed launchers.
- OEMs may restrict torch, audio, and settings behavior.
