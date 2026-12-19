# Security Baseline

## Network and API exposure
- The FastAPI development server defaults to loopback when started with the documented `uvicorn app.main:app --reload` command.
- The current backend API does not yet implement user authentication or authorization. Keep it bound to `127.0.0.1`; do not expose it to a LAN, public network, reverse proxy, or the internet.
- Before any remote/mobile-network access is enabled, implement and test authentication, authorization, TLS, rate limits, and secure secret handling.
- Use HTTPS for non-local API traffic; never enable cleartext traffic globally in the Android app.

## Data and credentials
- Do not commit API keys, tokens, passwords, signing keys, device identifiers, personal data, or local environment files.
- Provider keys belong in the ignored local `backend/.env` file.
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
- No root access, privilege escalation, hidden monitoring, or Android security bypasses.
- Request Android permissions only when a feature is invoked and explain why.
- Accessibility service, if later added, must be user-enabled and limited to transparent assistive workflows.

## Input and reporting
- Validate all API input with Pydantic and cap free-text lengths.
- Report security issues privately to the project maintainer; do not publish secrets in issues.
