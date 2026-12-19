# Phase 10 — APK completion and release preparation

## Liquid Glass UI

The Android Compose client now uses a unified dark Liquid Glass-inspired material system:
- Deep layered navy background with cool cyan and violet light.
- Translucent, softly elevated panels with rounded geometry and thin reflective rims.
- Consistent translucent action buttons with visible disabled and pressed states.
- Frosted-style input fields with explicit focus borders and readable text.
- The AI chat panel is wired to the existing backend `/ai/chat` endpoint, keeps recent messages in the current app session, and defaults to local-only routing. Cloud routing requires the user to turn on a clearly labelled consent switch for that request.
- Existing backend, security, device registration, OCR, device controls, and voice functions remain grouped in the glass surface layout.

This is a native Android Compose interpretation of the Liquid Glass visual language, not Apple's private rendering implementation. It uses layered translucent materials and gradients; it does not claim true optical refraction. Text and controls retain opaque-enough contrast for readability.

## Backend and model requirements

The APK is a client, not a bundled backend server. Before chat and server-backed features work, configure a reachable HTTPS FastAPI backend in the app. The build's default URL is intentionally non-routable. Local-only chat requires a configured llama.cpp-compatible local model on the backend host; enabling the cloud-consent switch only authorizes cloud routing and still requires valid provider credentials configured on that backend. No backend hosting/deployment or provider secret provisioning is performed by the APK build.

## Build APKs

From the `android/` directory:

```bash
gradle assembleDebug assembleRelease
```

Outputs:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release-unsigned.apk` when no signing configuration is supplied.

GitHub Actions builds both variants and uploads them as the `jarvis-android-apks` artifact (14-day retention). Older runs on the same branch are cancelled automatically so they do not compete with the latest verification run. The debug APK is suitable for local testing. The unsigned release APK is not installable as a normal signed release until it is signed.

## Configure release signing securely

Create a private Android signing keystore and store its file outside the repository. Set these environment variables in the build environment or protected CI secrets:

- `JARVIS_RELEASE_STORE_FILE` — absolute path to the keystore file.
- `JARVIS_RELEASE_STORE_PASSWORD`
- `JARVIS_RELEASE_KEY_ALIAS`
- `JARVIS_RELEASE_KEY_PASSWORD`

When all four are present, Gradle signs the release build. If any are missing, Gradle intentionally produces an unsigned release APK. Never commit the keystore, passwords, API keys, or owner token.
### Publish a signed GitHub Release

After the Phase 10 changes and `.github/workflows/release.yml` are merged into `main`, add these four repository Actions secrets under **Settings → Secrets and variables → Actions**:

- `JARVIS_RELEASE_KEYSTORE_BASE64` — base64-encoded private `.jks`/`.keystore` file.
- `JARVIS_RELEASE_STORE_PASSWORD`
- `JARVIS_RELEASE_KEY_ALIAS`
- `JARVIS_RELEASE_KEY_PASSWORD`

Generate and protect your own keystore; keep a secure offline backup. Then open **Actions → JARVIS Signed Android Release → Run workflow**, enter a new semantic version such as `1.0.0`, and run it from `main`. The workflow decodes the keystore only into the temporary runner directory, builds the release APK with the matching version name/code, verifies its APK signature, and publishes the signed APK as a GitHub Release asset. The workflow fails closed if any secret is missing. The signing key is permanent for future app updates; losing it can prevent updates to the same installed app. The repository ignores `*.jks` and `*.keystore`.

## Device acceptance checklist

Run on a physical Android 8.0+ device before calling the app release-ready:

- [ ] Install and launch the debug APK; check layout on small and large screens.
- [ ] Save, restart, and clear the owner token; confirm it is never displayed or logged.
- [ ] Configure a real HTTPS backend URL and test health reachability.
- [ ] Register the app installation only after tapping the registration action.
- [ ] Test English and Urdu speech recognition, stop/cancel, and speech output.
- [ ] Test microphone permission denied/granted and background stop behavior.
- [ ] Select an image and validate on-device OCR; verify image content is not uploaded.
- [ ] Verify Android settings shortcuts and device capability reporting.
- [ ] Review contrast, touch targets, reduced-motion behavior, and performance on a low-memory device.
- [ ] Configure a protected signing keystore, build the signed release APK, and verify installation/update behavior.

## Release boundary

CI verifies compilation and APK packaging, not physical-device behavior. A successful health check proves backend reachability only, not bearer-token validity. A public backend deployment, public app-store release, and physical-device acceptance are not included automatically. A signed GitHub Release can be published using `.github/workflows/release.yml` after the private signing values are added as repository Actions secrets.
