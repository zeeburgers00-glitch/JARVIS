# JARVIS — APIs Connected vs Remaining Work (analysis 2026-12-20 snapshot)

**Short mein:** APIs pehle se lagi hui hain aur `main` (e68cf53) par
backend ke **184 tests pass** + CI green hai. Agent catalog 36 families
× 25 templates = **900 generated profiles** tak pohanch gaya hai.
Asal baaki kaam: phone control (Accessibility), wake word/offline
voice, gehra agent execution loop, embeddings, real user accounts,
aur business modules (trading/YouTube/Shopify/payments) — ye sab
abhi nahi hain. Neechay tafseel hai.

Note: `main` ek nayi root commit (e68cf53, "Fix ORION provider API
replies and persistent consent") se rewrite ho chuki hai; purani
history wali ~50 branches is par directly merge nahi hongi —
cherry-pick/review chahiye hoga.

## 1. APIs already connected (backend, 17 modules / 75 routes)

| Area | Endpoints | Status |
|---|---|---|
| System | `/health`, `/version`, `/config`, `/diagnostics`, device register/capabilities/profile | Working, tested |
| AI / model router | `/ai/models`, `/ai/route`, `/ai/chat` (local llama.cpp-style, experiential gateway, Groq, Gemini, generic OpenAI-compatible — sab opt-in, consent-gated) | Working, fallback order tested |
| Brain | `/brain/plan`, `/brain/dispatch` (409 unless approved=true) | Working |
| Agents | CRUD + start/stop; catalog endpoint (900 generated profiles) | Working; profiles are data, executed via tasks |
| Tasks / chains / runs | `/tasks` (+run/cancel), `/task-chains`, `/agent-runs`, `/workflows` (+validate), workflow executor | Working but bounded (see §3) |
| Skills / tools | `/skills` CRUD + enable/disable + permission review; `/tools` allowlisted specs + OpenAI function schemas | Working, hard-coded allowlist only |
| Memory | `/memory` create/search/delete, scoped by memory-key digest | Working (keyword search) |
| Knowledge / RAG | `/knowledge` add/search/delete; learning documents per course; chunk scoring by term frequency | Working (no embeddings yet) |
| Learning | `/learning/courses`, progress GET/PUT, categories, documents, course knowledge; `/assessments` | Working |
| Automation | `/automation/plans` create/list/approve/cancel (hashed approval tokens, expiry) | Working; approval never executes by itself |
| WhatsApp | `/integrations/whatsapp/webhook` GET verify + POST receive, `/status` | Receive/verify only |
| Business | `/business/economics/calculate` (unit economics) | Calculator only |

## 2. APIs already connected (Android)

- **Direct AI:** Groq / Gemini / OpenAI-compatible presets with the
  user's own key in encrypted Keystore storage (`DirectAiClient`).
- **Backend client:** health/version/device/ai endpoints via Retrofit
  (`JarvisApi`), LAN mode, bearer token store.
- **Voice:** `SpeechRecognizer` (STT) + Android `TextToSpeech`.
- **Phone commands:** open app/settings, torch, volume, alarm,
  call-with-confirmation, time/date/battery (Phase 2, PR #6).
- **Screens wired:** Home, Chat, More, Log, Learning Lab, Memory,
  Agent Hub, ORION 3D Editor; design tokens + permission catalog.
- **Update checker** against GitHub release `mobile`.

## 3. Partially done (exists, but limited)

- **Task runtime:** executes built-in text transforms (word/char count,
  case, slugify...) with verification — gehra LLM tool-calling loop,
  step limits/retries/checkpoints abhi poori tarah nahi.
- **Knowledge search:** keyword term-count over 1200-char chunks;
  embeddings/vector search nahi (benchmark ke baad hi add hoga).
- **Memory isolation:** memory-key digest scoping hai, lekin server
  par **real user accounts/RBAC nahi** — ek shared bearer token hi auth hai.
- **WhatsApp:** webhook verify/receive/count; **send/reply flow nahi**.
- **Model router:** `task_type`/`device_tier` accept hote hain lekin
  selection mein istemal nahi; health checks, token/cost usage
  tracking nahi. Local model endpoint ready hai, lekin user's PC par
  model chala kar benchmark baaki hai (i5-2nd-gen → ≤3B Q4 only).
- **Version mismatch:** backend `0.2.0`, Android `0.4.4`.

## 4. Still missing (add karna baaki hai) — priority order

1. **Branch/history cleanup (M1):** ~50 purani branches (feat/*,
   feature/*, integrate/*) purani history par hain — khaas tor par
   `feat/bilingual-emotional-voice-media`,
   `feature/bounded-skill-runtime-v1`,
   `feature/900-agent-profile-catalog-v1`,
   `feat/3d-sci-fi-dashboard-device-control` review karke best parts
   cherry-pick karo; baqi close. PR #7 closed-unmerged tha lekin uske
   design tokens/screen main mein aa chuke hain.
2. **Phone control — AccessibilityService (M2):** screen read, tap by
   text, type, scroll, swipe, back/home. Abhi sirf intents/settings/
   torch/volume/call hain. Har action confirmation + STOP ke saath.
3. **Wake word + offline voice (M3):** openWakeWord (ONNX) "Jarvis"
   sunna battery-friendly tareeqe se; offline STT (whisper tiny/base
   ya faster-whisper backend par); Urdu TTS tuning. Abhi recognizer
   system/network-dependent hai.
4. **Gehrа agent loop (M4):** brain plan → tools (allowlist) → verify
   → retry/step-limit ke saath asal multi-step execution, Android
   se approval flow ke saath.
5. **Accounts & security (M5):** 2 users ke real accounts, RBAC,
   per-user memory_key derivation, prompt-injection defenses,
   metrics/observability, backup/restore.
6. **Business modules (M6+, official APIs, approvals):** trading
   paper engine (abhi sirf economics calculator + courses),
   YouTube upload pipeline (OAuth, publish = confirm), Shopify
   store APIs, JazzCash/Easypaisa/Raast sandbox (verification
   server-side; PIN/OTP kabhi store nahi).
7. **Release:** signed release APK + Play Store prep (Accessibility
   policy declaration), instrumented Android tests.

## 5. Hardware guardrails (unchanged)

i5 2nd-gen / 16 GB / no GPU: quantized ≤3B models, one at a time,
lazy load; cloud sirf consent + owner key; vLLM/TGI rejected;
embeddings/vector DB sirf benchmark ke baad.
