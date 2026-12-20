from app.core.config import Settings
from app.core.model_router import ModelRouter


def test_experiential_gateway_is_disabled_by_default() -> None:
    settings = Settings()
    assert not settings.experiential_gateway_enabled
    assert all(
        model.provider != "experiential_gateway"
        for model in ModelRouter(settings).configured_models()
    )


def test_experiential_gateway_is_blocked_in_local_only_mode() -> None:
    settings = Settings(
        experiential_gateway_enabled=True,
        experiential_gateway_model_id="jarvis-alias",
        experiential_gateway_api_key="test-key",
    )
    choices, reason = ModelRouter(settings).route_candidates(
        task_type="chat", privacy_mode="local_only", device_tier="lite"
    )
    assert choices == []
    assert "blocked" in reason.lower()


def test_experiential_gateway_is_available_only_with_cloud_consent() -> None:
    settings = Settings(
        experiential_gateway_enabled=True,
        experiential_gateway_model_id="jarvis-alias",
        experiential_gateway_base_url="http://127.0.0.1:8765/v1/",
        experiential_gateway_api_key="test-key",
    )
    choices, _ = ModelRouter(settings).route_candidates(
        task_type="coding", privacy_mode="allow_cloud", device_tier="standard"
    )
    assert len(choices) == 1
    assert choices[0].provider == "experiential_gateway"
    assert choices[0].model_id == "jarvis-alias"
    assert choices[0].base_url == "http://127.0.0.1:8765/v1"
    assert choices[0].api_key == "test-key"


def test_local_model_stays_ahead_of_experiential_gateway() -> None:
    settings = Settings(
        local_model_enabled=True,
        experiential_gateway_enabled=True,
        experiential_gateway_api_key="test-key",
    )
    choices, _ = ModelRouter(settings).route_candidates(
        task_type="chat", privacy_mode="allow_cloud", device_tier="standard"
    )
    assert [choice.provider for choice in choices] == [
        "llama_cpp",
        "experiential_gateway",
    ]
