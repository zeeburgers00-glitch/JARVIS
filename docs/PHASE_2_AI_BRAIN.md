# Phase 2 — AI Brain and Model Router

## Goal
Provide a provider-neutral AI gateway with privacy-aware local-first routing and explicit cloud fallback.

## Implemented
- [x] Typed model discovery, route and chat schemas.
- [x] Local llama.cpp OpenAI-compatible endpoint support.
- [x] Dedicated Groq provider configuration and OpenAI-compatible adapter.
- [x] Dedicated Gemini provider configuration using Google's OpenAI-compatible endpoint.
- [x] Local-first routing; Groq/Gemini are never used unless the request explicitly opts into cloud.
- [x] All providers disabled by default; missing credentials keep cloud providers unavailable.
- [x] Provider model IDs and endpoints configurable through environment variables.
- [x] Request bounds, provider timeout, error handling and Android Retrofit DTO/API methods.
- [x] Unit/API coverage for local preference, Groq, Gemini, privacy blocks and validation.

## API
- GET `/api/v1/ai/models` — list configured providers (configuration metadata, not a live health probe).
- POST `/api/v1/ai/route` — explain the selected provider without sending a prompt.
- POST `/api/v1/ai/chat` — send a chat request to eligible providers.

## Keys needed later
No API keys are needed to build or test local-only routing. When live cloud testing is requested:
- Groq: create a key at https://console.groq.com/keys and set `JARVIS_GROQ_API_KEY`.
- Gemini: create a key at https://aistudio.google.com/apikey and set `JARVIS_GEMINI_API_KEY`.

Never commit keys. Keep them in an untracked backend `.env` file for local development or a secret manager when deployed. Cloud use also requires setting the relevant `*_ENABLED=true`; each chat request must set `privacy_mode=allow_cloud`.

## Hardware policy
No model weights are downloaded automatically. On older CPU-only hardware, start with a small quantized local model and a short context; measure latency before increasing model size. Cloud inference remains optional.

## Remaining acceptance checks
- [ ] CI tests, Ruff and Android debug build pass on the final commit.
- [ ] Smoke-test local inference against a reachable llama.cpp server.
- [ ] Live Groq and Gemini calls require the user's API keys and are not claimed as tested without them.
- [ ] Add Android model settings UI, streaming/cancellation and production rate limiting in later integration work.

Phase 2 is implementation-complete when CI is green. Live provider tests remain explicitly dependent on user credentials and a running local model.
