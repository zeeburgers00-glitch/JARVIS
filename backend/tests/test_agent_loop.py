"""Tests for the bounded multi-step agent loop."""

import threading

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

from app.api import agent_loop as loop_api
from app.core.agent_factory import AgentFactory
from app.core.agent_loop import AgentLoop, LoopStep
from app.core.task_runtime import TaskRuntime


def _loop(tmp_path, monkeypatch):
    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    runtime = TaskRuntime(tmp_path / "tasks.sqlite3")
    monkeypatch.setattr("app.core.task_runtime.agent_factory", agents)
    agent = agents.create(
        _agent_create()
    )
    active = agents.set_status(agent.id, "active")
    assert active is not None
    return AgentLoop(runtime), active.id


def _agent_create():
    from app.schemas.agent import AgentCreate

    return AgentCreate(name="Loop agent", system_prompt="Run approved steps.")


def test_loop_chains_outputs_between_steps(tmp_path, monkeypatch):
    loop, agent_id = _loop(tmp_path, monkeypatch)
    result = loop.run(
        agent_id,
        [
            LoopStep(tool_id="text.uppercase", input_text="hello jarvis"),
            LoopStep(tool_id="text.word_count"),
        ],
    )
    assert result.status == "succeeded"
    assert result.final_output == "2"
    assert [trace.status for trace in result.traces] == ["succeeded", "succeeded"]
    assert all(trace.verified for trace in result.traces)


def test_loop_unknown_tool_fails_without_retry_loop(tmp_path, monkeypatch):
    loop, agent_id = _loop(tmp_path, monkeypatch)
    result = loop.run(
        agent_id,
        [LoopStep(tool_id="shell.exec", input_text="rm -rf /")],
        max_attempts=3,
    )
    assert result.status == "failed"
    assert result.traces[0].status == "failed"
    assert result.traces[0].attempts == 1  # validation errors are not retried


def test_loop_step_limit_enforced(tmp_path, monkeypatch):
    loop, agent_id = _loop(tmp_path, monkeypatch)
    steps = [LoopStep(tool_id="text.trim", input_text=" x ")] * 21
    with pytest.raises(ValueError):
        loop.run(agent_id, steps)


def test_loop_pre_cancelled_event_stops_immediately(tmp_path, monkeypatch):
    loop, agent_id = _loop(tmp_path, monkeypatch)
    event = threading.Event()
    event.set()
    result = loop.run(
        agent_id,
        [LoopStep(tool_id="text.word_count", input_text="one two")],
        cancel_event=event,
    )
    assert result.status == "cancelled"
    assert result.traces == []


def test_loop_api_requires_approval(tmp_path, monkeypatch):
    loop, agent_id = _loop(tmp_path, monkeypatch)
    monkeypatch.setattr(loop_api, "agent_loop", loop)
    app = FastAPI()
    app.include_router(loop_api.router, prefix="/api/v1")
    client = TestClient(app)

    denied = client.post(
        "/api/v1/agent-loop/run",
        json={
            "agent_id": agent_id,
            "steps": [{"tool_id": "text.word_count", "input_text": "a b c"}],
        },
    )
    assert denied.status_code == 409

    allowed = client.post(
        "/api/v1/agent-loop/run",
        json={
            "agent_id": agent_id,
            "approved": True,
            "steps": [{"tool_id": "text.word_count", "input_text": "a b c"}],
        },
    )
    assert allowed.status_code == 200
    assert allowed.json()["status"] == "succeeded"
    assert allowed.json()["final_output"] == "3"
