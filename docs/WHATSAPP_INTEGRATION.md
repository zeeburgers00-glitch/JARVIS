# WhatsApp integration (Meta Cloud API) — v1 foundation

This integration uses the official Meta WhatsApp Business Cloud API webhook contract. It does not automate WhatsApp Web, scrape sessions, request QR-session cookies, or bypass platform controls.

## Implemented

- GET /api/v1/integrations/whatsapp/status reports configuration state without exposing secrets.
- GET /api/v1/integrations/whatsapp/webhook performs Meta webhook challenge verification.
- POST /api/v1/integrations/whatsapp/webhook verifies X-Hub-Signature-256 using the configured Meta app secret.
- The webhook acknowledges and counts inbound message events only. It does not save or log message text, phone numbers, contact lists, or media.
- Webhook requests are exempt from the JARVIS bearer token only because Meta authenticates them using the challenge token and HMAC signature. All other API routes remain protected.

## Configuration

Set these variables in the private backend .env file or deployment secret store (never commit them):

- JARVIS_WHATSAPP_VERIFY_TOKEN — random secret chosen by the JARVIS owner and entered in Meta webhook configuration.
- JARVIS_WHATSAPP_APP_SECRET — Meta app secret used to validate webhook signatures.
- JARVIS_WHATSAPP_ACCESS_TOKEN — Meta system-user access token (reserved for a future outbound client).
- JARVIS_WHATSAPP_PHONE_NUMBER_ID — WhatsApp Business phone-number ID.
- JARVIS_WHATSAPP_GRAPH_API_VERSION — pinned Graph API version selected by the app owner.

Use HTTPS for the public webhook URL. Keep access tokens server-side; never put them in Android resources, logs, URLs, or client responses. Rotate credentials if exposed.

## Not enabled in v1

- Outbound message sending, templates, attachments, contact sync, read receipts, group access, bulk campaigns, and scheduled sends.
- Automatic reply agents and AI-generated replies.
- Reading historical WhatsApp chats or personal WhatsApp account data.

These require a separate feature with per-user consent, least-privilege scopes, recipient allowlists, rate limits, idempotency, audit records, template/policy checks where applicable, and a visible confirmation for every send. Business messaging requires an eligible WhatsApp Business Platform account and Meta approval/configuration; this is not the same as linking an ordinary personal WhatsApp account.

## Test

Run pytest -q from backend/. Configure the Meta app webhook callback URL to the HTTPS URL ending in /api/v1/integrations/whatsapp/webhook, subscribe to the required messages webhook field, and use Meta's webhook test tool. Do not expose a development machine directly to the public internet without a properly secured HTTPS tunnel or host.
