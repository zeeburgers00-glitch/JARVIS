from fastapi import APIRouter, HTTPException

from app.core.agent_planner import AgentPlannerError, create_plan
from app.schemas.agent_plan import AgentPlanCreate, AgentPlanRecord

router = APIRouter(prefix="/agent-plans", tags=["agent planning"])


@router.post("", response_model=AgentPlanRecord)
async def plan_agent_run(payload: AgentPlanCreate) -> AgentPlanRecord:
    try:
        return await create_plan(payload)
    except AgentPlannerError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
