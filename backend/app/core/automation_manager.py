import hashlib
import hmac
import secrets
from datetime import UTC, datetime
from threading import RLock
from uuid import uuid4

from app.schemas.automation import (
    AutomationPlan,
    AutomationPlanCreate,
    AutomationPlanCreated,
    plan_expiry,
)


class AutomationManager:
    """Stores allowlisted proposals; approval never executes an action."""

    def __init__(self) -> None:
        self._plans: dict[str, AutomationPlan] = {}
        self._approval_token_hashes: dict[str, str] = {}
        self._lock = RLock()

    def create(self, payload: AutomationPlanCreate) -> AutomationPlanCreated:
        now = datetime.now(UTC)
        record = AutomationPlan(
            **payload.model_dump(),
            plan_id=str(uuid4()),
            status="pending_approval",
            created_at=now.isoformat(),
            expires_at=plan_expiry().isoformat(),
        )
        approval_token = secrets.token_urlsafe(32)
        token_hash = hashlib.sha256(approval_token.encode("utf-8")).hexdigest()
        with self._lock:
            self._plans[record.plan_id] = record
            self._approval_token_hashes[record.plan_id] = token_hash
        return AutomationPlanCreated(**record.model_dump(), approval_token=approval_token)

    def list(self) -> list[AutomationPlan]:
        with self._lock:
            return list(self._plans.values())

    def get(self, plan_id: str) -> AutomationPlan | None:
        with self._lock:
            return self._plans.get(plan_id)

    def approve(self, plan_id: str, approval_token: str) -> AutomationPlan | None:
        supplied_hash = hashlib.sha256(approval_token.encode("utf-8")).hexdigest()
        with self._lock:
            current = self._plans.get(plan_id)
            expected_hash = self._approval_token_hashes.get(plan_id)
            if (
                current is None
                or current.status != "pending_approval"
                or expected_hash is None
                or not hmac.compare_digest(supplied_hash, expected_hash)
            ):
                return None
            if datetime.fromisoformat(current.expires_at) <= datetime.now(UTC):
                updated = current.model_copy(update={"status": "cancelled"})
            else:
                updated = current.model_copy(update={"status": "approved"})
            self._plans[plan_id] = updated
            self._approval_token_hashes.pop(plan_id, None)
            return updated

    def cancel(self, plan_id: str) -> AutomationPlan | None:
        with self._lock:
            current = self._plans.get(plan_id)
            if current is None or current.status == "cancelled":
                return None
            updated = current.model_copy(update={"status": "cancelled"})
            self._plans[plan_id] = updated
            self._approval_token_hashes.pop(plan_id, None)
            return updated

    def clear(self) -> None:
        with self._lock:
            self._plans.clear()
            self._approval_token_hashes.clear()


automation_manager = AutomationManager()
