from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import agent_runs as runs_api
from app.api import agents as agents_api
from app.api import tasks as tasks_api
from app.core.agent_factory import AgentFactory
from app.core.task_runtime import TaskRuntime


def _client(tmp_path, monkeypatch):
    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    runtime = TaskRuntime(tmp_path / "tasks.sqlite3")
    monkeypatch.setattr(agents_api, "agent_factory", agents)
    monkeypatch.setattr(runs_api, "agent_factory", agents)
    monkeypatch.setattr("app.core.task_runtime.agent_factory", agents)
    monkeypatch.setattr(tasks_api, "task_runtime", runtime)
    monkeypatch.setattr(runs_api, "task_runtime", runtime)
    app = FastAPI()
    app.include_router(agents_api.router, prefix="/api/v1")
    app.include_router(tasks_api.router, prefix="/api/v1")
    app.include_router(runs_api.router, prefix="/api/v1")
    return TestClient(app), agents, runtime


def _agent(agents, name):
    from app.schemas.agent import AgentCreate

    created = agents.create(
        AgentCreate(name=name, system_prompt="Use approved tools only.")
    )
    active = agents.set_status(created.id, "active")
    assert active is not None
    return active.id


def test_multi_agent_run_passes_verified_text_between_specialists(tmp_path, monkeypatch):
    client, agents, runtime = _client(tmp_path, monkeypatch)
    formatter = _agent(agents, "Formatter")
    normalizer = _agent(agents, "Normalizer")

    response = client.post(
        "/api/v1/agent-runs",
        json={
            "steps": [
                {
                    "agent_id": formatter,
                    "tool_id": "text.trim",
                    "input_text": "  Jarvis Agent  ",
                },
                {"agent_id": normalizer, "tool_id": "text.uppercase"},
            ]
        },
    )

    assert response.status_code == 201
    body = response.json()
    assert body["status"] == "succeeded"
    assert len(body["steps"]) == 2
    assert body["steps"][0]["task"]["result"] == {"text": "Jarvis Agent"}
    assert body["steps"][1]["task"]["result"] == {"text": "JARVIS AGENT"}
    assert all(item["task"]["verified"] for item in body["steps"])
    assert runtime.get(body["steps"][0]["task"]["task_id"]).status == "succeeded"


def test_run_validates_all_agents_before_starting_any_child_task(tmp_path, monkeypatch):
    client, agents, runtime = _client(tmp_path, monkeypatch)
    active = _agent(agents, "Active")
    from app.schemas.agent import AgentCreate

    inactive = agents.create(
        AgentCreate(name="Inactive", system_prompt="No execution.")
    )

    response = client.post(
        "/api/v1/agent-runs",
        json={
            "steps": [
                {
                    "agent_id": active,
                    "tool_id": "text.trim",
                    "input_text": " hello ",
                },
                {"agent_id": inactive.id, "tool_id": "text.uppercase"},
            ]
        },
    )

    assert response.status_code == 409
    assert runtime.list() == []


def test_run_stops_when_previous_step_has_no_text_output(tmp_path, monkeypatch):
    client, agents, runtime = _client(tmp_path, monkeypatch)
    first = _agent(agents, "Counter")
    second = _agent(agents, "Formatter")

    response = client.post(
        "/api/v1/agent-runs",
        json={
            "steps": [
                {"agent_id": first, "tool_id": "text.word_count", "input_text": "one two"},
                {"agent_id": second, "tool_id": "text.uppercase"},
            ]
        },
    )

    assert response.status_code == 201
    assert response.json()["status"] == "failed"
    assert "step 2" in response.json()["error"].lower()
    assert len(runtime.list()) == 1


def test_run_requires_first_input_and_bounds_plan_size(tmp_path, monkeypatch):
    client, agents, _ = _client(tmp_path, monkeypatch)
    active = _agent(agents, "Agent")

    missing_input = client.post(
        "/api/v1/agent-runs",
        json={"steps": [{"agent_id": active, "tool_id": "text.trim"}]},
    )
    too_many = client.post(
        "/api/v1/agent-runs",
        json={
            "steps": [
                {
                    "agent_id": active,
                    "tool_id": "text.trim",
                    "input_text": "x",
                }
                for _ in range(9)
            ]
        },
    )

    assert missing_input.status_code == 422
    assert too_many.status_code == 422
