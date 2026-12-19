import pytest
from fastapi.testclient import TestClient
from pydantic import SecretStr, ValidationError

import app.main as main_module
from app.core.api_auth import api_auth_failure
from app.core.config import Settings
from app.core.rate_limiter import InMemoryRateLimiter
from app.main import app


def test_configured_token_is_required_and_compared_exactly() -> None:
    settings = Settings(api_auth_token=SecretStr("owner-test-token"))

    assert api_auth_failure("/api/v1/config", None, settings, client_host="127.0.0.1") == (
        401,
        "A valid bearer token is required.",
    )
    assert api_auth_failure(
        "/api/v1/config", "Bearer wrong-token", settings, client_host="127.0.0.1"
    ) == (401, "A valid bearer token is required.")
    assert api_auth_failure(
        "/api/v1/config", "Bearer owner-test-token", settings, client_host="127.0.0.1"
    ) is None


def test_production_fails_closed_without_token() -> None:
    settings = Settings(environment="production")

    assert api_auth_failure("/api/v1/config", None, settings, client_host="127.0.0.1") == (
        503,
        "API authentication is not configured.",
    )
    assert api_auth_failure("/api/v1/health", None, settings) is None


def test_health_is_public_but_configured_api_and_docs_require_token(
    monkeypatch,
) -> None:
    monkeypatch.setattr(
        main_module,
        "settings",
        Settings(api_auth_token=SecretStr("owner-test-token")),
    )
    client = TestClient(app, client=("127.0.0.1", 12345))

    assert client.get("/api/v1/health").status_code == 200
    assert client.get("/api/v1/config").status_code == 401
    assert client.get("/docs").status_code == 401
    assert client.get(
        "/api/v1/config",
        headers={"Authorization": "Bearer owner-test-token"},
    ).status_code == 200


def test_development_without_token_remains_loopback_compatible(monkeypatch) -> None:
    monkeypatch.setattr(main_module, "settings", Settings(environment="development"))
    client = TestClient(app, client=("127.0.0.1", 12345))

    assert client.get("/api/v1/config").status_code == 200



def test_device_registration_requires_owner_token_when_configured(monkeypatch) -> None:
    monkeypatch.setattr(
        main_module,
        "settings",
        Settings(api_auth_token=SecretStr("owner-test-token")),
    )
    client = TestClient(app, client=("127.0.0.1", 12345))

    response = client.post(
        "/api/v1/device/register",
        json={"device_id": "c8e0a9f0-4b70-4e75-8a9e-39c8a7ed2b63"},
    )
    assert response.status_code == 401



def test_security_headers_are_added_to_api_responses() -> None:
    response = TestClient(app, client=("127.0.0.1", 12345)).get("/api/v1/health")

    assert response.status_code == 200
    assert response.headers["x-content-type-options"] == "nosniff"
    assert response.headers["x-frame-options"] == "DENY"
    assert response.headers["referrer-policy"] == "no-referrer"
    assert response.headers["permissions-policy"] == (
        "camera=(), microphone=(), geolocation=()"
    )


def test_rate_limit_returns_429_and_health_is_exempt(monkeypatch) -> None:
    monkeypatch.setattr(main_module, "settings", Settings())
    monkeypatch.setattr(
        main_module,
        "rate_limiter",
        InMemoryRateLimiter(limit=1, window_seconds=60),
    )
    client = TestClient(app, client=("127.0.0.1", 12345))

    assert client.get("/api/v1/config").status_code == 200
    limited = client.get("/api/v1/config")
    assert limited.status_code == 429
    assert int(limited.headers["retry-after"]) >= 1
    assert client.get("/api/v1/health").status_code == 200


def test_oversized_request_is_rejected_before_route_execution(monkeypatch) -> None:
    response = TestClient(app, client=("127.0.0.1", 12345)).post(
        "/api/v1/diagnostics",
        content=b"x",
        headers={"content-length": "2000000"},
    )

    assert response.status_code == 413


@pytest.mark.parametrize(
    "setting",
    [
        {"rate_limit_requests": 0},
        {"rate_limit_window_seconds": 0},
        {"rate_limit_max_clients": 0},
        {"max_request_body_bytes": 0},
    ],
)
def test_security_limits_must_be_positive(setting) -> None:
    with pytest.raises(ValidationError):
        Settings(**setting)



def test_invalid_token_attempts_are_rate_limited(monkeypatch) -> None:
    monkeypatch.setattr(
        main_module,
        "settings",
        Settings(api_auth_token=SecretStr("correct-owner-token")),
    )
    monkeypatch.setattr(
        main_module,
        "rate_limiter",
        InMemoryRateLimiter(limit=1, window_seconds=60),
    )
    client = TestClient(app, client=("127.0.0.1", 12345))

    first = client.get(
        "/api/v1/config",
        headers={"Authorization": "Bearer incorrect-token"},
    )
    second = client.get(
        "/api/v1/config",
        headers={"Authorization": "Bearer another-guess"},
    )

    assert first.status_code == 401
    assert second.status_code == 429



def test_development_without_token_rejects_non_loopback_client(monkeypatch) -> None:
    monkeypatch.setattr(main_module, "settings", Settings(environment="development"))
    client = TestClient(app, client=("192.0.2.10", 12345))

    response = client.get("/api/v1/config")
    assert response.status_code == 503
    assert "non-loopback" in response.json()["detail"]


def test_configured_owner_token_allows_remote_client(monkeypatch) -> None:
    monkeypatch.setattr(
        main_module,
        "settings",
        Settings(api_auth_token=SecretStr("owner-test-token")),
    )
    client = TestClient(
        app,
        base_url="https://testserver",
        client=("192.0.2.10", 12345),
    )

    response = client.get(
        "/api/v1/config",
        headers={"Authorization": "Bearer owner-test-token"},
    )
    assert response.status_code == 200


def test_remote_owner_token_requires_https(monkeypatch) -> None:
    monkeypatch.setattr(
        main_module,
        "settings",
        Settings(api_auth_token=SecretStr("owner-test-token")),
    )
    http_client = TestClient(app, client=("192.0.2.10", 12345))
    rejected = http_client.get(
        "/api/v1/config",
        headers={"Authorization": "Bearer owner-test-token"},
    )
    assert rejected.status_code == 403
    assert "HTTPS" in rejected.json()["detail"]

    https_client = TestClient(
        app,
        base_url="https://testserver",
        client=("192.0.2.10", 12345),
    )
    accepted = https_client.get(
        "/api/v1/config",
        headers={"Authorization": "Bearer owner-test-token"},
    )
    assert accepted.status_code == 200
