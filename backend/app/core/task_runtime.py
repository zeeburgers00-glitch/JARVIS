import os
import re
import sqlite3
from contextlib import closing
from datetime import UTC, datetime
from pathlib import Path
from threading import RLock
from uuid import uuid4

from app.core.agent_factory import agent_factory
from app.core.config import get_settings
from app.schemas.task import TaskCreate, TaskRecord


def _word_count(value: str) -> dict[str, int]:
    return {"word_count": len(value.split())}


def _character_count(value: str) -> dict[str, int]:
    return {"character_count": len(value)}


def _uppercase(value: str) -> dict[str, str]:
    return {"text": value.upper()}


def _lowercase(value: str) -> dict[str, str]:
    return {"text": value.lower()}


def _trim(value: str) -> dict[str, str]:
    return {"text": value.strip()}


def _slugify(value: str) -> dict[str, str]:
    normalized = value.casefold().strip()
    normalized = re.sub(r"[^a-z0-9]+", "-", normalized)
    return {"text": normalized.strip("-")}


def _line_count(value: str) -> dict[str, int]:
    return {"line_count": len(value.splitlines())}


def _verify_word_count(value: str, result: dict[str, int | str]) -> bool:
    return result == {"word_count": len(value.split())}


def _verify_character_count(value: str, result: dict[str, int | str]) -> bool:
    return result == {"character_count": len(value)}


def _verify_uppercase(value: str, result: dict[str, int | str]) -> bool:
    return result == {"text": value.upper()}


def _verify_lowercase(value: str, result: dict[str, int | str]) -> bool:
    return result == {"text": value.lower()}


def _verify_trim(value: str, result: dict[str, int | str]) -> bool:
    return result == {"text": value.strip()}


def _verify_slugify(value: str, result: dict[str, int | str]) -> bool:
    return result == _slugify(value)


def _verify_line_count(value: str, result: dict[str, int | str]) -> bool:
    return result == {"line_count": len(value.splitlines())}


# Explicit allowlist: no shell, filesystem, network, dynamic imports, or generated code.
TOOLS = {
    "text.word_count": (_word_count, _verify_word_count),
    "text.character_count": (_character_count, _verify_character_count),
    "text.uppercase": (_uppercase, _verify_uppercase),
    "text.lowercase": (_lowercase, _verify_lowercase),
    "text.trim": (_trim, _verify_trim),
    "text.slugify": (_slugify, _verify_slugify),
    "text.line_count": (_line_count, _verify_line_count),
}


class TaskRuntime:
    """Durable, manually-triggered runner for explicitly allowlisted pure tools."""

    def __init__(self, storage_path: str | Path | None = None) -> None:
        configured = storage_path or get_settings().workflow_db_path
        self._path = Path(configured)
        if not self._path.is_absolute():
            self._path = Path.cwd() / self._path
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._lock = RLock()
        self._initialize()

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._path, timeout=5.0)
        connection.execute("PRAGMA busy_timeout=5000")
        return connection

    def _initialize(self) -> None:
        with closing(self._connect()) as connection:
            connection.execute("PRAGMA journal_mode=WAL")
            connection.execute("""
                CREATE TABLE IF NOT EXISTS agent_tasks (
                    task_id TEXT PRIMARY KEY,
                    status TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL,
                    record_json TEXT NOT NULL
                )
            """)
            connection.execute("""
                CREATE TABLE IF NOT EXISTS agent_task_inputs (
                    task_id TEXT PRIMARY KEY,
                    input_text TEXT NOT NULL,
                    FOREIGN KEY(task_id) REFERENCES agent_tasks(task_id) ON DELETE CASCADE
                )
            """)
            connection.execute("""
                CREATE TABLE IF NOT EXISTS task_audit (
                    event_id TEXT PRIMARY KEY,
                    task_id TEXT NOT NULL,
                    occurred_at TEXT NOT NULL,
                    action TEXT NOT NULL
                )
            """)
            connection.execute(
                "CREATE INDEX IF NOT EXISTS idx_agent_tasks_created "
                "ON agent_tasks(created_at)"
            )
            connection.commit()
        if os.name == "posix":
            self._path.chmod(0o600)

    def _save(self, record: TaskRecord, action: str) -> None:
        with self._connect() as connection:
            connection.execute("""
                INSERT INTO agent_tasks(task_id,status,created_at,updated_at,record_json)
                VALUES(?,?,?,?,?)
                ON CONFLICT(task_id) DO UPDATE SET
                    status=excluded.status,
                    updated_at=excluded.updated_at,
                    record_json=excluded.record_json
            """, (
                record.task_id, record.status, record.created_at,
                record.updated_at, record.model_dump_json(),
            ))
            connection.execute(
                "INSERT INTO task_audit VALUES(?,?,?,?)",
                (str(uuid4()), record.task_id, record.updated_at, action),
            )
            connection.commit()

    def create(self, payload: TaskCreate) -> TaskRecord:
        agent = agent_factory.get(payload.agent_id)
        if agent is None or agent.status != "active":
            raise ValueError("Task requires an existing active agent.")
        if payload.tool_id not in TOOLS:
            raise ValueError("Tool is not registered.")
        now = datetime.now(UTC).isoformat()
        record = TaskRecord(
            task_id=str(uuid4()), agent_id=payload.agent_id,
            tool_id=payload.tool_id, status="queued",
            created_at=now, updated_at=now,
        )
        with self._lock:
            self._save(record, "queued")
            with self._connect() as connection:
                connection.execute(
                    "INSERT INTO agent_task_inputs(task_id,input_text) VALUES(?,?)",
                    (record.task_id, payload.input_text),
                )
                connection.commit()
        return record

    def get(self, task_id: str) -> TaskRecord | None:
        with self._connect() as connection:
            row = connection.execute(
                "SELECT record_json FROM agent_tasks WHERE task_id=?", (task_id,)
            ).fetchone()
        return TaskRecord.model_validate_json(row[0]) if row else None

    def list(self, limit: int = 100) -> list[TaskRecord]:
        bounded = max(1, min(limit, 200))
        with self._connect() as connection:
            rows = connection.execute(
                "SELECT record_json FROM agent_tasks "
                "ORDER BY created_at DESC LIMIT ?", (bounded,)
            ).fetchall()
        return [TaskRecord.model_validate_json(row[0]) for row in rows]

    def run(self, task_id: str) -> TaskRecord | None:
        with self._lock:
            current = self.get(task_id)
            if current is None:
                return None
            if current.status != "queued":
                raise ValueError("Only queued tasks can be run.")
            now = datetime.now(UTC).isoformat()
            running = current.model_copy(update={"status": "running", "updated_at": now})
            self._save(running, "started")
            execute, verify = TOOLS[running.tool_id]
            try:
                # Input is data only; it is never interpreted as instructions or code.
                running_input = self._input_for(task_id)
                output = execute(running_input)
                verifying = running.model_copy(update={
                    "status": "verifying", "updated_at": datetime.now(UTC).isoformat()
                })
                self._save(verifying, "verifying")
                valid = verify(running_input, output)
                final = verifying.model_copy(update={
                    "status": "succeeded" if valid else "failed",
                    "updated_at": datetime.now(UTC).isoformat(),
                    "result": output if valid else None,
                    "verified": valid,
                    "error": None if valid else "Independent result verification failed.",
                })
            except Exception:  # noqa: BLE001 - redact all tool failures from the public API
                final = running.model_copy(update={
                    "status": "failed",
                    "updated_at": datetime.now(UTC).isoformat(),
                    "error": "The approved tool failed; details were withheld from the API.",
                })
            self._save(final, final.status)
            self._discard_input(task_id)
            return final

    def _input_for(self, task_id: str) -> str:
        # User input is stored separately from the public task projection.
        with self._connect() as connection:
            payload = connection.execute(
                "SELECT input_text FROM agent_task_inputs WHERE task_id=?", (task_id,)
            ).fetchone()
        if payload is None:
            raise ValueError("Task input is unavailable.")
        return str(payload[0])

    def _discard_input(self, task_id: str) -> None:
        with closing(self._connect()) as connection:
            connection.execute(
                "DELETE FROM agent_task_inputs WHERE task_id=?", (task_id,)
            )
            connection.commit()

    def cancel(self, task_id: str) -> TaskRecord | None:
        with self._lock:
            current = self.get(task_id)
            if current is None:
                return None
            if current.status != "queued":
                raise ValueError("Only queued tasks can be cancelled.")
            cancelled = current.model_copy(update={
                "status": "cancelled", "updated_at": datetime.now(UTC).isoformat()
            })
            self._save(cancelled, "cancelled")
            self._discard_input(task_id)
            return cancelled


task_runtime = TaskRuntime()
