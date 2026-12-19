# Integration Priority — What Gets Built When (and What Does Not)

Everything is sequenced for the real hardware: **Intel i5 2nd-gen, 16 GB
RAM, no GPU, ~100 GB storage, Android-first, local PC backend, 2 users,
free/OSS first, cloud only with explicit consent. No deployment.**

## P0 — Foundation (done / in flight)

- Backend hardening, registries, model router consent logic (done, tested)
- Android Phase 1+2 (PR #6, CI green) · Task runtime (PR #9) · Agent
  templates (PR #10) · Design tokens (PR #7, rebase after #6) · Docs (PR #8)
- Audit + catalogs + emotion/Learning-Lab foundations (this commit)

## P1 — Next safe integrations (after P0 merges)

- **Ollama or llama.cpp** local inference (≤3B Q4, one model at a time,
  lazy load) behind existing ModelRouter kinds
- **faster-whisper** (small/base, CPU) offline STT; **openWakeWord** (ONNX)
  wake word; Android TTS tuning for Urdu/English
- **MarkItDown** for document ingestion into SQLite memory/RAG (Phase 5)
- Memory design inspired by Mem0 concepts — implemented natively on
  SQLite first; vector DB only after a benchmark on this CPU
- PydanticAI *or* native orchestrator completion — decide after PR #9 lands

## P2 — Evaluate when the phase arrives

LangGraph (MIT) if graph workflows outgrow native runtime; LiteLLM
**only after manual LICENSE review** (API says NOASSERTION); Qdrant/
Chroma/FAISS/embeddings small-models; Cloudy/AndroidLiquidGlass UI
effects behind performance tiers (PR #7 first); browser-use with
approval gates; OpenHands/Continue as *references*, not dependencies.

## P3 — Business modules (official APIs, owner accounts, approvals)

Trading center paper-first (Freqtrade = GPL study-only); YouTube
Studio (OAuth, publish requires confirmation); Shopify (merchant API);
freelancing/CRM; payments sandbox (JazzCash/Easypaisa/Raast —
investigate onboarding; never store PINs/OTPs; verify server-side).

## Rejected for this hardware / policy

vLLM, Text Generation Inference (GPU-oriented) · ComfyUI GPU workflows
on the local PC · AutoGen (archived) · any no-license code reuse ·
1000-model loading · mandatory paid APIs · silent cloud use.

## Agent catalog growth rule

Profiles are *data* on one shared runtime: 25 functional first
(PR #10 starts with 5 templates), then expand by category only when
each profile has tools, permissions, limits and a test. Count is never
inflated with empty duplicates. 1000+ is the long-term catalog target,
validated profile-by-profile (master Phase 16).
