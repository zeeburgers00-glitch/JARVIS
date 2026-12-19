# Phase 8 — Advanced Agents and Workflow Orchestration

## Implemented
- Added declarative multi-agent workflow definitions with 1–20 steps.
- Each step references an existing agent, optional enabled skill IDs, and prerequisite step IDs.
- Workflow step IDs, dependencies, and skill references are validated for duplicates and unknown references.
- Workflow validation requires every referenced agent to be active and every referenced skill to be enabled.
- Dependency cycles are detected; invalid plans remain in `draft` and include clear validation errors.
- Workflow plans are persisted in local SQLite using Python's standard-library `sqlite3`; they survive backend restarts.
- Agent profiles and skill manifests are also persisted in local SQLite. Agent status and skill enabled-state changes are saved, and deletion removes the stored record.
- Both registries share the configurable `JARVIS_REGISTRY_DB_PATH` database (default: `data/registries.sqlite3` relative to the backend working directory). Workflow plans use `JARVIS_WORKFLOW_DB_PATH` (default: `data/workflows.sqlite3`).
- Added a read-only permission review endpoint that classifies each declared skill permission by risk and marks explicit approval as required.

## API
- `POST /api/v1/workflows`
- `GET /api/v1/workflows`
- `GET /api/v1/workflows/{workflow_id}`
- `POST /api/v1/workflows/{workflow_id}/validate`
- `DELETE /api/v1/workflows/{workflow_id}`
- `GET /api/v1/skills/{skill_id}/permissions` — read-only review of declared permissions and risk levels.
- Existing agent and skill APIs continue to manage their records; their data now survives process restarts.

## Safety and limitations
- This phase creates, stores, and validates declarative profiles and workflow plans only; it does not execute agent prompts, skill code, shell commands, or arbitrary scripts.
- The permission review endpoint is informational only: it cannot grant permissions, record approval, or enable execution. `execution_allowed` is always `false`, even when a skill is enabled or declares no permissions.
- Declaring a permission is not an OS permission grant or user approval. Every requested permission is marked as requiring explicit approval; higher-impact capabilities are classified as high risk.
- Skills remain declarative manifests; runtime execution, authenticated permission mediation, retries, and event-driven integrations are not yet implemented.
- Agent and skill records are loaded from SQLite when their registries initialize. If multiple independent backend processes write to the same database concurrently, restart each process to refresh its in-memory registry view.
- Workflow validation does not lock referenced agent/skill state. Revalidate immediately before any future execution engine is introduced.

## Validation coverage
- Active agent and enabled skill success path.
- Inactive agents, disabled skills, and unknown references.
- Duplicate step IDs and unknown dependencies.
- Dependency cycle detection.
- Revalidation after an agent becomes active.
- Missing workflow behavior.
- Workflow deletion and not-found behavior.
- Workflow persistence across orchestrator instances.
- Agent and skill persistence across registry instances, including status/enabled-state changes.
- Permission review risk classification, empty permission lists, missing skills, and the invariant that review never grants execution.
