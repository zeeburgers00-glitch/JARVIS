from fastapi import APIRouter, HTTPException, status

from app.core.agent_factory import agent_factory
from app.schemas.agent import AgentCreate, AgentRecord

router = APIRouter(prefix="/agents", tags=["agents"])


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
