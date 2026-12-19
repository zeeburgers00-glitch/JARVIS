from typing import Literal

from pydantic import BaseModel, Field

MemoryKind = Literal["fact", "preference", "project", "note", "decision"]


class MemoryCreate(BaseModel):
    title: str = Field(min_length=1, max_length=160)
    content: str = Field(min_length=1, max_length=8000)
    kind: MemoryKind = "note"


class MemoryRecord(BaseModel):
    memory_id: str
    title: str
    content: str
    kind: MemoryKind
    created_at: str
    updated_at: str


class MemorySearchResponse(BaseModel):
    items: list[MemoryRecord]
    count: int
