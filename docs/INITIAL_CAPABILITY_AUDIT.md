# JARVIS Initial Capability Audit

Audit date: 2026-12-20  
Audited ref: `main` at `a7a55ffe264d68e43ce4732346a3d5d02096415c`  
Working branch: `audit/initial-capability-review`

## Executive summary

JARVIS has a useful FastAPI/Android foundation, a model-provider router, persistent registries, a small deterministic task runner, workflow persistence, and security controls. It is not yet a general-purpose autonomous agent system. The biggest gap is not the number of agent profiles: it is the narrow set of tools that agents can actually invoke and the absence of a model-backed agent execution loop that safely connects prompts, tools, permissions, and verified results.

The advertised large agent catalog is a set of role/domain configurations generated from shared templates. Catalog entries do not represent independent models, dedicated processes, or additional capabilities.

## Verified strengths

- FastAPI backend and Android client are separated into clear modules.
- Model routing supports a configured local OpenAI-compatible endpoint and opt-in cloud providers (including Groq and Gemini); local is preferred and cloud routing is gated by `privacy_mode`.
- Agent and skill metadata are stored in SQLite registries. New agents start as drafts; new skills start disabled.
- Task execution uses a hard-coded allowlist of seven pure text tools: word count, character count, uppercase, lowercase, trim, slugify, and line count. Each tool has a verifier.
- Task inputs are kept separately from the public task record and deleted after execution.
- Workflow DAGs are validated for agent/skill state and dependency cycles.
- API hardening includes bearer-token checks, request-size limits, rate limiting, security headers, and opt-in CORS.
- Security documentation explicitly rules out arbitrary shell execution, generated code execution, hidden monitoring, and unsafe device automation.

## High-priority gaps and findings

### P0 — Agent profiles do not perform their described specialist work

- `AgentFactory` creates and manages declarative records. Starting an agent changes its status; it does not start a worker or model-backed agent loop.
- `TaskRuntime` executes the selected deterministic function from its fixed allowlist. It does not send the agent's system prompt to a model, invoke model-selected tools, or use agent-specific reasoning.
- The current Brain API only supports `count_words` and `count_characters`.
- The AI chat endpoint talks to a configured model, but it is a standalone chat endpoint rather than an agent/tool orchestration runtime.

**Impact:** having hundreds of catalog profiles does not make JARVIS capable of hundreds of task types. The runtime must grow before the catalog grows.

### P0 — The executable tool surface is extremely small

The seven built-in tools are safe and deterministic, but cannot browse, read user-selected documents, analyze repositories, create files, call approved APIs, or operate Android features. The workflow schema's `skill_ids` are validated, but the workflow executor currently queues each step's `tool_id`; it does not invoke the referenced skill implementation.

**Impact:** most business, research, coding, creator, and automation profiles are currently prompts/catalog entries rather than usable capabilities.

### P1 — Skill permission metadata is not a complete permission mediator

- Skill permissions are declared and reviewed as metadata.
- The permission review correctly reports `execution_allowed: false`.
- The current task allowlist is limited to pure text transformations, which avoids arbitrary side effects; however, a future expansion must not interpret `enabled=true` as granting OS or network permissions.
- The API uses a shared owner bearer token, not separate user identities, scoped roles, or per-device credentials.

**Required before adding side-effecting tools:** typed tool manifests, server-side permission checks, per-action approval, revocation, owner identity, audit events, and tests for denied as well as allowed paths.

### P1 — Workflow execution is a basic sequential runner

The executor runs validated steps in dependency order and verifies deterministic tool outputs. It does not yet provide durable run-level state, resumability, retry policies, cancellation of an in-progress run, model-based agent handoffs, or general skill execution. Steps use their configured input text; dependency edges currently order steps but do not implement a general data-mapping contract.

### P1 — Model routing is not yet a full policy-aware router

The current router selects configured providers and prefers local inference. In the inspected implementation, `task_type` and `device_tier` are not used to select specialized models or enforce hardware-aware capability tiers. The router does enforce the local-only/cloud-consent boundary.

### P2 — Hardware and cost constraints need explicit runtime budgets

The target baseline is an older dual-core-era i5, 16 GB RAM, no dedicated GPU, and limited disk. JARVIS should therefore use CPU-friendly local models for lightweight tasks, avoid automatic large model downloads, and make cloud usage opt-in with visible provider/cost disclosure. A 900+ profile catalog should remain metadata-only and share a small runtime.

## Existing feature branches reviewed

Several branches are ahead of `main`, but their existence alone is not evidence they are safe to merge. In particular, the inspected agent-planner and multi-agent-run branches still plan and execute only the same seven deterministic text tools. They are useful prototypes, not a complete model-backed agent runtime. They should be reviewed and selectively ported rather than merged wholesale.

## Recommended implementation order

1. **Truthful capability status:** expose a machine-readable capability manifest that distinguishes available, configured, consent-required, disabled, and planned features.
2. **Runtime foundation:** define typed tool manifests, strict input/output schemas, tool registration, per-tool permissions, timeout/cost budgets, verifier hooks, and audit events.
3. **Model-backed agent loop:** connect active agent profiles to the model router; support bounded tool selection; validate every model-produced tool call against the allowlist and permission mediator; cap turns and tokens.
4. **Useful read-only tools:** add opt-in web research and user-selected document/repository analysis with source references and clear data boundaries.
5. **Draft-only creator/business tools:** add local draft creation, calculators, plans, and reports before any publishing, messaging, purchasing, or account changes.
6. **Workflow engine:** add typed outputs/inputs, safe handoffs, durable run state, cancellation, retries, and verification.
7. **Android/device tools:** implement only transparent, user-initiated, permission-scoped capabilities; no hidden control or security bypass.
8. **Cybersecurity lab:** support defensive code review, dependency scanning, configuration checks, and explicitly authorized lab exercises. Do not add unauthorized intrusion, credential theft, persistence, evasion, or destructive actions.
9. **Catalog expansion:** grow beyond the initial profiles only when each profile has a real tool contract, tests, verifier, documentation, and capability evidence.

## Validation limits

This was a source review through GitHub file access. The repository's CI workflow and README were inspected, but the test suite was not executed in a local checkout during this audit. The README reports 84 backend tests in its latest phase note; that reported count has not been independently reproduced here. No production deployment was performed.

## Safety boundary

JARVIS can be made substantially more capable without becoming unrestricted. External writes, publishing, sending messages, purchases, payments, account changes, and live trading must remain approval-gated. Cybersecurity functionality must stay within systems the owner is authorized to test.


## Phase 2 implementation update — bounded tool gateway

Implemented on `audit/initial-capability-review`:
- Added a static tool catalog and `GET /api/v1/tools` manifest for the seven existing deterministic handlers.
- Added `POST /api/v1/agents/{agent_id}/run`, which lets an active profile use a configured model to select from that allowlist and perform a bounded multi-turn tool loop.
- Each call must use an exact registered function name and exactly one `input_text` argument (1–12,000 characters). Each run is capped at four tool calls.
- Calls are executed by the existing durable task runner; the independent verifier must pass before the result is returned to the model.
- Tool manifest explicitly reports zero permissions and no side effects. The model cannot access the web, filesystem, shell, accounts, or device controls.
- Added tests for manifest contents, successful verified tool invocation, unknown tool rejection, extra argument rejection, zero-tool budgets, and local-only cloud blocking.

This is a first executable tool loop, not yet a general-purpose agent. External research, document reading, and repository integration remain future read-only adapters that need their own domain restrictions, provenance handling, data limits, and tests. No deployment or merge was performed.
