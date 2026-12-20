from fastapi import APIRouter, HTTPException, status

from app.core.assessment_store import assessment_store
from app.core.learning_lab import learning_store
from app.schemas.assessment import AssessmentCreate, AssessmentRecord

router = APIRouter(
    prefix="/learning/courses/{course_id}/assessments",
    tags=["learning-assessments"],
)


def _ensure_course(course_id: str) -> None:
    if not any(course.id == course_id for course in learning_store.list_courses()):
        raise HTTPException(status_code=404, detail="Course not found.")


@router.post("", response_model=AssessmentRecord, status_code=status.HTTP_201_CREATED)
def create_assessment(course_id: str, payload: AssessmentCreate) -> AssessmentRecord:
    _ensure_course(course_id)
    try:
        return assessment_store.create(course_id, payload)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc


@router.get("", response_model=list[AssessmentRecord])
def list_assessments(course_id: str) -> list[AssessmentRecord]:
    _ensure_course(course_id)
    return assessment_store.list_for_course(course_id)
