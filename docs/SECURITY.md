# Security Baseline

## Network and API exposure
- The FastAPI development server defaults to loopback when started with the documented `uvicorn app.main:app --reload` command.
- Development mode permits local API calls without a token for backward-compatible local testing; this is not suitable for a shared network.
- Set `JARVIS_API_AUTH_TOKEN` in the ignored `backend/.env` file to require an exact `Authorization: Bearer <token>` header on API routes and interactive API documentation. Token comparison uses a constant-time comparison.
- In `JARVIS_ENV=production`, a missing or blank owner token fails closed with HTTP 503 on protected routes. The health endpoint is intentionally unauthenticated and returns only a basic status.
- Keep the backend bound to `127.0.0.1`; do not expose it to a LAN, public network, reverse proxy, or the internet until authorization, TLS, rate limits, and secure secret handling are complete.
- The current bearer token is a single shared owner secret, not multi-user identity, scoped roles, or per-device authorization. Rotate it if exposed; do not commit it or place it in client source code.
- Use HTTPS for non-local API traffic; never enable cleartext traffic globally in the Android app.

## Data and credentials
- Do not commit API keys, tokens, passwords, signing keys, device identifiers, personal data, or local environment files.
- Provider keys and the owner token belong in the ignored local `backend/.env` file.
- Local SQLite workflow and registry databases are ignored by git. On POSIX systems, the backend restricts database file permissions to owner read/write (`0600`).
- Back up local databases securely; they may contain agent prompts, workflow descriptions, and skill manifests.

## Agent and skill safety
- Agent and skill records are declarative metadata only; they are not executable code.
- A skill's declared permissions are metadata, not an OS permission grant or user approval.
- The `GET /api/v1/skills/{skill_id}/permissions` endpoint is read-only. It reports declared permissions and risk levels; it cannot grant permissions or approve actions.
- Registry mutations append metadata-only audit events in the same SQLite transaction. Events identify the actor as `local_api_unverified`; they are not proof of authenticated identity and are not tamper-proof security logs. No public audit-read endpoint is exposed.
- Every declared permission is marked as requiring explicit approval. File writes, microphone, and camera capabilities are classified as high risk.
- Skill execution remains disabled. Do not add execution or permission-grant endpoints until authenticated owner identity, authorization, explicit per-action approval, revocation, and audit logging are implemented and tested.
- Never implement skill execution, shell access, file writes, camera/microphone access, or device automation until a permission mediator and explicit per-action user approval are implemented.
- Never automate password entry, banking approvals, payment confirmation, or other high-risk protected actions.

## Android safety
- The Android API token store encrypts the owner token with an AES-GCM key held by Android Keystore; the key is non-exportable and ciphertext is stored in private app preferences.
- The Retrofit client reads the token at request time and sends it only over HTTPS or to exact loopback hostnames (localhost, 127.0.0.1, or 10.0.2.2). It does not forward the token to arbitrary cleartext hosts.
- Android backend URL settings are stored in private app preferences. The app accepts HTTPS URLs, or HTTP only for exact loopback hosts (`localhost`, `127.0.0.1`, `10.0.2.2`); credentials, query strings, and fragments in the URL are rejected. The default URL can be overridden at build time with the Gradle property `JARVIS_API_BASE_URL`.
- The Android settings screen can save/reset the backend URL and run a health check. A successful health check proves reachability only; it does not prove the owner token is accepted because the health endpoint is intentionally public.
- The Android settings screen exposes explicit owner-token entry/save/clear and a separate opt-in device registration action. The backend stores only a random app-install UUID, user-visible device label, Android API level, app version, and timestamps. It does not collect IMEI, serial number, advertising ID, or hardware fingerprints.
- Device registration/list/forget routes are protected by the shared owner bearer token whenever one is configured. In development mode with no token configured, the existing local-testing compatibility behavior still permits API access; do not expose that mode to a network.
- Forgetting a device deletes its registration metadata only. It does not revoke the shared owner token or block a device that still possesses that token. Per-device credentials, authorization scopes, and revocation are not implemented.
- No root access, privilege escalation, hidden monitoring, or Android security bypasses.
- Request Android permissions only when a feature is invoked and explain why.
- Accessibility service, if later added, must be user-enabled and limited to transparent assistive workflows.

## Input and reporting
- Validate all API input with Pydantic and cap free-text lengths.
- Report security issues privately to the project maintainer; do not publish secrets in issues.
