import os
from collections.abc import Sequence
import sqlite3
from contextlib import closing
from datetime import UTC, datetime
from pathlib import Path
from typing import TypeVar
from uuid import uuid4

from pydantic import BaseModel

RecordT = TypeVar("RecordT", bound=BaseModel)


class RegistryStore:
    """SQLite store for declarative records with a metadata-only audit trail."""

    def __init__(self, storage_path: str | Path, table: str) -> None:
        if table not in {"agents", "skills"}:
            raise ValueError("Unsupported registry table.")
        self._path = Path(storage_path)
        if not self._path.is_absolute():
            self._path = Path.cwd() / self._path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._table = table
        with closing(self._connect()) as connection:
            connection.execute("PRAGMA journal_mode=WAL")
            connection.execute("PRAGMA synchronous=NORMAL")
            connection.execute(
                f"""
                CREATE TABLE IF NOT EXISTS {self._table} (
                    record_id TEXT PRIMARY KEY,
                    record_json TEXT NOT NULL
                )
                """
            )
            connection.execute(
                """
                CREATE TABLE IF NOT EXISTS audit_events (
                    event_id TEXT PRIMARY KEY,
                    occurred_at TEXT NOT NULL,
                    actor TEXT NOT NULL,
                    action TEXT NOT NULL,
                    resource_type TEXT NOT NULL,
                    resource_id TEXT NOT NULL
                )
                """
            )
            connection.execute(
                "CREATE INDEX IF NOT EXISTS idx_audit_events_occurred_at "
                "ON audit_events(occurred_at)"
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._path, timeout=5.0)
        connection.execute("PRAGMA busy_timeout = 5000")
        connection.execute("PRAGMA synchronous=NORMAL")
        return connection

    def _record_event(
        self,
        connection: sqlite3.Connection,
        action: str,
        resource_id: str,
    ) -> None:
        connection.execute(
            """
            INSERT INTO audit_events (
                event_id, occurred_at, actor, action, resource_type, resource_id
            ) VALUES (?, ?, ?, ?, ?, ?)
            """,
            (
                str(uuid4()),
                datetime.now(UTC).isoformat(),
                "local_api_unverified",
                action,
                self._table,
                resource_id,
            ),
        )

    def list_audit_events(self, limit: int = 100) -> list[dict[str, str]]:
        """Return metadata-only events for internal use; no public API is exposed."""
        bounded_limit = max(1, min(limit, 500))
        with closing(self._connect()) as connection:
            rows = connection.execute(
                """
                SELECT event_id, occurred_at, actor, action, resource_type, resource_id
                FROM audit_events
                ORDER BY occurred_at DESC, rowid DESC
                LIMIT ?
                """,
                (bounded_limit,),
            ).fetchall()
        fields = (
            "event_id",
            "occurred_at",
            "actor",
            "action",
            "resource_type",
            "resource_id",
        )
        return [dict(zip(fields, row, strict=True)) for row in rows]

    def list(self, model: type[RecordT]) -> list[RecordT]:
        with closing(self._connect()) as connection:
            rows = connection.execute(
                f"SELECT record_json FROM {self._table} ORDER BY rowid"
            ).fetchall()
        return [model.model_validate_json(row[0]) for row in rows]

    def get(self, record_id: str, model: type[RecordT]) -> RecordT | None:
        with closing(self._connect()) as connection:
            row = connection.execute(
                f"SELECT record_json FROM {self._table} WHERE record_id = ?",
                (record_id,),
            ).fetchone()
        return model.model_validate_json(row[0]) if row else None

    def save(self, record_id: str, record: BaseModel) -> None:
        with closing(self._connect()) as connection:
            exists = connection.execute(
                f"SELECT 1 FROM {self._table} WHERE record_id = ?",
                (record_id,),
            ).fetchone()
            connection.execute(
                f"""
                INSERT INTO {self._table} (record_id, record_json)
                VALUES (?, ?)
                ON CONFLICT(record_id) DO UPDATE SET
                    record_json = excluded.record_json
                """,
                (record_id, record.model_dump_json()),
            )
            self._record_event(
                connection, "updated" if exists else "created", record_id
            )
            connection.commit()

    def save_many(self, records: Sequence[tuple[str, BaseModel]]) -> None:
        """Insert a batch and its audit events atomically; duplicates roll back all rows."""
        if not records:
            return
        with closing(self._connect()) as connection:
            try:
                connection.execute("BEGIN IMMEDIATE")
                for record_id, record in records:
                    connection.execute(
                        f"INSERT INTO {self._table} (record_id, record_json) VALUES (?, ?)",
                        (record_id, record.model_dump_json()),
                    )
                    self._record_event(connection, "created", record_id)
                connection.commit()
            except Exception:
                connection.rollback()
                raise

    def delete(self, record_id: str) -> bool:
        with closing(self._connect()) as connection:
            cursor = connection.execute(
                f"DELETE FROM {self._table} WHERE record_id = ?",
                (record_id,),
            )
            if cursor.rowcount > 0:
                self._record_event(connection, "deleted", record_id)
            connection.commit()
            return cursor.rowcount > 0

    def clear(self) -> None:
        with closing(self._connect()) as connection:
            cursor = connection.execute(f"DELETE FROM {self._table}")
            if cursor.rowcount > 0:
                self._record_event(connection, "cleared", "*")
            connection.commit()
