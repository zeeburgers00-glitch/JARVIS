from fastapi.testclient import TestClient

from app.core.config import Settings
from app.core.model_router import ModelRouter
from app.main import app

client = TestClient(app)


def test_router_prefers_local_model() -> None:
    settings = Settings(
        local_model_enabled=True,
        local_model_id="tiny-local",
        cloud_model_enabled=True,
        cloud_model_base_url="https://example.invalid/v1",
        cloud_model_api_key="test-key",
    )
    choice, reason = ModelRouter(settings).route(
        task_type="chat", privacy_mode="allow_cloud", device_tier="lite"
    )
    assert choice is not None
    assert choice.kind == "local"
    assert choice.model_id == "tiny-local"
    assert "local model first" in reason.lower()


def test_router_blocks_cloud_in_local_only_mode() -> None:
    settings = Settings(
        cloud_model_enabled=True,
        cloud_model_base_url="https://example.invalid/v1",
        cloud_model_api_key="test-key",
    )
    choice, reason = ModelRouter(settings).route(
        task_type="reasoning", privacy_mode="local_only", device_tier="advanced"
    )
    assert choice is None
    assert "blocked" in reason.lower()


def test_router_allows_explicit_cloud_selection() -> None:
    settings = Settings(
        cloud_model_enabled=True,
        cloud_model_id="cloud-test",
        cloud_model_base_url="https://example.invalid/v1",
        cloud_model_api_key="test-key",
    )
    choice, _ = ModelRouter(settings).route(
        task_type="coding", privacy_mode="allow_cloud", device_tier="standard"
    )
    assert choice is not None
    assert choice.kind == "cloud"
    assert choice.model_id == "cloud-test"


def test_router_exposes_cloud_only_as_explicit_fallback() -> None:
    settings = Settings(
        local_model_enabled=True,
        cloud_model_enabled=True,
        cloud_model_base_url="https://example.invalid/v1",
        cloud_model_api_key="test-key",
    )
    choices, _ = ModelRouter(settings).route_candidates(
        task_type="chat", privacy_mode="allow_cloud", device_tier="standard"
    )
    assert [choice.kind for choice in choices] == ["local", "cloud"]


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
