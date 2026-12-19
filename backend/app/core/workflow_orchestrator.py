from datetime import UTC, datetime
from threading import RLock
from uuid import uuid4

from app.core.agent_factory import agent_factory
from app.core.skill_registry import skill_registry
from app.schemas.workflow import WorkflowCreate, WorkflowRecord


class WorkflowOrchestrator:
    """Validates declarative multi-agent workflows; it does not execute steps."""

    def __init__(self) -> None:
        self._workflows: dict[str, WorkflowRecord] = {}
        self._lock = RLock()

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
            self._workflows[record.workflow_id] = record
        return record

    def list(self) -> list[WorkflowRecord]:
        with self._lock:
            return list(self._workflows.values())

    def get(self, workflow_id: str) -> WorkflowRecord | None:
        with self._lock:
            return self._workflows.get(workflow_id)

    def revalidate(self, workflow_id: str) -> WorkflowRecord | None:
        with self._lock:
            current = self._workflows.get(workflow_id)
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
            self._workflows[workflow_id] = updated
            return updated


workflow_orchestrator = WorkflowOrchestrator()
