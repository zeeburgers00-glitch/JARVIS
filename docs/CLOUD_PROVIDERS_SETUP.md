# Groq + Gemini Cloud Provider Setup

This repository already includes OpenAI-compatible adapters for both providers. This guide configures them for local backend development. No API key is required by CI, and no key should be committed.

## 1. Create API keys

- Groq: https://console.groq.com/keys
- Gemini: https://aistudio.google.com/app/apikey

Create each key in its provider console. Keep both values private.

## 2. Create the backend environment file (Windows PowerShell)

From the repository root:

```powershell
Copy-Item backend/.env.example backend/.env
notepad backend/.env
```

In `backend/.env`, set:

```dotenv
JARVIS_GROQ_ENABLED=true
JARVIS_GROQ_MODEL_ID=llama-3.3-70b-versatile
JARVIS_GROQ_BASE_URL=https://api.groq.com/openai/v1
JARVIS_GROQ_API_KEY=paste_your_groq_key_here

JARVIS_GEMINI_ENABLED=true
JARVIS_GEMINI_MODEL_ID=gemini-2.5-flash
JARVIS_GEMINI_BASE_URL=https://generativelanguage.googleapis.com/v1beta/openai
JARVIS_GEMINI_API_KEY=paste_your_gemini_key_here
```

Replace the two example key values with your real keys. Do not add quotes unless the provider key itself contains them. Keep `backend/.env` untracked; the repository .gitignore already excludes `.env` files.

## 3. Start or restart the backend

```powershell
cd backend
.venv\Scripts\Activate.ps1
uvicorn app.main:app --reload
```

If the virtual environment does not exist yet, create it and install dependencies first:

```powershell
py -3.11 -m venv .venv
.venv\Scripts\Activate.ps1
python -m pip install -e ".[dev]"
uvicorn app.main:app --reload
```

## 4. Verify provider configuration

Open:

- http://127.0.0.1:8000/docs
- GET http://127.0.0.1:8000/api/v1/ai/models

When both keys are present and both providers are enabled, the model list should include `groq` and `gemini`. This endpoint confirms configuration only; it does not make a live provider request.

## 5. Make a cloud-enabled chat request

Cloud use is intentionally blocked by the default `local_only` privacy mode. To explicitly permit cloud processing, send `privacy_mode: "allow_cloud"`:

```json
{
  "task_type": "chat",
  "privacy_mode": "allow_cloud",
  "device_tier": "standard",
  "messages": [
    {"role": "user", "content": "Hello JARVIS"}
  ],
  "max_tokens": 512,
  "temperature": 0.4
}
```

POST the JSON to `/api/v1/ai/chat`. With both cloud providers configured and no local model, JARVIS tries Groq first and then Gemini if the first provider request fails. If a local model is configured, it remains first; cloud fallback is only eligible for a request explicitly set to `allow_cloud`.

## Security notes

- Never paste API keys into chat, GitHub source files, commits, issues, or logs.
- Never put provider keys in the Android app. Requests must go through the backend.
- `backend/.env` is for local development only and is ignored by Git.
- GitHub Actions secrets do not automatically configure a running backend. There is currently no deployed backend in this project, so adding repository secrets alone would not connect the app to either provider.
- For a future deployment, add the same environment variables to the hosting provider's secret/environment settings. Do not deploy until explicitly requested.
- Cloud requests send prompt content to the selected provider. Use `local_only` for prompts that must not leave the device/backend environment.
- Live Groq/Gemini connectivity cannot be verified until you supply the keys locally and run a live request.
