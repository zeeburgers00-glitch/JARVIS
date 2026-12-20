import httpx
from fastapi import APIRouter, HTTPException

from app.core.assistant_preferences import preferences_store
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
    chat_messages: list[dict[str, str]],
) -> str:
    headers = {"Authorization": f"Bearer {choice.api_key}"} if choice.api_key else {}
    body = {
        "model": choice.model_id,
        "messages": chat_messages,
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

    preferences = preferences_store.get()
    emotion_instructions = {
        "natural": "Speak naturally, with emotionally appropriate but honest expression.",
        "friendly": "Use a friendly, warm, conversational tone.",
        "empathetic": "Respond with empathy and acknowledge the user's feelings without pretending to have human feelings.",
        "calm": "Use a calm, reassuring, measured tone.",
        "confident": "Use a clear, confident tone without overstating certainty.",
        "playful": "Use light, respectful playfulness when appropriate.",
        "professional": "Use a polished, professional and respectful tone.",
    }
    gender_instruction = {
        "male": "If voice output is used, select a male voice.",
        "female": "If voice output is used, select a female voice.",
        "neutral": "If voice output is used, select a neutral voice.",
    }[preferences.voice_gender]
    persona = (
        "JARVIS assistant style preferences: "
        + emotion_instructions[preferences.emotion_style]
        + " " + gender_instruction
        + f" Response warmth preference: {preferences.response_warmth}/100."
        + (" Use natural emotional expression when suitable." if preferences.use_natural_emotion else " Keep emotional expression restrained and direct.")
        + " Be truthful; do not claim to be human or to feel emotions."
    )
    chat_messages = [message.model_dump() for message in payload.messages]
    chat_messages.insert(0, {"role": "system", "content": persona})

    try:
        async with httpx.AsyncClient(timeout=settings.model_request_timeout_seconds) as client:
            for index, choice in enumerate(candidates):
                try:
                    content = await _request_provider(client, choice, payload, chat_messages)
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
