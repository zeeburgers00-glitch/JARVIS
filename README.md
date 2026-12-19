# JARVIS

Private-first, hybrid AI assistant for Android with a modular multi-agent backend.

## Current status
Phases 1–7 — implementation and CI milestones complete (physical-device acceptance remains for voice, Android controller, and OCR). Phase 8 — persistent agent/skill registries and workflow plans in review; CI verification is running for the latest changes. Phases 9–10 remain.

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
- `docs/` — architecture, setup, security, and phase tracking.
- `.github/workflows/ci.yml` — backend test/lint and Android debug-build checks.

## Backend quick start
Use Python 3.11+.

```bash
cd backend
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# Linux/macOS: source .venv/bin/activate
pip install -e ".[dev]"
uvicorn app.main:app --reload
```

The API is available at `http://127.0.0.1:8000`; interactive docs at `/docs`.

To configure Groq and Gemini for local backend testing, follow [Cloud Provider Setup](docs/CLOUD_PROVIDERS_SETUP.md). Provider keys belong in the ignored `backend/.env` file, never in source control.

Run tests with `pytest -q` from the `backend/` directory.

## Android quick start
Open the `android/` directory in Android Studio with JDK 17 and Android SDK Platform 35 installed. The app uses minSdk 26.

The default API URL is a deliberately non-routable placeholder. To point the app at a development backend, set a Gradle project property:

```bash
gradle assembleDebug -PJARVIS_API_BASE_URL=https://your-development-host/api/v1/
```

For the Android emulator, expose the backend through a reachable HTTPS development endpoint; do not enable cleartext traffic globally.

## Security
Do not commit API keys, tokens, passwords, personal data, or local environment files. See [Security](docs/SECURITY.md).
