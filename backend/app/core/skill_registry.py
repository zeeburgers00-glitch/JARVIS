from datetime import UTC, datetime
from threading import RLock

from app.schemas.skill import SkillCreate, SkillRecord


class DuplicateSkillError(Exception):
    """Raised when a skill ID is already registered."""


class SkillRegistry:
    """Stores declarative skill manifests; it never loads or executes skill code."""

    def __init__(self) -> None:
        self._skills: dict[str, SkillRecord] = {}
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
            self._skills[record.skill_id] = record
            return record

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
            self._skills[skill_id] = updated
            return updated

    def delete(self, skill_id: str) -> bool:
        with self._lock:
            current = self._skills.get(skill_id)
            if current is None or current.enabled:
                return False
            del self._skills[skill_id]
            return True

    def clear(self) -> None:
        """Remove all registered manifests; intended for isolated test setup."""
        with self._lock:
            self._skills.clear()


skill_registry = SkillRegistry()
