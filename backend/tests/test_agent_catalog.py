from fastapi import FastAPI
from fastapi.testclient import TestClient

import app.api.agents as agents_api
from app.api.agents import router
from app.core.agent_catalog import count_agent_profiles, get_agent_profile, list_agent_profiles
from app.core.agent_factory import AgentFactory


def _client(tmp_path, monkeypatch):
    factory = AgentFactory(str(tmp_path / "agents.sqlite3"))
    monkeypatch.setattr(agents_api, "agent_factory", factory)
    app = FastAPI()
    app.include_router(router, prefix="/api/v1")
    return TestClient(app), factory


def test_catalog_contains_nine_hundred_stable_profiles():
    assert count_agent_profiles() == 900
    first = list_agent_profiles(offset=0, limit=100)
    second = list_agent_profiles(offset=100, limit=100)
    assert len(first) == 100
    assert len(second) == 100
    assert len({item.id for item in first + second}) == 200
    assert first[0].id == "productivity__planner"


def test_catalog_pagination_is_bounded_and_complete():
    last_page = list_agent_profiles(offset=850, limit=100)
    assert len(last_page) == 50
    assert list_agent_profiles(offset=900, limit=100) == []
    assert len(list_agent_profiles(offset=-10, limit=500)) == 100


def test_profile_lookup_supports_last_family_and_template():
    profile = get_agent_profile("knowledge__trading_education_analyst")
    assert profile is not None
    assert profile.family_id == "knowledge"
    assert profile.template_id == "trading_education_analyst"
    assert "paper-trading" in profile.system_prompt or "paper trading" in profile.system_prompt.lower()


def test_catalog_endpoint_and_profile_creation(tmp_path, monkeypatch):
    client, factory = _client(tmp_path, monkeypatch)
    response = client.get("/api/v1/agents/catalog", params={"offset": 850, "limit": 100})
    assert response.status_code == 200
    payload = response.json()
    assert payload["total"] == 900
    assert payload["count"] == 50

    created = client.post("/api/v1/agents/from-catalog/knowledge__researcher")
    assert created.status_code == 201
    assert created.json()["status"] == "draft"
    assert factory.get(created.json()["id"]).status == "draft"


def test_unknown_catalog_profile_returns_not_found(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    response = client.post("/api/v1/agents/from-catalog/unknown__missing")
    assert response.status_code == 404
