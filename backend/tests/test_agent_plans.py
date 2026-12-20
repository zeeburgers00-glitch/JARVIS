import json

import httpx
import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import agent_plans as plans_api
from app.core.agent_factory import AgentFactory
from app.schemas.agent import AgentCreate
from app.schemas.agent_plan import AgentPlanCreate


def _active_agent(factory: AgentFactory) -> str:
    created = factory.create(AgentCreate(name="Text specialist", system_prompt="Use approved tools only."))
    active = factory.set_status(created.id, "active")
    assert active is not None
    return active.id


@pytest.mark.anyio
async def test_planner_validates_model_plan_and_agent_allowlist(tmp_path, monkeypatch):
    factory = AgentFactory(str(tmp_path / "agents.sqlite3"))
    agent_id = _active_agent(factory)
    monkeypatch.setattr(plans_api, "create_plan", lambda payload: None)

    from app.core import agent_planner

    monkeypatch.setattr(agent_planner, "agent_factory", factory)
    # Test the validation boundary through a fake provider response.
    class FakeResponse:
        def raise_for_status(self): pass
        def json(self):
            return {"choices": [{"message": {"content": json.dumps({
                "explanation": "Trim then uppercase the text.",
                "steps": [
                    {"agent_id": agent_id, "tool_id": "text.trim", "input_text": "  hello "},
                    {"agent_id": agent_id, "tool_id": "text.uppercase"},
                ],
            })}}]}

    class FakeClient:
        async def __aenter__(self): return self
        async def __aexit__(self, *args): return None
        async def post(self, *args, **kwargs): return FakeResponse()

    from app.core import agent_planner as planner_module
    from app.core.model_router import ModelChoice
    monkeypatch.setattr(planner_module, "get_settings", lambda: type("Settings", (), {
        "model_request_timeout_seconds": 1
    })())
    monkeypatch.setattr(planner_module.ModelRouter, "route_candidates", lambda *a, **k: (
        [ModelChoice("local", "test-model", "local", "http://localhost", None)], "local"
    ))
    monkeypatch.setattr(planner_module.httpx, "AsyncClient", lambda **kwargs: FakeClient())

    result = await planner_module.create_plan(AgentPlanCreate(task="Clean and uppercase hello"))
    assert result.status == "planned"
    assert [step.tool_id for step in result.steps] == ["text.trim", "text.uppercase"]


@pytest.mark.anyio
async def test_planner_rejects_unknown_agent_from_model(tmp_path, monkeypatch):
    factory = AgentFactory(str(tmp_path / "agents.sqlite3"))
    _active_agent(factory)

    from app.core import agent_planner as planner_module
    from app.core.model_router import ModelChoice

    class FakeResponse:
        def raise_for_status(self): pass
        def json(self):
            return {"choices": [{"message": {"content": json.dumps({
                "explanation": "Invalid agent.",
                "steps": [{"agent_id": "not-allowed", "tool_id": "text.trim", "input_text": "hello"}],
            })}}]}

    class FakeClient:
        async def __aenter__(self): return self
        async def __aexit__(self, *args): return None
        async def post(self, *args, **kwargs): return FakeResponse()

    monkeypatch.setattr(planner_module, "agent_factory", factory)
    monkeypatch.setattr(planner_module, "get_settings", lambda: type("Settings", (), {
        "model_request_timeout_seconds": 1
    })())
    monkeypatch.setattr(planner_module.ModelRouter, "route_candidates", lambda *a, **k: (
        [ModelChoice("local", "test-model", "local", "http://localhost", None)], "local"
    ))
    monkeypatch.setattr(planner_module.httpx, "AsyncClient", lambda **kwargs: FakeClient())

    with pytest.raises(planner_module.AgentPlannerError):
        await planner_module.create_plan(AgentPlanCreate(task="Do something"))


def test_plan_request_schema_limits_task_size():
    with pytest.raises(Exception):
        AgentPlanCreate(task="x" * 12001)
