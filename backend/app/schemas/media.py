from typing import Literal

from pydantic import BaseModel, Field


class MediaGenerationRequest(BaseModel):
    media_type: Literal["image", "video"]
    prompt: str = Field(min_length=1, max_length=4000)


class MediaGenerationAccepted(BaseModel):
    provider: Literal["comfyui"]
    media_type: Literal["image", "video"]
    prompt_id: str
    status: Literal["queued"]


class MediaOutput(BaseModel):
    filename: str
    subfolder: str = ""
    media_type: str = "output"


class MediaGenerationStatus(BaseModel):
    provider: Literal["comfyui"]
    prompt_id: str
    status: Literal["running", "completed", "unknown"]
    outputs: list[MediaOutput] = Field(default_factory=list)
