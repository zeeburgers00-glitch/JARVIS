from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import brain as brain_api
from app.core.agent_factory import AgentFactory
from app.core.task_runtime import TaskRuntime


def _client(tmp_path, monkeypatch):
    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    runtime = TaskRuntime(tmp_path / "tasks.sqlite3")
    monkeypatch.setattr(brain_api, "agent_factory", agents)
    monkeypatch.setattr(brain_api, "task_runtime", runtime)
    monkeypatch.setattr("app.core.task_runtime.agent_factory", agents)
    app = FastAPI()
    app.include_router(brain_api.router, prefix="/api/v1")
    return TestClient(app), agents, runtime


def _make_agent(agents, name, task_type, status="active"):
    from app.schemas.agent import AgentCreate

    record = agents.create(
        AgentCreate(name=name, task_type=task_type, system_prompt="Bounded test agent.")
    )
    if status == "active":
        record = agents.set_status(record.id, "active")
    assert record is not None
    return record


def test_brain_plan_selects_best_active_agent_without_queueing(tmp_path, monkeypatch):
    client, agents, runtime = _client(tmp_path, monkeypatch)
    _make_agent(agents, "Chat helper", "chat")
    reasoning = _make_agent(agents, "Planner", "reasoning")

    response = client.post("/api/v1/brain/plan", json={
        "operation": "count_words",
        "input_text": "JARVIS core brain",
    })

    assert response.status_code == 200
    body = response.json()
    assert body["agent_id"] == reasoning.id
    assert body["tool_id"] == "text.word_count"
    assert body["execution_mode"] == "deterministic"
    assert body["requires_user_approval"] is True
    assert runtime.list() == []


def test_brain_plan_can_target_an_explicit_active_agent(tmp_path, monkeypatch):
    client, agents, _ = _client(tmp_path, monkeypatch)
    selected = _make_agent(agents, "Chosen helper", "chat")

    response = client.post("/api/v1/brain/plan", json={
        "operation": "count_characters",
        "input_text": "hello",
        "agent_id": selected.id,
    })

    assert response.status_code == 200
    assert response.json()["agent_id"] == selected.id
    assert response.json()["tool_id"] == "text.character_count"


def test_brain_rejects_missing_or_inactive_agent(tmp_path, monkeypatch):
    client, agents, _ = _client(tmp_path, monkeypatch)
    inactive = _make_agent(agents, "Draft helper", "reasoning", status="draft")

    missing = client.post("/api/v1/brain/plan", json={
        "operation": "count_words",
        "input_text": "hello",
        "agent_id": "missing-agent",
    })
    paused = client.post("/api/v1/brain/plan", json={
        "operation": "count_words",
        "input_text": "hello",
        "agent_id": inactive.id,
    })

    assert missing.status_code == 409
    assert paused.status_code == 409


def test_brain_requires_approval_before_queueing(tmp_path, monkeypatch):
    client, agents, runtime = _client(tmp_path, monkeypatch)
    _make_agent(agents, "Planner", "reasoning")

    response = client.post("/api/v1/brain/dispatch", json={
        "operation": "count_words",
        "input_text": "do not run yet",
        "approved": False,
    })

    assert response.status_code == 409
    assert runtime.list() == []


def test_brain_dispatch_queues_but_does_not_execute(tmp_path, monkeypatch):
    client, agents, runtime = _client(tmp_path, monkeypatch)
    selected = _make_agent(agents, "Planner", "reasoning")

    response = client.post("/api/v1/brain/dispatch", json={
        "operation": "count_words",
        "input_text": "one two three",
        "agent_id": selected.id,
        "approved": True,
    })

    assert response.status_code == 201
    body = response.json()
    assert body["task"]["status"] == "queued"
    assert body["task"]["verified"] is False
    assert body["plan"]["agent_id"] == selected.id
    assert runtime.get(body["task"]["task_id"]).status == "queued"
