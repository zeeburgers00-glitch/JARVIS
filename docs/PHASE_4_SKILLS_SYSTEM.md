# Phase 4 — Skills System

## Scope
- Validated, declarative skill manifests with stable IDs, versions, categories and input metadata.
- Explicit allowlisted permission declarations.
- In-memory registry APIs to register, discover, inspect, enable, disable and delete skills.
- Enabled skills cannot be deleted until disabled.
- Duplicate IDs and unknown permissions are rejected.

## API
- `POST /api/v1/skills`
- `GET /api/v1/skills`
- `GET /api/v1/skills/{skill_id}`
- `POST /api/v1/skills/{skill_id}/enable`
- `POST /api/v1/skills/{skill_id}/disable`
- `DELETE /api/v1/skills/{skill_id}`

## Safety and current limitations
Skill manifests are metadata only. The registry does not import, load, or execute arbitrary code. Permission declarations do not grant operating-system access by themselves. The registry is in-memory and resets when the backend restarts. Durable storage, per-agent skill assignment, audited permission grants and sandboxed execution are future work; no skill execution is claimed in this phase.
