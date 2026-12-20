from typing import Literal

from pydantic import BaseModel, Field

from app.schemas.task import RuntimeTool


class AgentPlanCreate(BaseModel):
    task: str = Field(min_length=1, max_length=12000)
    privacy_mode: Literal["local_only", "allow_cloud"] = "local_only"
    device_tier: Literal["lite", "standard", "advanced"] = "standard"


class AgentPlanStep(BaseModel):
    agent_id: str = Field(min_length=1, max_length=64)
    tool_id: RuntimeTool
    input_text: str | None = Field(default=None, min_length=1, max_length=12000)


class AgentPlanRecord(BaseModel):
    status: Literal["planned"]
    provider: str
    model_id: str
    explanation: str = Field(max_length=2000)
    steps: list[AgentPlanStep] = Field(min_length=1, max_length=8)
