import json

from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import agents as agents_api
from app.api import tools as tools_api
from app.core.agent_factory import AgentFactory
from app.core.config import Settings
from app.core.task_runtime import TaskRuntime
from app.schemas.agent import AgentCreate


def _client(tmp_path, monkeypatch, settings: Settings):
    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    runtime = TaskRuntime(tmp_path / "tasks.sqlite3")
    monkeypatch.setattr(agents_api, "agent_factory", agents)
    monkeypatch.setattr(agents_api, "task_runtime", runtime)
    monkeypatch.setattr(agents_api, "get_settings", lambda: settings)
    monkeypatch.setattr("app.core.task_runtime.agent_factory", agents)
    app = FastAPI()
    app.include_router(agents_api.router, prefix="/api/v1")
    app.include_router(tools_api.router, prefix="/api/v1")
    return TestClient(app), agents, runtime


def _active_agent(agents: AgentFactory) -> str:
    created = agents.create(
        AgentCreate(
            name="Text Specialist",
            task_type="reasoning",
            system_prompt="Process the user's task accurately.",
        )
    )
    active = agents.set_status(created.id, "active")
    assert active is not None
    return active.id


def _tool_call_response(tool_name="text_word_count", arguments=None):
    return {
        "choices": [{
            "message": {
                "role": "assistant",
                "content": None,
                "tool_calls": [{
                    "id": "call_1",
                    "type": "function",
                    "function": {
                        "name": tool_name,
                        "arguments": json.dumps(
                            {"input_text": "JARVIS builds agents"}
                            if arguments is None
                            else arguments
                        ),
                    },
                }],
            }
        }]
    }


def test_tool_manifest_exposes_only_verified_pure_text_handlers(tmp_path, monkeypatch):
    client, _, _ = _client(tmp_path, monkeypatch, Settings())
    response = client.get("/api/v1/tools")

    assert response.status_code == 200
    body = response.json()
    assert body["count"] == 7
    assert {item["side_effects"] for item in body["items"]} == {"none"}
    assert all(item["result_verification"] is True for item in body["items"])
    assert all(item["required_permissions"] == [] for item in body["items"])
    assert any(item["tool_id"] == "text.word_count" for item in body["items"])


def test_agent_run_executes_only_allowlisted_tool_and_verifies_result(tmp_path, monkeypatch):
    client, agents, runtime = _client(
        tmp_path,
        monkeypatch,
        Settings(local_model_enabled=True, local_model_id="tiny-local"),
    )
    agent_id = _active_agent(agents)
    responses = [
        _tool_call_response(),
        {"choices": [{"message": {"role": "assistant", "content": "The text contains three words."}}]},
    ]
    requests = []

    class FakeResponse:
        def __init__(self, body):
            self.body = body

        def raise_for_status(self):
            return None

        def json(self):
            return self.body

    class FakeClient:
        def __init__(self, timeout):
            self.timeout = timeout

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, headers, json):
            requests.append(json)
            return FakeResponse(responses.pop(0))

    monkeypatch.setattr(agents_api.httpx, "AsyncClient", FakeClient)
    response = client.post(
        f"/api/v1/agents/{agent_id}/run",
        json={"input_text": "Count the words: JARVIS builds agents", "max_tool_calls": 1},
    )

    assert response.status_code == 200, response.text
    body = response.json()
    assert body["content"] == "The text contains three words."
    assert len(body["tool_executions"]) == 1
    assert body["tool_executions"][0]["tool_id"] == "text.word_count"
    assert body["tool_executions"][0]["result"] == {"word_count": 3}
    assert body["tool_executions"][0]["verified"] is True
    assert runtime.get(body["tool_executions"][0]["task_id"]).status == "succeeded"
    assert requests[0]["tool_choice"] == "auto"
    assert requests[1]["tool_choice"] == "none"
    assert requests[1]["messages"][-1]["role"] == "tool"
    assert requests[1]["messages"][-1]["content"] == '{"word_count": 3}'
    assert any(
        item["function"]["name"] == "text_word_count"
        for item in requests[0]["tools"]
    )


def test_agent_run_rejects_model_tool_outside_allowlist(tmp_path, monkeypatch):
    client, agents, runtime = _client(
        tmp_path,
        monkeypatch,
        Settings(local_model_enabled=True, local_model_id="tiny-local"),
    )
    agent_id = _active_agent(agents)

    class FakeResponse:
        def raise_for_status(self):
            return None

        def json(self):
            return _tool_call_response("shell_execute", {"input_text": "echo unsafe"})

    class FakeClient:
        def __init__(self, timeout):
            pass

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, *args, **kwargs):
            return FakeResponse()

    monkeypatch.setattr(agents_api.httpx, "AsyncClient", FakeClient)
    response = client.post(
        f"/api/v1/agents/{agent_id}/run",
        json={"input_text": "Run an arbitrary command."},
    )

    assert response.status_code == 502
    assert runtime.list() == []


def test_agent_run_rejects_extra_tool_arguments(tmp_path, monkeypatch):
    client, agents, runtime = _client(
        tmp_path,
        monkeypatch,
        Settings(local_model_enabled=True, local_model_id="tiny-local"),
    )
    agent_id = _active_agent(agents)

    class FakeResponse:
        def raise_for_status(self):
            return None

        def json(self):
            return _tool_call_response(
                arguments={"input_text": "hello", "shell": "not allowed"}
            )

    class FakeClient:
        def __init__(self, timeout):
            pass

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, *args, **kwargs):
            return FakeResponse()

    monkeypatch.setattr(agents_api.httpx, "AsyncClient", FakeClient)
    response = client.post(
        f"/api/v1/agents/{agent_id}/run",
        json={"input_text": "Count the words."},
    )

    assert response.status_code == 502
    assert runtime.list() == []


def test_agent_run_zero_tool_budget_disables_tool_choice(tmp_path, monkeypatch):
    client, agents, runtime = _client(
        tmp_path,
        monkeypatch,
        Settings(local_model_enabled=True, local_model_id="tiny-local"),
    )
    agent_id = _active_agent(agents)
    captured = {}

    class FakeResponse:
        def raise_for_status(self):
            return None

        def json(self):
            return {"choices": [{"message": {"role": "assistant", "content": "I will answer without tools."}}]}

    class FakeClient:
        def __init__(self, timeout):
            pass

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, headers, json):
            captured.update(json)
            return FakeResponse()

    monkeypatch.setattr(agents_api.httpx, "AsyncClient", FakeClient)
    response = client.post(
        f"/api/v1/agents/{agent_id}/run",
        json={"input_text": "Explain your capabilities.", "max_tool_calls": 0},
    )

    assert response.status_code == 200
    assert response.json()["tool_executions"] == []
    assert captured["tool_choice"] == "none"
    assert runtime.list() == []


def test_agent_run_local_only_never_selects_cloud(tmp_path, monkeypatch):
    client, agents, runtime = _client(
        tmp_path,
        monkeypatch,
        Settings(groq_enabled=True, groq_api_key="test-key"),
    )
    agent_id = _active_agent(agents)
    response = client.post(
        f"/api/v1/agents/{agent_id}/run",
        json={"input_text": "Keep this private.", "privacy_mode": "local_only"},
    )

    assert response.status_code == 503
    assert "blocked" in response.json()["detail"].lower()
    assert runtime.list() == []



def test_agent_run_rejects_tool_batch_larger_than_remaining_budget(tmp_path, monkeypatch):
    client, agents, runtime = _client(
        tmp_path,
        monkeypatch,
        Settings(local_model_enabled=True, local_model_id="tiny-local"),
    )
    agent_id = _active_agent(agents)

    class FakeResponse:
        def raise_for_status(self):
            return None

        def json(self):
            first = _tool_call_response()["choices"][0]["message"]["tool_calls"][0]
            second = {
                **first,
                "id": "call_2",
                "function": {
                    "name": "text_character_count",
                    "arguments": json.dumps({"input_text": "second"}),
                },
            }
            return {"choices": [{"message": {
                "role": "assistant",
                "content": None,
                "tool_calls": [first, second],
            }}]}

    class FakeClient:
        def __init__(self, timeout):
            pass

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, *args, **kwargs):
            return FakeResponse()

    monkeypatch.setattr(agents_api.httpx, "AsyncClient", FakeClient)
    response = client.post(
        f"/api/v1/agents/{agent_id}/run",
        json={"input_text": "Use at most one tool.", "max_tool_calls": 1},
    )

    assert response.status_code == 502
    assert runtime.list() == []
