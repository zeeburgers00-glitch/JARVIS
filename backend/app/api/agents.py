from fastapi import APIRouter, HTTPException, status

from app.core.agent_factory import agent_factory
from app.core.agent_templates import get_agent_template, list_agent_templates
from app.schemas.agent import AgentCreate, AgentRecord

router = APIRouter(prefix="/agents", tags=["agents"])


@router.get("/templates")
def get_templates() -> list[dict[str, str]]:
    return [item.__dict__ for item in list_agent_templates()]


@router.post(
    "/from-template/{template_id}",
    response_model=AgentRecord,
    status_code=status.HTTP_201_CREATED,
)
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


@router.delete("/{agent_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_agent(agent_id: str) -> None:
    agent = agent_factory.get(agent_id)
    if agent is None:
        raise HTTPException(status_code=404, detail="Agent not found.")
    if agent.status == "active":
        raise HTTPException(status_code=409, detail="Stop the agent before deleting it.")
    agent_factory.delete(agent_id)
