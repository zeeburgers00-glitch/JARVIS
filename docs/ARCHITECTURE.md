# JARVIS Architecture — Phase 1

## High-level design
- Android client: Kotlin, Jetpack Compose, MVVM/Clean Architecture.
- Backend: FastAPI, typed Pydantic schemas, versioned REST API.
- Storage: Room/SQLite on Android; no server-side user database in Phase 1.
- AI runtime: not connected in this phase. Model router and agent runtime arrive in later phases.

## Trust boundaries
1. Android app owns device permissions and user consent.
2. Backend receives only explicitly submitted, minimal API payloads.
3. Secrets belong in Android Keystore or server environment variables; never in source control.
4. Diagnostics are acknowledged but not persisted in Phase 1.

## Initial API
- GET /api/v1/health
- GET /api/v1/version
- POST /api/v1/device/register
- GET /api/v1/device/capabilities
- GET /api/v1/config
- POST /api/v1/diagnostics

## Future modules
Model router, agent factory, skills registry, workflow engine, voice, vision and integrations are intentionally deferred to their dedicated phases.
