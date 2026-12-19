"""Tests for the explicit development LAN opt-in and CORS configuration.

The LAN opt-in (``JARVIS_ALLOW_INSECURE_LAN=true``) exists so the Android
debug APK can talk to a backend on a PC on the same trusted Wi-Fi. It must
never widen access beyond private addresses, never bypass the bearer token
when one is configured, and never apply in production.
"""

from fastapi.testclient import TestClient
from pydantic import SecretStr

import app.main as main_module
from app.core.api_auth import api_auth_failure
from app.core.config import Settings
from app.main import app

TOKEN = SecretStr("owner-test-token")
LAN_IP = "192.168.1.50"
PUBLIC_IP = "203.0.113.9"  # TEST-NET-3 documentation range, never a LAN


def test_lan_opt_in_allows_http_with_valid_token() -> None:
    settings = Settings(api_auth_token=TOKEN, allow_insecure_lan=True)

    assert (
        api_auth_failure(
            "/api/v1/config",
            "Bearer owner-test-token",
            settings,
            client_host=LAN_IP,
        )
        is None
    )


def test_lan_opt_in_still_requires_the_token() -> None:
    settings = Settings(api_auth_token=TOKEN, allow_insecure_lan=True)

    assert api_auth_failure("/api/v1/config", None, settings, client_host=LAN_IP) == (
        401,
        "A valid bearer token is required.",
    )
    assert api_auth_failure(
        "/api/v1/config", "Bearer wrong", settings, client_host=LAN_IP
    ) == (401, "A valid bearer token is required.")


def test_lan_opt_in_rejects_public_addresses() -> None:
    settings = Settings(api_auth_token=TOKEN, allow_insecure_lan=True)

    failure = api_auth_failure(
        "/api/v1/config",
        "Bearer owner-test-token",
        settings,
        client_host=PUBLIC_IP,
    )
    assert failure is not None and failure[0] == 403


def test_lan_http_stays_blocked_by_default() -> None:
    settings = Settings(api_auth_token=TOKEN)  # allow_insecure_lan defaults to False

    failure = api_auth_failure(
        "/api/v1/config",
        "Bearer owner-test-token",
        settings,
        client_host=LAN_IP,
    )
    assert failure is not None and failure[0] == 403


def test_all_private_ranges_are_recognised() -> None:
    settings = Settings(api_auth_token=TOKEN, allow_insecure_lan=True)

    for host in ("10.0.0.5", "172.16.0.9", "172.31.255.1", "192.168.0.2", "fd00::1"):
        assert (
            api_auth_failure(
                "/api/v1/config",
                "Bearer owner-test-token",
                settings,
                client_host=host,
            )
            is None
        ), host
    # Just outside 172.16.0.0/12 and a public IPv4 must stay blocked.
    for host in ("172.32.0.1", "8.8.8.8"):
        failure = api_auth_failure(
            "/api/v1/config",
            "Bearer owner-test-token",
            settings,
            client_host=host,
        )
        assert failure is not None and failure[0] == 403, host


def test_lan_opt_in_without_token_is_development_only() -> None:
    dev = Settings(allow_insecure_lan=True)
    assert api_auth_failure("/api/v1/config", None, dev, client_host=LAN_IP) is None
    failure = api_auth_failure("/api/v1/config", None, dev, client_host=PUBLIC_IP)
    assert failure is not None and failure[0] == 503

    # Production fails closed even if the opt-in is accidentally enabled.
    prod = Settings(environment="production", allow_insecure_lan=True)
    failure = api_auth_failure("/api/v1/config", None, prod, client_host=LAN_IP)
    assert failure is not None and failure[0] == 503


def test_lan_opt_in_end_to_end_over_http(monkeypatch) -> None:
    monkeypatch.setattr(
        main_module,
        "settings",
        Settings(api_auth_token=TOKEN, allow_insecure_lan=True),
    )
    client = TestClient(app, client=(LAN_IP, 12345))

    assert client.get("/api/v1/config").status_code == 401
    accepted = client.get(
        "/api/v1/config", headers={"Authorization": "Bearer owner-test-token"}
    )
    assert accepted.status_code == 200


def test_cors_origins_accept_comma_separated_and_json_values() -> None:
    assert Settings(cors_origins="http://localhost:3000, https://example.com").cors_origins == [
        "http://localhost:3000",
        "https://example.com",
    ]
    assert Settings(cors_origins='["http://localhost:3000"]').cors_origins == [
        "http://localhost:3000"
    ]
    assert Settings(cors_origins="").cors_origins == []
    assert Settings().cors_origins == []
