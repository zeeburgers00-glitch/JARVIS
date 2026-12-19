from functools import lru_cache

from pydantic import SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    app_name: str = "JARVIS API"
    environment: str = "development"
    api_prefix: str = "/api/v1"
    log_level: str = "INFO"
    api_auth_token: SecretStr | None = None
    rate_limit_requests: int = 120
    rate_limit_window_seconds: int = 60
    rate_limit_max_clients: int = 10_000
    max_request_body_bytes: int = 1_048_576

    # All inference providers are opt-in. Never place credentials in source control.
    local_model_enabled: bool = False
    local_model_id: str = "local-model"
    local_model_base_url: str = "http://127.0.0.1:8080/v1"
    local_model_api_key: str | None = None

    # Optional generic OpenAI-compatible cloud endpoint.
    cloud_model_enabled: bool = False
    cloud_model_id: str = "cloud-model"
    cloud_model_base_url: str | None = None
    cloud_model_api_key: str | None = None

    # Dedicated providers; disabled until explicitly configured by the owner.
    groq_enabled: bool = False
    groq_model_id: str = "llama-3.3-70b-versatile"
    groq_base_url: str = "https://api.groq.com/openai/v1"
    groq_api_key: str | None = None

    gemini_enabled: bool = False
    gemini_model_id: str = "gemini-2.5-flash"
    gemini_base_url: str = "https://generativelanguage.googleapis.com/v1beta/openai"
    gemini_api_key: str | None = None

    workflow_db_path: str = "data/workflows.sqlite3"
    registry_db_path: str = "data/registries.sqlite3"

    model_request_timeout_seconds: float = 90.0

    @field_validator(
        "rate_limit_requests",
        "rate_limit_window_seconds",
        "rate_limit_max_clients",
        "max_request_body_bytes",
    )
    @classmethod
    def validate_positive_limits(cls, value: int) -> int:
        if value < 1:
            raise ValueError("Security limits must be positive.")
        return value

    model_config = SettingsConfigDict(
        env_prefix="JARVIS_",
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )


@lru_cache
def get_settings() -> Settings:
    return Settings()
