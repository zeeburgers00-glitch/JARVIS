"""Bounded observe -> act -> verify loop over the durable task runtime.

Each step runs one allowlisted tool through [TaskRuntime] (which creates,
executes and independently verifies the task), optionally retries failed
steps, honours a cooperative cancellation event and an overall deadline,
and records a trace. Steps are hard-capped so a runaway loop cannot spin:
at most 20 steps, at most 3 attempts per step. Tools remain the existing
pure text tools — no shell, network, filesystem or generated code.
"""

import threading
import time
from dataclasses import dataclass, field

from app.core.task_runtime import TaskRuntime, task_runtime
from app.schemas.task import TaskCreate

MAX_STEPS = 20
MAX_ATTEMPTS = 3


@dataclass(frozen=True)
class LoopStep:
    tool_id: str
    input_text: str | None = None  # None = feed previous step output forward


@dataclass
class StepTrace:
    index: int
    tool_id: str
    status: str  # succeeded | failed | skipped
    verified: bool
    attempts: int
    task_ids: list[str] = field(default_factory=list)
    elapsed_ms: float = 0.0
    error: str | None = None


@dataclass
class LoopResult:
    status: str  # succeeded | failed | cancelled
    agent_id: str
    traces: list[StepTrace]
    final_output: str | None = None
    error: str | None = None


def _render_output(result: dict[str, int | str] | None) -> str:
    if not result:
        return ""
    if "text" in result:
        return str(result["text"])
    if len(result) == 1:
        return str(next(iter(result.values())))
    return str(result)


class AgentLoop:
    """Sequential multi-step runner with verification, retries and limits."""

    def __init__(self, runtime: TaskRuntime = task_runtime) -> None:
        self._runtime = runtime

    def run(
        self,
        agent_id: str,
        steps: list[LoopStep],
        *,
        max_attempts: int = 1,
        deadline_seconds: float | None = None,
        cancel_event: threading.Event | None = None,
    ) -> LoopResult:
        if not steps:
            raise ValueError("At least one step is required.")
        if len(steps) > MAX_STEPS:
            raise ValueError(f"Step limit exceeded: at most {MAX_STEPS} steps per run.")
        attempts_cap = max(1, min(MAX_ATTEMPTS, max_attempts))
        deadline = (
            time.monotonic() + deadline_seconds if deadline_seconds else None
        )

        traces: list[StepTrace] = []
        previous = ""
        for index, step in enumerate(steps):
            if cancel_event is not None and cancel_event.is_set():
                return LoopResult("cancelled", agent_id, traces, None, "Cancelled by caller.")
            if deadline is not None and time.monotonic() > deadline:
                return LoopResult("failed", agent_id, traces, None, "Loop deadline exceeded.")

            input_text = step.input_text if step.input_text is not None else previous
            started = time.monotonic()
            trace = StepTrace(
                index=index, tool_id=step.tool_id, status="failed",
                verified=False, attempts=0,
            )
            if not input_text:
                trace.error = "Step has no input text and no previous output."
                trace.elapsed_ms = (time.monotonic() - started) * 1000
                traces.append(trace)
                return LoopResult("failed", agent_id, traces, None, trace.error)

            succeeded = False
            while trace.attempts < attempts_cap:
                trace.attempts += 1
                try:
                    queued = self._runtime.create(
                        TaskCreate(
                            agent_id=agent_id,
                            tool_id=step.tool_id,  # type: ignore[arg-type]
                            input_text=input_text,
                        )
                    )
                except (ValueError, TypeError) as exc:  # validation errors
                    trace.error = str(exc)[:300]
                    break
                trace.task_ids.append(queued.task_id)
                done = self._runtime.run(queued.task_id)
                if done is None:
                    trace.error = "Task disappeared during execution."
                    break
                if done.status == "succeeded" and done.verified:
                    trace.status = "succeeded"
                    trace.verified = True
                    trace.error = None
                    previous = _render_output(done.result)
                    succeeded = True
                    break
                trace.error = done.error or (
                    f"Task ended with status {done.status} without verification."
                )
                if cancel_event is not None and cancel_event.is_set():
                    break

            trace.elapsed_ms = round((time.monotonic() - started) * 1000, 3)
            traces.append(trace)
            if cancel_event is not None and cancel_event.is_set():
                return LoopResult("cancelled", agent_id, traces, None, "Cancelled by caller.")
            if not succeeded:
                return LoopResult(
                    "failed", agent_id, traces, None,
                    trace.error or f"Step {index} failed.",
                )

        return LoopResult("succeeded", agent_id, traces, previous or None, None)


agent_loop = AgentLoop()
