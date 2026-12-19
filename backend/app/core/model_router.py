from dataclasses import dataclass
from typing import Literal

from app.core.config import Settings


@dataclass(frozen=True)
class ModelChoice:
    provider: str
    model_id: str
    kind: Literal["local", "cloud"]
    base_url: str
    api_key: str | None


class ModelRouter:
    """Selects only explicitly configured providers; local inference is preferred."""

    def __init__(self, settings: Settings) -> None:
        self.settings = settings

    def configured_models(self) -> list[ModelChoice]:
        models: list[ModelChoice] = []
        if self.settings.local_model_enabled:
            models.append(
                ModelChoice(
                    provider="llama_cpp",
                    model_id=self.settings.local_model_id,
                    kind="local",
                    base_url=self.settings.local_model_base_url.rstrip("/"),
                    api_key=self.settings.local_model_api_key,
                )
            )
        if (
            self.settings.cloud_model_enabled
            and self.settings.cloud_model_base_url
            and self.settings.cloud_model_api_key
        ):
            models.append(
                ModelChoice(
                    provider="openai_compatible_cloud",
                    model_id=self.settings.cloud_model_id,
                    kind="cloud",
                    base_url=self.settings.cloud_model_base_url.rstrip("/"),
                    api_key=self.settings.cloud_model_api_key,
                )
            )
        return models

    def route(
        self,
        *,
        task_type: str,
        privacy_mode: str,
        device_tier: str,
    ) -> tuple[ModelChoice | None, str]:
        models = self.configured_models()
        local = next((model for model in models if model.kind == "local"), None)
        cloud = next((model for model in models if model.kind == "cloud"), None)

        if local is not None:
            return local, "Local model selected to prioritize privacy and reduce cloud usage."
        if privacy_mode == "allow_cloud" and cloud is not None:
            return cloud, "Cloud fallback selected because the request permits cloud processing."
        if privacy_mode == "local_only":
            return None, "No local model is configured; cloud use is blocked by local_only privacy mode."
        return None, "No eligible model is configured. Configure a local model or explicitly enable a cloud provider."
