import sqlite3
from datetime import UTC, datetime
from threading import RLock

from app.core.config import get_settings
from app.core.registry_store import RegistryStore
from app.schemas.skill import SkillCreate, SkillRecord


class DuplicateSkillError(Exception):
    """Raised when a skill ID is already registered."""


class SkillRegistry:
    """Stores declarative skill manifests; it never loads or executes skill code."""

    def __init__(self, storage_path: str | None = None) -> None:
        self._store = RegistryStore(
            storage_path or get_settings().registry_db_path, "skills"
        )
        self._skills: dict[str, SkillRecord] = {
            record.skill_id: record for record in self._store.list(SkillRecord)
        }
        self._lock = RLock()

    def register(self, payload: SkillCreate) -> SkillRecord:
        with self._lock:
            if payload.skill_id in self._skills:
                raise DuplicateSkillError("A skill with this ID is already registered.")
            record = SkillRecord(
                **payload.model_dump(),
                enabled=False,
                created_at=datetime.now(UTC).isoformat(),
            )
            self._store.save(record.skill_id, record)
            self._skills[record.skill_id] = record
            return record

    def register_many(self, payloads: list[SkillCreate]) -> list[SkillRecord]:
        """Register a bounded batch atomically, including cross-process duplicate checks."""
        with self._lock:
            ids = [payload.skill_id for payload in payloads]
            if len(ids) != len(set(ids)) or set(ids).intersection(self._skills):
                raise DuplicateSkillError("One or more skill IDs already exist.")
            records = [
                SkillRecord(
                    **payload.model_dump(),
                    enabled=False,
                    created_at=datetime.now(UTC).isoformat(),
                )
                for payload in payloads
            ]
            try:
                self._store.save_many(
                    [(record.skill_id, record) for record in records]
                )
            except sqlite3.IntegrityError as exc:
                raise DuplicateSkillError(
                    "One or more skill IDs already exist."
                ) from exc
            self._skills.update({record.skill_id: record for record in records})
            return records

    def list(self) -> list[SkillRecord]:
        with self._lock:
            return list(self._skills.values())

    def get(self, skill_id: str) -> SkillRecord | None:
        with self._lock:
            return self._skills.get(skill_id)

    def set_enabled(self, skill_id: str, enabled: bool) -> SkillRecord | None:
        with self._lock:
            current = self._skills.get(skill_id)
            if current is None:
                return None
            updated = current.model_copy(update={"enabled": enabled})
            self._store.save(skill_id, updated)
            self._skills[skill_id] = updated
            return updated

    def delete(self, skill_id: str) -> bool:
        with self._lock:
            current = self._skills.get(skill_id)
            if current is None or current.enabled:
                return False
            self._store.delete(skill_id)
            del self._skills[skill_id]
            return True

    def clear(self) -> None:
        """Remove all registered manifests; intended for isolated test setup."""
        with self._lock:
            self._store.clear()
            self._skills.clear()


skill_registry = SkillRegistry()
