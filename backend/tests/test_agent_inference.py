from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import agents as agents_api
from app.core.agent_factory import AgentFactory
from app.core.config import Settings
from app.core.model_router import ModelRouter
from app.schemas.agent import AgentCreate


def _client(tmp_path, monkeypatch, settings: Settings):
    factory = AgentFactory(str(tmp_path / "agents.sqlite3"))
    monkeypatch.setattr(agents_api, "agent_factory", factory)
    monkeypatch.setattr(agents_api, "get_settings", lambda: settings)
    app = FastAPI()
    app.include_router(agents_api.router, prefix="/api/v1")
    return TestClient(app), factory


def _active_agent(factory: AgentFactory) -> str:
    created = factory.create(
        AgentCreate(
            name="Research Specialist",
            task_type="reasoning",
            system_prompt="Use evidence carefully and explain uncertainty.",
        )
    )
    active = factory.set_status(created.id, "active")
    assert active is not None
    return active.id


def test_invoke_agent_uses_profile_prompt_and_configured_local_model(tmp_path, monkeypatch):
    client, factory = _client(
        tmp_path,
        monkeypatch,
        Settings(
            local_model_enabled=True,
            local_model_id="tiny-local",
            local_model_base_url="http://127.0.0.1:8080/v1",
            model_request_timeout_seconds=3,
        ),
    )
    agent_id = _active_agent(factory)
    captured = {}

    class FakeResponse:
        def raise_for_status(self):
            return None

        def json(self):
            return {"choices": [{"message": {"content": "Here is the analysis."}}]}

    class FakeClient:
        def __init__(self, timeout):
            captured["timeout"] = timeout

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, headers, json):
            captured["url"] = url
            captured["headers"] = headers
            captured["body"] = json
            return FakeResponse()

    monkeypatch.setattr(agents_api.httpx, "AsyncClient", FakeClient)

    response = client.post(
        f"/api/v1/agents/{agent_id}/invoke",
        json={"input_text": "Compare these two approaches."},
    )

    assert response.status_code == 200, response.text
    assert response.json()["content"] == "Here is the analysis."
    assert response.json()["provider"] == "llama_cpp"
    assert captured["body"]["model"] == "tiny-local"
    assert captured["body"]["messages"][0]["content"].startswith(
        "Use evidence carefully and explain uncertainty."
    )
    assert captured["body"]["messages"][1]["content"] == "Compare these two approaches."
    assert "device-control tools" in captured["body"]["messages"][0]["content"]


def test_invoke_agent_rejects_inactive_agent_before_provider_call(tmp_path, monkeypatch):
    client, factory = _client(
        tmp_path,
        monkeypatch,
        Settings(local_model_enabled=True, local_model_id="tiny-local"),
    )
    created = factory.create(
        AgentCreate(name="Draft Specialist", system_prompt="Do not execute.")
    )

    response = client.post(
        f"/api/v1/agents/{created.id}/invoke",
        json={"input_text": "Run this."},
    )

    assert response.status_code == 409
    assert "active" in response.json()["detail"].lower()


def test_invoke_agent_local_only_blocks_cloud_provider(tmp_path, monkeypatch):
    client, factory = _client(
        tmp_path,
        monkeypatch,
        Settings(groq_enabled=True, groq_api_key="test-key"),
    )
    agent_id = _active_agent(factory)

    response = client.post(
        f"/api/v1/agents/{agent_id}/invoke",
        json={"input_text": "Keep this private.", "privacy_mode": "local_only"},
    )

    assert response.status_code == 503
    assert "blocked" in response.json()["detail"].lower()
