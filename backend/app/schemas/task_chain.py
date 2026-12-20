from typing import Literal

from pydantic import BaseModel, Field

ChainTool = Literal[
    "text.uppercase",
    "text.lowercase",
    "text.trim",
    "text.slugify",
]


class TaskChainCreate(BaseModel):
    agent_id: str = Field(min_length=1, max_length=64)
    input_text: str = Field(min_length=1, max_length=12000)
    steps: list[ChainTool] = Field(min_length=1, max_length=8)


class TaskChainStep(BaseModel):
    index: int
    tool_id: str
    task_id: str
    status: str
    result: dict[str, int | str] | None = None
    verified: bool = False


class TaskChainRecord(BaseModel):
    status: Literal["succeeded", "failed"]
    input_text: str
    output_text: str | None = None
    steps: list[TaskChainStep]
