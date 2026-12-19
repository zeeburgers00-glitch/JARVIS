# Phase 9 — Testing, Optimization, and Security Hardening

## Implemented
- Added a bounded, thread-safe, per-process fixed-window API rate limiter. It runs before bearer-token validation so repeated invalid-token guesses are throttled too. Defaults: 120 requests per client per 60 seconds, with at most 10,000 tracked client keys.
- Added request-body size enforcement for both Content-Length requests and streamed/chunked request bodies. Default maximum: 1 MiB.
- Added baseline response headers: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, and a restrictive `Permissions-Policy`. HSTS is emitted only for HTTPS requests.
- Added validated positive settings for rate-limit thresholds, tracked-client capacity, and maximum request size.
- Enabled SQLite WAL journaling and `synchronous=NORMAL` for agent/skill registries, workflows, and device metadata to improve concurrent reader/writer behavior.
- Added a SQLite integrity-check helper and atomic, integrity-checked backup helper. Backups are written to a temporary file in the destination directory, set to owner-only permissions on POSIX, and atomically replaced into place.
- Added regression tests for rate-limit windows and capacity, invalid-token throttling, security headers, request-size limits (including streamed bodies), SQLite WAL mode, backup integrity, and invalid backup operations.
- Added a Python dependency vulnerability audit to GitHub Actions using `pip-audit --local`.

## Configuration
- `JARVIS_RATE_LIMIT_REQUESTS` — requests allowed per client per window (default `120`).
- `JARVIS_RATE_LIMIT_WINDOW_SECONDS` — fixed-window duration (default `60`).
- `JARVIS_RATE_LIMIT_MAX_CLIENTS` — maximum tracked client keys (default `10000`).
- `JARVIS_MAX_REQUEST_BODY_BYTES` — maximum streamed request body size (default `1048576`).
- All four settings must be positive integers.

## Operational boundaries
- Tokenless development API access is restricted to direct loopback clients (`127.0.0.0/8` or `::1`). Non-loopback clients require a configured owner bearer token and HTTPS; plain HTTP remote requests are rejected. Forwarded headers are not trusted.
- The rate limiter is in-memory and process-local. It resets on restart and each worker has its own counters; it is a local/single-process defense, not a distributed gateway limiter.
- Client identity uses the direct ASGI peer address. Forwarded headers are deliberately not trusted. If a reverse proxy is introduced later, configure trusted proxy handling at that boundary rather than accepting arbitrary client-supplied IP headers.
- SQLite WAL improves local concurrency but does not replace backups or make a shared network filesystem safe.
- The backup helper is internal code; no remote backup or unauthenticated database-export endpoint is exposed.
- HSTS is set only when the ASGI request scheme is HTTPS. TLS termination and trusted-proxy configuration must be designed before remote deployment.
- No runtime agent/skill execution, arbitrary shell execution, hidden monitoring, or automatic device control is enabled.

## Verification required
- GitHub Actions must pass on the latest PR head: backend tests, Ruff, pip-audit, and Android debug build.
- Physical Android acceptance remains required for Keystore persistence, token transport, backend URL validation, explicit device registration, voice, and OCR behavior. CI compilation does not replace testing on the actual device.


## Dependency audit remediation
- The initial vulnerability scan identified an outdated pytest test dependency and an outdated setuptools build dependency.
- Updated the development test range to pytest 9.0.3 or newer (within major version 9) and raised the build-system minimum to setuptools 84.1.0.
- CI upgrades setuptools to the patched minimum before running `pip-audit --local`.
- The latest backend CI run reports the dependency audit as successful.
