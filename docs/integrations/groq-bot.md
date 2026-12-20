# Groq and groq-bot integration

JARVIS already contains a first-party Groq provider in `backend/app/core/config.py` and `backend/app/core/model_router.py`. The chat API uses the OpenAI-compatible Groq endpoint, so the separate `cedroid/groq-bot` Flask/Termux application is **not** copied wholesale into the FastAPI backend.

## Enable Groq

Set these variables in the backend's private `.env` file:

```dotenv
JARVIS_GROQ_ENABLED=true
JARVIS_GROQ_MODEL_ID=llama-3.3-70b-versatile
JARVIS_GROQ_BASE_URL=https://api.groq.com/openai/v1
JARVIS_GROQ_API_KEY=replace-with-your-own-key
```

Never commit `.env`, paste API keys into GitHub issues, or put provider keys in the Android app. Keep the key on the backend.

Restart the backend, then check:

- `GET /api/v1/ai/models` — lists Groq only when enabled and configured.
- `POST /api/v1/ai/route` with `{"task_type":"chat","privacy_mode":"allow_cloud","device_tier":"lite"}` — reports the selected provider.
- `POST /api/v1/ai/chat` — sends an OpenAI-compatible chat-completions request.

Example request:

```json
{
  "task_type": "chat",
  "privacy_mode": "allow_cloud",
  "device_tier": "lite",
  "messages": [{"role": "user", "content": "Hello"}]
}
```

Cloud use is deliberately opt-in. Requests with `privacy_mode: "local_only"` never select Groq. If a local model is configured, it is tried first; cloud fallback is available only when the request explicitly sets `allow_cloud`.

## What is reused from groq-bot

| groq-bot capability | JARVIS status |
| --- | --- |
| Groq chat completion | Already supported by JARVIS's Groq model router and `/ai/chat`. |
| Lightweight TF-IDF RAG | JARVIS has its own local, per-user SQLite knowledge store and search API at `/knowledge`; automatic retrieval injection into chat is not included in this provider setup. |
| Per-sender WhatsApp session memory | Not imported. JARVIS memory is a separate, user-scoped feature. |
| WhatsAuto Flask webhook and Cloudflare tunnel manager | Not imported into the FastAPI service. JARVIS's existing WhatsApp route is a Meta WhatsApp Cloud webhook receiver and currently acknowledges events without sending replies. |
| Termux wake lock / Android phone hosting | Not applicable to the JARVIS PC backend. |

The upstream groq-bot expects a Groq API key and a separate WhatsAuto/Termux setup. JARVIS does not silently create a public Cloudflare tunnel or expose a webhook.

## Security and privacy

- Groq is a cloud provider: prompts sent to it leave the local machine.
- Keep cloud routing disabled unless the user explicitly chooses cloud processing.
- Do not log message text, phone numbers, or API keys.
- Do not enable outbound WhatsApp messages until an authenticated, rate-limited, approval-aware send flow is implemented and tested.

## Upstream

- Source: https://github.com/cedroid/groq-bot
- JARVIS provider implementation: `backend/app/core/model_router.py`
- JARVIS chat endpoint: `backend/app/api/ai.py`
- JARVIS local knowledge store: `backend/app/core/knowledge_store.py`
