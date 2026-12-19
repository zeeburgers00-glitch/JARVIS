from fastapi import APIRouter, HTTPException, status

from app.core.agent_factory import agent_factory
from app.core.brain_router import build_brain_plan
from app.core.task_runtime import task_runtime
from app.schemas.brain import (
    BrainDispatchRequest,
    BrainDispatchResult,
    BrainPlan,
    BrainRequest,
)
from app.schemas.task import TaskCreate

router = APIRouter(prefix="/brain", tags=["core brain"])


@router.post("/plan", response_model=BrainPlan)
def plan_request(payload: BrainRequest) -> BrainPlan:
    try:
        return build_brain_plan(payload, agent_factory)
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc


@router.post(
    "/dispatch",
    response_model=BrainDispatchResult,
    status_code=status.HTTP_201_CREATED,
)
def dispatch_request(payload: BrainDispatchRequest) -> BrainDispatchResult:
    if not payload.approved:
        raise HTTPException(
            status_code=409,
            detail="Explicit approval is required before a task can be queued.",
        )
    try:
        plan = build_brain_plan(payload, agent_factory)
        task = task_runtime.create(
            TaskCreate(
                agent_id=plan.agent_id,
                tool_id=plan.tool_id,
                input_text=payload.input_text,
            )
        )
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc
    return BrainDispatchResult(plan=plan, task=task)
