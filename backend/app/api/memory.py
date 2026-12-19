from typing import Annotated

from fastapi import APIRouter, Header, HTTPException, Query, status

from app.core.memory_store import memory_store
from app.schemas.memory import MemoryCreate, MemoryRecord, MemorySearchResponse

router = APIRouter(prefix="/memory", tags=["memory"])


def _key(value: str) -> str:
    if not 32 <= len(value) <= 128:
        raise HTTPException(
            status_code=422,
            detail="X-JARVIS-Memory-Key must contain 32 to 128 characters.",
        )
    return value


@router.post("", response_model=MemoryRecord, status_code=status.HTTP_201_CREATED)
def create_memory(
    payload: MemoryCreate,
    memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")],
) -> MemoryRecord:
    try:
        return memory_store.create(_key(memory_key), payload)
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc


@router.get("", response_model=MemorySearchResponse)
def search_memory(
    memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")],
    query: str | None = Query(default=None, max_length=160),
    limit: int = Query(default=50, ge=1, le=100),
) -> MemorySearchResponse:
    try:
        items = memory_store.list(_key(memory_key), query=query, limit=limit)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    return MemorySearchResponse(items=items, count=len(items))


@router.delete("/{memory_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_memory(
    memory_id: str,
    memory_key: Annotated[str, Header(alias="X-JARVIS-Memory-Key")],
) -> None:
    try:
        deleted = memory_store.delete(_key(memory_key), memory_id)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    if not deleted:
        raise HTTPException(status_code=404, detail="Memory not found.")
