# OpenDots / OpenBot architecture integration

## Upstream status

The supplied [CopilotKit/OpenDots](https://github.com/CopilotKit/OpenDots) repository is explicitly marked **no longer maintained**. Its README says the project was merged into [CopilotKit/OpenBot](https://github.com/CopilotKit/OpenBot), where new work continues. JARVIS therefore tracks OpenBot as the current upstream reference rather than embedding the archived OpenDots code.

OpenBot's application template is MIT-licensed. Its README also states that CopilotKit Intelligence is separately licensed; self-hosting it is not equivalent to a completely free, dependency-free install.

## What is relevant to JARVIS

| Upstream concept | JARVIS integration direction |
| --- | --- |
| Specialist Dots with role, instructions and permitted tools | Map to JARVIS agent templates and a runtime-owned per-agent permission set. |
| Agent teams / long-running work | Use JARVIS task runtime as the authoritative job lifecycle; workers must emit real task events and verifiable outputs. |
| AG-UI event protocol | Preferred interoperability boundary for connecting external agent runtimes without rewriting JARVIS's Android client. |
| MCP connections | Add only explicitly registered tools; read-only calls can be policy-allowed, writes/destructive actions require approval. |
| Human-in-the-loop review | Reuse JARVIS permission review and task verification before external side effects. |
| Per-agent computer/browser | Treat as a separate, opt-in execution sidecar with isolated browser profiles, filesystem boundaries, audit logs and explicit user consent. |
| Spaces and saved pages | Map to JARVIS's existing knowledge/document stores rather than introducing a second competing persistence layer. |

## Why the full OpenBot stack is not vendored into JARVIS

OpenBot is a large TypeScript workspace with a separate backend and CopilotKit Intelligence services. Its documented Kubernetes evaluation includes PostgreSQL, persistent storage, a license token, and a model key. That is not a sensible mandatory dependency for the existing Python 3.11+ FastAPI / Android application, especially for a local-first installation on a low-resource PC.

The integration boundary should remain optional:

1. Keep JARVIS's Python backend and task runtime as the owner of user identity, policy, tasks and audit.
2. Implement AG-UI-compatible agent adapters as optional services; do not require OpenBot or Kubernetes for local JARVIS.
3. Expose only approved tools to each worker.
4. Require confirmation for sending messages, modifying external accounts, deleting files, purchases, or other consequential actions.
5. Show live worker states only when backed by actual runtime events; never render catalog profiles as running agents.

## Current status

This document records the verified upstream direction and an implementation contract. It does **not** claim that AG-UI transport, OpenBot services, isolated computers, Slack, voice calls, or agent-team execution have already been implemented in JARVIS.

## References

- OpenDots (archived): https://github.com/CopilotKit/OpenDots
- OpenBot (successor): https://github.com/CopilotKit/OpenBot
- OpenBot README and licensing/setup details: https://github.com/CopilotKit/OpenBot#readme
- AG-UI protocol: https://docs.ag-ui.com/introduction
