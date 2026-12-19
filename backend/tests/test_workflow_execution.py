from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import agents as agents_api
from app.api import workflows as workflows_api
from app.core.agent_factory import AgentFactory
from app.core.task_runtime import TaskRuntime
from app.core.workflow_executor import WorkflowExecutor
from app.core.workflow_orchestrator import WorkflowOrchestrator


def _client(tmp_path, monkeypatch):
    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    runtime = TaskRuntime(tmp_path / "tasks.sqlite3")
    workflows = WorkflowOrchestrator(tmp_path / "workflows.sqlite3")
    monkeypatch.setattr(agents_api, "agent_factory", agents)
    monkeypatch.setattr("app.core.workflow_orchestrator.agent_factory", agents)
    monkeypatch.setattr("app.core.task_runtime.agent_factory", agents)
    monkeypatch.setattr("app.core.workflow_orchestrator.skill_registry", __import__(
        "app.core.skill_registry", fromlist=["skill_registry"]
    ).skill_registry)
    monkeypatch.setattr(workflows_api, "workflow_orchestrator", workflows)
    monkeypatch.setattr(workflows_api, "workflow_executor", WorkflowExecutor(runtime, workflows))
    app = FastAPI()
    app.include_router(agents_api.router, prefix="/api/v1")
    app.include_router(workflows_api.router, prefix="/api/v1")
    return TestClient(app), agents


def _active_agent(agents):
    from app.schemas.agent import AgentCreate

    record = agents.create(AgentCreate(name="Workflow agent", system_prompt="Use allowlisted tools."))
    active = agents.set_status(record.id, "active")
    assert active is not None
    return active.id


def test_validated_workflow_runs_steps_in_dependency_order(tmp_path, monkeypatch):
    client, agents = _client(tmp_path, monkeypatch)
    agent_id = _active_agent(agents)
    response = client.post("/api/v1/workflows", json={
        "name": "Text workflow",
        "steps": [
            {"step_id": "second", "agent_id": agent_id, "tool_id": "text.character_count",
             "input_text": "JARVIS", "depends_on": ["first"]},
            {"step_id": "first", "agent_id": agent_id, "tool_id": "text.word_count",
             "input_text": "hello from JARVIS"},
        ],
    })
    assert response.status_code == 201
    workflow_id = response.json()["workflow_id"]
    assert response.json()["status"] == "validated"

    result = client.post(f"/api/v1/workflows/{workflow_id}/run")
    assert result.status_code == 200
    assert result.json()["status"] == "succeeded"
    assert [step["step_id"] for step in result.json()["steps"]] == ["first", "second"]
    assert result.json()["steps"][0]["result"] == {"word_count": 3}
    assert result.json()["steps"][1]["result"] == {"character_count": 6}


def test_workflow_execution_rejects_empty_input_and_unvalidated_plan(tmp_path, monkeypatch):
    client, agents = _client(tmp_path, monkeypatch)
    agent_id = _active_agent(agents)
    response = client.post("/api/v1/workflows", json={
        "name": "Empty workflow",
        "steps": [{"step_id": "first", "agent_id": agent_id}],
    })
    workflow_id = response.json()["workflow_id"]
    result = client.post(f"/api/v1/workflows/{workflow_id}/run")
    assert result.status_code == 409
    assert "non-empty input_text" in result.json()["detail"]


def test_workflow_execution_rejects_missing_workflow(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    assert client.post("/api/v1/workflows/missing/run").status_code == 404
