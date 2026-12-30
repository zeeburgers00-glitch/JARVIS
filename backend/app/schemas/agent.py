from typing import Literal

from pydantic import BaseModel, Field

AgentTask = Literal["chat", "reasoning", "coding", "summarization", "translation"]
AgentStatus = Literal["draft", "active", "paused"]
AgentPrivacyMode = Literal["local_only", "allow_cloud"]
AgentDeviceTier = Literal["lite", "standard", "advanced"]


class AgentCreate(BaseModel):
    name: str = Field(min_length=2, max_length=80, pattern=r"^[A-Za-z0-9][A-Za-z0-9 _-]*$")
    description: str = Field(default="", max_length=500)
    task_type: AgentTask = "chat"
    system_prompt: str = Field(min_length=1, max_length=4000)
    model_preference: str | None = Field(default=None, max_length=100)


class AgentBulkCreate(BaseModel):
    """Bounded batch request; callers can submit multiple batches for larger colonies."""

    agents: list[AgentCreate] = Field(min_length=1, max_length=500)


class AgentRecord(AgentCreate):
    id: str
    status: AgentStatus
    created_at: str


class AgentBulkCreateResponse(BaseModel):
    created: int
    agents: list[AgentRecord]


class AgentInferenceRequest(BaseModel):
    input_text: str = Field(min_length=1, max_length=12000)
    privacy_mode: AgentPrivacyMode = "local_only"
    device_tier: AgentDeviceTier = "standard"
    max_tokens: int = Field(default=512, ge=1, le=4096)
    temperature: float = Field(default=0.4, ge=0, le=2)


class AgentInferenceResponse(BaseModel):
    agent_id: str
    provider: str
    model_id: str
    content: str


class AgentExecutionRequest(AgentInferenceRequest):
    max_tool_calls: int = Field(default=2, ge=0, le=4)


class AgentToolExecution(BaseModel):
    tool_id: str
    task_id: str
    result: dict[str, int | str]
    verified: bool


class AgentExecutionResponse(BaseModel):
    agent_id: str
    provider: str
    model_id: str
    content: str
    tool_executions: list[AgentToolExecution] = Field(default_factory=list)
