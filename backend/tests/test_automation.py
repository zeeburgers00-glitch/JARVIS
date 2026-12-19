from importlib import import_module

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

automation_api = import_module("app.api.automation")


@pytest.fixture
def client(monkeypatch: pytest.MonkeyPatch) -> TestClient:
    from app.core.automation_manager import AutomationManager

    monkeypatch.setattr(automation_api, "automation_manager", AutomationManager())
    app = FastAPI()
    app.include_router(automation_api.router, prefix="/api/v1")
    return TestClient(app)


def test_plan_requires_explicit_approval_and_never_executes(client: TestClient) -> None:
    created = client.post(
        "/api/v1/automation/plans",
        json={"action": "open_wifi_settings", "summary": "Open Wi-Fi settings"},
    )
    assert created.status_code == 201
    plan = created.json()
    assert plan["status"] == "pending_approval"
    assert plan["action"] == "open_wifi_settings"

    listed = client.get("/api/v1/automation/plans").json()
    assert "approval_token" not in listed[0]
    fetched = client.get(f"/api/v1/automation/plans/{plan['plan_id']}").json()
    assert "approval_token" not in fetched

    rejected = client.post(
        f"/api/v1/automation/plans/{plan['plan_id']}/approve",
        json={"approval_token": "x" * 32},
    )
    assert rejected.status_code == 409

    approved = client.post(
        f"/api/v1/automation/plans/{plan['plan_id']}/approve",
        json={"approval_token": plan["approval_token"]},
    )
    assert approved.status_code == 200
    assert approved.json()["status"] == "approved"
    assert "executed" not in approved.json()


def test_plan_rejects_unlisted_actions_and_oversized_payload(client: TestClient) -> None:
    rejected_action = client.post(
        "/api/v1/automation/plans",
        json={"action": "run_shell_command", "summary": "Run a command"},
    )
    assert rejected_action.status_code == 422

    rejected_payload = client.post(
        "/api/v1/automation/plans",
        json={
            "action": "speak_text",
            "summary": "Speak a phrase",
            "payload": {"text": "x" * 501},
        },
    )
    assert rejected_payload.status_code == 422


def test_plan_cancel_and_double_approval_are_guarded(client: TestClient) -> None:
    created = client.post(
        "/api/v1/automation/plans",
        json={"action": "speak_text", "summary": "Speak greeting", "payload": {"text": "Hello"}},
    )
    plan_id = created.json()["plan_id"]
    cancelled = client.post(f"/api/v1/automation/plans/{plan_id}/cancel")
    assert cancelled.status_code == 200
    assert cancelled.json()["status"] == "cancelled"
    second_approval = client.post(
        f"/api/v1/automation/plans/{plan_id}/approve",
        json={"approval_token": created.json()["approval_token"]},
    )
    assert second_approval.status_code == 409


def test_action_payload_is_scoped_to_speak_text(client: TestClient) -> None:
    settings_payload = client.post(
        "/api/v1/automation/plans",
        json={
            "action": "open_wifi_settings",
            "summary": "Open Wi-Fi settings",
            "payload": {"command": "unexpected"},
        },
    )
    assert settings_payload.status_code == 422

    missing_speech = client.post(
        "/api/v1/automation/plans",
        json={"action": "speak_text", "summary": "Speak a message"},
    )
    assert missing_speech.status_code == 422


def test_missing_plan_returns_404(client: TestClient) -> None:
    assert client.get("/api/v1/automation/plans/not-found").status_code == 404
