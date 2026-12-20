from pydantic import BaseModel, Field

from app.schemas.task import RuntimeTool


class LoopStepRequest(BaseModel):
    tool_id: RuntimeTool
    input_text: str | None = Field(default=None, max_length=12000)


class LoopRunRequest(BaseModel):
    agent_id: str = Field(min_length=1, max_length=64)
    steps: list[LoopStepRequest] = Field(min_length=1, max_length=20)
    max_attempts: int = Field(default=1, ge=1, le=3)
    approved: bool = False


class StepTraceResponse(BaseModel):
    index: int
    tool_id: str
    status: str
    verified: bool
    attempts: int
    task_ids: list[str]
    elapsed_ms: float
    error: str | None = None


class LoopRunResponse(BaseModel):
    status: str
    agent_id: str
    traces: list[StepTraceResponse]
    final_output: str | None = None
    error: str | None = None
