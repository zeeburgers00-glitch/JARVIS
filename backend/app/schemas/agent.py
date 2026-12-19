# ruff: noqa: I001
from typing import Literal

from pydantic import BaseModel, Field


AgentTask = Literal["chat", "reasoning", "coding", "summarization", "translation"]
AgentStatus = Literal["draft", "active", "paused"]


class AgentCreate(BaseModel):
    name: str = Field(min_length=2, max_length=80, pattern=r"^[A-Za-z0-9][A-Za-z0-9 _-]*$")
    description: str = Field(default="", max_length=500)
    task_type: AgentTask = "chat"
    system_prompt: str = Field(min_length=1, max_length=4000)
    model_preference: str | None = Field(default=None, max_length=100)


class AgentRecord(AgentCreate):
    id: str
    status: AgentStatus
    created_at: str
