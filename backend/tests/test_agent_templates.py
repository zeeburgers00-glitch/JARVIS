from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api.agents import router
from app.core.agent_factory import AgentFactory
import app.api.agents as agents_api


def _client(tmp_path, monkeypatch):
    factory = AgentFactory(str(tmp_path / "agents.sqlite3"))
    monkeypatch.setattr(agents_api, "agent_factory", factory)
    app = FastAPI()
    app.include_router(router, prefix="/api/v1")
    return TestClient(app), factory


def test_lists_five_bounded_agent_templates(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    response = client.get("/api/v1/agents/templates")
    assert response.status_code == 200
    templates = response.json()
    assert {item["id"] for item in templates} == {
        "planner", "researcher", "writer", "coder", "android_helper"
    }
    assert len(templates) == 5


def test_creates_template_as_draft_until_explicit_start(tmp_path, monkeypatch):
    client, factory = _client(tmp_path, monkeypatch)
    response = client.post("/api/v1/agents/from-template/planner")
    assert response.status_code == 201
    agent = response.json()
    assert agent["name"] == "JARVIS Planner"
    assert agent["status"] == "draft"
    assert factory.get(agent["id"]).status == "draft"


def test_unknown_template_returns_not_found(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    assert client.post("/api/v1/agents/from-template/root_shell").status_code == 404
