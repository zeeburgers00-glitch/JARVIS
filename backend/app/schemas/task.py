from typing import Literal

from pydantic import BaseModel, Field

TaskStatus = Literal["queued", "running", "verifying", "succeeded", "failed", "cancelled"]


class TaskCreate(BaseModel):
    agent_id: str = Field(min_length=1, max_length=64)
    tool_id: Literal["text.word_count", "text.character_count"]
    input_text: str = Field(min_length=1, max_length=12000)


class TaskRecord(BaseModel):
    task_id: str
    agent_id: str
    tool_id: str
    status: TaskStatus
    created_at: str
    updated_at: str
    result: dict[str, int] | None = None
    error: str | None = None
    verified: bool = False
