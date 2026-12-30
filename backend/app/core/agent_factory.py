from datetime import UTC, datetime
from threading import RLock
from uuid import uuid4

from app.core.config import get_settings
from app.core.registry_store import RegistryStore
from app.schemas.agent import AgentCreate, AgentRecord


class AgentFactory:
    """Creates declarative agent profiles; it never executes generated code."""

    def __init__(self, storage_path: str | None = None) -> None:
        self._store = RegistryStore(
            storage_path or get_settings().registry_db_path, "agents"
        )
        self._agents: dict[str, AgentRecord] = {
            record.id: record for record in self._store.list(AgentRecord)
        }
        self._lock = RLock()

    def _build_record(self, payload: AgentCreate) -> AgentRecord:
        return AgentRecord(
            **payload.model_dump(),
            id=str(uuid4()),
            status="draft",
            created_at=datetime.now(UTC).isoformat(),
        )

    def create(self, payload: AgentCreate) -> AgentRecord:
        record = self._build_record(payload)
        with self._lock:
            self._store.save(record.id, record)
            self._agents[record.id] = record
        return record

    def create_many(self, payloads: list[AgentCreate]) -> list[AgentRecord]:
        """Persist a bounded caller-supplied batch atomically.

        The API schema caps each batch at 500 records. A failed database transaction
        leaves both persistent storage and the in-memory registry unchanged.
        """
        if not payloads:
            return []
        if len(payloads) > 500:
            raise ValueError("A batch cannot contain more than 500 agents.")

        records = [self._build_record(payload) for payload in payloads]
        with self._lock:
            self._store.save_many([(record.id, record) for record in records])
            self._agents.update({record.id: record for record in records})
        return records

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
            self._store.save(agent_id, updated)
            self._agents[agent_id] = updated
            return updated

    def delete(self, agent_id: str) -> bool:
        with self._lock:
            current = self._agents.get(agent_id)
            if current is None or current.status == "active":
                return False
            self._store.delete(agent_id)
            del self._agents[agent_id]
            return True


agent_factory = AgentFactory()
