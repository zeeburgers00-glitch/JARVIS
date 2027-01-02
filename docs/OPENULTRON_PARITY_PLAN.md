# ORION AI — OpenUltron Parity & Integration Plan

**Status:** integration branch started; this is not yet a complete desktop-app fork.

## Target

Keep this repository as the canonical ORION AI/JARVIS engine and add a separately branded desktop companion. The existing Android app and FastAPI backend remain intact. The user-facing product name is **ORION AI**. Keep original JARVIS package/API identifiers where changing them would break Android upgrades, device registrations, or clients.

## Verified starting point

- This repository already contains the Android Compose app, FastAPI backend, agent factory, model router, memory, skills/workflows registries, permission checks, activity log, and an APK release workflow.
- The Android voice adapter currently uses the device's installed Android SpeechRecognizer and TextToSpeech services.
- The current wake-word gate filters recognized transcripts for “Jarvis” or “ORION”; it is not a continuously running, on-device wake-word model.
- The backend emotion module is a transparent English/Roman-Urdu keyword estimate. It does not analyze vocal tone or infer a clinical/psychological state.
- OpenUltron provides a Windows/macOS/Linux desktop HUD and Tauri wrapper, a Windows PowerShell bootstrap installer, PC automation, speech features, and Android automation. Its repository is Apache-2.0.

## Integration slices

### Slice A — sensory voice foundation (started on this branch)

- Added deterministic voice-delivery profiles that map explicit words in the current transcript to TTS pitch/rate settings.
- Added low-volume, original system-tone cues for listen, response, error, and stop events.
- Added unit tests for Roman Urdu/emotion mapping.
- This is not voice-prosody emotion recognition, and the tones are not a music/soundtrack library.

### Slice B — local speech and wake word

- Evaluate TinyASR as an offline speech-to-text candidate. It is a Rust/C API library; model files are downloaded separately and integration requires an Android JNI bridge plus model lifecycle/version management.
- Evaluate an on-device wake-word model (for example openWakeWord/ONNX) instead of continuously restarting Android's network-backed SpeechRecognizer.
- Require a visible microphone indicator, explicit opt-in, a stop control, and no background recording by default.
- Benchmark CPU/RAM/battery on the actual target phone before enabling features.

### Slice C — branded desktop client

- Create a Tauri desktop client using an original ORION AI visual identity and connect it to the existing authenticated FastAPI API.
- Bring over desktop capabilities only after mapping each feature to an existing backend route and a user-visible permission/approval check.
- Do not enable arbitrary shell, unrestricted file access, hidden screen capture, unattended posting, or uncontrolled PC automation.
- Keep full upstream attribution and Apache-2.0 license notices for any OpenUltron code later copied into this project.

### Slice D — installer and releases

- A Windows x64 NSIS installer pipeline now exists at `desktop/package.json` and `.github/workflows/ci.yml`; it creates an ORION-branded, per-user install with install-folder choice and Start Menu/Desktop shortcuts.
- The existing NSIS package contains the desktop UI only. The Python backend must still be installed and started separately using `desktop/README.md`; an all-in-one backend+desktop bootstrap remains outstanding.
- The installer is unsigned until the owner supplies a Windows code-signing certificate. A local CI artifact is not yet a public GitHub Release asset.
- Next, provide a PowerShell bootstrap installer that installs/checks Python, Git and Node requirements, prepares the backend environment, and launches the ORION installer. Fetch only tagged releases and verify checksums before executing published binaries.
- Keep local backend setup separate from Vercel: Vercel is suitable for a website/control-plane API, not for a persistent local-first assistant that writes to local SQLite files.
- Publish Android APKs and Windows installers as separate release assets, with checksums and a clean uninstall/upgrade path.

### Slice E — soundtrack and media

- OpenUltron's checked source tree did not establish that a reusable music/soundtrack pack is included. Do not claim its sounds or music have been copied.
- Android uses original, low-volume ToneGenerator cues. Desktop uses original Web Audio tone cues and a synthesized ambient chord, with an independent volume control, off by default and user-mutable.
- These are original system-generated sounds, not a full cinematic soundtrack or a copied upstream music pack. A larger soundtrack requires original or separately licensed assets.

## Repository/license rules

- OpenUltron is Apache-2.0: retain its LICENSE, copyright, patent, and NOTICE material for any copied portions; mark changed files where appropriate.
- TinyASR and OpenJarvis are Apache-2.0. OmniRoute, FreeLLMAPI, ECC, REA, and Blood are MIT.
- Respect third-party licenses and model/provider terms. A permissive repository license does not make upstream API free tiers unlimited or remove provider terms.
- Keep all API keys, owner tokens, signing credentials, and installer secrets out of source control. Rotate any credential pasted into chat or committed publicly.

## Acceptance checklist

- [ ] Desktop Tauri app starts against a locally running JARVIS API.
- [ ] All dangerous controls have permission gates, visible status, and user confirmation.
- [ ] TinyASR loads supported model versions and passes real-device language tests.
- [ ] Wake-word detection is on-device, opt-in, and battery-tested.
- [ ] Emotional TTS profiles are user-adjustable and can be disabled.
- [ ] Sound effects can be muted; soundtrack is optional and off by default.
- [ ] Windows installer installs, upgrades, repairs, and uninstalls cleanly on Windows 10/11.
- [ ] Windows release is signed by the owner and published with SHA-256 checksums.
- [ ] CI, Android tests, desktop tests, license checks, and security review pass.
- [ ] Vercel website preview is tested separately from the local desktop/backend installation.
