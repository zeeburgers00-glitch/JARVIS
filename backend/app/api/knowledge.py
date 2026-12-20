from typing import Annotated

from fastapi import APIRouter, Header, HTTPException, Query, status

from app.core.knowledge_store import knowledge_store
from app.schemas.knowledge import (
    KnowledgeDocumentCreate,
    KnowledgeDocumentRecord,
    KnowledgeSearchResponse,
)

router = APIRouter(prefix="/knowledge", tags=["knowledge"])


def _validate_key(value: str) -> str:
    if not 32 <= len(value) <= 128:
        raise HTTPException(
            status_code=422,
            detail="X-JARVIS-Memory-Key must contain 32 to 128 characters.",
        )
    return value


@router.post(
    "/documents",
    response_model=KnowledgeDocumentRecord,
    status_code=status.HTTP_201_CREATED,
)
def add_document(
    payload: KnowledgeDocumentCreate,
    memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")],
) -> KnowledgeDocumentRecord:
    try:
        return knowledge_store.add(_validate_key(memory_key), payload)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc


@router.get("/search", response_model=KnowledgeSearchResponse)
def search_knowledge(
    memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")],
    query: str = Query(min_length=1, max_length=200),
    limit: int = Query(default=5, ge=1, le=10),
) -> KnowledgeSearchResponse:
    try:
        items = knowledge_store.search(_validate_key(memory_key), query, limit)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    return KnowledgeSearchResponse(items=items, count=len(items), query=query)


@router.delete(
    "/documents/{document_id}",
    status_code=status.HTTP_204_NO_CONTENT,
)
def delete_document(
    document_id: str,
    memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")],
) -> None:
    try:
        deleted = knowledge_store.delete(_validate_key(memory_key), document_id)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    if not deleted:
        raise HTTPException(status_code=404, detail="Knowledge document not found.")
