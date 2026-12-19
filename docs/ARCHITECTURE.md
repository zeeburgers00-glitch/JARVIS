# JARVIS Architecture — Phase 1

## High-level design
- Android client: Kotlin, Jetpack Compose, MVVM/Clean Architecture baseline.
- Backend: FastAPI, typed Pydantic schemas, versioned REST API.
- Local storage: Room/SQLite for a minimal device profile.
- API communication: Retrofit client; base URL is a build-time Gradle property.
- Device profiling: Android API level, manufacturer/model, RAM, available app storage, and supported ABIs. No serial number, IMEI, contacts, or location are collected.
- AI runtime: deferred; model router and agent runtime arrive in later phases.

## Android modules
- `data/local`: Room entity, DAO, and database.
- `data/remote`: typed Retrofit API interface and DTOs.
- `device`: capability reader using standard Android APIs.
- `MainActivity`: minimal Compose entry point.

## Backend API
- GET /api/v1/health
- GET /api/v1/version
- POST /api/v1/device/register
- GET /api/v1/device/capabilities
- GET /api/v1/config
- POST /api/v1/diagnostics

## Trust boundaries
1. Android owns device permissions and user consent.
2. Backend receives only explicitly submitted, minimal API payloads.
3. Secrets belong in Android Keystore or server environment variables, never source control.
4. Diagnostics are acknowledged but not persisted in Phase 1.
5. API base URL is configurable; production traffic must use HTTPS.

Model router, agent factory, skills registry, workflow engine, voice, vision and integrations are deferred to their dedicated phases.
