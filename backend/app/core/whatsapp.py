import hashlib
import hmac
import json
from typing import Any


def verify_webhook_signature(
    raw_body: bytes, signature: str | None, app_secret: str
) -> bool:
    """Verify Meta's X-Hub-Signature-256 header without logging message content."""
    if not signature or not signature.startswith("sha256=") or not app_secret:
        return False
    expected = "sha256=" + hmac.new(
        app_secret.encode("utf-8"), raw_body, hashlib.sha256
    ).hexdigest()
    return hmac.compare_digest(signature, expected)


def parse_webhook_payload(raw_body: bytes) -> dict[str, Any] | None:
    """Parse only a JSON object; callers must not persist or log its contents by default."""
    try:
        payload = json.loads(raw_body)
    except (UnicodeDecodeError, json.JSONDecodeError):
        return None
    return payload if isinstance(payload, dict) else None


def count_message_events(payload: dict[str, Any]) -> int:
    """Count inbound message objects without extracting their text or contact details."""
    count = 0
    entries = payload.get("entry", [])
    if not isinstance(entries, list):
        return 0
    for entry in entries:
        if not isinstance(entry, dict):
            continue
        changes = entry.get("changes", [])
        if not isinstance(changes, list):
            continue
        for change in changes:
            if not isinstance(change, dict):
                continue
            value = change.get("value", {})
            if not isinstance(value, dict):
                continue
            messages = value.get("messages", [])
            if isinstance(messages, list):
                count += sum(isinstance(message, dict) for message in messages)
    return count
