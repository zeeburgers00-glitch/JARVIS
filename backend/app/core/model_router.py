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
        settings = self.settings
        models: list[ModelChoice] = []
        if settings.local_model_enabled:
            models.append(
                ModelChoice(
                    provider="llama_cpp",
                    model_id=settings.local_model_id,
                    kind="local",
                    base_url=settings.local_model_base_url.rstrip("/"),
                    api_key=settings.local_model_api_key,
                )
            )

        if settings.experiential_gateway_enabled:
            models.append(
                ModelChoice(
                    provider="experiential_gateway",
                    model_id=settings.experiential_gateway_model_id,
                    kind="cloud",
                    base_url=settings.experiential_gateway_base_url.rstrip("/"),
                    api_key=settings.experiential_gateway_api_key,
                )
            )

        cloud_providers = [
            ("groq", settings.groq_enabled, settings.groq_model_id,
             settings.groq_base_url, settings.groq_api_key),
            ("gemini", settings.gemini_enabled, settings.gemini_model_id,
             settings.gemini_base_url, settings.gemini_api_key),
            ("openai_compatible_cloud", settings.cloud_model_enabled,
             settings.cloud_model_id, settings.cloud_model_base_url,
             settings.cloud_model_api_key),
        ]
        for provider, enabled, model_id, base_url, api_key in cloud_providers:
            if enabled and base_url and api_key:
                models.append(
                    ModelChoice(
                        provider=provider,
                        model_id=model_id,
                        kind="cloud",
                        base_url=base_url.rstrip("/"),
                        api_key=api_key,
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
        """Return eligible models without silently enabling cloud processing."""
        del task_type, device_tier
        models = self.configured_models()
        local = [model for model in models if model.kind == "local"]
        cloud = [model for model in models if model.kind == "cloud"]

        if local:
            if privacy_mode == "allow_cloud":
                return local + cloud, "Local model first; explicitly permitted cloud gateways/providers are fallbacks."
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
