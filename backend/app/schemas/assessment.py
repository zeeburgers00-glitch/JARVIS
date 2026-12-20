from datetime import UTC, datetime

from pydantic import BaseModel, Field


class AssessmentCreate(BaseModel):
    title: str = Field(min_length=2, max_length=120)
    questions_total: int = Field(ge=1, le=500)
    correct_answers: int = Field(ge=0, le=500)
    notes: str = Field(default="", max_length=5000)


class AssessmentRecord(AssessmentCreate):
    id: str
    course_id: str
    score_percent: int
    passed: bool
    created_at: str = Field(default_factory=lambda: datetime.now(UTC).isoformat())
