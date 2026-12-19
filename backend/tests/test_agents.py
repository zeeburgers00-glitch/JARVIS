from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app, client=("127.0.0.1", 12345))


def _create_agent() -> dict:
    response = client.post(
        "/api/v1/agents",
        json={
            "name": "Research Assistant",
            "description": "Organizes research tasks",
            "task_type": "summarization",
            "system_prompt": "Summarize supplied research accurately.",
        },
    )
    assert response.status_code == 201
    return response.json()


def test_agent_lifecycle_create_start_stop_delete() -> None:
    agent = _create_agent()
    agent_id = agent["id"]
    assert agent["status"] == "draft"

    started = client.post(f"/api/v1/agents/{agent_id}/start")
    assert started.status_code == 200
    assert started.json()["status"] == "active"

    blocked_delete = client.delete(f"/api/v1/agents/{agent_id}")
    assert blocked_delete.status_code == 409

    stopped = client.post(f"/api/v1/agents/{agent_id}/stop")
    assert stopped.status_code == 200
    assert stopped.json()["status"] == "paused"

    deleted = client.delete(f"/api/v1/agents/{agent_id}")
    assert deleted.status_code == 204


def test_agent_validation_and_missing_agent() -> None:
    invalid = client.post(
        "/api/v1/agents",
        json={"name": "x", "system_prompt": "ok", "task_type": "unknown"},
    )
    assert invalid.status_code == 422

    missing = client.get("/api/v1/agents/not-a-real-id")
    assert missing.status_code == 404


def test_agent_list_includes_created_agent() -> None:
    agent = _create_agent()
    response = client.get("/api/v1/agents")
    assert response.status_code == 200
    assert any(item["id"] == agent["id"] for item in response.json())
