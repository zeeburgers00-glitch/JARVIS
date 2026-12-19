# Phase 8 — Advanced Agents and Workflow Orchestration

## Implemented
- Added declarative multi-agent workflow definitions with 1–20 steps.
- Each step references an existing agent, optional enabled skill IDs, and prerequisite step IDs.
- Workflow step IDs, dependencies, and skill references are validated for duplicates and unknown references.
- Workflow validation requires every referenced agent to be active and every referenced skill to be enabled.
- Dependency cycles are detected; invalid plans remain in `draft` and include clear validation errors.
- Workflows can be listed, retrieved, and revalidated after agent/skill state changes.
- Workflow records are persisted in a local SQLite database using Python's standard-library `sqlite3` module, so no additional runtime package is required, and they survive backend process restarts. The database path is configurable with `JARVIS_WORKFLOW_DB_PATH` (default: `backend/data/workflows.sqlite3` when launched from the backend directory).

## API
- `POST /api/v1/workflows`
- `GET /api/v1/workflows`
- `GET /api/v1/workflows/{workflow_id}`
- `POST /api/v1/workflows/{workflow_id}/validate`
- `DELETE /api/v1/workflows/{workflow_id}`

## Safety and limitations
- This phase creates and validates workflow plans only; it does not execute agent prompts, skill code, shell commands, or arbitrary scripts.
- Skills remain declarative manifests; runtime execution, permission mediation, retries, and event-driven integrations are not yet implemented.
- Workflow plans are durable in SQLite; agent and skill registries remain in-memory and reset when the backend restarts, so workflows may need revalidation after agents/skills are recreated.
- A workflow can be revalidated, but validation does not lock referenced agent/skill state. Revalidate immediately before any future execution engine is introduced.

## Validation coverage
- Active agent and enabled skill success path.
- Inactive agents, disabled skills, and unknown references.
- Duplicate step IDs and unknown dependencies.
- Dependency cycle detection.
- Revalidation after an agent becomes active.
- Missing workflow behavior.
- Workflow deletion and not-found behavior.
- Persistence across orchestrator instances using the same SQLite database.
