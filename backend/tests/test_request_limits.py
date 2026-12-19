import asyncio

from app.core.request_limits import RequestBodyLimitMiddleware


def _run_request(messages, max_bytes: int, declared_length: bytes = b""):
    sent = []
    message_iterator = iter(messages)

    async def receive():
        return next(message_iterator)

    async def send(message):
        sent.append(message)

    async def app(scope, receive, send):
        while True:
            message = await receive()
            if message["type"] == "http.request" and not message.get("more_body", False):
                break
        await send({"type": "http.response.start", "status": 200, "headers": []})
        await send({"type": "http.response.body", "body": b"ok"})

    scope = {
        "type": "http",
        "method": "POST",
        "path": "/api/v1/diagnostics",
        "headers": (
            [(b"content-length", declared_length)] if declared_length else []
        ),
    }
    asyncio.run(RequestBodyLimitMiddleware(app, max_bytes)(scope, receive, send))
    return sent


def test_streamed_body_is_limited_even_without_content_length() -> None:
    sent = _run_request(
        [
            {"type": "http.request", "body": b"123", "more_body": True},
            {"type": "http.request", "body": b"456", "more_body": False},
        ],
        max_bytes=5,
    )

    assert sent[0]["status"] == 413
    assert b"configured size limit" in sent[1]["body"]


def test_declared_oversized_body_is_rejected_without_reading_body() -> None:
    sent = _run_request(
        [{"type": "http.request", "body": b"", "more_body": False}],
        max_bytes=5,
        declared_length=b"100",
    )

    assert sent[0]["status"] == 413
    assert b"configured size limit" in sent[1]["body"]


def test_body_at_limit_is_accepted() -> None:
    sent = _run_request(
        [{"type": "http.request", "body": b"12345", "more_body": False}],
        max_bytes=5,
    )

    assert sent[0]["status"] == 200
