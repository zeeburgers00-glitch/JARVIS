import json

from fastapi import APIRouter, HTTPException

from app.core.agent_factory import agent_factory
from app.core.task_runtime import task_runtime
from app.schemas.task import TaskCreate
from app.schemas.task_chain import TaskChainCreate, TaskChainRecord, TaskChainStep

router = APIRouter(prefix="/task-chains", tags=["agent task chains"])


@router.post("", response_model=TaskChainRecord)
def execute_task_chain(payload: TaskChainCreate) -> TaskChainRecord:
    agent = agent_factory.get(payload.agent_id)
    if agent is None or agent.status != "active":
        raise HTTPException(status_code=409, detail="Task chains require an active agent.")

    current_text = payload.input_text
    completed: list[TaskChainStep] = []
    for index, tool_id in enumerate(payload.steps, start=1):
        try:
            task = task_runtime.create(TaskCreate(
                agent_id=payload.agent_id,
                tool_id=tool_id,
                input_text=current_text,
            ))
            result = task_runtime.run(task.task_id)
        except ValueError as exc:
            raise HTTPException(status_code=409, detail=str(exc)) from exc

        if result is None or result.status != "succeeded" or not result.verified:
            if result is not None:
                completed.append(TaskChainStep(
                    index=index, tool_id=tool_id, task_id=result.task_id,
                    status=result.status, result=result.result, verified=result.verified,
                ))
            return TaskChainRecord(
                status="failed", input_text=payload.input_text, steps=completed,
            )

        completed.append(TaskChainStep(
            index=index, tool_id=tool_id, task_id=result.task_id,
            status=result.status, result=result.result, verified=result.verified,
        ))
        # Only text-transform tools are admitted by ChainTool; their output is text.
        current_text = str(result.result["text"])

    return TaskChainRecord(
        status="succeeded", input_text=payload.input_text,
        output_text=current_text, steps=completed,
    )
