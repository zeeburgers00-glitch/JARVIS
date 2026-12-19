import httpx
from fastapi import APIRouter, HTTPException

from app.core.config import get_settings
from app.core.model_router import ModelRouter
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
    settings = get_settings()
    router = ModelRouter(settings)
    configured = router.configured_models()
    return [
        ModelDescriptor(
            provider=model.provider,
            model_id=model.model_id,
            display_name=model.model_id,
            kind=model.kind,
            configured=True,
            available=True,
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


@router.post("/chat", response_model=ChatResponse)
async def chat(payload: ChatRequest) -> ChatResponse:
    settings = get_settings()
    choice, reason = ModelRouter(settings).route(
        task_type=payload.task_type,
        privacy_mode=payload.privacy_mode,
        device_tier=payload.device_tier,
    )
    if choice is None:
        raise HTTPException(status_code=503, detail=reason)

    headers = {"Authorization": f"Bearer {choice.api_key}"} if choice.api_key else {}
    body = {
        "model": choice.model_id,
        "messages": [message.model_dump() for message in payload.messages],
        "max_tokens": payload.max_tokens,
        "temperature": payload.temperature,
    }
    try:
        async with httpx.AsyncClient(timeout=settings.model_request_timeout_seconds) as client:
            response = await client.post(
                f"{choice.base_url}/chat/completions",
                headers=headers,
                json=body,
            )
            response.raise_for_status()
            data = response.json()
            content = data["choices"][0]["message"]["content"]
    except (httpx.HTTPError, KeyError, IndexError, TypeError, ValueError) as exc:
        raise HTTPException(status_code=502, detail="Configured model provider request failed.") from exc

    if not isinstance(content, str) or not content.strip():
        raise HTTPException(status_code=502, detail="Model provider returned an empty response.")
    return ChatResponse(provider=choice.provider, model_id=choice.model_id, content=content)
