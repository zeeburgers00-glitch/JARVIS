# Delivery Phases

- [x] Phase 1 — Foundation: FastAPI backend, Android Compose shell, Room storage, Retrofit API client, device capability detection, security baseline, documentation, tests and CI.
- [x] Phase 2 — AI brain and model router: local-first model selection, explicit cloud fallback, model discovery/chat APIs, privacy guardrails and request validation. Live llama.cpp and cloud-provider smoke tests remain credential/server-dependent.
- [x] Phase 3 — Agent factory and lifecycle: declarative agent profiles and lifecycle API.
- [x] Phase 4 — Skills registry and permissions: declarative skill manifests, permission allowlists, lifecycle APIs, validation and tests.
- [x] Phase 5 — Voice intelligence implementation: Android speech recognition and TextToSpeech adapters, runtime microphone permission prompt, start/stop/cancel controls, and English/Urdu language selection. Physical-device end-to-end validation remains.
- [x] Phase 6 — Android controller implementation: user-initiated Android settings shortcuts, capability checks, device/RAM/CPU/storage/battery summary, visible status feedback, and permission rationale. Physical-device acceptance remains.
- [x] Phase 7 — Vision and user-authorized automation implementation: Android Photo Picker plus on-device Latin OCR; backend allowlisted automation proposals with one-time approval tokens, expiry, cancellation, strict payload validation, and no server-side execution. Physical-device OCR acceptance remains. See `docs/PHASE_7_VISION_AUTOMATION.md`.
- [x] Phase 8 — Advanced agents and workflow planning: SQLite-persisted agent/skill registries and declarative workflow DAGs, dependency and lifecycle validation, permission review, metadata-only audit trail, device registration metadata, shared owner-token API protection, and Android Keystore token storage. No workflow/skill execution or per-device credentials. See `docs/PHASE_8_WORKFLOWS.md`.
- [x] Phase 9 — Testing, optimization, and security hardening implementation: loopback-only tokenless development access, bounded rate limiting, streamed request-size enforcement, security headers, SQLite WAL and per-connection synchronous tuning, integrity-checked atomic backups, regression tests, and `pip-audit` in CI. Latest-head CI verification is tracked in GitHub Actions; physical Android acceptance remains.
- [x] Phase 10 implementation — Liquid Glass-inspired Compose visual system, debug/release APK packaging, optional environment-based signing, CI APK artifact upload, and release/device-acceptance guide. Physical-device acceptance and user-provided signing keystore remain outstanding; no public deployment is included.
- [ ] Phase 11 — ORION desktop parity (in progress): emotional TTS delivery profiles and original voice-interaction tones are implemented on the orion-openultron-integration branch with unit tests. Windows Tauri client, TinyASR JNI integration, true local wake-word engine, optional music, and branded Windows installer are not yet implemented. See docs/OPENULTRON_PARITY_PLAN.md.

## Project-wide boundaries
- Local-first behavior remains the default; cloud inference requires explicit per-request `allow_cloud` consent and configured provider credentials.
- No API keys, owner tokens, signing keys, or local database files belong in Git.
- Runtime agent/skill execution, arbitrary shell access, hidden monitoring, and remote deployment are not enabled.
- The shared owner token is not multi-user identity or per-device authorization. Device registration stores metadata only.
- Phase implementation/CI does not replace physical Android acceptance testing.
