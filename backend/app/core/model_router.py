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
    """Select explicitly configured models; local inference is always preferred."""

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

    def route_candidates(
        self,
        *,
        task_type: str,
        privacy_mode: str,
        device_tier: str,
    ) -> tuple[list[ModelChoice], str]:
        """Return eligible models in preference order without silently enabling cloud."""
        del task_type, device_tier  # Capability-aware profiles are added with model metadata.
        models = self.configured_models()
        local = [model for model in models if model.kind == "local"]
        cloud = [model for model in models if model.kind == "cloud"]

        if local:
            if privacy_mode == "allow_cloud":
                return local + cloud, "Local model first; cloud is an explicit fallback."
            return local, "Local model selected to enforce local-only processing."
        if privacy_mode == "allow_cloud" and cloud:
            return cloud, "Cloud model selected because this request permits cloud processing."
        if privacy_mode == "local_only":
            return [], "No local model is configured; cloud use is blocked by local_only mode."
        return [], "No eligible model is configured."

    def route(
        self,
        *,
        task_type: str,
        privacy_mode: str,
        device_tier: str,
    ) -> tuple[ModelChoice | None, str]:
        candidates, reason = self.route_candidates(
            task_type=task_type,
            privacy_mode=privacy_mode,
            device_tier=device_tier,
        )
        return (candidates[0], reason) if candidates else (None, reason)
