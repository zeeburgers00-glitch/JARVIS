from fastapi import FastAPI
from fastapi.testclient import TestClient

import app.api.agents as agents_api
from app.api.agents import router
from app.core.agent_factory import AgentFactory


def _client(tmp_path, monkeypatch):
    factory = AgentFactory(str(tmp_path / "agents.sqlite3"))
    monkeypatch.setattr(agents_api, "agent_factory", factory)
    app = FastAPI()
    app.include_router(router, prefix="/api/v1")
    return TestClient(app), factory


def test_lists_twenty_five_bounded_agent_templates(tmp_path, monkeypatch):
    client, _ = _client(tmp_path, monkeypatch)
    response = client.get("/api/v1/agents/templates")
    assert response.status_code == 200
    templates = response.json()
    ids = {item["id"] for item in templates}
    assert {
        "planner", "researcher", "writer", "coder", "android_helper",
        "youtube_niche_researcher", "youtube_scriptwriter", "youtube_seo",
        "youtube_analytics", "amazon_product_research", "amazon_listing_writer",
        "supplier_due_diligence", "shopify_store_planner",
        "reselling_margin_calculator", "freelance_proposal_writer",
        "portfolio_builder", "seo_content_brief", "affiliate_disclosure_checker",
        "course_curator", "learning_path_planner", "prompt_engineer",
        "workflow_architect", "business_plan_writer", "customer_support_drafter",
        "trading_education_analyst",
    } == ids
    assert len(templates) == 25
    assert all(item["system_prompt"] for item in templates)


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
