from typing import Literal
from uuid import UUID

from pydantic import BaseModel, Field

from app.schemas.task import RuntimeTool, TaskRecord


class AgentRunStep(BaseModel):
    agent_id: str = Field(min_length=1, max_length=64)
    tool_id: RuntimeTool
    # Omit input_text to consume the previous step's verified text output.
    input_text: str | None = Field(default=None, min_length=1, max_length=12000)


class AgentRunCreate(BaseModel):
    steps: list[AgentRunStep] = Field(min_length=1, max_length=8)


class AgentRunStepResult(BaseModel):
    position: int
    agent_id: str
    task: TaskRecord


class AgentRunRecord(BaseModel):
    run_id: UUID
    status: Literal["succeeded", "failed"]
    steps: list[AgentRunStepResult]
    error: str | None = None
