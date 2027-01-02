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

- The ORION React/Vite command center and Electron desktop shell are now under `desktop/`, connected to the existing JARVIS FastAPI API for chat, agents, skills, tasks, settings and private memory.
- Electron is configured with context isolation, sandboxing, Node integration disabled, and external navigation blocked. Microphone permission is limited to the app window and user-initiated recording.
- Optional installed-system-voice output, keyword-based expressive delivery profiles, local TinyASR Voice Studio, original sound cues and a generated ambient chord are included. Voice/ambient output are opt-in; ambient audio is off by default.
- This is not yet a full OpenUltron feature clone: always-on wake word, voice identification, full desktop Pilot automation, Android Accessibility automation and a bundled cinematic TTS voice remain outstanding.
- No OpenUltron application code or music assets have been copied; its repository is used as a feature/architecture reference. Any future code reuse must keep Apache-2.0 notices.

### Slice D — installer and releases

- A Windows x64 NSIS installer pipeline now exists at `desktop/package.json` and `.github/workflows/ci.yml`; it creates an ORION-branded, per-user install with install-folder choice and Start Menu/Desktop shortcuts.
- The existing NSIS package contains the desktop UI and bundled TinyASR Voice Studio assets only. The Python backend must still be installed and started separately using `desktop/README.md`; an all-in-one backend+desktop bootstrap remains outstanding.
- The installer is unsigned until the owner supplies a Windows code-signing certificate. A CI artifact is not yet a public GitHub Release asset.
- A source-based PowerShell bootstrap now exists at `deploy/windows/install-orion.ps1`. It checks Python/Node, creates the backend venv, installs backend dependencies, preserves provider secrets and existing CORS origins in `.env`, adds the Electron origin, starts FastAPI on `127.0.0.1`, builds the ORION Windows installer and launches its wizard. Separate start/stop scripts manage the backend.
- The NSIS executable itself still packages the desktop UI and Voice Studio assets only. A self-contained downloadable installer that bundles a portable Python runtime/backend, plus a signed public release and checksum-verified updater, remains outstanding.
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
