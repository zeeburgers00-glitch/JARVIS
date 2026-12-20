from fastapi import APIRouter, HTTPException

from app.core.agent_loop import LoopStep, agent_loop
from app.schemas.agent_loop import LoopRunRequest, LoopRunResponse, StepTraceResponse

router = APIRouter(prefix="/agent-loop", tags=["agent loop"])


@router.post("/run", response_model=LoopRunResponse)
def run_loop(payload: LoopRunRequest) -> LoopRunResponse:
    """Execute approved bounded steps. Planning/queueing alone never runs."""
    if not payload.approved:
        raise HTTPException(
            status_code=409,
            detail="Explicit approval is required before the loop can run.",
        )
    steps = [
        LoopStep(tool_id=step.tool_id, input_text=step.input_text)
        for step in payload.steps
    ]
    try:
        result = agent_loop.run(
            payload.agent_id, steps, max_attempts=payload.max_attempts
        )
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc
    return LoopRunResponse(
        status=result.status,
        agent_id=result.agent_id,
        traces=[
            StepTraceResponse(**vars(trace)) for trace in result.traces
        ],
        final_output=result.final_output,
        error=result.error,
    )
