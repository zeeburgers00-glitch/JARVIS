import hashlib
import os
import re
import sqlite3
from datetime import UTC, datetime
from pathlib import Path
from threading import RLock
from uuid import uuid4

from app.core.config import get_settings
from app.schemas.knowledge import (
    KnowledgeDocumentCreate,
    KnowledgeDocumentRecord,
    KnowledgeSearchResult,
)


def _scope_digest(memory_key: str) -> str:
    if not 32 <= len(memory_key) <= 128:
        raise ValueError("Memory key must contain 32 to 128 characters.")
    return hashlib.sha256(memory_key.encode("utf-8")).hexdigest()


def _split_chunks(content: str, size: int = 1200, overlap: int = 160) -> list[str]:
    normalized = re.sub(r"\s+", " ", content).strip()
    if not normalized:
        return []
    chunks: list[str] = []
    start = 0
    while start < len(normalized):
        end = min(len(normalized), start + size)
        if end < len(normalized):
            boundary = normalized.rfind(" ", start + size // 2, end)
            if boundary > start:
                end = boundary
        chunk = normalized[start:end].strip()
        if chunk:
            chunks.append(chunk)
        if end >= len(normalized):
            break
        start = max(start + 1, end - overlap)
    return chunks


class KnowledgeStore:
    """Local lexical knowledge store with per-capability-key data isolation."""

    def __init__(self, storage_path: str | Path | None = None) -> None:
        configured = storage_path or (
            Path(get_settings().registry_db_path).parent / "knowledge.sqlite3"
        )
        self._path = Path(configured)
        if not self._path.is_absolute():
            self._path = Path.cwd() / self._path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._lock = RLock()
        self._initialize()

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._path, timeout=5.0)
        connection.execute("PRAGMA busy_timeout=5000")
        connection.execute("PRAGMA foreign_keys=ON")
        return connection

    def _initialize(self) -> None:
        with self._lock, self._connect() as connection:
            connection.execute("PRAGMA journal_mode=WAL")
            connection.execute(
                """CREATE TABLE IF NOT EXISTS knowledge_documents (
                    document_id TEXT PRIMARY KEY,
                    scope_digest TEXT NOT NULL,
                    title TEXT NOT NULL,
                    source TEXT NOT NULL,
                    created_at TEXT NOT NULL
                )"""
            )
            connection.execute(
                """CREATE TABLE IF NOT EXISTS knowledge_chunks (
                    chunk_id TEXT PRIMARY KEY,
                    document_id TEXT NOT NULL REFERENCES knowledge_documents(document_id)
                        ON DELETE CASCADE,
                    scope_digest TEXT NOT NULL,
                    chunk_index INTEGER NOT NULL,
                    content TEXT NOT NULL
                )"""
            )
            columns = {row[1] for row in connection.execute("PRAGMA table_info(knowledge_documents)")}
            if "course_id" not in columns:
                connection.execute("ALTER TABLE knowledge_documents ADD COLUMN course_id TEXT")
            connection.execute(
                "CREATE INDEX IF NOT EXISTS idx_knowledge_course "
                "ON knowledge_documents(scope_digest, course_id, created_at)"
            )
            connection.execute(
                "CREATE INDEX IF NOT EXISTS idx_knowledge_scope "
                "ON knowledge_chunks(scope_digest, document_id, chunk_index)"
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)
            for suffix in ("-wal", "-shm"):
                sidecar = Path(f"{self._path}{suffix}")
                if sidecar.exists():
                    sidecar.chmod(0o600)

    def add(
        self, memory_key: str, payload: KnowledgeDocumentCreate, course_id: str | None = None
    ) -> KnowledgeDocumentRecord:
        scope = _scope_digest(memory_key)
        chunks = _split_chunks(payload.content)
        if not chunks:
            raise ValueError("Document contains no searchable text.")
        document_id = str(uuid4())
        created_at = datetime.now(UTC).isoformat()
        with self._lock, self._connect() as connection:
            count = connection.execute(
                "SELECT COUNT(*) FROM knowledge_documents WHERE scope_digest=?",
                (scope,),
            ).fetchone()[0]
            if count >= 100:
                raise ValueError("Knowledge document limit reached (100 per user).")
            total_chunks = connection.execute(
                "SELECT COUNT(*) FROM knowledge_chunks WHERE scope_digest=?", (scope,)
            ).fetchone()[0]
            if total_chunks + len(chunks) > 5000:
                raise ValueError("Knowledge chunk limit reached (5000 per user).")
            connection.execute(
                "INSERT INTO knowledge_documents (document_id,scope_digest,title,source,created_at,course_id) VALUES(?,?,?,?,?,?)",
                (document_id, scope, payload.title, payload.source, created_at, course_id),
            )
            connection.executemany(
                "INSERT INTO knowledge_chunks VALUES(?,?,?,?,?)",
                [
                    (str(uuid4()), document_id, scope, index, chunk)
                    for index, chunk in enumerate(chunks)
                ],
            )
            connection.commit()
        return KnowledgeDocumentRecord(
            document_id=document_id,
            title=payload.title,
            source=payload.source,
            chunk_count=len(chunks),
            created_at=created_at,
            course_id=course_id,
        )

    def list_course_documents(self, memory_key: str, course_id: str) -> list[KnowledgeDocumentRecord]:
        scope = _scope_digest(memory_key)
        with self._connect() as connection:
            rows = connection.execute(
                "SELECT d.document_id,d.title,d.source,d.created_at,COUNT(c.chunk_id) "
                "FROM knowledge_documents d LEFT JOIN knowledge_chunks c ON c.document_id=d.document_id "
                "WHERE d.scope_digest=? AND d.course_id=? GROUP BY d.document_id ORDER BY d.created_at DESC",
                (scope, course_id),
            ).fetchall()
        return [KnowledgeDocumentRecord(document_id=r[0], title=r[1], source=r[2], created_at=r[3], chunk_count=r[4], course_id=course_id) for r in rows]

    def search(
        self, memory_key: str, query: str, limit: int = 5, course_id: str | None = None
    ) -> list[KnowledgeSearchResult]:
        scope = _scope_digest(memory_key)
        terms = list(dict.fromkeys(re.findall(r"[\w'-]{2,}", query.casefold())))[:20]
        if not terms:
            return []
        bounded_limit = max(1, min(limit, 10))
        with self._connect() as connection:
            rows = connection.execute(
                """SELECT c.document_id, d.title, d.source, c.chunk_index, c.content
                FROM knowledge_chunks AS c
                JOIN knowledge_documents AS d ON d.document_id=c.document_id
                WHERE c.scope_digest=? AND d.scope_digest=? AND (? IS NULL OR d.course_id=?)
                ORDER BY d.created_at DESC, c.chunk_index ASC
                LIMIT 5000""",
                (scope, scope, course_id, course_id),
            ).fetchall()
        scored: list[KnowledgeSearchResult] = []
        for document_id, title, source, chunk_index, content in rows:
            folded = content.casefold()
            score = sum(folded.count(term) for term in terms)
            if score:
                scored.append(
                    KnowledgeSearchResult(
                        citation_id=f"kb:{document_id}:{chunk_index}",
                        document_id=document_id,
                        title=title,
                        source=source,
                        chunk_index=chunk_index,
                        excerpt=content[:1200],
                        score=score,
                    )
                )
        scored.sort(key=lambda item: (-item.score, item.title, item.chunk_index))
        return scored[:bounded_limit]

    def delete(self, memory_key: str, document_id: str) -> bool:
        scope = _scope_digest(memory_key)
        with self._lock, self._connect() as connection:
            cursor = connection.execute(
                "DELETE FROM knowledge_documents WHERE scope_digest=? AND document_id=?",
                (scope, document_id),
            )
            connection.commit()
            return cursor.rowcount == 1


knowledge_store = KnowledgeStore()
