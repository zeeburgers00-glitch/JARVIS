from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_health() -> None:
    response = client.get("/api/v1/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_version() -> None:
    response = client.get("/api/v1/version")
    assert response.status_code == 200
    assert response.json()["name"] == "JARVIS API"


def test_device_registration() -> None:
    response = client.post(
        "/api/v1/device/register",
        json={"device_label": "Test phone", "android_api_level": 33},
    )
    assert response.status_code == 200
    assert response.json()["status"] == "accepted"


def test_diagnostics_validation() -> None:
    response = client.post("/api/v1/diagnostics", json={"report_type": "startup"})
    assert response.status_code == 200
    assert response.json()["status"] == "received"
