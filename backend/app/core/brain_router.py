from app.core.agent_factory import AgentFactory, agent_factory
from app.schemas.brain import BrainPlan, BrainRequest

_OPERATION_TO_TOOL = {
    "count_words": "text.word_count",
    "count_characters": "text.character_count",
}

_TASK_TYPE_PRIORITY = {
    "reasoning": 0,
    "chat": 1,
    "summarization": 2,
}


def build_brain_plan(
    request: BrainRequest,
    agents: AgentFactory = agent_factory,
) -> BrainPlan:
    """Route a typed request to an active profile without executing anything."""
    if request.agent_id:
        selected = agents.get(request.agent_id)
        if selected is None:
            raise ValueError("Requested agent does not exist.")
        if selected.status != "active":
            raise ValueError("Requested agent must be active.")
    else:
        candidates = [
            agent for agent in agents.list()
            if agent.status == "active"
            and agent.task_type in _TASK_TYPE_PRIORITY
        ]
        candidates.sort(
            key=lambda agent: (
                _TASK_TYPE_PRIORITY[agent.task_type],
                agent.created_at,
                agent.id,
            )
        )
        selected = candidates[0] if candidates else None
        if selected is None:
            raise ValueError("No compatible active agent is available.")

    tool_id = _OPERATION_TO_TOOL[request.operation]
    return BrainPlan(
        operation=request.operation,
        agent_id=selected.id,
        agent_name=selected.name,
        tool_id=tool_id,
    )
