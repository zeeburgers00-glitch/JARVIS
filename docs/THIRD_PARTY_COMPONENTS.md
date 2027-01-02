# Third-Party Components — License & Integration Register

Checked via GitHub API on 2026-12-19 (metadata only; **no code copied**).
Rule: a component is "integrated" only when this repo actually depends on
it and its license/attribution is recorded here. Research candidates are
not integrations.

## Already integrated (existing dependencies)

| Component | Where | License | Notes |
|---|---|---|---|
| FastAPI / Starlette | `backend/pyproject.toml` | MIT | Backend framework |
| Uvicorn | backend | BSD-3-Clause | ASGI server |
| Pydantic / pydantic-settings | backend | MIT | Schemas/settings |
| httpx | backend + Android (OkHttp/Retrofit separately) | BSD-3-Clause | HTTP clients |
| pytest / ruff | backend dev | MIT / MIT | Tests/lint |
| AndroidX Compose + Material3 | `android/app/build.gradle.kts` | Apache-2.0 | UI |
| Room (+KSP) | Android | Apache-2.0 | Local DB |
| OkHttp / Retrofit / Gson | Android | Apache-2.0 | API client |
| ML Kit text recognition | Android | Google terms (SDK) | OCR dependency; feature completeness unverified in audit |

## Checked candidates (research only — nothing integrated yet)

| Repository | License (API) | Activity | JARVIS fit / decision |
|---|---|---|---|
| langchain-ai/langgraph | MIT | active | P1 candidate for orchestrator graphs; decide vs. native runtime (PR #9) before adding |
| crewAIInc/crewai | MIT | active | P2; heavy — only if LangGraph/native insufficient |
| pydantic/pydantic-ai | MIT | active | P1 candidate; aligns with existing Pydantic stack |
| huggingface/smolagents | Apache-2.0 | active | P2 reference for lightweight agents |
| ollama/ollama | MIT | active | **P0/P1 local inference** for i5-2nd-gen with small Q4 models |
| ggml-org/llama.cpp | MIT | active | **P0/P1 local inference** CPU-first; also future Android option |
| BerriAI/litellm | NOASSERTION | active | ⚠️ Read LICENSE file manually before any use; do not assume permissive |
| SYSTRAN/faster-whisper | MIT | active | P1 offline STT (CPU, small models) |
| dscripka/openWakeWord | Apache-2.0 | pushed 2025-12-30 | P1 wake word (ONNX) — matches existing roadmap |
| qdrant/qdrant | Apache-2.0 | active | P2 vector DB only if SQLite/FAISS benchmarks justify |
| chroma-core/chroma | Apache-2.0 | active | P2 alternative to Qdrant |
| mem0ai/mem0 | Apache-2.0 | active | P1 memory *concepts*; prefer lightweight SQLite design first |
| facebookresearch/faiss | MIT | active | P2 embedded vector search candidate |
| UKPLab/sentence-transformers | Apache-2.0 | active | P2 embeddings (CPU-heavy; small models only) |
| microsoft/markitdown | MIT | active | P1 document→markdown ingestion for RAG |
| openai/whisper | MIT | pushed 2026-08-31 | Reference; faster-whisper preferred on CPU |
| rhasspy/piper | MIT | **archived** | ⚠️ Upstream archived — check maintained forks before TTS phase |
| Kyant0/AndroidLiquidGlass | Apache-2.0 | active | P2 UI reference; do not copy blindly (PR #7 coordinate) |
| skydoves/Cloudy | Apache-2.0 | active | P2 blur effects; performance tiers required |
| android/nowinandroid | API returned 404 on check day | — | ⚠️ Re-verify location/license before Phase 14 |
| browser-use/browser-use | MIT | active | P2 browser automation; approval-gated only |
| OpenInterpreter/open-interpreter | Apache-2.0 | active | P2 reference; **no** unrestricted shell execution design |
| All-Hands-AI/OpenHands | MIT | active | P2 coding-agent reference; heavy for i5-2nd-gen |
| freqtrade/freqtrade | **GPL-3.0** | active | ⚠️ Study concepts only. Copying code would make JARVIS GPL — needs explicit owner license decision |
| jesse-ai/jesse | MIT | active | P3 trading research/backtest reference |

## Explicitly avoided for now

- **microsoft/autogen** — archived upstream (owner-reported); prefer
  actively maintained alternatives (LangGraph / PydanticAI / native).
- **vLLM / text-generation-inference** — GPU-oriented; unsuitable for
  CPU-only i5-2nd-gen target.
- Any `NOASSERTION`/no-license repo — concepts only, zero code reuse.

## Catalog

Full topic crawl: `docs/REPOSITORY_CATALOG.csv` (6310 unique candidates,
2026-12-19, `scripts/discover_repositories.py`). Every row is
`candidate-needs-review`; license column is GitHub's SPDX detection and
must be re-checked in the repo's LICENSE file before integration.


## Additional repositories reviewed (2027-01-02)

These repositories were inspected for fit and license. They remain research/reference inputs unless a row explicitly says otherwise.

| Repository | License | Decision for ORION AI |
|---|---|---|
| codeWithNitish01/OpenUltron | Apache-2.0 | Desktop/voice/installer reference. No upstream code or media assets copied on this branch. Any future copied code must retain Apache notices and attribution. |
| dkaraush/tinyasr | Apache-2.0 | Integrated as the desktop TinyASR WebAssembly Voice Studio with upstream LICENSE/attribution, first-use model downloads from Hugging Face and transcript handoff to chat. Android JNI integration and target-device benchmarks remain pending. |
| open-jarvis/OpenJarvis | Apache-2.0 | Local-first agent architecture and skill catalog reference; avoid duplicating the existing native JARVIS registries. |
| cheaper-inference/OmniRoute | MIT | Candidate local inference gateway. Existing model router supports explicit OpenAI-compatible endpoints; gateway operation and provider policy must be configured separately. |
| tashfeenahmed/freellmapi | MIT | Alternative inference gateway; README warns free tiers have variable availability and no SLA. Do not run alongside OmniRoute without a concrete need. |
| affaan-m/ECC | MIT | Selected skill/workflow concepts only; review individual skill content and dependencies before import. |
| morluto/rea | MIT | Optional developer-only reverse-engineering tool; only analyze owned or authorized software. |
| anomalyco/blood | MIT | Not selected for this project: pre-alpha language and its documented x86-64 Linux baseline is newer than the target second-generation Intel CPU. |
