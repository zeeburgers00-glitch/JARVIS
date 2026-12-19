# JARVIS Liquid Interface — Design Direction

Status: foundation specification; implementation follows in small, testable slices.

## Product direction

Build a distinctive JARVIS command interface for Android, not a clone of another assistant. The visual language combines a dark cinematic control room, restrained liquid-glass materials, precise information hierarchy, and fluid but purposeful motion.

Reference research:
- https://github.com/Kyant0/AndroidLiquidGlass — Apache-2.0 Compose Multiplatform liquid-glass research/reference. Evaluate APIs and compatibility before adopting.
- https://github.com/skydoves/Cloudy — Compose blur/liquid-glass rendering reference. Evaluate runtime cost and platform fallbacks before adopting.
- Existing app baseline: Kotlin + Jetpack Compose, minSdk 26, compileSdk 35, Compose BOM 2024.12.01.

Do not copy another app's layout, branding, assets, or proprietary implementation. Reinterpret interaction patterns with original JARVIS components.

## Visual identity

- Base: deep midnight navy/graphite, not pure black.
- Primary signal: cool cyan/ice blue.
- Secondary signal: violet for intelligence/agent states.
- Warm amber: pending approvals and attention; red only for errors or dangerous states.
- Surfaces: layered translucent panels with subtle edge highlights, controlled blur, restrained refraction, and readable contrast.
- Typography: strong display hierarchy, compact technical metadata, generous spacing around primary actions.
- Signature element: a JARVIS "core" visualization that communicates idle/listening/thinking/working/speaking/error states without pretending to show real model internals.

## App information architecture

1. **Command Home** — core status, greeting, one primary voice/action affordance, active task summary, quick actions.
2. **Chat** — conversation, attachments, model/privacy indicator, explicit cloud-consent control.
3. **Agents** — agent catalog, lifecycle, current work, result and verification status.
4. **Skills** — searchable categorized capability library; distinguish available, installed, enabled, permissioned, and executable states.
5. **Automations** — plans, schedules, approvals, run history, and cancellation.
6. **Memory** — searchable saved context, source/provenance, edit and delete controls.
7. **Devices** — registered devices, capabilities, connection and permission state.
8. **Settings** — model routing, privacy, accessibility, appearance, backend and diagnostics.

## Interaction principles

- One clear primary action per screen; secondary actions stay visually quieter.
- Show the current privacy mode and whether a request will use local or cloud inference.
- Show a plan before consequential multi-step work.
- Safe, reversible, allowlisted actions may run automatically when the user has enabled them.
- Messaging, purchases, payments, deletion, account changes, calls, and other sensitive or externally consequential actions require explicit confirmation.
- Every running task has visible progress, a stop/cancel affordance, and a verifiable result state.
- Do not represent a registered device or enabled skill as executable unless its actual authorization and runtime path exist.

## Performance and accessibility

- Preserve minSdk 26; use progressive enhancement for newer shader-capable Android versions.
- Provide a low-effects mode and a static/frosted fallback when blur/refraction is expensive, unsupported, or Battery Saver is active.
- Avoid continuous full-screen shader animation. Animate only meaningful state changes and honor system reduced-motion preferences.
- Maintain readable contrast over every glass surface; never place essential text over uncontrolled moving backgrounds.
- Keep touch targets at least 48dp, support font scaling, TalkBack labels, and RTL layouts.
- Benchmark on a real mid-range/older Android device before making effects default.

## Acceptance checklist

- [ ] Navigation works across all top-level destinations.
- [ ] UI state is driven by real backend/device state; no fake agent counts or fabricated activity.
- [ ] Chat preserves explicit per-request cloud consent.
- [ ] Approval-required actions cannot be triggered by UI styling or a hidden shortcut.
- [ ] Low-effects mode is usable and visually coherent.
- [ ] Compose UI tests cover navigation, consent, empty/loading/error states, and approval prompts.
- [ ] APK builds on CI and physical-device checks cover scrolling, animation jank, contrast, font scaling, and RTL.
- [ ] Third-party dependencies are reviewed for license, API compatibility, maintenance, and performance before adoption.

## Delivery strategy

Refactor the existing single-screen Compose entry point incrementally: extract theme/tokens and reusable surfaces first, then navigation and screen state, then connect each screen to existing APIs. Keep the existing backend and security boundaries intact. Do not add an unverified liquid-glass dependency merely for appearance.
