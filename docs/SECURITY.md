# Security Baseline

## Network and API exposure
- The FastAPI development server defaults to loopback when started with the documented `uvicorn app.main:app --reload` command.
- Development mode permits API calls without a token only when the direct ASGI peer address is a loopback IP (`127.0.0.0/8` or `::1`). Non-loopback clients receive HTTP 503 even if the developer accidentally binds Uvicorn to a LAN/public interface. This does not trust forwarded IP headers.
- Set `JARVIS_API_AUTH_TOKEN` in the ignored `backend/.env` file to require an exact `Authorization: Bearer <token>` header on API routes and interactive API documentation. Token comparison uses a constant-time comparison.
- In `JARVIS_ENV=production`, a missing or blank owner token fails closed with HTTP 503 on protected routes. The health endpoint is intentionally unauthenticated and returns only a basic status.
- Keep the backend bound to `127.0.0.1`; do not expose it to a LAN, public network, reverse proxy, or the internet until authorization, TLS, rate limits, and secure secret handling are complete.
- The current bearer token is a single shared owner secret, not multi-user identity, scoped roles, or per-device authorization. Rotate it if exposed; do not commit it or place it in client source code.
- The backend rejects non-loopback API requests over plain HTTP even when a valid owner token is supplied. Use HTTPS for non-local API traffic; never enable cleartext traffic globally in the Android app. TLS-terminating reverse proxies need an explicitly trusted proxy configuration before they can be used.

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
- General-purpose and side-effecting skill execution is not implemented. The only executable handlers are seven hard-coded pure-text transformations (word count, character count, uppercase, lowercase, trim, slugify, and line count); they have no network, filesystem, shell, or device access. A skill may reference one of these handlers, but `enabled=true` does not grant its declared permissions.
- Do not add side-effecting skill execution, shell access, file writes, camera/microphone access, or device automation until authenticated owner identity, scoped authorization, a permission mediator, explicit per-action user approval, revocation, and auditable tests are implemented. Model-backed agent runs may invoke only the seven static pure-text handlers documented by the tool manifest. Tool arguments are schema-checked and every result is independently verified; no web, filesystem, shell, account, or device tools are exposed.
- Never automate password entry, banking approvals, payment confirmation, or other high-risk protected actions.

## Android safety
- The Android API token store encrypts the owner token with an AES-GCM key held by Android Keystore; the key is non-exportable and ciphertext is stored in private app preferences.
- The Retrofit client reads the token at request time and sends it only over HTTPS or to exact app-local loopback hostnames (localhost or 127.0.0.1). It does not forward the token to arbitrary cleartext hosts.
- Android backend URL settings are stored in private app preferences. The app accepts HTTPS URLs, or HTTP only for exact app-local loopback hosts (`localhost`, `127.0.0.1`); credentials, query strings, and fragments in the URL are rejected. The default URL can be overridden at build time with the Gradle property `JARVIS_API_BASE_URL`.
- The Android settings screen can save/reset the backend URL and run a health check. A successful health check proves reachability only; it does not prove the owner token is accepted because the health endpoint is intentionally public.
- The Android settings screen exposes explicit owner-token entry/save/clear and a separate opt-in device registration action. The backend stores only a random app-install UUID, user-visible device label, Android API level, app version, and timestamps. It does not collect IMEI, serial number, advertising ID, or hardware fingerprints.
- Device registration/list/forget routes are protected by the shared owner bearer token whenever one is configured. In development mode with no token configured, the existing local-testing compatibility behavior still permits API access; do not expose that mode to a network.
- Forgetting a device deletes its registration metadata only. It does not revoke the shared owner token or block a device that still possesses that token. Per-device credentials, authorization scopes, and revocation are not implemented.
- No root access, privilege escalation, hidden monitoring, or Android security bypasses.
- Request Android permissions only when a feature is invoked and explain why. Speech recognition is cancelled and TextToSpeech output is stopped when the app leaves the foreground; voice does not remain active in the background.
- Accessibility service, if later added, must be user-enabled and limited to transparent assistive workflows.

## Input and reporting
- Validate all API input with Pydantic and cap free-text lengths.
- Report security issues privately to the project maintainer; do not publish secrets in issues.


## Phase 9 hardening
- API requests are rate-limited before bearer-token validation so invalid-token guessing is throttled. Defaults are 120 requests per client per 60 seconds, with a bounded 10,000-key in-memory tracker.
- Rate-limit counters are process-local and reset when the backend restarts. Multiple workers have independent counters; do not treat this as distributed abuse protection.
- The limiter uses the direct ASGI peer address and does not trust arbitrary `X-Forwarded-For` or similar headers. Configure trusted proxy handling explicitly if a reverse proxy is introduced.
- Request bodies are capped at 1 MiB by default. The ASGI middleware enforces the cap for both declared Content-Length and streamed/chunked bodies.
- Responses include `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, and a restrictive `Permissions-Policy`. HSTS is emitted only for HTTPS requests.
- Security limits are configurable through `JARVIS_RATE_LIMIT_REQUESTS`, `JARVIS_RATE_LIMIT_WINDOW_SECONDS`, `JARVIS_RATE_LIMIT_MAX_CLIENTS`, and `JARVIS_MAX_REQUEST_BODY_BYTES`; all must be positive.
- SQLite stores use WAL journaling and `synchronous=NORMAL`. WAL improves local concurrency but does not make shared network filesystems safe.
- Internal SQLite backup helpers use SQLite's online backup API, run `integrity_check`, write to a same-directory temporary file, and atomically replace the destination. POSIX backup files are owner-only. No public database backup/export endpoint exists.
- GitHub Actions runs `pip-audit --local` against installed Python packages in addition to tests and Ruff. A clean audit is a point-in-time dependency check, not a guarantee that future versions remain vulnerability-free.
