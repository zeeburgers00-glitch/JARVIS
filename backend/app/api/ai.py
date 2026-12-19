import httpx
from fastapi import APIRouter, HTTPException

from app.core.config import get_settings
from app.core.model_router import ModelChoice, ModelRouter
from app.schemas.ai import (
    ChatRequest,
    ChatResponse,
    ModelDescriptor,
    ModelRouteRequest,
    ModelRouteResponse,
)

router = APIRouter(prefix="/ai", tags=["ai"])


@router.get("/models", response_model=list[ModelDescriptor])
def list_models() -> list[ModelDescriptor]:
    configured = ModelRouter(get_settings()).configured_models()
    return [
        ModelDescriptor(
            provider=model.provider,
            model_id=model.model_id,
            display_name=model.model_id,
            kind=model.kind,
            configured=True,
            capabilities=["chat", "reasoning", "coding", "summarization", "translation"],
        )
        for model in configured
    ]


@router.post("/route", response_model=ModelRouteResponse)
def route_model(payload: ModelRouteRequest) -> ModelRouteResponse:
    choice, reason = ModelRouter(get_settings()).route(
        task_type=payload.task_type,
        privacy_mode=payload.privacy_mode,
        device_tier=payload.device_tier,
    )
    if choice is None:
        return ModelRouteResponse(status="unavailable", reason=reason)
    return ModelRouteResponse(
        status="ready",
        provider=choice.provider,
        model_id=choice.model_id,
        kind=choice.kind,
        reason=reason,
    )


async def _request_provider(
    client: httpx.AsyncClient,
    choice: ModelChoice,
    payload: ChatRequest,
) -> str:
    headers = {"Authorization": f"Bearer {choice.api_key}"} if choice.api_key else {}
    body = {
        "model": choice.model_id,
        "messages": [message.model_dump() for message in payload.messages],
        "max_tokens": payload.max_tokens,
        "temperature": payload.temperature,
    }
    response = await client.post(
        f"{choice.base_url}/chat/completions",
        headers=headers,
        json=body,
    )
    response.raise_for_status()
    data = response.json()
    content = data["choices"][0]["message"]["content"]
    if not isinstance(content, str) or not content.strip():
        raise ValueError("Provider returned an empty response.")
    return content


@router.post("/chat", response_model=ChatResponse)
async def chat(payload: ChatRequest) -> ChatResponse:
    settings = get_settings()
    candidates, reason = ModelRouter(settings).route_candidates(
        task_type=payload.task_type,
        privacy_mode=payload.privacy_mode,
        device_tier=payload.device_tier,
    )
    if not candidates:
        raise HTTPException(status_code=503, detail=reason)

    try:
        async with httpx.AsyncClient(timeout=settings.model_request_timeout_seconds) as client:
            for index, choice in enumerate(candidates):
                try:
                    content = await _request_provider(client, choice, payload)
                    return ChatResponse(
                        provider=choice.provider,
                        model_id=choice.model_id,
                        content=content,
                    )
                except (httpx.HTTPError, KeyError, IndexError, TypeError, ValueError):
                    # Try cloud only when the request explicitly permits it.
                    if index == len(candidates) - 1:
                        break
    except httpx.HTTPError as exc:
        raise HTTPException(status_code=502, detail="Configured model provider request failed.") from exc

    raise HTTPException(
        status_code=502,
        detail="All eligible model providers failed. Check provider availability and configuration.",
    )
