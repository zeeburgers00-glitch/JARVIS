from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app, client=("127.0.0.1", 23456))


def _active_agent() -> str:
    response = client.post("/api/v1/agents", json={
        "name": "Chain Worker",
        "description": "Runs verified text transformations",
        "task_type": "summarization",
        "system_prompt": "Transform supplied text using approved tools.",
    })
    assert response.status_code == 201
    agent_id = response.json()["id"]
    started = client.post(f"/api/v1/agents/{agent_id}/start")
    assert started.status_code == 200
    return agent_id


def test_task_chain_executes_and_verifies_each_step() -> None:
    response = client.post("/api/v1/task-chains", json={
        "agent_id": _active_agent(),
        "input_text": "  Jarvis Agent  ",
        "steps": ["text.trim", "text.uppercase"],
    })
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "succeeded"
    assert body["output_text"] == "JARVIS AGENT"
    assert len(body["steps"]) == 2
    assert all(step["verified"] for step in body["steps"])


def test_task_chain_rejects_inactive_agent() -> None:
    response = client.post("/api/v1/agents", json={
        "name": "Draft Worker",
        "description": "Not active",
        "task_type": "summarization",
        "system_prompt": "No execution.",
    })
    assert response.status_code == 201
    chain = client.post("/api/v1/task-chains", json={
        "agent_id": response.json()["id"],
        "input_text": "hello",
        "steps": ["text.uppercase"],
    })
    assert chain.status_code == 409


def test_task_chain_bounds_steps_and_disallows_non_transform_tools() -> None:
    agent_id = _active_agent()
    too_many = client.post("/api/v1/task-chains", json={
        "agent_id": agent_id, "input_text": "x",
        "steps": ["text.trim"] * 9,
    })
    assert too_many.status_code == 422
    unsafe_tool = client.post("/api/v1/task-chains", json={
        "agent_id": agent_id, "input_text": "x",
        "steps": ["system.shell"],
    })
    assert unsafe_tool.status_code == 422
