from pydantic import BaseModel, Field


class KnowledgeDocumentCreate(BaseModel):
    title: str = Field(min_length=1, max_length=160)
    source: str = Field(min_length=1, max_length=500)
    content: str = Field(min_length=1, max_length=50000)


class KnowledgeDocumentRecord(BaseModel):
    document_id: str
    title: str
    source: str
    chunk_count: int
    created_at: str
    course_id: str | None = None


class KnowledgeSearchResult(BaseModel):
    citation_id: str
    document_id: str
    title: str
    source: str
    chunk_index: int
    excerpt: str
    score: int


class KnowledgeSearchResponse(BaseModel):
    items: list[KnowledgeSearchResult]
    count: int
    query: str
