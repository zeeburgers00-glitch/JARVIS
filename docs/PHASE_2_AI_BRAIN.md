# Phase 2 — AI Brain and Model Router

## Goal
Build a provider-neutral AI gateway that can route requests to an explicitly configured local model or, only with explicit request consent, a configured cloud model.

## Scope
- [x] Typed request/response schemas for model discovery, routing and chat.
- [x] Provider configuration via environment variables; all providers disabled by default.
- [x] Local-first routing with strict `local_only` privacy behavior.
- [x] Explicit cloud fallback only when the request allows cloud and cloud credentials are configured.
- [x] OpenAI-compatible chat-completions adapter with timeout and sanitized provider errors.
- [x] Unit/API tests for provider selection and privacy guardrails.
- [ ] Add model capability metadata and tier-aware model profiles.
- [ ] Add streaming responses, cancellation and request-size/rate limits.
- [ ] Add Android model settings UI and secure credential configuration.
- [ ] Verify llama.cpp integration against a real local server and document low-RAM model profiles.
- [ ] Complete CI verification and security review.

## API
- GET `/api/v1/ai/models` — list configured providers (does not probe provider health).
- POST `/api/v1/ai/route` — explain the selected provider without sending a prompt.
- POST `/api/v1/ai/chat` — send a chat request to the selected provider.

## Configuration
See `backend/.env.example`. Do not commit API keys. Local and cloud providers are disabled by default. The local endpoint is intended for an OpenAI-compatible llama.cpp server. Cloud use requires both server-side enablement and per-request `privacy_mode=allow_cloud`.

## Hardware policy
Do not download model weights automatically. On the user's older CPU-only PC, start with a small quantized model and short context; exact model choice must be validated against available RAM and measured latency. Cloud fallback is optional, not mandatory.

## Exit criteria
- All backend tests and Ruff checks pass.
- Android debug build remains green.
- Privacy routing tests prove that `local_only` cannot use cloud.
- Real local inference is smoke-tested with a configured local endpoint.
