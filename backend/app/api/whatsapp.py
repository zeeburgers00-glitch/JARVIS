import hmac

from fastapi import APIRouter, HTTPException, Query, Request
from fastapi.responses import PlainTextResponse

from app.core.config import get_settings
from app.core.whatsapp import (
    count_message_events,
    parse_webhook_payload,
    verify_webhook_signature,
)

router = APIRouter(prefix="/integrations/whatsapp", tags=["WhatsApp Cloud API"])


@router.get("/status")
def whatsapp_status() -> dict[str, object]:
    settings = get_settings()
    configured = bool(
        settings.whatsapp_verify_token
        and settings.whatsapp_app_secret
        and settings.whatsapp_access_token
        and settings.whatsapp_phone_number_id
    )
    return {
        "provider": "Meta WhatsApp Cloud API",
        "configured": configured,
        "webhook_enabled": bool(settings.whatsapp_verify_token and settings.whatsapp_app_secret),
        "outbound_sending_enabled": False,
        "note": "Credentials are never returned. Outbound sending remains disabled until a separate approval-gated implementation is installed.",
    }


@router.get("/webhook", response_class=PlainTextResponse, include_in_schema=False)
def verify_whatsapp_webhook(
    hub_mode: str | None = Query(default=None, alias="hub.mode"),
    hub_verify_token: str | None = Query(default=None, alias="hub.verify_token"),
    hub_challenge: str | None = Query(default=None, alias="hub.challenge"),
) -> PlainTextResponse:
    settings = get_settings()
    expected = (
        settings.whatsapp_verify_token.get_secret_value()
        if settings.whatsapp_verify_token
        else None
    )
    if (
        hub_mode != "subscribe"
        or not expected
        or not hub_verify_token
        or not hub_challenge
        or not hmac.compare_digest(hub_verify_token, expected)
    ):
        raise HTTPException(status_code=403, detail="Webhook verification failed.")
    return PlainTextResponse(hub_challenge)


@router.post("/webhook")
async def receive_whatsapp_webhook(request: Request) -> dict[str, int | str]:
    settings = get_settings()
    secret = settings.whatsapp_app_secret
    if not secret:
        raise HTTPException(status_code=503, detail="WhatsApp webhook is not configured.")
    raw_body = await request.body()
    signature = request.headers.get("x-hub-signature-256")
    if not verify_webhook_signature(raw_body, signature, secret.get_secret_value()):
        raise HTTPException(status_code=401, detail="Invalid webhook signature.")
    payload = parse_webhook_payload(raw_body)
    if payload is None:
        raise HTTPException(status_code=400, detail="Webhook body must be a JSON object.")
    # Privacy-first v1: acknowledge and count events only. Message bodies,
    # phone numbers and media are neither persisted nor logged.
    return {"status": "accepted", "message_events": count_message_events(payload)}
