from uuid import uuid4

from fastapi import APIRouter, HTTPException, status

from app.core.agent_factory import agent_factory
from app.core.task_runtime import task_runtime
from app.schemas.agent_run import (
    AgentRunCreate,
    AgentRunRecord,
    AgentRunStepResult,
)
from app.schemas.task import TaskCreate

router = APIRouter(prefix="/agent-runs", tags=["multi-agent orchestration"])


@router.post("", response_model=AgentRunRecord, status_code=status.HTTP_201_CREATED)
def create_agent_run(payload: AgentRunCreate) -> AgentRunRecord:
    # Validate the complete plan before executing its first step, avoiding
    # predictable partial runs caused by a missing/paused downstream agent.
    for step in payload.steps:
        agent = agent_factory.get(step.agent_id)
        if agent is None or agent.status != "active":
            raise HTTPException(
                status_code=status.HTTP_409_CONFLICT,
                detail=f"Agent {step.agent_id} must exist and be active.",
            )

    if payload.steps[0].input_text is None:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
            detail="The first step must provide input_text.",
        )

    run_id = uuid4()
    results: list[AgentRunStepResult] = []
    previous_text: str | None = None

    for position, step in enumerate(payload.steps, start=1):
        input_text = step.input_text if step.input_text is not None else previous_text
        if input_text is None:
            return AgentRunRecord(
                run_id=run_id,
                status="failed",
                steps=results,
                error=(
                    f"Execution stopped before step {position}: provide input_text "
                    "because the previous verified result did not contain text."
                ),
            )

        try:
            queued = task_runtime.create(TaskCreate(
                agent_id=step.agent_id,
                tool_id=step.tool_id,
                input_text=input_text,
            ))
            completed = task_runtime.run(queued.task_id)
        except ValueError as exc:
            raise HTTPException(status_code=409, detail=str(exc)) from exc

        if completed is None:
            raise HTTPException(status_code=500, detail="A child task disappeared.")
        results.append(AgentRunStepResult(
            position=position,
            agent_id=step.agent_id,
            task=completed,
        ))

        if completed.status != "succeeded" or not completed.verified:
            return AgentRunRecord(
                run_id=run_id,
                status="failed",
                steps=results,
                error=f"Execution stopped at step {position}; output was not verified.",
            )

        value = completed.result.get("text") if completed.result else None
        previous_text = value if isinstance(value, str) else None

    return AgentRunRecord(run_id=run_id, status="succeeded", steps=results)
