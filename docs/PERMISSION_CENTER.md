# JARVIS Permission Center — v1

## Principles

- Least privilege: request only the permission required for the feature the user just enabled.
- Explain before asking: show the feature, data involved, and whether data leaves the device.
- No blanket grant: enabling one capability does not enable other capabilities.
- Revocable: reflect Android's current permission state whenever the app resumes; explain how to revoke access in Android Settings.
- Sensitive actions still need an in-app confirmation even when Android permission is granted.
- Permission denial must leave the rest of JARVIS usable.

## Android permission catalogue

| Capability | Platform permission | Guardrail |
| --- | --- | --- |
| Microphone | RECORD_AUDIO | Visible, user-started voice session; no hidden recording |
| Camera | CAMERA | User-started capture only |
| Contacts | READ_CONTACTS | Only resolve a contact needed for the requested action |
| Phone call | CALL_PHONE | Show number and ask before placing call |
| Notifications | POST_NOTIFICATIONS (Android 13+) | User-visible reminders and status only |
| Approximate / precise location | COARSE / FINE | Foreground use only; precise location only when needed |
| Calendar read/write | READ_CALENDAR / WRITE_CALENDAR | Read on request; confirm event changes |

The Kotlin catalogue is a capability registry, not a permission grant. Features must declare the matching permission in AndroidManifest before launching the Android runtime permission flow. No permission prompt is launched automatically.

## Prefer scoped system pickers

- Files: Storage Access Framework document picker; no broad all-files permission.
- Photos: Android Photo Picker; no broad photo-library access.
- Downloads: write only through a user-selected destination where practical.
- Background location: unsupported in v1.
- SMS and call logs: unsupported.
- WhatsApp messages: Android permissions do not provide WhatsApp chat access. Use the official WhatsApp Business Cloud API with the account owner's Meta configuration and separate messaging consent.

## Approval levels

1. Android runtime permission: grants the operating-system capability.
2. JARVIS feature toggle: enables the specific feature.
3. Action confirmation: approves a specific sensitive action (send, call, edit, delete, publish, purchase).
4. Provider authorization: OAuth/API access for an external service; tokens remain in secure storage and can be revoked.

All four are separate. Granting Android microphone permission does not authorize uploading recordings; connecting WhatsApp does not authorize sending messages; granting file access does not authorize deletion.

## Not in scope

No root access, accessibility-service takeover, unrestricted shell, hidden camera/microphone, background location, SMS scraping, WhatsApp Web session scraping, or automatic purchases/trades/publication.
