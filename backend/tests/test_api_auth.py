from fastapi.testclient import TestClient
from pydantic import SecretStr

import app.main as main_module
from app.core.api_auth import api_auth_failure
from app.core.config import Settings
from app.main import app


def test_configured_token_is_required_and_compared_exactly() -> None:
    settings = Settings(api_auth_token=SecretStr("owner-test-token"))

    assert api_auth_failure("/api/v1/config", None, settings) == (
        401,
        "A valid bearer token is required.",
    )
    assert api_auth_failure(
        "/api/v1/config", "Bearer wrong-token", settings
    ) == (401, "A valid bearer token is required.")
    assert api_auth_failure(
        "/api/v1/config", "Bearer owner-test-token", settings
    ) is None


def test_production_fails_closed_without_token() -> None:
    settings = Settings(environment="production")

    assert api_auth_failure("/api/v1/config", None, settings) == (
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
    client = TestClient(app)

    assert client.get("/api/v1/health").status_code == 200
    assert client.get("/api/v1/config").status_code == 401
    assert client.get("/docs").status_code == 401
    assert client.get(
        "/api/v1/config",
        headers={"Authorization": "Bearer owner-test-token"},
    ).status_code == 200


def test_development_without_token_remains_loopback_compatible(monkeypatch) -> None:
    monkeypatch.setattr(main_module, "settings", Settings(environment="development"))
    client = TestClient(app)

    assert client.get("/api/v1/config").status_code == 200



def test_device_registration_requires_owner_token_when_configured(monkeypatch) -> None:
    monkeypatch.setattr(
        main_module,
        "settings",
        Settings(api_auth_token=SecretStr("owner-test-token")),
    )
    client = TestClient(app)

    response = client.post(
        "/api/v1/device/register",
        json={"device_id": "c8e0a9f0-4b70-4e75-8a9e-39c8a7ed2b63"},
    )
    assert response.status_code == 401
