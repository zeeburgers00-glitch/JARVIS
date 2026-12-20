import json

import httpx
from pydantic import ValidationError

from app.core.agent_factory import agent_factory
from app.core.config import get_settings
from app.core.model_router import ModelRouter
from app.schemas.agent_plan import AgentPlanCreate, AgentPlanRecord


class AgentPlannerError(ValueError):
    """A planning request could not be safely completed or validated."""


def _provider_request_body(payload: AgentPlanCreate, active_agents: list[dict[str, str]]) -> dict[str, object]:
    system_prompt = (
        "You are JARVIS task planner. Produce only a JSON object with keys "
        '"explanation" and "steps". Create 1 to 8 sequential steps. Each step '
        'must contain agent_id, tool_id, and optionally input_text. Select '
        "agent_id only from the supplied active agents. tool_id must be one of "
        "text.word_count, text.character_count, text.uppercase, text.lowercase, "
        "text.trim, text.slugify, text.line_count. The first step MUST include "
        "input_text. Later steps may omit input_text to consume the previous "
        "verified text output. Never propose shell, code execution, network, "
        "filesystem, browser, desktop, credential, or security attack actions. "
        "If the requested task cannot be completed by these tools, explain that "
        "limitation and still return a minimal safe plan only if meaningful."
    )
    return {
        "model": "__MODEL_ID__",
        "messages": [
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": json.dumps({
                "task": payload.task,
                "active_agents": active_agents,
            })},
        ],
        "max_tokens": 1200,
        "temperature": 0.1,
        "response_format": {"type": "json_object"},
    }


async def create_plan(payload: AgentPlanCreate) -> AgentPlanRecord:
    settings = get_settings()
    candidates, reason = ModelRouter(settings).route_candidates(
        task_type="reasoning",
        privacy_mode=payload.privacy_mode,
        device_tier=payload.device_tier,
    )
    if not candidates:
        raise AgentPlannerError(reason)

    active_agents = [
        {"id": agent.id, "name": agent.name, "task_type": agent.task_type,
         "description": agent.description}
        for agent in agent_factory.list()
        if agent.status == "active"
    ]
    if not active_agents:
        raise AgentPlannerError("No active specialist agents are available.")

    last_error = "No eligible model provider completed planning."
    async with httpx.AsyncClient(timeout=settings.model_request_timeout_seconds) as client:
        for choice in candidates:
            try:
                body = _provider_request_body(payload, active_agents)
                body["model"] = choice.model_id
                headers = {"Authorization": f"Bearer {choice.api_key}"} if choice.api_key else {}
                response = await client.post(
                    f"{choice.base_url}/chat/completions",
                    headers=headers,
                    json=body,
                )
                response.raise_for_status()
                data = response.json()
                content = data["choices"][0]["message"]["content"]
                if not isinstance(content, str) or not content.strip():
                    raise ValueError("Model returned empty planning output.")
                raw = json.loads(content)
                raw["status"] = "planned"
                raw["provider"] = choice.provider
                raw["model_id"] = choice.model_id
                plan = AgentPlanRecord.model_validate(raw)
                allowed_ids = {agent["id"] for agent in active_agents}
                if any(step.agent_id not in allowed_ids for step in plan.steps):
                    raise ValueError("Planner selected an agent outside the active-agent allowlist.")
                if plan.steps[0].input_text is None:
                    raise ValueError("The first planned step must include input_text.")
                return plan
            except (httpx.HTTPError, KeyError, IndexError, TypeError, ValueError, ValidationError) as exc:
                last_error = str(exc)[:300]
    raise AgentPlannerError(f"Planning failed safely: {last_error}")
