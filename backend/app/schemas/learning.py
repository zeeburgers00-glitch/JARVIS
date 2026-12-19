from datetime import UTC, datetime
from typing import Literal

from pydantic import BaseModel, Field, HttpUrl


class CourseResource(BaseModel):
    id: str
    title: str
    provider: str
    category: str
    url: HttpUrl
    description: str
    level: Literal["beginner", "intermediate", "advanced", "all"] = "all"
    pricing: Literal["free", "freemium", "paid", "unknown"] = "unknown"
    language: str = "English"
    region_note: str = ""
    official: bool = False


class LearningProgressUpdate(BaseModel):
    status: Literal["saved", "in_progress", "completed"] = "saved"
    progress_percent: int = Field(default=0, ge=0, le=100)
    notes: str = Field(default="", max_length=5000)


class LearningProgressRecord(LearningProgressUpdate):
    course_id: str
    updated_at: str = Field(default_factory=lambda: datetime.now(UTC).isoformat())
