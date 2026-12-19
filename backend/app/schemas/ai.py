from typing import Literal

from pydantic import BaseModel, Field, model_validator


TaskType = Literal["chat", "reasoning", "coding", "summarization", "translation"]
PrivacyMode = Literal["local_only", "allow_cloud"]


class ModelDescriptor(BaseModel):
    provider: str
    model_id: str
    display_name: str
    kind: Literal["local", "cloud"]
    configured: bool
    available: bool | None = None
    capabilities: list[str]


class ModelRouteRequest(BaseModel):
    task_type: TaskType = "chat"
    privacy_mode: PrivacyMode = "local_only"
    device_tier: Literal["lite", "standard", "advanced"] = "standard"


class ModelRouteResponse(BaseModel):
    status: Literal["ready", "unavailable"]
    provider: str | None = None
    model_id: str | None = None
    kind: Literal["local", "cloud"] | None = None
    reason: str


class ChatMessage(BaseModel):
    role: Literal["system", "user", "assistant"]
    content: str = Field(min_length=1, max_length=12000)


class ChatRequest(ModelRouteRequest):
    messages: list[ChatMessage] = Field(min_length=1, max_length=40)
    max_tokens: int = Field(default=512, ge=1, le=4096)
    temperature: float = Field(default=0.4, ge=0, le=2)

    @model_validator(mode="after")
    def validate_total_prompt_size(self) -> "ChatRequest":
        total_characters = sum(len(message.content) for message in self.messages)
        if total_characters > 32000:
            raise ValueError("Combined message content must not exceed 32000 characters.")
        return self


class ChatResponse(BaseModel):
    provider: str
    model_id: str
    content: str
