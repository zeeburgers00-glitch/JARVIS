# Delivery Phases

- [x] Phase 1 — Foundation: FastAPI backend, Android Compose shell, Room storage, Retrofit API client, device capability detection, security baseline, documentation, tests and CI. Backend tests, Ruff and Android debug build passed in CI run 50480164626.
- [x] Phase 2 — AI brain and model router: local-first model selection, explicit cloud fallback, model discovery/chat APIs, privacy guardrails and request validation implemented; backend tests, Ruff and Android debug build passed in CI run 50481769655. Live llama.cpp and cloud-provider smoke tests remain credential/server-dependent.
- [x] Phase 3 — Agent factory and lifecycle: declarative agent profiles and lifecycle API; backend tests, Ruff and Android debug build passed in CI run 50482804810.
- [x] Phase 4 — Skills registry and permissions: declarative skill manifests, category and permission allowlists, registration/list/detail/enable/disable/delete APIs, validation and lifecycle tests; backend tests (24 passed), Ruff and Android debug build passed in CI run 50483867316.
- [x] Phase 5 — Voice intelligence: Android speech recognition and TextToSpeech adapter, runtime microphone permission prompt, Compose start/stop/cancel controls, spoken-response test and English (US)/Urdu (Pakistan) recognition language selection; backend tests and Android debug build passed in CI run 50485013423. Physical-device end-to-end validation remains.
- [x] Phase 6 — Android controller implementation: explicit user-initiated Wi-Fi, Bluetooth, display, sound, JARVIS app details and app notification settings shortcuts; runtime capability checks disable unsupported shortcuts; device/API/RAM/CPU-ABI/storage/battery summary, visible status feedback, microphone privacy explanation, a pre-permission rationale dialog with Continue/Not now choices, and manual device-status refresh. No silent system changes or root access. GitHub Actions run #110 (50489890024) passed both Android debug build and backend tests after the scroll-layout update. Physical-device acceptance checklist is documented separately and remains to be run on real hardware.
- [ ] Phase 7 — Vision and user-authorized automation (implementation in progress): Android Photo Picker plus on-device Latin OCR; backend allowlisted automation proposals with 15-minute expiry, explicit approval/cancellation, strict payload validation, and no server-side execution. See `docs/PHASE_7_VISION_AUTOMATION.md`.
- [ ] Phase 8 — Advanced agents and integrations.
- [ ] Phase 9 — Testing, optimization and security review.
- [ ] Phase 10 — APK completion and release preparation.

No deployment is included in these phases unless explicitly approved later.
