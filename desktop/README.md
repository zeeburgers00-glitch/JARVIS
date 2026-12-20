# ORION AI — PC Command Center

A desktop-first React/Vite interface for the existing JARVIS FastAPI backend. The product identity remains **ORION AI**; backend route names and stored data are unchanged.

## Requirements
- Node.js 18+
- Python 3.11+ for the existing backend

## Start locally (Windows PowerShell)
Terminal 1:
```powershell
cd backend
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
uvicorn app.main:app --reload
```

Terminal 2:
```powershell
cd desktop
npm install
npm run dev
```

Open http://127.0.0.1:5173. The default backend URL is http://127.0.0.1:8000/api/v1.

If the backend uses a bearer token, enter it in System Settings. The token is held only in the current browser session memory; it is not stored in source files or local storage. The backend URL is saved in this browser's local storage.

## Current integration
- Health check: `GET /health`
- Agent list and activate/pause: `GET /agents`, `POST /agents/{id}/start|stop`
- Skills list and enable/disable: `GET /skills`, `POST /skills/{id}/enable|disable`
- Recent task list: `GET /tasks`
- Provider/model list: `GET /ai/models`
- Neural chat: `POST /ai/chat` with explicit local-only default; cloud use requires selecting "Allow cloud".

Memory is intentionally not fetched yet: the existing API requires a separate 32–128 character `X-JARVIS-Memory-Key`. This UI does not invent or bypass that secret. Skills without an approved runtime handler remain non-executable.

## Browser CORS
For local Vite development, set this in `backend/.env` if browser requests are blocked:
```dotenv
JARVIS_CORS_ORIGINS=["http://127.0.0.1:5173","http://localhost:5173"]
```
Restart the backend after changing environment settings.

## Build
```powershell
npm run build
```

This is a local desktop web UI foundation, not yet a packaged Windows installer. No deployment is performed. Android source, workflows, and existing PRs are untouched.
