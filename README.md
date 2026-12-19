# JARVIS

Private-first, hybrid AI assistant for Android with a modular multi-agent backend.

## Project status
Phase 1 — Foundation (in progress).

## Principles
- Android-first client; Kotlin and Jetpack Compose.
- FastAPI backend with a clean, modular API boundary.
- Local-first data handling with optional cloud/model providers.
- Explicit user consent for permissions and device automation.
- No root requirement, security bypasses, or deployment in Phase 1.
- Lightweight defaults; no large model downloads during foundation setup.

## Repository layout
- `backend/` — FastAPI service, configuration, schemas, API routes, and tests.
- `android/` — Android application foundation (Kotlin/Compose).
- `docs/` — architecture, setup, security, and phase tracking.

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

The API will be available at `http://127.0.0.1:8000`; interactive docs at `/docs`.

## Tests
```bash
cd backend
pytest
```

## Security
Do not commit API keys, tokens, passwords, personal data, or local environment files. See [Security](docs/SECURITY.md).

## Status
This repository is under active foundation development. Features and integrations will be added in verified phases.
