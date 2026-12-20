# ORION AI — Android client

The Android client is a Kotlin + Jetpack Compose application targeting Android SDK 35 (minimum SDK 26), built with JDK 17 and Gradle.

## Implemented
- Compose settings screen for backend URL configuration, encrypted owner-token storage, backend health checks, and explicit app-install device registration.
- Retrofit/OkHttp API client. The owner token is read from Android Keystore-backed encrypted preferences and attached only over HTTPS or the explicitly allowed loopback hosts.
- Room database foundation for a local device profile.
- On-demand Android speech recognition and TextToSpeech adapters, with runtime microphone permission handling.
- Android Photo Picker and on-device Latin-script OCR using ML Kit.
- Device capability summary and explicit shortcuts to Android-owned settings screens. ORION AI does not silently toggle protected system settings.


## ORION AI branding and crimson energy orb

The installed app display name is **ORION AI**. ORION is expanded in this project as **Operational Reasoning & Intelligent Orchestration Network**. Its original launcher mark and vector brand lockup use a crimson energy sphere with orbit trails and sparks. The home-screen assistant orb is a native Jetpack Compose Canvas animation: the rings counter-rotate, energy particles orbit, and the sphere pulses faster while listening or thinking. This is an original visual treatment inspired by the red energy mood of Free Fire Orion's Crimson Crush; it does not include Free Fire character artwork, game assets, or game code.

- Brand logo: `../docs/assets/orion-ai-logo.svg`
- Branded CI APK artifacts: `ORION-AI-debug.apk` and `ORION-AI-release.apk`
- The release variant may be unsigned unless the documented release signing environment variables are configured.

## Liquid Glass UI

The Android app uses a consistent dark, translucent Liquid Glass-inspired system for panels, action buttons, inputs, and section surfaces. The AI chat screen uses the existing `/ai/chat` backend route, defaults to local-only privacy mode, and requires an explicit per-request switch before allowing cloud routing. The implementation is native Compose layering and gradients with readable contrast; it does not claim platform-private optical refraction.

## AI chat runtime requirements

The APK does not bundle or host the FastAPI backend. Set a reachable HTTPS backend URL in the app before using chat, device registration, or server-backed features. The default build URL is intentionally non-routable. `local_only` chat requires `JARVIS_LOCAL_MODEL_ENABLED=true` and a reachable llama.cpp-compatible local model endpoint on the backend host. The cloud-consent switch only permits cloud routing; it still requires a valid Groq/Gemini (or other configured provider) key in the backend environment. Without an eligible model, chat correctly returns an unavailable/provider error instead of silently sending data to cloud.

## Build
Open this directory in Android Studio with JDK 17 and Android SDK Platform 35 installed, or run:

```bash
./gradlew assembleDebug assembleRelease
```

The default API URL is a deliberately non-routable placeholder. To set a backend endpoint at build time:

```bash
./gradlew assembleDebug -PJARVIS_API_BASE_URL=https://your-development-host/api/v1/
```

The in-app settings screen can override the endpoint. Use HTTPS for non-loopback endpoints. HTTP is limited in app configuration and Android Network Security Configuration to exact app-local `localhost` and `127.0.0.1` endpoints in release builds; debug builds additionally allow a literal private-LAN address (paired with the backend's `JARVIS_ALLOW_INSECURE_LAN=true` opt-in) for phone-on-same-Wi-Fi use — see `../docs/MOBILE_SETUP.md`. The Android emulator must use HTTPS to reach a backend running on the host computer. A ready-made installable APK is published by the `build-apk` workflow to the rolling mobile GitHub Release, so no local build is needed just to try the app.

The debug APK and unsigned release APK are generated under `app/build/outputs/apk/`. CI uploads both variants as the `orion-ai-android-apks` artifact for 14 days. Release signing is configured through the `JARVIS_RELEASE_STORE_FILE`, `JARVIS_RELEASE_STORE_PASSWORD`, `JARVIS_RELEASE_KEY_ALIAS`, and `JARVIS_RELEASE_KEY_PASSWORD` environment variables; without all four, the release APK remains unsigned. Never commit signing files or passwords.

Physical-device validation is still required for voice, OCR, Keystore persistence, backend token transport, device registration, screen layouts, and low-memory performance. See `../docs/PHASE_10_RELEASE.md`.


## 500 MB package budget and 3D editor

The Android CI enforces a hard maximum of 500 MiB for each generated APK. The app is not padded with dummy files to reach that number. The built-in 3D Scene Editor is a lightweight native primitive editor with a live wireframe cube, X/Y rotation, scale controls, reset, and JSON scene export. It intentionally adds no large 3D engine or bundled model pack, keeping installation practical on mid-range devices.

If larger AI models or high-detail 3D asset libraries are added later, they should be optional, user-selected downloads with clear storage estimates rather than forcing every user to install hundreds of megabytes.


### Configure the API URL in GitHub Actions

Set a repository Actions variable named `JARVIS_API_BASE_URL` to the reachable backend base URL, including the `/api/v1/` path and trailing slash (for example, `https://your-host.example/api/v1/`). CI and the rolling APK workflow pass this value into the Android build. If the variable is not set, the build deliberately uses a non-routable placeholder; the app will not pretend that the backend is connected. You can also enter the same URL in Settings → Backend connection on the device.
