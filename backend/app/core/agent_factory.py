from datetime import UTC, datetime
from threading import RLock
from uuid import uuid4

from app.schemas.agent import AgentCreate, AgentRecord


class AgentFactory:
    """Creates declarative agent profiles; it never executes generated code."""

    def __init__(self) -> None:
        self._agents: dict[str, AgentRecord] = {}
        self._lock = RLock()

    def create(self, payload: AgentCreate) -> AgentRecord:
        record = AgentRecord(
            **payload.model_dump(),
            id=str(uuid4()),
            status="draft",
            created_at=datetime.now(UTC).isoformat(),
        )
        with self._lock:
            self._agents[record.id] = record
        return record

    def list(self) -> list[AgentRecord]:
        with self._lock:
            return list(self._agents.values())

    def get(self, agent_id: str) -> AgentRecord | None:
        with self._lock:
            return self._agents.get(agent_id)

    def set_status(self, agent_id: str, status: str) -> AgentRecord | None:
        with self._lock:
            current = self._agents.get(agent_id)
            if current is None:
                return None
            updated = current.model_copy(update={"status": status})
            self._agents[agent_id] = updated
            return updated

    def delete(self, agent_id: str) -> bool:
        with self._lock:
            current = self._agents.get(agent_id)
            if current is None or current.status == "active":
                return False
            del self._agents[agent_id]
            return True


agent_factory = AgentFactory()
