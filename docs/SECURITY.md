# Security Baseline

- No root access, privilege escalation, hidden monitoring, or Android security bypasses.
- Request Android permissions only when a feature is invoked and explain why.
- Accessibility service, if later added, must be user-enabled and limited to transparent assistive workflows.
- Never automate password entry, banking approvals, payment confirmation, or other high-risk protected actions.
- Do not commit API keys, tokens, passwords, signing keys, device identifiers, or personal data.
- Use HTTPS for non-local API traffic; Phase 1 local development defaults to loopback.
- Validate all API input with Pydantic and cap free-text lengths.
- Diagnostics are not stored by the Phase 1 backend.
- Report security issues privately to the project maintainer; do not publish secrets in issues.
