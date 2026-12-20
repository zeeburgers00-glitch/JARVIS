import hashlib
import hmac
import json

from fastapi.testclient import TestClient
from pydantic import SecretStr

from app.core.config import get_settings
from app.core.whatsapp import (
    count_message_events,
    parse_webhook_payload,
    verify_webhook_signature,
)
from app.main import app


def test_signature_verification():
    body = b'{"object":"whatsapp_business_account"}'
    digest = hmac.new(b"test-secret", body, hashlib.sha256).hexdigest()
    assert verify_webhook_signature(body, f"sha256={digest}", "test-secret")
    assert not verify_webhook_signature(body, "sha256=bad", "test-secret")
    assert not verify_webhook_signature(body, None, "test-secret")


def test_payload_parser_and_message_count():
    payload = {
        "entry": [{"changes": [{"value": {"messages": [{"id": "1"}, {"id": "2"}]}}]}]
    }
    assert count_message_events(payload) == 2
    assert parse_webhook_payload(json.dumps(payload).encode()) == payload
    assert parse_webhook_payload(b"not-json") is None
    assert count_message_events({"entry": "invalid"}) == 0


def test_webhook_verification_and_signed_receive(monkeypatch):
    settings = get_settings()
    monkeypatch.setattr(settings, "whatsapp_verify_token", SecretStr("verify-me"))
    monkeypatch.setattr(settings, "whatsapp_app_secret", SecretStr("app-secret"))
    monkeypatch.setattr("app.api.whatsapp.get_settings", lambda: settings)
    client = TestClient(app, client=("127.0.0.1", 12345))

    verified = client.get(
        "/api/v1/integrations/whatsapp/webhook",
        params={
            "hub.mode": "subscribe",
            "hub.verify_token": "verify-me",
            "hub.challenge": "12345",
        },
    )
    assert verified.status_code == 200
    assert verified.text == "12345"

    payload = {"entry": [{"changes": [{"value": {"messages": [{"id": "m1"}]}}]}]}
    body = json.dumps(payload).encode()
    signature = hmac.new(b"app-secret", body, hashlib.sha256).hexdigest()
    response = client.post(
        "/api/v1/integrations/whatsapp/webhook",
        content=body,
        headers={
            "x-hub-signature-256": f"sha256={signature}",
            "content-type": "application/json",
        },
    )
    assert response.status_code == 200
    assert response.json() == {"status": "accepted", "message_events": 1}


def test_webhook_rejects_invalid_signature(monkeypatch):
    settings = get_settings()
    monkeypatch.setattr(settings, "whatsapp_app_secret", SecretStr("app-secret"))
    monkeypatch.setattr("app.api.whatsapp.get_settings", lambda: settings)
    response = TestClient(app, client=("127.0.0.1", 12345)).post(
        "/api/v1/integrations/whatsapp/webhook",
        content=b'{"object":"whatsapp_business_account"}',
        headers={"x-hub-signature-256": "sha256=invalid"},
    )
    assert response.status_code == 401
