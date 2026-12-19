# JARVIS Repository Audit — 2026-12-19

**Short mein:** Backend foundation asal mein kaam karta hai (auth, model router,
registries, workflow validation) lekin execution engines jaan-bujh kar band hain.
Android Phase 1+2 (Liquid Glass UI, direct API, local voice commands) PR #6 par
ready hai aur CI green hai. Agents/skills/trading/YouTube waghera abhi
*declarative* (sirf profiles/manifests) hain — asal execution PR #9/#10 aur
baad walay phases mein aayegi. Koi feature "working" tabhi likha hai jab test
ya endpoint asal mein exercise hua ho.

## 1. Snapshot

| Item | State |
|---|---|
| `main` | `ee7160f`, backend 0.2.0, CI green |
| This branch (`arena/f17f0aa4-jarvis`) | Android v0.4.0 (Phase 1 UI/direct API + Phase 2 service/commands), PR #6 open, CI run 50520982153 green |
| Backend tests | 84 baseline passed; 101 passed after this audit's foundation additions |
| Android | Debug + release APK build in CI (compiles; no instrumented tests yet) |

## 2. Open pull requests (all preserved, none merged without owner permission)

| PR | Branch → Base | Content | Coordination note |
|---|---|---|---|
| #6 | `arena/f17f0aa4-jarvis` → `main` | Android Phase 1+2 (v0.4.0) | **Merge first.** #9 is stacked on this branch. |
| #7 | `feature/jarvis-liquid-ui-foundation` → `main` | `JarvisDesignTokens.kt` + MainActivity UI + design doc | Touches `MainActivity.kt` — conflicts with #6 expected. Rebase #7 onto merged #6 before merging. |
| #8 | `feature/jarvis-agent-learning-blueprint` → `main` | Docs: agent OS architecture + Learning Lab curriculum | Docs-only, safe to merge anytime. |
| #9 | `feature/agent-os-task-runtime` → `arena/f17f0aa4-jarvis` | Bounded task runtime (`task_runtime.py`, `/tasks` API) | Merge after #6. |
| #10 | `feature/agent-factory-templates` → `feature/agent-os-task-runtime` | Five agent factory templates | Merge after #9. |

Other branches seen: `phase-8-sqlite-validation`, `phase-10-liquid-glass-release`,
`mobile-readiness-fixed`, `arena/46e121ba-jarvis` (old, superseded by PR #6 lineage).
Inspect before reusing; do not assume they are dead or alive.

## 3. What already works (verified by tests/endpoints)

- **Auth & hardening:** Bearer-token auth (fail-closed), LAN opt-in mode with
  private-IP checks, per-IP rate limiting before auth, request-body limits,
  security headers, opt-in CORS. Tests: `test_api_auth`, `test_lan_mode`,
  `test_rate_limiter`, `test_request_limits`.
- **Model router:** local-first selection; cloud only when the request sets
  `privacy_mode="allow_cloud"`. `/ai/models`, `/ai/route`, `/ai/chat` with
  ordered fallback across eligible providers. Tests: `test_model_router`.
- **Registries:** agents & skills CRUD persisted in SQLite (WAL, 0600 file,
  metadata-only audit events). Tests: `test_registry_persistence`,
  `test_registry_audit`, `test_sqlite_storage`.
- **Workflow validation:** unknown/inactive agent and disabled-skill checks,
  dependency cycle detection, persisted status `validated|draft`.
  Tests: `test_workflows`.
- **Automation approval:** allowlisted plans with hashed one-time approval
  tokens and expiry. Approval **never executes** anything.
  Tests: `test_automation`.
- **Permission review:** per-skill risk summary; `execution_allowed` is
  literally `False` today. Tests: `test_skills`.
- **Android (PR #6):** Liquid Glass home + ON/STOP, direct API mode
  (Groq/Gemini/OpenAI key in encrypted Keystore storage), update checker,
  action log, foreground service with STOP, local voice commands
  (apps, torch, volume, alarm, call-with-confirmation, time/date/battery).
  Verified by CI compile; on-device behavior needs the owner's phone test.

## 4. Partially implemented

- **AgentFactory:** creates/lists/starts-stops *declarative profiles only*.
  No task execution — that is PR #9 (in flight) and master Phase 2.
- **SkillRegistry:** stores manifests and enable/disable only. No tool
  gateway executes skills yet (master Phase 4).
- **ModelRouter:** routing logic real, but no provider health checks, no
  token/cost usage accounting, no task-type-based selection yet
  (`task_type`/`device_tier` are accepted and ignored — see placeholders).
- **Memory:** Android stores key/token/action-log locally; backend chat is
  stateless per request. No long-term memory or RAG yet (master Phase 5).
- **Voice:** Android SpeechRecognizer + TTS only. No wake word, no offline
  STT, no Urdu TTS tuning yet (master Phase 7).
- **OCR:** ML Kit dependency is declared in Gradle; end-to-end OCR feature
  completeness on-device is unverified in this audit.
- **Learning Lab:** course catalog + per-user progress code added in this
  audit commit (`learning_catalog.py`, 18 courses / 83 lessons, metadata
  only). No UI, no exercise runner, no persistence table yet (Phase 6).
- **Emotion engine:** deterministic EN/Roman-Urdu mood estimator added
  (`emotion.py`) with tests. Not yet wired into `/ai/chat` or Android TTS.

## 5. Placeholders (looks done, is not)

- Backend `app_version` still `0.2.0` while Android is `0.4.0`.
- `/ai/models` reports the same hardcoded capability list for every model.
- Automation plans and approval tokens live **in memory only** — lost on restart.
- Registry audit actor is hardcoded to `local_api_unverified`
  (single shared token = no real per-user identity yet).
- Course catalog entries are metadata/links; "training" JARVIS on them means
  retrieval/prompts/progress (Phase 5/6), **not** model retraining.

## 6. Missing (planned by master phase)

Multi-agent execution engine (parallel/sequential/dependencies/retries/
checkpoints — PR #9 partial), skills tool gateway & marketplace UI,
per-user accounts/RBAC + server-side secret vault, long-term memory & RAG,
Learning Lab UI/exercises, wake word + offline STT/TTS, computer vision,
trading center (paper-first), YouTube studio, Shopify, freelancing CRM,
payment sandbox (JazzCash/Easypaisa/Raast — onboarding-gated), full Android
dashboard screens, observability/metrics, backup/restore, Android
instrumented tests.

## 7. Unsafe / needs improvement

1. **Single shared API token** = both authorized users have full access;
   server-side per-user isolation does not exist yet. Android-side stores
   are per-device/per-app, which helps but is not a server boundary.
2. **LAN mode** is opt-in and documented, but token still travels over
   plaintext HTTP on the LAN — trusted-home-network only.
3. **No prompt-injection defenses yet** beyond "skills never execute" and
   cloud-consent gating. Required before any tool-execution phase.
4. **Debug-signed APKs** for sideloading; release signing only via
   env/secrets (correct), Play Store signing still to set up.
5. `model_router` ignores `task_type`/`device_tier` — resource-aware
   routing on the i5-2nd-gen must be implemented before local models
   are enabled by default.

## 8. Reuse decisions

- Keep: `RegistryStore` SQLite pattern, `ModelRouter` consent logic,
  `PermissionReview` risk model, Android Keystore stores, `ActionLogStore`.
- Extend in place (do not duplicate): `AgentFactory` ← PR #10 templates;
  workflow validation ← PR #9 runtime execution.
- Hardware rule: i5 2nd-gen / 16 GB / no GPU → quantized models ≤3B
  (Q4) via llama.cpp/Ollama, lazy-loaded, one model at a time.
  vLLM and Text Generation Inference are **rejected** for this hardware
  (GPU-oriented). ComfyUI GPU workflows likewise optional/cloud-only.

## 9. Courses & the linked Google Drive folder

The owner's Drive folder could not be opened from the sandbox (outbound
host allowlist), so nothing from it was ingested or copied. Public free
course metadata was cataloged instead (`learning_catalog.py` +
`docs/AGENT_SKILLS_COURSES_CATALOG.md`). To use Drive material later:
export/share files into the repo (e.g. a `courses/` folder) or paste
individual links; ingestion then happens as RAG documents with licenses
checked per item. Reading courses does **not** retrain LLM weights —
knowledge use is retrieval + instructions + evaluation.
