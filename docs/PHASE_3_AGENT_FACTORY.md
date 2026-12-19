# Phase 3 — Agent Factory and Lifecycle

## Goal
Give the JARVIS backend a safe, provider-neutral way to define and manage specialized agent profiles.

## Implemented in this phase
- [x] Declarative agent profile schema with bounded name, description, task type, system prompt and optional model preference.
- [x] Agent factory that creates unique agent IDs and records creation timestamps.
- [x] Lifecycle states: draft, active and paused.
- [x] REST endpoints to create, list, retrieve, start, stop and delete agent profiles.
- [x] Validation and lifecycle conflict handling (for example, an active agent cannot be deleted).
- [x] Unit/API tests for lifecycle, validation and missing-agent behavior.

## API
- POST `/api/v1/agents` — create a draft agent profile.
- GET `/api/v1/agents` — list agent profiles.
- GET `/api/v1/agents/{agent_id}` — retrieve one profile.
- POST `/api/v1/agents/{agent_id}/start` — mark a profile active.
- POST `/api/v1/agents/{agent_id}/stop` — pause an active profile.
- DELETE `/api/v1/agents/{agent_id}` — delete a draft or paused profile.

## Safety and current limitations
- Agent profiles are declarative data only. This phase does not execute generated code, shell commands, arbitrary tools or autonomous actions.
- The registry is in-memory for this first backend milestone. Profiles reset when the backend process restarts; durable persistence and per-agent permissions are planned for later phases.
- Starting an agent currently changes its lifecycle state; task execution and skill permissions arrive in later phases.
- No deployment is performed.

## Acceptance checks
- [ ] Backend tests and Ruff pass on the final Phase 3 commit.
- [ ] Android debug build passes on the same commit.
- [ ] Persistence and permission enforcement are intentionally deferred to later phases.
