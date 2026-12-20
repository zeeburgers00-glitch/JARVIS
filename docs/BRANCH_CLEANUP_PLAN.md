# Branch Cleanup Plan (M1) — 2026-12-19

**Short mein:** 55 branches hain. Maine **koi branch delete nahi ki**
(owner ka kaam hai). Ye inventory batati hai konsi branch ka content
`main` (e68cf53) mein pehle se aa chuka hai (Group A — owner confirm
kare to archive/delete safe), konsi review karke cherry-pick karni
hai (Group B), aur konsi purani/superseded hai (Group C).

| Group | Tip date | Branch | Tip commit |
|---|---|---|---|
| MAIN | 2026-12-20 | `main` | Fix ORION provider API replies and persistent consent |
| CURRENT | 2026-12-20 | `arena/79a0da5c-jarvis` | Docs: JARVIS analysis — connected APIs (75 routes, 184 tests on main)  |
| A-in-main | 2026-12-19 | `feature/900-agent-profile-catalog-v1` | Fix unused import in agent catalog |
| A-in-main | 2026-12-19 | `feature/agent-factory-templates` | Test built-in agent template factory |
| A-in-main | 2026-12-19 | `feature/agent-os-task-runtime` | Finalize task runtime safety regression tests |
| A-in-main | 2026-12-19 | `feature/android-memory-client-v1` | Add private memory screen with save search and delete |
| A-in-main | 2026-12-19 | `feature/bounded-skill-runtime-v1` | Correct multiline test input for line counter |
| A-in-main | 2026-12-19 | `feature/core-brain-router-v1` | Fix Core Brain API route import ordering |
| A-in-main | 2026-12-19 | `feature/jarvis-agent-learning-blueprint` | docs: add JARVIS learning lab curriculum and evaluation pipeline |
| A-in-main | 2026-12-19 | `feature/jarvis-liquid-ui-foundation` | refactor(android): use shared liquid panel spacing token |
| A-in-main | 2026-12-19 | `feature/local-knowledge-rag-v1` | Test local knowledge retrieval isolation and citations |
| A-in-main | 2026-12-20 | `feature/permission-center-v1` | Add least-privilege Android permission center |
| A-in-main | 2026-12-19 | `feature/persistent-memory-v1` | Simplify memory persistence test |
| A-in-main | 2026-12-20 | `feature/whatsapp-cloud-webhook-v1` | Fix remaining WhatsApp SecretStr test fixture |
| A-in-main | 2026-12-20 | `integration/knowledge-whatsapp-permissions-v1` | Correct sorted router imports and remove duplicate tasks import |
| A-in-main | 2026-12-20 | `port/task-chains-after-main-merges` | test: cover verified task chain execution |
| B-cherrypick | 2026-12-20 | `audit/initial-capability-review` | fix: use type errors for malformed provider objects |
| B-cherrypick | 2026-12-20 | `feat/3d-sci-fi-dashboard-device-control` | Cancel pending voice replies when app backgrounds |
| B-cherrypick | 2026-12-20 | `feat/assistant-persona-emotion-settings` | Add system-default option to installed TTS voice picker |
| B-cherrypick | 2026-12-20 | `feat/aurion-ai-branding` | fix: correct multiline ORION energy orb float animation |
| B-cherrypick | 2026-12-20 | `feat/automatic-agent-planner-mvp` | style: sort planner API router imports |
| B-cherrypick | 2026-12-20 | `feat/automatic-update-notices` | Check for JARVIS updates automatically on launch and periodically |
| B-cherrypick | 2026-12-20 | `feat/bilingual-emotional-voice-media` | style: organize test imports for Ruff |
| B-cherrypick | 2026-12-20 | `feat/course-document-ingestion` | Fix Ruff import formatting in stacked Learning Lab changes |
| B-cherrypick | 2026-12-20 | `feat/course-document-ingestion-clean` | Format course knowledge schema imports |
| B-cherrypick | 2026-12-20 | `feat/expand-learning-course-catalog` | Test expanded Learning Lab course catalog coverage |
| B-cherrypick | 2026-12-20 | `feat/expanded-learning-course-library` | Preserve existing Learning Lab entries in expanded catalog |
| B-cherrypick | 2026-12-20 | `feat/experiential-gateway-adapter` | Clarify upstream Experiential telemetry behavior |
| B-cherrypick | 2026-12-20 | `feat/jarvis-branding-logo` | Show JARVIS brand mark in project README |
| B-cherrypick | 2026-12-20 | `feat/learning-lab-assessments` | Fix Ruff spacing in assessment schema |
| B-cherrypick | 2026-12-20 | `feat/learning-lab-assessments-clean` | Sort assessment router imports |
| B-cherrypick | 2026-12-20 | `feat/local-media-output-preview` | Fix media proxy lint and keep streaming limits |
| B-cherrypick | 2026-12-20 | `feat/multi-agent-orchestrator-mvp` | style: sort API router imports |
| B-cherrypick | 2026-12-20 | `feat/orion-english-commander-updater` | Document version-manifest update detection |
| B-cherrypick | 2026-12-20 | `feat/orion-guardian-agent-hub` | Test ORION internal navigation voice phrases |
| B-cherrypick | 2026-12-20 | `feat/orion-sci-fi-command-deck` | Name the OpenAI model regression test accurately |
| B-cherrypick | 2026-12-20 | `feat/safe-skill-catalog-importer` | Test bounded safe skill batch imports |
| B-cherrypick | 2026-12-20 | `feat/sequential-agent-task-chains` | Fix Ruff import ordering for task chain routes |
| B-cherrypick | 2026-12-20 | `feat/verified-multi-agent-runs` | feat: register verified multi-agent run endpoint |
| B-cherrypick | 2026-12-19 | `feature/core-workflow-execution-v1` | Isolate task runtime agent registry in workflow tests |
| B-cherrypick | 2026-12-19 | `feature/jarvis-learning-business-ecosystem` | style: organize agent template test imports |
| B-cherrypick | 2026-12-20 | `fix/orion-api-connection-setup` | Add shortcut to create a Groq provider API key |
| B-cherrypick | 2026-12-20 | `fix/orion-english-voice-and-api-health` | Preserve destination name casing in navigation voice commands |
| B-cherrypick | 2026-12-20 | `fix/orion-provider-api-routing` | Fix backend test import formatting |
| B-cherrypick | 2026-12-20 | `fix/orion-update-checker-041` | Correct mobile APK and updater setup guide |
| B-cherrypick | 2026-12-20 | `integrate/awesome-muse-skills` | Format registry store imports |
| B-cherrypick | 2026-12-20 | `integrate/awesome-muse-skills-clean` | Document attributed external skill import |
| B-cherrypick | 2026-12-20 | `integrate/groq-bot-provider` | Document Groq provider and groq-bot compatibility |
| B-cherrypick | 2026-12-20 | `integrate/openbot-agent-workspace` | Document OpenBot successor and agent workspace integration contract |
| B-cherrypick | 2026-12-19 | `integration/jarvis-learning-lab-mainline` | refactor(android): use centralized JARVIS liquid design tokens |
| C-superseded | 2026-12-19 | `arena/46e121ba-jarvis` | Android: pure-literal LAN check in build script (no InetAddress) |
| C-superseded | 2026-12-19 | `arena/f17f0aa4-jarvis` | Learning Lab: add 18 business-track courses (YouTube, Amazon, Shopify, |
| C-superseded | 2026-12-19 | `mobile-readiness-fixed` | CI: publish a rolling debug APK to GitHub Releases |
| C-superseded | 2026-12-19 | `phase-10-liquid-glass-release` | Document backend and model prerequisites for the released Android clie |
| C-superseded | 2026-12-19 | `phase-8-sqlite-validation` | Record successful Phase 9 CI verification |

## Groups ki wazahat

- **A-in-main:** in branches ka kaam naye `main` root mein mojood hai
  (task runtime, templates, brain, memory, knowledge, WhatsApp,
  900-catalog, design tokens, permission catalog). Confirm karke delete safe.
- **B-cherrypick:** unique kaam (3D dashboard, bilingual voice media,
  ORION command deck/guardian hub, muse skills importer, course ingestion,
  automatic planner/updater, fix/orion-*). Ek ek review karke cherry-pick,
  phir delete. Fix branches pehle verify karo ke fix main mein hai ya nahi.
- **C-superseded:** PR #4-era branch, purane phase branches, aur PR #6 wali
  branch (uska kaam merge ho chuka). Confirm karke delete safe.

## Rule aage ke liye

Nayi branch sirf tab jab asal feature ho; merge ke baad usi din delete;
ek waqt mein 1–2 active feature branches se zyada nahi.
