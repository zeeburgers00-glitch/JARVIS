import hashlib
import os
import sqlite3
from datetime import UTC, datetime
from pathlib import Path
from threading import RLock
from uuid import uuid4

from app.core.config import get_settings
from app.schemas.memory import MemoryCreate, MemoryRecord


def _scope_digest(memory_key: str) -> str:
    # Store only a one-way digest of the per-user capability key.
    return hashlib.sha256(memory_key.encode("utf-8")).hexdigest()


class MemoryStore:
    """Local SQLite memory partitioned by a per-user secret capability key."""

    def __init__(self, storage_path: str | Path | None = None) -> None:
        configured = storage_path or (
            Path(get_settings().registry_db_path).parent / "memory.sqlite3"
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
            connection.execute("""
                CREATE TABLE IF NOT EXISTS memories (
                    memory_id TEXT PRIMARY KEY,
                    scope_digest TEXT NOT NULL,
                    title TEXT NOT NULL,
                    content TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL
                )
            """)
            connection.execute(
                "CREATE INDEX IF NOT EXISTS idx_memories_scope_updated "
                "ON memories(scope_digest, updated_at DESC)"
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)
            for suffix in ("-wal", "-shm"):
                sidecar = Path(f"{self._path}{suffix}")
                if sidecar.exists():
                    sidecar.chmod(0o600)

    @staticmethod
    def _validate_key(memory_key: str) -> str:
        if len(memory_key) < 32 or len(memory_key) > 128:
            raise ValueError("Memory key must contain 32 to 128 characters.")
        return _scope_digest(memory_key)

    def create(self, memory_key: str, payload: MemoryCreate) -> MemoryRecord:
        scope = self._validate_key(memory_key)
        now = datetime.now(UTC).isoformat()
        record = MemoryRecord(
            memory_id=str(uuid4()),
            title=payload.title,
            content=payload.content,
            kind=payload.kind,
            created_at=now,
            updated_at=now,
        )
        with self._lock, self._connect() as connection:
            count = connection.execute(
                "SELECT COUNT(*) FROM memories WHERE scope_digest=?", (scope,)
            ).fetchone()[0]
            if count >= 1000:
                raise ValueError("Memory limit reached for this user scope (1000).")
            connection.execute(
                "INSERT INTO memories VALUES(?,?,?,?,?,?,?)",
                (
                    record.memory_id, scope, record.title, record.content,
                    record.kind, record.created_at, record.updated_at,
                ),
            )
            connection.commit()
        return record

    def list(
        self, memory_key: str, query: str | None = None, limit: int = 50
    ) -> list[MemoryRecord]:
        scope = self._validate_key(memory_key)
        bounded = max(1, min(limit, 100))
        sql = (
            "SELECT memory_id,title,content,kind,created_at,updated_at "
            "FROM memories WHERE scope_digest=?"
        )
        params: list[object] = [scope]
        if query and query.strip():
            term = query.strip()[:160].replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
            sql += " AND (title LIKE ? ESCAPE '\\\\' OR content LIKE ? ESCAPE '\\\\')"
            params.extend([f"%{term}%", f"%{term}%"])
        sql += " ORDER BY updated_at DESC, memory_id LIMIT ?"
        params.append(bounded)
        with self._connect() as connection:
            rows = connection.execute(sql, params).fetchall()
        return [MemoryRecord(
            memory_id=row[0], title=row[1], content=row[2], kind=row[3],
            created_at=row[4], updated_at=row[5],
        ) for row in rows]

    def delete(self, memory_key: str, memory_id: str) -> bool:
        scope = self._validate_key(memory_key)
        with self._lock, self._connect() as connection:
            cursor = connection.execute(
                "DELETE FROM memories WHERE scope_digest=? AND memory_id=?",
                (scope, memory_id),
            )
            connection.commit()
            return cursor.rowcount == 1


memory_store = MemoryStore()
