from app.core.config import Settings
from app.core.model_router import ModelRouter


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
    assert "privacy" in reason.lower()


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


def test_router_allows_explicit_cloud_fallback() -> None:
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


def test_router_reports_unavailable_without_provider() -> None:
    choice, reason = ModelRouter(Settings()).route(
        task_type="chat", privacy_mode="local_only", device_tier="lite"
    )
    assert choice is None
    assert "no local model" in reason.lower()
