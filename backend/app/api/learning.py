from fastapi import APIRouter, HTTPException, Query

from app.core.learning_lab import learning_store
from app.schemas.learning import LearningProgressRecord, LearningProgressUpdate

router = APIRouter(prefix="/learning", tags=["learning-lab"])


@router.get("/courses")
def list_courses(
    category: str | None = Query(default=None, min_length=1, max_length=60),
    q: str | None = Query(default=None, min_length=1, max_length=100),
):
    """List curated course metadata and external learning links."""
    return [course.model_dump(mode="json") for course in learning_store.list_courses(category, q)]


@router.get("/courses/{course_id}/progress", response_model=LearningProgressRecord | None)
def get_course_progress(course_id: str):
    if not any(item.id == course_id for item in learning_store.list_courses()):
        raise HTTPException(status_code=404, detail="Course not found.")
    return learning_store.get_progress(course_id)


@router.put("/courses/{course_id}/progress", response_model=LearningProgressRecord)
def update_course_progress(course_id: str, payload: LearningProgressUpdate):
    if not any(item.id == course_id for item in learning_store.list_courses()):
        raise HTTPException(status_code=404, detail="Course not found.")
    return learning_store.set_progress(course_id, payload)


@router.get("/progress", response_model=list[LearningProgressRecord])
def list_learning_progress():
    return learning_store.list_progress()


@router.get("/categories")
def list_learning_categories():
    courses = learning_store.list_courses()
    counts = {}
    for course in courses:
        counts[course.category] = counts.get(course.category, 0) + 1
    return [{"id": key, "course_count": counts[key]} for key in sorted(counts)]
