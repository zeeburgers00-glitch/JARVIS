from fastapi import FastAPI
from fastapi.testclient import TestClient

import app.api.agents as agents_api
from app.api.agents import router
from app.core.agent_factory import AgentFactory


def _client(tmp_path, monkeypatch):
    factory = AgentFactory(str(tmp_path / "bulk-agents.sqlite3"))
    monkeypatch.setattr(agents_api, "agent_factory", factory)
    app = FastAPI()
    app.include_router(router, prefix="/api/v1")
    return TestClient(app), factory


def _payload(index: int) -> dict[str, str]:
    return {
        "name": f"Colony Agent {index}",
        "description": "Bulk-created test agent.",
        "task_type": "reasoning",
        "system_prompt": "Analyze only the information supplied to you.",
    }


def test_bulk_endpoint_creates_and_persists_batch(tmp_path, monkeypatch):
    client, factory = _client(tmp_path, monkeypatch)
    response = client.post(
        "/api/v1/agents/bulk",
        json={"agents": [_payload(1), _payload(2), _payload(3)]},
    )

    assert response.status_code == 201
    body = response.json()
    assert body["created"] == 3
    assert len(body["agents"]) == 3
    assert len({agent["id"] for agent in body["agents"]}) == 3
    assert all(agent["status"] == "draft" for agent in body["agents"])

    restarted = AgentFactory(str(tmp_path / "bulk-agents.sqlite3"))
    assert len(restarted.list()) == 3
    assert {agent["id"] for agent in body["agents"]} == {
        agent.id for agent in restarted.list()
    }
    assert len(factory.list()) == 3


def test_bulk_endpoint_rejects_more_than_500_agents(tmp_path, monkeypatch):
    client, factory = _client(tmp_path, monkeypatch)
    response = client.post(
        "/api/v1/agents/bulk",
        json={"agents": [_payload(index) for index in range(501)]},
    )

    assert response.status_code == 422
    assert factory.list() == []


def test_factory_accepts_maximum_batch_of_500(tmp_path):
    factory = AgentFactory(str(tmp_path / "maximum-batch.sqlite3"))
    from app.schemas.agent import AgentCreate

    payloads = [
        AgentCreate(**_payload(index))
        for index in range(500)
    ]
    created = factory.create_many(payloads)

    assert len(created) == 500
    assert len(factory.list()) == 500
    assert len({agent.id for agent in created}) == 500


def test_empty_bulk_batch_is_rejected_by_request_schema(tmp_path, monkeypatch):
    client, factory = _client(tmp_path, monkeypatch)
    response = client.post("/api/v1/agents/bulk", json={"agents": []})

    assert response.status_code == 422
    assert factory.list() == []
