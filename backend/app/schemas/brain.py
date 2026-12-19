from typing import Literal

from pydantic import BaseModel, Field

BrainOperation = Literal["count_words", "count_characters"]


class BrainRequest(BaseModel):
    operation: BrainOperation
    input_text: str = Field(min_length=1, max_length=12000)
    agent_id: str | None = Field(default=None, min_length=1, max_length=64)


class BrainPlan(BaseModel):
    operation: BrainOperation
    agent_id: str
    agent_name: str
    tool_id: Literal["text.word_count", "text.character_count"]
    execution_mode: Literal["deterministic"] = "deterministic"
    requires_user_approval: bool = True
    execution_note: str = (
        "Planning only: no task has been queued or executed."
    )


class BrainDispatchRequest(BrainRequest):
    approved: bool = False


class BrainDispatchResult(BaseModel):
    plan: BrainPlan
    task: "TaskRecord"
    execution_note: str = (
        "Task queued only. Call the task run endpoint to execute it manually."
    )


from app.schemas.task import TaskRecord

BrainDispatchResult.model_rebuild()
