from typing import Annotated

from fastapi import APIRouter, Header, HTTPException, Query, status

from app.core.knowledge_store import knowledge_store
from app.core.learning_lab import learning_store
from app.schemas.knowledge import (
    KnowledgeDocumentCreate,
    KnowledgeDocumentRecord,
    KnowledgeSearchResponse,
)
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


def _course_exists(course_id: str) -> bool:
    return any(item.id == course_id for item in learning_store.list_courses())


def _memory_key(value: str) -> str:
    if not 32 <= len(value) <= 128:
        raise HTTPException(status_code=422, detail="X-JARVIS-Memory-Key must contain 32 to 128 characters.")
    return value


@router.post("/courses/{course_id}/documents", response_model=KnowledgeDocumentRecord, status_code=status.HTTP_201_CREATED)
def add_course_document(course_id: str, payload: KnowledgeDocumentCreate, memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")]) -> KnowledgeDocumentRecord:
    if not _course_exists(course_id):
        raise HTTPException(status_code=404, detail="Course not found.")
    try:
        return knowledge_store.add(_memory_key(memory_key), payload, course_id=course_id)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc


@router.get("/courses/{course_id}/documents", response_model=list[KnowledgeDocumentRecord])
def list_course_documents(course_id: str, memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")]) -> list[KnowledgeDocumentRecord]:
    if not _course_exists(course_id):
        raise HTTPException(status_code=404, detail="Course not found.")
    try:
        return knowledge_store.list_course_documents(_memory_key(memory_key), course_id)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc


@router.get("/courses/{course_id}/knowledge", response_model=KnowledgeSearchResponse)
def search_course_knowledge(course_id: str, memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")], q: str = Query(min_length=1, max_length=200), limit: int = Query(default=5, ge=1, le=10)) -> KnowledgeSearchResponse:
    if not _course_exists(course_id):
        raise HTTPException(status_code=404, detail="Course not found.")
    try:
        items = knowledge_store.search(_memory_key(memory_key), q, limit=limit, course_id=course_id)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    return KnowledgeSearchResponse(items=items, count=len(items), query=q)


@router.delete("/courses/{course_id}/documents/{document_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_course_document(course_id: str, document_id: str, memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")]) -> None:
    if not _course_exists(course_id):
        raise HTTPException(status_code=404, detail="Course not found.")
    try:
        documents = knowledge_store.list_course_documents(_memory_key(memory_key), course_id)
        if not any(item.document_id == document_id for item in documents):
            raise HTTPException(status_code=404, detail="Course document not found.")
        knowledge_store.delete(memory_key, document_id)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
