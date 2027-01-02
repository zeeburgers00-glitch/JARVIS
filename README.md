# ORION AI

<p align="center"><img src="docs/assets/orion-ai-logo.svg" alt="ORION AI — Crimson Energy Personal Assistant" width="760" /></p>

**ORION AI** is the Android app identity; ORION means **Operational Reasoning & Intelligent Orchestration Network**. The backend repository and API internals remain named JARVIS for compatibility.


Private-first, hybrid AI assistant for Android with a modular multi-agent backend.

## Learning Lab and online business ecosystem

The Learning Lab course/resource directory and the online-business/creator-agent architecture are documented here:
- [Learning Lab course catalog](docs/LEARNING_LAB_COURSE_CATALOG.md) — YouTube, Amazon, Shopify, eBay, Walmart, reselling, SEO, affiliate marketing, freelancing, AI automation, video editing and business foundations.
- [Online Business & Creator Ecosystem](docs/ONLINE_BUSINESS_CREATOR_ECOSYSTEM.md) — capability families, starter agents, approval gates, privacy, hardware limits and implementation sequence.

These are curated learning links and architecture plans, not a claim that external integrations, autonomous marketplace operations, or income generation are already implemented. Agent execution is currently limited to the bounded model and pure-text tool APIs described below. Course availability, pricing, and regional access can change. Consequential actions remain approval-gated.

## Learning Lab API and agent catalog

The backend now exposes a read-only course catalog and local learning progress:
- `GET /api/v1/learning/courses` — list course resources; optional `category` and `q` filters.
- `GET /api/v1/learning/categories` — category counts.
- `GET /api/v1/learning/progress` — saved progress records.
- `GET /api/v1/learning/courses/{course_id}/progress` — one course's progress.
- `PUT /api/v1/learning/courses/{course_id}/progress` — save status, percentage, and private notes.
- `POST /api/v1/business/economics/calculate` — estimate ecommerce contribution profit, fee impact, margin, and break-even price from user-entered costs (not live marketplace fee data).

The course catalog stores public course metadata and links only. It does not download or redistribute lessons. The Agent Factory exposes 25 bounded role templates; catalog profiles are configurations, not separate models or independent workers. Active agents can use `POST /api/v1/agents/{agent_id}/invoke` for text-only model inference or `POST /api/v1/agents/{agent_id}/run` to use a bounded tool loop. The `GET /api/v1/tools` manifest lists the seven available pure-text tools; model-generated calls are checked against this allowlist and every result is independently verified. Requests default to `local_only`; cloud providers are eligible only when the request explicitly sets `privacy_mode` to `allow_cloud`. There are still no web, filesystem, shell, account, publishing, or device-control tools.

## Current status
Phases 1–7 — implementation and CI milestones complete (physical-device acceptance remains for voice, Android controller, and OCR). Phase 8 — persistent agent/skill/workflow registries, workflow validation, metadata-only audit trail, shared bearer-token API protection, Android Keystore-backed token storage, configurable secure backend URL, and explicit device-registration metadata flow are implemented. General-purpose and side-effecting skill execution, per-device credentials, and scoped per-device authorization remain disabled. Bounded model-backed agent runs are documented below. Phase 9 — API hardening, SQLite WAL/backup utilities, regression tests, and dependency auditing implemented; latest code CI run #244 passed 76 backend tests, Ruff, pip-audit, and Android debug APK build. Physical-device acceptance remains. Phase 10 — Liquid Glass Android UI with an AI chat screen, explicit per-request cloud consent, debug/release APK packaging, optional environment-based release signing, and CI APK artifacts are implemented. Physical-device acceptance and user-owned release signing remain. See [Phase 10 release guide](docs/PHASE_10_RELEASE.md), including the signed GitHub Release workflow and required protected signing secrets. Phase 11 (mobile readiness, v0.2.0) — Gradle wrapper, launcher icon, a `build-apk` workflow publishing an installable APK to the rolling mobile GitHub Release, an explicit opt-in LAN development mode for phone-on-same-Wi-Fi use (debug builds + backend token + `JARVIS_ALLOW_INSECURE_LAN=true` only), opt-in CORS, and one-click backend start scripts are implemented; backend suite now 84 tests. See [Mobile setup](docs/MOBILE_SETUP.md).

## Principles
- Android-first client built with Kotlin and Jetpack Compose.
- FastAPI backend with a versioned API.
- Local-first data handling with optional cloud/model providers.
- Explicit user consent for permissions and device automation.
- No root requirement, security bypasses, or deployment in Phase 1.
- Lightweight defaults; no large model downloads during foundation setup.

## Repository layout
- `backend/` — FastAPI service, configuration, schemas, API routes, and tests.
- `android/` — Android application, Room storage, API client, and device capability detection.
- `docs/` — architecture, setup, security, learning resources, and phase tracking.
- `.github/workflows/ci.yml` — backend test/lint, Android debug/release APK builds, and downloadable APK artifacts.

## Mobile APK (just install it)
A ready-to-install APK is published on every build to the rolling **mobile** release: https://github.com/zeeburgers00-glitch/JARVIS/releases/tag/mobile — download `ORION-AI.apk` on your phone (Android 8+) and install it. On-device features (voice, OCR, device info) work immediately; for AI chat run the backend on a PC on the same Wi-Fi. Step-by-step setup (Roman Urdu + English): [docs/MOBILE_SETUP.md](docs/MOBILE_SETUP.md).

## ORION PC quick start

The Windows PC command center is in `desktop/`. It uses the same backend, agent registry, skill registry, task runtime, memory vault, and model router as the Android companion.

For browser development:

```powershell
cd desktop
npm install
npm run dev
```

Open `http://127.0.0.1:5173`. For a native Windows desktop window, run `npm run desktop:dev`. To build the Windows x64 NSIS installer locally, run `npm run desktop:package`; the output is written to `desktop/release/`. For the source-based one-command Windows setup (Python backend + desktop installer), run `deploy\\windows\\install-orion.ps1` from PowerShell in the repo root.

GitHub Actions also builds a Windows installer artifact named `ORION-AI-Windows-Installer` on a pull request to `main`. The current installer packages the PC interface only: the Python backend still needs to be installed and started separately. See [desktop setup](desktop/README.md). It is not yet a single bundle containing Python, backend, and frontend.

For the packaged Electron app, add `JARVIS_CORS_ORIGINS=["app://orion"]` to `backend/.env` and restart the backend. Configure the API URL and bearer token in the desktop System Settings. Provider credentials remain in the backend's ignored `.env` or the provider's secure client settings; never commit them.

## Backend quick start
Use Python 3.11+. On Windows you can double-click `backend\\start.bat`; on Linux/macOS run `backend/start.sh` — both create the venv, install the backend, create `.env` from the example on first run, and serve on `0.0.0.0:8000` so a phone on the same Wi-Fi can reach it. Or manually:

```bash
cd backend
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# Linux/macOS: source .venv/bin/activate
pip install -e ".[dev]"
uvicorn app.main:app --reload
```

The API is available at `http://127.0.0.1:8000`; interactive docs at `/docs`.

In development, API auth is optional only for direct loopback clients (`127.0.0.0/8` or `::1`); non-loopback clients require a configured bearer token and HTTPS. To require a bearer token, set `JARVIS_API_AUTH_TOKEN` in the ignored `backend/.env` file. Production mode (`JARVIS_ENV=production`) refuses protected API requests until a non-empty token is configured. Never commit or embed the token in Android source code. See [Security](docs/SECURITY.md).

To configure Groq and Gemini for local backend testing, follow [Cloud Provider Setup](docs/CLOUD_PROVIDERS_SETUP.md). Provider keys belong in the ignored `backend/.env` file, never in source control.

Run tests with `pytest -q` from the `backend/` directory.

## ORION AI Android branding

The installed Android application is named **ORION AI** and uses an original crimson-orb launcher icon and animated home-screen energy sphere. The moving orb is built with Jetpack Compose and accelerates while listening or thinking. The home screen also includes an original crimson sci-fi sentinel/warrior silhouette inspired by futuristic battle-royale aesthetics; it does not include or redistribute Free Fire character artwork. The Android package ID remains `ai.jarvis` to preserve install/update compatibility.

## ORION sci-fi command deck and provider connections

The Android 0.4.5 command deck uses an original crimson/cyan HUD, animated guardian core, live voice/API/agent readouts, and touch-friendly navigation panels for Chat, Agent Hub, Memory, 3D Workshop, Settings, Activity Log, and Learning Lab.

The direct Android AI client includes selectable OpenAI-compatible profiles for Groq, Google Gemini, OpenAI, OpenRouter, and DeepSeek. Each provider has its own endpoint/model profile and key-console link. API keys are stored separately per provider using Android Keystore AES-GCM encryption; switching providers no longer overwrites or accidentally reuses another provider's key. Existing single-provider keys are migrated to the provider that was selected when they were saved. The app never ships with embedded user API keys: the owner must create/paste their own provider credential once. Cloud access remains opt-in and the provider switch is disabled until the selected provider has a saved key.

The current default profile IDs are configuration defaults, not a guarantee of provider uptime, free quota, or continued model availability. Users can update provider/model configuration in future releases as vendors change their APIs. Direct client requests require internet access and the provider's own account/quota. Physical-device acceptance is still required for microphone, speech, provider connectivity, and screen layout.

## Android Agent Hub

The Android **Agent Hub** connects to the real backend agent APIs:
- Browse the 25 bounded specialist templates and create local agent profiles.
- Activate or pause saved agents.
- Choose an active agent and invoke it with a text task.
- Keep model routing local-only by default; cloud use requires turning on the per-task consent switch.
- See the provider/model response or a clear backend/configuration error in the app.

Agent profiles are role configurations, not 25 bundled models. The current backend exposes text-only inference and a bounded verified text-tool gateway; it does not grant agents unrestricted access to the phone, browser, filesystem, shell, or online accounts. A reachable backend and configured local model or explicitly enabled provider are still required for AI task execution.

## Android quick start
Open the `android/` directory in Android Studio with JDK 17 and Android SDK Platform 35 installed. The app uses minSdk 26.

The default API URL is a deliberately non-routable placeholder. To point the app at a development backend, set a Gradle project property (use the bundled wrapper — no system Gradle needed):

```bash
./gradlew assembleDebug -PJARVIS_API_BASE_URL=https://your-development-host/api/v1/
# Windows: gradlew.bat assembleDebug
```

For the Android emulator, expose the backend through a reachable HTTPS development endpoint. The release network security configuration keeps cleartext disabled except for exact app-local `localhost` and `127.0.0.1` endpoints. **Debug builds only** also permit cleartext to a literal private-LAN backend (e.g. `http://192.168.1.10:8000/api/v1/`) when the backend itself opts in with `JARVIS_ALLOW_INSECURE_LAN=true` plus an owner token — this is the supported phone-on-same-Wi-Fi setup in [docs/MOBILE_SETUP.md](docs/MOBILE_SETUP.md), and it never applies to release builds.

The Android settings screen lets the user configure the backend URL, save/clear the shared owner token, test backend reachability, and explicitly register the current app installation. Registration uses a random app-install UUID and sends only the device label, Android API level, and app version. It does not read or transmit IMEI, serial number, advertising ID, or other hardware identifiers.

## Phase 8 device API
- `POST /api/v1/device/register` — create/update registration metadata for the supplied app-install UUID.
- `GET /api/v1/device/registered` — list registration metadata.
- `DELETE /api/v1/device/register/{device_id}` — forget registration metadata.
- `GET /api/v1/device/capabilities` — return conservative server capabilities.

When a bearer token is configured, these routes require the shared owner token. Development without a configured token remains unauthenticated for local testing. Device registration is metadata only: it does not issue a device credential, create per-device authorization, or revoke the shared owner token. Runtime agent/skill execution remains disabled.

## Security
Do not commit API keys, tokens, passwords, personal data, or local environment files. See [Security](docs/SECURITY.md).

## Phase 9 security configuration
The API applies a bounded per-process request rate limit (default 120 requests/client/60 seconds), including before bearer-token checks, and enforces a 1 MiB request-body cap including streamed bodies. Security response headers are enabled; HSTS is added only for HTTPS. Rate limits are process-local and are not a substitute for a production gateway. See [Phase 9](docs/PHASE_9_SECURITY.md).

Persistent SQLite stores use WAL mode. The backend also provides internal integrity-check and atomic backup helpers; no remote database-export endpoint is exposed.


## Bounded agent tool gateway (Phase 2 foundation)
- `GET /api/v1/tools` lists the available, static tool allowlist and each handler's side-effect and verification metadata.
- `POST /api/v1/agents/{agent_id}/run` lets an active agent request up to four pure-text tool calls per run. The provider call is local-only by default; cloud fallback remains opt-in per request.
- Tool names are resolved from a static registry; JSON arguments must contain exactly one bounded `input_text` field; arbitrary names and extra arguments are rejected.
- Each tool runs through the existing durable task runner and its independent result verifier. This is not general web research, document access, shell execution, file access, or an external action gateway.
