# Android client

The Android client is a Kotlin + Jetpack Compose application targeting Android SDK 35 (minimum SDK 26), built with JDK 17 and Gradle.

## Implemented
- Compose settings screen for backend URL configuration, encrypted owner-token storage, backend health checks, and explicit app-install device registration.
- Retrofit/OkHttp API client. The owner token is read from Android Keystore-backed encrypted preferences and attached only over HTTPS or the explicitly allowed loopback hosts.
- Room database foundation for a local device profile.
- On-demand Android speech recognition and TextToSpeech adapters, with runtime microphone permission handling.
- Android Photo Picker and on-device Latin-script OCR using ML Kit.
- Device capability summary and explicit shortcuts to Android-owned settings screens. JARVIS does not silently toggle protected system settings.

## Build
Open this directory in Android Studio with JDK 17 and Android SDK Platform 35 installed, or run:

```bash
gradle assembleDebug
```

The default API URL is a deliberately non-routable placeholder. To set a backend endpoint at build time:

```bash
gradle assembleDebug -PJARVIS_API_BASE_URL=https://your-development-host/api/v1/
```

The in-app settings screen can override the endpoint. Use HTTPS for non-loopback endpoints. HTTP is limited in app configuration and Android Network Security Configuration to exact app-local `localhost` and `127.0.0.1` endpoints. The Android emulator must use HTTPS to reach a backend running on the host computer.

Physical-device validation is still required for voice, OCR, Keystore persistence, backend token transport, and device registration.
