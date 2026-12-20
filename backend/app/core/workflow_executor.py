from app.core.task_runtime import TaskRuntime, task_runtime
from app.core.workflow_orchestrator import WorkflowOrchestrator, workflow_orchestrator
from app.schemas.task import TaskCreate


class WorkflowExecutor:
    """Runs validated DAGs using only the task runtime's explicit tool allowlist."""

    def __init__(
        self,
        runtime: TaskRuntime = task_runtime,
        workflow_store: WorkflowOrchestrator = workflow_orchestrator,
    ) -> None:
        self._runtime = runtime
        self._workflow_store = workflow_store

    @staticmethod
    def _execution_order(steps: list) -> list:
        by_id = {step.step_id: step for step in steps}
        pending = set(by_id)
        completed: set[str] = set()
        ordered = []
        while pending:
            ready = sorted(
                step_id for step_id in pending
                if set(by_id[step_id].depends_on).issubset(completed)
            )
            if not ready:
                raise ValueError("Workflow dependencies contain a cycle.")
            for step_id in ready:
                ordered.append(by_id[step_id])
                completed.add(step_id)
                pending.remove(step_id)
        return ordered

    def run(self, workflow_id: str) -> dict[str, object] | None:
        workflow = self._workflow_store.get(workflow_id)
        if workflow is None:
            return None
        if workflow.status != "validated":
            raise ValueError("Workflow must be validated before execution.")
        if any(not step.input_text.strip() for step in workflow.steps):
            raise ValueError("Every executable workflow step needs non-empty input_text.")

        results: list[dict[str, object]] = []
        for step in self._execution_order(workflow.steps):
            queued = self._runtime.create(TaskCreate(
                agent_id=step.agent_id,
                tool_id=step.tool_id,
                input_text=step.input_text,
            ))
            completed = self._runtime.run(queued.task_id)
            if completed is None or completed.status != "succeeded" or not completed.verified:
                results.append({
                    "step_id": step.step_id,
                    "task_id": queued.task_id,
                    "status": "failed",
                })
                return {"workflow_id": workflow_id, "status": "failed", "steps": results}
            results.append({
                "step_id": step.step_id,
                "task_id": completed.task_id,
                "status": completed.status,
                "result": completed.result,
                "verified": completed.verified,
            })
        return {"workflow_id": workflow_id, "status": "succeeded", "steps": results}


workflow_executor = WorkflowExecutor()
