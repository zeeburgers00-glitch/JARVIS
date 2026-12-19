from datetime import UTC, datetime
from threading import RLock
from uuid import uuid4

from app.schemas.automation import AutomationPlan, AutomationPlanCreate, plan_expiry


class AutomationManager:
    """Stores allowlisted action proposals; approval never executes an action."""

    def __init__(self) -> None:
        self._plans: dict[str, AutomationPlan] = {}
        self._lock = RLock()

    def create(self, payload: AutomationPlanCreate) -> AutomationPlan:
        now = datetime.now(UTC)
        record = AutomationPlan(
            **payload.model_dump(),
            plan_id=str(uuid4()),
            status="pending_approval",
            created_at=now.isoformat(),
            expires_at=plan_expiry().isoformat(),
        )
        with self._lock:
            self._plans[record.plan_id] = record
        return record

    def list(self) -> list[AutomationPlan]:
        with self._lock:
            return list(self._plans.values())

    def get(self, plan_id: str) -> AutomationPlan | None:
        with self._lock:
            return self._plans.get(plan_id)

    def approve(self, plan_id: str) -> AutomationPlan | None:
        with self._lock:
            current = self._plans.get(plan_id)
            if current is None or current.status != "pending_approval":
                return None
            if datetime.fromisoformat(current.expires_at) <= datetime.now(UTC):
                updated = current.model_copy(update={"status": "cancelled"})
            else:
                updated = current.model_copy(update={"status": "approved"})
            self._plans[plan_id] = updated
            return updated

    def cancel(self, plan_id: str) -> AutomationPlan | None:
        with self._lock:
            current = self._plans.get(plan_id)
            if current is None or current.status == "cancelled":
                return None
            updated = current.model_copy(update={"status": "cancelled"})
            self._plans[plan_id] = updated
            return updated

    def clear(self) -> None:
        with self._lock:
            self._plans.clear()


automation_manager = AutomationManager()
