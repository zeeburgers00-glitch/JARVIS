# Phase 2 — AI Brain and Model Router

## Goal
Provide a provider-neutral AI gateway with privacy-aware local-first routing and explicit cloud fallback.

## Delivered
- [x] Typed schemas for model discovery, routing and chat.
- [x] Provider configuration via environment variables; providers disabled by default.
- [x] Local-first routing.
- [x] Strict `local_only` behavior: cloud providers are never candidates.
- [x] Cloud fallback is available only when each request sets `privacy_mode=allow_cloud` and cloud credentials are configured.
- [x] OpenAI-compatible chat-completions adapter with configurable timeout and sanitized provider errors.
- [x] Combined prompt-size validation and per-message/token bounds.
- [x] Unit/API tests for routing order, privacy controls, unavailable providers and request validation.

## API
- GET `/api/v1/ai/models` — list configured providers; this is configuration metadata, not a live health probe.
- POST `/api/v1/ai/route` — explain the selected provider without sending a prompt.
- POST `/api/v1/ai/chat` — send a chat request to eligible providers.

## Configuration
See `backend/.env.example`. Do not commit API keys. Local and cloud providers are disabled by default. The local endpoint is intended for an OpenAI-compatible llama.cpp server. Cloud use requires server-side enablement and per-request `privacy_mode=allow_cloud`.

## Hardware policy
Do not download model weights automatically. On the user's older CPU-only PC, start with a small quantized model and short context; validate model choice against available RAM and measured latency. Cloud fallback is optional, not mandatory.

## Remaining integration checks
- [ ] Smoke-test against a real local llama.cpp server (requires a reachable local model endpoint).
- [ ] Add Android model settings UI and Android Keystore-backed user configuration in a later Android integration task.
- [ ] Add streaming/cancellation and production rate limiting before exposing the API publicly.
- [ ] Complete live provider security review.

## Exit criteria
Backend tests and Ruff must pass; Android debug build must remain green; privacy tests must prove that `local_only` cannot route to cloud. Live local inference is an environment-dependent acceptance test and is not claimed as passed here.
