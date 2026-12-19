import os
import sqlite3
from contextlib import closing
from pathlib import Path
from typing import TypeVar

from pydantic import BaseModel

RecordT = TypeVar("RecordT", bound=BaseModel)


class RegistryStore:
    """Small SQLite store for declarative agent and skill records."""

    def __init__(self, storage_path: str | Path, table: str) -> None:
        if table not in {"agents", "skills"}:
            raise ValueError("Unsupported registry table.")
        self._path = Path(storage_path)
        if not self._path.is_absolute():
            self._path = Path.cwd() / self._path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._table = table
        with closing(self._connect()) as connection:
            connection.execute(
                f"""
                CREATE TABLE IF NOT EXISTS {self._table} (
                    record_id TEXT PRIMARY KEY,
                    record_json TEXT NOT NULL
                )
                """
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._path, timeout=5.0)
        connection.execute("PRAGMA busy_timeout = 5000")
        return connection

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
            connection.execute(
                f"""
                INSERT INTO {self._table} (record_id, record_json)
                VALUES (?, ?)
                ON CONFLICT(record_id) DO UPDATE SET
                    record_json = excluded.record_json
                """,
                (record_id, record.model_dump_json()),
            )
            connection.commit()

    def delete(self, record_id: str) -> bool:
        with closing(self._connect()) as connection:
            cursor = connection.execute(
                f"DELETE FROM {self._table} WHERE record_id = ?",
                (record_id,),
            )
            connection.commit()
            return cursor.rowcount > 0

    def clear(self) -> None:
        with closing(self._connect()) as connection:
            connection.execute(f"DELETE FROM {self._table}")
            connection.commit()
