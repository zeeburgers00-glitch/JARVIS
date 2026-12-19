import os
import sqlite3
from datetime import UTC, datetime
from pathlib import Path
from threading import RLock
from uuid import uuid4

from app.core.agent_factory import agent_factory
from app.core.config import get_settings
from app.core.skill_registry import skill_registry
from app.schemas.workflow import WorkflowCreate, WorkflowRecord


class WorkflowOrchestrator:
    """Persists and validates declarative workflows; it does not execute steps."""

    def __init__(self, storage_path: str | Path | None = None) -> None:
        configured_path = storage_path or get_settings().workflow_db_path
        self._storage_path = Path(configured_path)
        if not self._storage_path.is_absolute():
            self._storage_path = Path.cwd() / self._storage_path
        self._storage_path.parent.mkdir(parents=True, exist_ok=True)
        self._lock = RLock()
        self._initialize_storage()

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self._storage_path, timeout=5.0)
        connection.execute("PRAGMA busy_timeout = 5000")
        connection.execute("PRAGMA synchronous=NORMAL")
        return connection

    def _initialize_storage(self) -> None:
        with self._lock:
            connection = self._connect()
            try:
                connection.execute("PRAGMA journal_mode=WAL")
                connection.execute("PRAGMA synchronous=NORMAL")
                connection.execute(
                    """
                    CREATE TABLE IF NOT EXISTS workflows (
                        workflow_id TEXT PRIMARY KEY,
                        created_at TEXT NOT NULL,
                        record_json TEXT NOT NULL
                    )
                    """
                )
                connection.execute(
                    "CREATE INDEX IF NOT EXISTS idx_workflows_created_at "
                    "ON workflows(created_at)"
                )
                connection.commit()
            finally:
                connection.close()
            if os.name == "posix":
                self._storage_path.chmod(0o600)

    @staticmethod
    def validate(payload: WorkflowCreate) -> list[str]:
        errors: list[str] = []
        step_ids = {step.step_id for step in payload.steps}
        graph: dict[str, list[str]] = {step.step_id: step.depends_on for step in payload.steps}

        for step in payload.steps:
            agent = agent_factory.get(step.agent_id)
            if agent is None:
                errors.append(f"Step '{step.step_id}' references an unknown agent.")
            elif agent.status != "active":
                errors.append(f"Agent for step '{step.step_id}' must be active.")
            for skill_id in step.skill_ids:
                skill = skill_registry.get(skill_id)
                if skill is None:
                    errors.append(f"Step '{step.step_id}' references unknown skill '{skill_id}'.")
                elif not skill.enabled:
                    errors.append(f"Skill '{skill_id}' used by step '{step.step_id}' is disabled.")

        visiting: set[str] = set()
        visited: set[str] = set()

        def visit(step_id: str) -> None:
            if step_id in visiting:
                errors.append("Workflow dependencies contain a cycle.")
                return
            if step_id in visited:
                return
            visiting.add(step_id)
            for dependency in graph.get(step_id, []):
                if dependency in step_ids:
                    visit(dependency)
            visiting.remove(step_id)
            visited.add(step_id)

        for step_id in graph:
            visit(step_id)
        return list(dict.fromkeys(errors))

    def _save(self, record: WorkflowRecord) -> None:
        connection = self._connect()
        try:
            connection.execute(
                """
                INSERT INTO workflows (workflow_id, created_at, record_json)
                VALUES (?, ?, ?)
                ON CONFLICT(workflow_id) DO UPDATE SET
                    created_at = excluded.created_at,
                    record_json = excluded.record_json
                """,
                (record.workflow_id, record.created_at, record.model_dump_json()),
            )
            connection.commit()
        finally:
            connection.close()

    def create(self, payload: WorkflowCreate) -> WorkflowRecord:
        errors = self.validate(payload)
        record = WorkflowRecord(
            **payload.model_dump(),
            workflow_id=str(uuid4()),
            status="validated" if not errors else "draft",
            created_at=datetime.now(UTC).isoformat(),
            validation_errors=errors,
        )
        with self._lock:
            self._save(record)
        return record

    def list(self) -> list[WorkflowRecord]:
        with self._lock:
            connection = self._connect()
            try:
                rows = connection.execute(
                    "SELECT record_json FROM workflows ORDER BY created_at, workflow_id"
                ).fetchall()
                return [WorkflowRecord.model_validate_json(row[0]) for row in rows]
            finally:
                connection.close()

    def get(self, workflow_id: str) -> WorkflowRecord | None:
        with self._lock:
            connection = self._connect()
            try:
                row = connection.execute(
                    "SELECT record_json FROM workflows WHERE workflow_id = ?",
                    (workflow_id,),
                ).fetchone()
                return WorkflowRecord.model_validate_json(row[0]) if row else None
            finally:
                connection.close()

    def delete(self, workflow_id: str) -> bool:
        """Delete a saved workflow plan without executing or modifying its agents."""
        with self._lock:
            connection = self._connect()
            try:
                cursor = connection.execute(
                    "DELETE FROM workflows WHERE workflow_id = ?",
                    (workflow_id,),
                )
                connection.commit()
                return cursor.rowcount > 0
            finally:
                connection.close()

    def revalidate(self, workflow_id: str) -> WorkflowRecord | None:
        with self._lock:
            current = self.get(workflow_id)
            if current is None:
                return None
            payload = WorkflowCreate(
                name=current.name,
                description=current.description,
                steps=current.steps,
            )
            errors = self.validate(payload)
            updated = current.model_copy(
                update={"status": "validated" if not errors else "draft", "validation_errors": errors}
            )
            self._save(updated)
            return updated


workflow_orchestrator = WorkflowOrchestrator()
