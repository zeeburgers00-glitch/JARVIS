import httpx
from fastapi import APIRouter, HTTPException

from app.core.config import get_settings
from app.core.model_router import ModelChoice, ModelRouter
from app.schemas.ai import (
    ChatMessage,
    ChatRequest,
    ChatResponse,
    ModelDescriptor,
    ModelRouteRequest,
    ModelRouteResponse,
)

router = APIRouter(prefix="/ai", tags=["ai"])


def _provider_messages(choice: ModelChoice, payload: ChatRequest) -> list[dict[str, str]]:
    """Prepare messages in the format expected by the selected provider."""
    messages = [message.model_dump() for message in payload.messages]
    if choice.provider != "groq" or not choice.model_id.startswith("openai/gpt-oss"):
        return messages

    # Groq recommends placing GPT-OSS instructions in the user message rather
    # than using a system role for these reasoning models.
    instructions = "\\n\\n".join(
        message["content"].strip()
        for message in messages
        if message["role"] == "system" and message["content"].strip()
    )
    conversation = [message for message in messages if message["role"] != "system"]
    if not instructions:
        return conversation

    first_user_index = next(
        (index for index, message in enumerate(conversation) if message["role"] == "user"),
        None,
    )
    if first_user_index is None:
        conversation.insert(0, {"role": "user", "content": instructions})
    else:
        original_content = conversation[first_user_index]["content"]
        conversation[first_user_index]["content"] = (
            "Instructions for this conversation:\\n"
            f"{instructions}\\n\\n"
            "User request:\\n"
            f"{original_content}"
        )
    return conversation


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
    is_groq_gpt_oss = (
        choice.provider == "groq" and choice.model_id.startswith("openai/gpt-oss")
    )
    body = {
        "model": choice.model_id,
        "messages": _provider_messages(choice, payload),
        "temperature": payload.temperature,
    }
    if is_groq_gpt_oss:
        # Reserve enough completion budget for both reasoning and the final reply.
        body["max_completion_tokens"] = max(payload.max_tokens, 1200)
        body["reasoning_effort"] = "medium"
        body["include_reasoning"] = False
    else:
        body["max_tokens"] = payload.max_tokens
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

    failures: list[str] = []
    try:
        async with httpx.AsyncClient(timeout=settings.model_request_timeout_seconds) as client:
            for choice in candidates:
                try:
                    content = await _request_provider(client, choice, payload)
                    return ChatResponse(
                        provider=choice.provider,
                        model_id=choice.model_id,
                        content=content,
                    )
                except httpx.HTTPStatusError as exc:
                    # Include a bounded, provider-supplied reason so the Android
                    # client can show actionable 401/403/404/429 diagnostics.
                    response_text = exc.response.text.strip().replace("\\n", " ")[:160]
                    failures.append(
                        f"{choice.provider} HTTP {exc.response.status_code}"
                        + (f": {response_text}" if response_text else "")
                    )
                except httpx.TimeoutException:
                    failures.append(f"{choice.provider} request timed out")
                except (httpx.HTTPError, KeyError, IndexError, TypeError, ValueError) as exc:
                    failures.append(f"{choice.provider}: {type(exc).__name__}")
    except httpx.HTTPError as exc:
        raise HTTPException(status_code=502, detail="Could not connect to the configured model provider.") from exc

    failure_detail = "; ".join(failures)[:320] or "No eligible provider returned a response."
    raise HTTPException(
        status_code=502,
        detail=f"Model provider request failed: {failure_detail}",
    )
