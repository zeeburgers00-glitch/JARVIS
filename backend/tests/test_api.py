from uuid import uuid4

from fastapi.testclient import TestClient

import app.api.routes as api_routes
from app.core.device_registry import DeviceRegistry
from app.main import app

client = TestClient(app, client=("127.0.0.1", 12345))


def test_health() -> None:
    response = client.get("/api/v1/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_version() -> None:
    response = client.get("/api/v1/version")
    assert response.status_code == 200
    assert response.json()["name"] == "JARVIS API"


def test_device_registration_persists_and_is_idempotent(monkeypatch, tmp_path) -> None:
    monkeypatch.setattr(
        api_routes, "device_registry", DeviceRegistry(tmp_path / "devices.sqlite3")
    )
    payload = {
        "device_id": str(uuid4()),
        "device_label": "Test phone",
        "android_api_level": 33,
        "app_version": "0.1.0",
    }

    first = client.post("/api/v1/device/register", json=payload)
    second = client.post("/api/v1/device/register", json={**payload, "device_label": "Updated phone"})

    assert first.status_code == 200
    assert first.json()["device_label"] == "Test phone"
    assert second.status_code == 200
    assert second.json()["device_label"] == "Updated phone"
    assert second.json()["created_at"] == first.json()["created_at"]

    listed = client.get("/api/v1/device/registered")
    assert listed.status_code == 200
    assert len(listed.json()) == 1
    assert listed.json()[0]["device_id"] == payload["device_id"]


def test_device_registration_rejects_invalid_api_level() -> None:
    response = client.post(
        "/api/v1/device/register",
        json={
            "device_id": str(uuid4()),
            "device_label": "Test phone",
            "android_api_level": 10,
        },
    )
    assert response.status_code == 422


def test_device_registration_rejects_invalid_device_id() -> None:
    response = client.post(
        "/api/v1/device/register",
        json={"device_id": "not-a-uuid", "device_label": "Test phone"},
    )
    assert response.status_code == 422


def test_device_can_be_forgotten(monkeypatch, tmp_path) -> None:
    monkeypatch.setattr(
        api_routes, "device_registry", DeviceRegistry(tmp_path / "devices.sqlite3")
    )
    device_id = str(uuid4())
    created = client.post(
        "/api/v1/device/register",
        json={"device_id": device_id, "device_label": "Forget me"},
    )
    assert created.status_code == 200

    deleted = client.delete(f"/api/v1/device/register/{device_id}")
    assert deleted.status_code == 204
    assert client.delete(f"/api/v1/device/register/{device_id}").status_code == 404


def test_device_capabilities() -> None:
    response = client.get("/api/v1/device/capabilities")
    assert response.status_code == 200
    assert "lite" in response.json()["supported_modes"]


def test_public_config() -> None:
    response = client.get("/api/v1/config")
    assert response.status_code == 200
    assert response.json()["features"]["agent_execution"] is True\n    assert response.json()["features"]["bounded_tool_gateway"] is True\n    assert response.json()["features"]["external_actions"] is False\n    assert response.json()["features"]["device_control"] is False


def test_diagnostics_validation() -> None:
    response = client.post("/api/v1/diagnostics", json={"report_type": "startup"})
    assert response.status_code == 200
    assert response.json()["status"] == "received"


def test_diagnostics_rejects_empty_report_type() -> None:
    response = client.post("/api/v1/diagnostics", json={"report_type": ""})
    assert response.status_code == 422
