import json
from functools import lru_cache

from pydantic import Field, SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    app_name: str = "JARVIS API"
    app_version: str = "0.2.0"
    environment: str = "development"
    api_prefix: str = "/api/v1"
    log_level: str = "INFO"
    api_auth_token: SecretStr | None = None
    # Development opt-in: permit HTTP bearer-token access from private LAN
    # addresses (phone on the same Wi-Fi as the backend PC). Default off so
    # production keeps failing closed; never enable on untrusted networks.
    allow_insecure_lan: bool = False
    # Browser origins for CORS, e.g. "http://localhost:3000,https://example.com"
    # or a JSON list. Empty (default) disables CORS entirely.
    cors_origins: list[str] = Field(default_factory=list)
    rate_limit_requests: int = 120
    rate_limit_window_seconds: int = 60
    rate_limit_max_clients: int = 10_000
    max_request_body_bytes: int = 1_048_576

    @field_validator("cors_origins", mode="before")
    @classmethod
    def _split_cors_origins(cls, value: object) -> object:
        if isinstance(value, str):
            text = value.strip()
            if not text:
                return []
            if text.startswith("["):
                try:
                    parsed = json.loads(text)
                except ValueError:
                    parsed = None
                if isinstance(parsed, list):
                    return parsed
            return [item.strip() for item in text.split(",") if item.strip()]
        return value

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

    # WhatsApp Business Cloud API credentials; keep all secrets server-side.
    whatsapp_verify_token: SecretStr | None = None
    whatsapp_app_secret: SecretStr | None = None
    whatsapp_access_token: SecretStr | None = None
    whatsapp_phone_number_id: str | None = None
    whatsapp_graph_api_version: str = "v21.0"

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
