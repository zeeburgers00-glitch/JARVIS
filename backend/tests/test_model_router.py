from fastapi.testclient import TestClient

from app.core.config import Settings
from app.api.ai import _provider_messages
from app.core.model_router import ModelChoice, ModelRouter
from app.schemas.ai import ChatRequest
from app.main import app

client = TestClient(app, client=("127.0.0.1", 12345))


def test_router_prefers_local_model() -> None:
    settings = Settings(
        local_model_enabled=True,
        local_model_id="tiny-local",
        groq_enabled=True,
        groq_api_key="test-groq-key",
    )
    choice, reason = ModelRouter(settings).route(
        task_type="chat", privacy_mode="allow_cloud", device_tier="lite"
    )
    assert choice is not None
    assert choice.kind == "local"
    assert choice.model_id == "tiny-local"
    assert "local model first" in reason.lower()


def test_router_blocks_all_cloud_providers_in_local_only_mode() -> None:
    settings = Settings(
        groq_enabled=True,
        groq_api_key="test-groq-key",
        gemini_enabled=True,
        gemini_api_key="test-gemini-key",
    )
    choice, reason = ModelRouter(settings).route(
        task_type="reasoning", privacy_mode="local_only", device_tier="advanced"
    )
    assert choice is None
    assert "blocked" in reason.lower()


def test_router_allows_explicit_groq_selection() -> None:
    settings = Settings(groq_enabled=True, groq_api_key="test-groq-key")
    choice, _ = ModelRouter(settings).route(
        task_type="coding", privacy_mode="allow_cloud", device_tier="standard"
    )
    assert choice is not None
    assert choice.provider == "groq"
    assert choice.base_url == "https://api.groq.com/openai/v1"


def test_router_allows_explicit_gemini_selection() -> None:
    settings = Settings(gemini_enabled=True, gemini_api_key="test-gemini-key")
    choice, _ = ModelRouter(settings).route(
        task_type="chat", privacy_mode="allow_cloud", device_tier="standard"
    )
    assert choice is not None
    assert choice.provider == "gemini"
    assert choice.base_url == "https://generativelanguage.googleapis.com/v1beta/openai"


def test_router_exposes_cloud_fallbacks_only_with_explicit_consent() -> None:
    settings = Settings(
        local_model_enabled=True,
        groq_enabled=True,
        groq_api_key="test-groq-key",
        gemini_enabled=True,
        gemini_api_key="test-gemini-key",
    )
    choices, _ = ModelRouter(settings).route_candidates(
        task_type="chat", privacy_mode="allow_cloud", device_tier="standard"
    )
    assert [choice.provider for choice in choices] == ["llama_cpp", "groq", "gemini"]


def test_router_reports_unavailable_without_provider() -> None:
    choice, reason = ModelRouter(Settings()).route(
        task_type="chat", privacy_mode="local_only", device_tier="lite"
    )
    assert choice is None
    assert "no local model" in reason.lower()


def test_model_catalog_is_empty_when_providers_are_not_configured() -> None:
    response = client.get("/api/v1/ai/models")
    assert response.status_code == 200
    assert response.json() == []


def test_route_endpoint_returns_unavailable_without_local_model() -> None:
    response = client.post(
        "/api/v1/ai/route",
        json={"task_type": "chat", "privacy_mode": "local_only", "device_tier": "lite"},
    )
    assert response.status_code == 200
    assert response.json()["status"] == "unavailable"


def test_chat_endpoint_does_not_use_cloud_without_explicit_consent() -> None:
    response = client.post(
        "/api/v1/ai/chat",
        json={
            "task_type": "chat",
            "privacy_mode": "local_only",
            "device_tier": "standard",
            "messages": [{"role": "user", "content": "Hello"}],
        },
    )
    assert response.status_code == 503


def test_chat_rejects_oversized_combined_prompt() -> None:
    response = client.post(
        "/api/v1/ai/chat",
        json={
            "messages": [{"role": "user", "content": "x" * 12000} for _ in range(3)]
        },
    )
    assert response.status_code == 422



def test_groq_gpt_oss_messages_move_system_instructions_into_first_user_message() -> None:
    choice = ModelChoice(
        provider="groq",
        model_id="openai/gpt-oss-120b",
        kind="cloud",
        base_url="https://api.groq.com/openai/v1",
        api_key="test-groq-key",
    )
    payload = ChatRequest(
        privacy_mode="allow_cloud",
        messages=[
            {"role": "system", "content": "Always reply in English."},
            {"role": "user", "content": "What is an API?"},
            {"role": "assistant", "content": "A way for software to communicate."},
            {"role": "user", "content": "Give me an example."},
        ],
    )

    messages = _provider_messages(choice, payload)

    assert [message["role"] for message in messages] == ["user", "assistant", "user"]
    assert "Always reply in English." in messages[0]["content"]
    assert "What is an API?" in messages[0]["content"]
    assert messages[-1]["content"] == "Give me an example."


def test_other_provider_message_roles_are_not_rewritten() -> None:
    choice = ModelChoice(
        provider="gemini",
        model_id="gemini-3.8-flash",
        kind="cloud",
        base_url="https://generativelanguage.googleapis.com/v1beta/openai",
        api_key="test-gemini-key",
    )
    payload = ChatRequest(
        privacy_mode="allow_cloud",
        messages=[
            {"role": "system", "content": "Always reply in English."},
            {"role": "user", "content": "Hello."},
        ],
    )

    messages = _provider_messages(choice, payload)

    assert [message["role"] for message in messages] == ["system", "user"]
