from importlib import import_module

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

workflow_api = import_module("app.api.workflows")


@pytest.fixture
def client(monkeypatch: pytest.MonkeyPatch, tmp_path) -> TestClient:
    from app.api import agents as agents_api
    from app.api import skills as skills_api
    from app.core.agent_factory import AgentFactory
    from app.core.skill_registry import SkillRegistry
    from app.core.workflow_orchestrator import WorkflowOrchestrator

    # Isolated tmp stores: the no-arg defaults point at the real development
    # DB (data/registries.sqlite3), which made reruns collide on fixed IDs.
    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    skills = SkillRegistry(str(tmp_path / "skills.sqlite3"))
    monkeypatch.setattr(agents_api, "agent_factory", agents)
    monkeypatch.setattr(skills_api, "skill_registry", skills)
    monkeypatch.setattr("app.core.workflow_orchestrator.agent_factory", agents)
    monkeypatch.setattr("app.core.workflow_orchestrator.skill_registry", skills)
    orchestrator = WorkflowOrchestrator(storage_path=tmp_path / "test-workflows.sqlite3")
    monkeypatch.setattr(workflow_api, "workflow_orchestrator", orchestrator)
    app = FastAPI()
    app.include_router(agents_api.router, prefix="/api/v1")
    app.include_router(skills_api.router, prefix="/api/v1")
    app.include_router(workflow_api.router, prefix="/api/v1")
    app.state.agents = agents
    app.state.skills = skills
    return TestClient(app)


def _active_agent(client: TestClient, name: str) -> str:
    response = client.post(
        "/api/v1/agents",
        json={"name": name, "system_prompt": "Follow the task instructions safely."},
    )
    assert response.status_code == 201
    agent_id = response.json()["id"]
    client.post(f"/api/v1/agents/{agent_id}/start")
    return agent_id


def test_workflow_validates_active_agents_and_enabled_skills(client: TestClient) -> None:
    from app.schemas.skill import SkillCreate

    agent_id = _active_agent(client, "Research agent")
    skill = client.app.state.skills.register(
        SkillCreate(
            skill_id="research-search",
            name="Research Search",
            description="Search approved sources",
            category="research",
        )
    )
    client.app.state.skills.set_enabled(skill.skill_id, True)

    response = client.post(
        "/api/v1/workflows",
        json={
            "name": "Research pipeline",
            "steps": [
                {"step_id": "collect", "agent_id": agent_id, "skill_ids": ["research-search"]},
                {"step_id": "summarize", "agent_id": agent_id, "depends_on": ["collect"]},
            ],
        },
    )
    assert response.status_code == 201
    assert response.json()["status"] == "validated"
    assert response.json()["validation_errors"] == []


def test_workflow_reports_inactive_agent_and_disabled_skill(client: TestClient) -> None:
    from app.schemas.agent import AgentCreate
    from app.schemas.skill import SkillCreate

    agent = client.app.state.agents.create(
        AgentCreate(name="Draft agent", system_prompt="Do not execute code.")
    )
    client.app.state.skills.register(
        SkillCreate(skill_id="disabled-helper", name="Helper", description="Disabled skill")
    )
    response = client.post(
        "/api/v1/workflows",
        json={
            "name": "Invalid workflow",
            "steps": [
                {
                    "step_id": "step-one",
                    "agent_id": agent.id,
                    "skill_ids": ["disabled-helper", "missing-helper"],
                }
            ],
        },
    )
    assert response.status_code == 201
    result = response.json()
    assert result["status"] == "draft"
    assert any("must be active" in error for error in result["validation_errors"])
    assert any("disabled" in error for error in result["validation_errors"])
    assert any("unknown skill" in error for error in result["validation_errors"])


def test_workflow_rejects_duplicate_or_unknown_dependencies(client: TestClient) -> None:
    agent_id = _active_agent(client, "Planner agent")
    duplicate = client.post(
        "/api/v1/workflows",
        json={
            "name": "Duplicate steps",
            "steps": [
                {"step_id": "same", "agent_id": agent_id},
                {"step_id": "same", "agent_id": agent_id},
            ],
        },
    )
    assert duplicate.status_code == 422

    unknown_dependency = client.post(
        "/api/v1/workflows",
        json={
            "name": "Unknown dependency",
            "steps": [{"step_id": "one", "agent_id": agent_id, "depends_on": ["missing"]}],
        },
    )
    assert unknown_dependency.status_code == 422


def test_workflow_detects_dependency_cycles(client: TestClient) -> None:
    agent_id = _active_agent(client, "Cycle agent")
    response = client.post(
        "/api/v1/workflows",
        json={
            "name": "Cycle test",
            "steps": [
                {"step_id": "first", "agent_id": agent_id, "depends_on": ["second"]},
                {"step_id": "second", "agent_id": agent_id, "depends_on": ["first"]},
            ],
        },
    )
    assert response.status_code == 201
    result = response.json()
    assert result["status"] == "draft"
    assert any("cycle" in error for error in result["validation_errors"])


def test_workflow_revalidate_after_agent_activation(client: TestClient) -> None:
    from app.schemas.agent import AgentCreate

    agent = client.app.state.agents.create(
        AgentCreate(name="Waiting agent", system_prompt="Only plan tasks.")
    )
    created = client.post(
        "/api/v1/workflows",
        json={"name": "Revalidation", "steps": [{"step_id": "one", "agent_id": agent.id}]},
    )
    workflow_id = created.json()["workflow_id"]
    assert created.json()["status"] == "draft"

    client.app.state.agents.set_status(agent.id, "active")
    validated = client.post(f"/api/v1/workflows/{workflow_id}/validate")
    assert validated.status_code == 200
    assert validated.json()["status"] == "validated"


def test_missing_workflow_returns_404(client: TestClient) -> None:
    assert client.get("/api/v1/workflows/missing").status_code == 404



def test_workflow_survives_orchestrator_restart(client: TestClient, tmp_path) -> None:
    agent_id = _active_agent(client, "Persistent agent")
    created = client.post(
        "/api/v1/workflows",
        json={
            "name": "Persistent workflow",
            "steps": [{"step_id": "first", "agent_id": agent_id}],
        },
    )
    assert created.status_code == 201
    workflow_id = created.json()["workflow_id"]

    from app.core.workflow_orchestrator import WorkflowOrchestrator

    restarted = WorkflowOrchestrator(storage_path=tmp_path / "test-workflows.sqlite3")
    restored = restarted.get(workflow_id)
    assert restored is not None
    assert restored.name == "Persistent workflow"
    assert restored.status == "validated"
    assert len(restarted.list()) == 1


def test_workflow_delete_removes_persisted_record(client: TestClient) -> None:
    agent_id = _active_agent(client, "Delete agent")
    created = client.post(
        "/api/v1/workflows",
        json={"name": "Delete workflow", "steps": [{"step_id": "first", "agent_id": agent_id}]},
    )
    assert created.status_code == 201
    workflow_id = created.json()["workflow_id"]

    deleted = client.delete(f"/api/v1/workflows/{workflow_id}")
    assert deleted.status_code == 204
    assert client.get(f"/api/v1/workflows/{workflow_id}").status_code == 404
    assert client.delete(f"/api/v1/workflows/{workflow_id}").status_code == 404
