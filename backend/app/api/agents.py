import httpx
from fastapi import APIRouter, HTTPException, Query, status

from app.core.agent_catalog import count_agent_profiles, get_agent_profile, list_agent_profiles
from app.core.agent_factory import agent_factory
from app.core.agent_templates import get_agent_template, list_agent_templates
from app.core.config import get_settings
from app.core.model_router import ModelRouter
from app.schemas.agent import (
    AgentCreate,
    AgentInferenceRequest,
    AgentInferenceResponse,
    AgentRecord,
)

router = APIRouter(prefix="/agents", tags=["agents"])


@router.get("/catalog")
def get_agent_catalog(
    offset: int = Query(default=0, ge=0),
    limit: int = Query(default=50, ge=1, le=100),
) -> dict[str, object]:
    profiles = list_agent_profiles(offset=offset, limit=limit)
    return {
        "items": [item.__dict__ for item in profiles],
        "count": len(profiles),
        "total": count_agent_profiles(),
        "offset": offset,
        "limit": limit,
    }


@router.post("/from-catalog/{profile_id}", response_model=AgentRecord, status_code=status.HTTP_201_CREATED)
def create_agent_from_catalog(profile_id: str) -> AgentRecord:
    profile = get_agent_profile(profile_id)
    if profile is None:
        raise HTTPException(status_code=404, detail="Agent profile not found.")
    return agent_factory.create(
        AgentCreate(
            name=profile.name,
            description=profile.description,
            task_type=profile.task_type,
            system_prompt=profile.system_prompt,
        )
    )


@router.get("/templates")
def get_templates() -> list[dict[str, str]]:
    return [item.__dict__ for item in list_agent_templates()]


@router.post("/from-template/{template_id}", response_model=AgentRecord, status_code=status.HTTP_201_CREATED)
def create_agent_from_template(template_id: str) -> AgentRecord:
    template = get_agent_template(template_id)
    if template is None:
        raise HTTPException(status_code=404, detail="Agent template not found.")
    return agent_factory.create(
        AgentCreate(
            name=template.name,
            description=template.description,
            task_type=template.task_type,
            system_prompt=template.system_prompt,
        )
    )


@router.post("", response_model=AgentRecord, status_code=status.HTTP_201_CREATED)
def create_agent(payload: AgentCreate) -> AgentRecord:
    return agent_factory.create(payload)


@router.get("", response_model=list[AgentRecord])
def list_agents() -> list[AgentRecord]:
    return agent_factory.list()


@router.get("/{agent_id}", response_model=AgentRecord)
def get_agent(agent_id: str) -> AgentRecord:
    agent = agent_factory.get(agent_id)
    if agent is None:
        raise HTTPException(status_code=404, detail="Agent not found.")
    return agent


@router.post("/{agent_id}/start", response_model=AgentRecord)
def start_agent(agent_id: str) -> AgentRecord:
    agent = agent_factory.get(agent_id)
    if agent is None:
        raise HTTPException(status_code=404, detail="Agent not found.")
    if agent.status == "active":
        raise HTTPException(status_code=409, detail="Agent is already active.")
    updated = agent_factory.set_status(agent_id, "active")
    assert updated is not None
    return updated


@router.post("/{agent_id}/stop", response_model=AgentRecord)
def stop_agent(agent_id: str) -> AgentRecord:
    agent = agent_factory.get(agent_id)
    if agent is None:
        raise HTTPException(status_code=404, detail="Agent not found.")
    if agent.status != "active":
        raise HTTPException(status_code=409, detail="Only an active agent can be stopped.")
    updated = agent_factory.set_status(agent_id, "paused")
    assert updated is not None
    return updated


@router.post("/{agent_id}/invoke", response_model=AgentInferenceResponse)
async def invoke_agent(agent_id: str, payload: AgentInferenceRequest) -> AgentInferenceResponse:
    agent = agent_factory.get(agent_id)
    if agent is None:
        raise HTTPException(status_code=404, detail="Agent not found.")
    if agent.status != "active":
        raise HTTPException(status_code=409, detail="Only an active agent can be invoked.")

    settings = get_settings()
    candidates, reason = ModelRouter(settings).route_candidates(
        task_type=agent.task_type,
        privacy_mode=payload.privacy_mode,
        device_tier=payload.device_tier,
    )
    if not candidates:
        raise HTTPException(status_code=503, detail=reason)

    system_prompt = (
        f"{agent.system_prompt}\n\n"
        "Runtime boundary: you are a text-only assistant for this request. "
        "You have no browser, filesystem, shell, account, or device-control tools. "
        "Do not claim to have performed actions outside this response."
    )
    last_error = "No eligible model provider completed the request."
    try:
        async with httpx.AsyncClient(timeout=settings.model_request_timeout_seconds) as client:
            for choice in candidates:
                try:
                    headers = {"Authorization": f"Bearer {choice.api_key}"} if choice.api_key else {}
                    response = await client.post(
                        f"{choice.base_url}/chat/completions",
                        headers=headers,
                        json={
                            "model": choice.model_id,
                            "messages": [
                                {"role": "system", "content": system_prompt},
                                {"role": "user", "content": payload.input_text},
                            ],
                            "max_tokens": payload.max_tokens,
                            "temperature": payload.temperature,
                        },
                    )
                    response.raise_for_status()
                    data = response.json()
                    content = data["choices"][0]["message"]["content"]
                    if not isinstance(content, str) or not content.strip():
                        raise ValueError("Provider returned an empty response.")
                    return AgentInferenceResponse(
                        agent_id=agent.id,
                        provider=choice.provider,
                        model_id=choice.model_id,
                        content=content,
                    )
                except (httpx.HTTPError, KeyError, IndexError, TypeError, ValueError) as exc:
                    last_error = str(exc)[:200]
    except httpx.HTTPError as exc:
        last_error = str(exc)[:200]

    raise HTTPException(
        status_code=502,
        detail="Agent inference failed for all eligible providers. "
        "Check provider configuration and availability.",
    ) from None


@router.delete("/{agent_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_agent(agent_id: str) -> None:
    agent = agent_factory.get(agent_id)
    if agent is None:
        raise HTTPException(status_code=404, detail="Agent not found.")
    if agent.status == "active":
        raise HTTPException(status_code=409, detail="Stop the agent before deleting it.")
    agent_factory.delete(agent_id)
