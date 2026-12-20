from importlib import import_module
from uuid import uuid4

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

skills_api = import_module("app.api.skills")


@pytest.fixture
def client(monkeypatch: pytest.MonkeyPatch, tmp_path) -> TestClient:
    """Build a test app with an isolated persistent registry."""
    from app.core.agent_factory import AgentFactory
    from app.core.skill_registry import SkillRegistry
    from app.core.task_runtime import TaskRuntime

    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    monkeypatch.setattr(
        skills_api, "skill_registry", SkillRegistry(str(tmp_path / "skills.sqlite3"))
    )
    monkeypatch.setattr(
        skills_api, "task_runtime", TaskRuntime(tmp_path / "tasks.sqlite3")
    )
    monkeypatch.setattr("app.core.task_runtime.agent_factory", agents)
    test_app = FastAPI()
    test_app.state.agents = agents
    test_app.include_router(skills_api.router, prefix="/api/v1")
    return TestClient(test_app)


def _register_skill(client: TestClient, skill_id: str | None = None) -> dict:
    unique_id = skill_id or f"web-search-{uuid4().hex}"
    response = client.post(
        "/api/v1/skills",
        json={
            "skill_id": unique_id,
            "name": "Web Search",
            "description": "Searches approved public information sources.",
            "category": "research",
            "required_permissions": ["network"],
            "input_schema": {"type": "object", "properties": {"query": {"type": "string"}}},
        },
    )
    assert response.status_code == 201, response.text
    return response.json()


def test_skill_register_list_and_get(client: TestClient) -> None:
    skill = _register_skill(client)
    assert skill["enabled"] is False
    assert skill["required_permissions"] == ["network"]

    listed = client.get("/api/v1/skills")
    assert listed.status_code == 200
    assert any(item["skill_id"] == skill["skill_id"] for item in listed.json())

    fetched = client.get(f"/api/v1/skills/{skill['skill_id']}")
    assert fetched.status_code == 200
    assert fetched.json()["name"] == "Web Search"


def test_skill_enable_disable_and_delete_guard(client: TestClient) -> None:
    skill = _register_skill(client, f"calendar-helper-{uuid4().hex}")
    skill_id = skill["skill_id"]

    enabled = client.post(f"/api/v1/skills/{skill_id}/enable")
    assert enabled.status_code == 200
    assert enabled.json()["enabled"] is True

    blocked_delete = client.delete(f"/api/v1/skills/{skill_id}")
    assert blocked_delete.status_code == 409

    disabled = client.post(f"/api/v1/skills/{skill_id}/disable")
    assert disabled.status_code == 200
    assert disabled.json()["enabled"] is False

    deleted = client.delete(f"/api/v1/skills/{skill_id}")
    assert deleted.status_code == 204


def test_skill_duplicate_missing_and_invalid_permission(client: TestClient) -> None:
    skill_id = f"duplicate-skill-{uuid4().hex}"
    _register_skill(client, skill_id)
    duplicate = client.post(
        "/api/v1/skills",
        json={
            "skill_id": skill_id,
            "name": "Another Skill",
            "description": "Duplicate identifier test",
        },
    )
    assert duplicate.status_code == 409

    missing = client.get("/api/v1/skills/not-registered")
    assert missing.status_code == 404

    invalid = client.post(
        "/api/v1/skills",
        json={
            "skill_id": f"bad-permission-{uuid4().hex}",
            "name": "Bad Permission",
            "description": "Must reject unknown permissions",
            "required_permissions": ["root_access"],
        },
    )
    assert invalid.status_code == 422


def test_permission_review_is_read_only_and_never_grants_execution(client: TestClient) -> None:
    skill = _register_skill(client)
    skill_id = skill["skill_id"]

    review = client.get(f"/api/v1/skills/{skill_id}/permissions")
    assert review.status_code == 200
    result = review.json()
    assert result["skill_id"] == skill_id
    assert result["review_required"] is True
    assert result["execution_allowed"] is False
    assert result["requested_permissions"] == [
        {
            "permission": "network",
            "risk_level": "medium",
            "requires_explicit_approval": True,
            "description": (
                "May communicate with remote services or send data over a network."
            ),
        }
    ]

    client.post(f"/api/v1/skills/{skill_id}/enable")
    enabled_review = client.get(f"/api/v1/skills/{skill_id}/permissions")
    assert enabled_review.json()["enabled"] is True
    assert enabled_review.json()["execution_allowed"] is False


def test_permission_review_handles_no_permissions_and_missing_skill(client: TestClient) -> None:
    skill_id = f"no-permissions-{uuid4().hex}"
    created = client.post(
        "/api/v1/skills",
        json={
            "skill_id": skill_id,
            "name": "Local Formatter",
            "description": "Formats text without external capabilities.",
            "required_permissions": [],
        },
    )
    assert created.status_code == 201

    review = client.get(f"/api/v1/skills/{skill_id}/permissions")
    assert review.status_code == 200
    assert review.json()["requested_permissions"] == []
    assert review.json()["review_required"] is False
    assert review.json()["execution_allowed"] is False

    missing = client.get("/api/v1/skills/not-registered/permissions")
    assert missing.status_code == 404



def test_enabled_builtin_skill_queues_verified_task(client: TestClient) -> None:
    from app.schemas.agent import AgentCreate

    agent = client.app.state.agents.create(
        AgentCreate(name="Text worker", system_prompt="Run approved text utilities.")
    )
    active = client.app.state.agents.set_status(agent.id, "active")
    assert active is not None

    skill_id = f"uppercase-{uuid4().hex}"
    registered = client.post("/api/v1/skills", json={
        "skill_id": skill_id,
        "name": "Uppercase Text",
        "description": "Converts supplied text to uppercase.",
        "runtime_tool_id": "text.uppercase",
    })
    assert registered.status_code == 201
    assert client.post(f"/api/v1/skills/{skill_id}/run", json={
        "agent_id": active.id,
        "input_text": "Jarvis",
    }).status_code == 409

    assert client.post(f"/api/v1/skills/{skill_id}/enable").status_code == 200
    queued = client.post(f"/api/v1/skills/{skill_id}/run", json={
        "agent_id": active.id,
        "input_text": "Jarvis",
    })
    assert queued.status_code == 201
    assert queued.json()["tool_id"] == "text.uppercase"
    assert queued.json()["status"] == "queued"


def test_skill_without_builtin_handler_cannot_execute(client: TestClient) -> None:
    skill_id = f"declarative-only-{uuid4().hex}"
    _register_skill(client, skill_id)
    assert client.post(f"/api/v1/skills/{skill_id}/enable").status_code == 200
    response = client.post(f"/api/v1/skills/{skill_id}/run", json={
        "agent_id": "irrelevant",
        "input_text": "hello",
    })
    assert response.status_code == 409


def test_task_runtime_verifies_builtin_text_transformations(tmp_path, monkeypatch):
    from app.core.agent_factory import AgentFactory
    from app.core.task_runtime import TaskRuntime
    from app.schemas.agent import AgentCreate
    from app.schemas.task import TaskCreate

    agents = AgentFactory(str(tmp_path / "agents.sqlite3"))
    monkeypatch.setattr("app.core.task_runtime.agent_factory", agents)
    agent = agents.create(AgentCreate(name="Utility agent", system_prompt="Text only."))
    active = agents.set_status(agent.id, "active")
    assert active is not None
    runtime = TaskRuntime(tmp_path / "tasks.sqlite3")

    cases = [
        ("text.uppercase", "Jarvis", {"text": "JARVIS"}),
        ("text.lowercase", "JARVIS", {"text": "jarvis"}),
        ("text.trim", "  hello  ", {"text": "hello"}),
        ("text.slugify", "Hello, JARVIS World!", {"text": "hello-jarvis-world"}),
        ("text.line_count", "one\ntwo\nthree", {"line_count": 3}),
    ]
    for tool_id, input_text, expected in cases:
        task = runtime.create(TaskCreate(
            agent_id=active.id, tool_id=tool_id, input_text=input_text
        ))
        result = runtime.run(task.task_id)
        assert result is not None
        assert result.status == "succeeded"
        assert result.verified is True
        assert result.result == expected


def test_imported_skill_instructions_are_stored_as_inert_attributed_content(
    client: TestClient,
) -> None:
    skill_id = f"imported-skill-{uuid4().hex}"
    response = client.post(
        "/api/v1/skills",
        json={
            "skill_id": skill_id,
            "name": "Imported Research Workflow",
            "description": "A reusable research workflow imported from an external catalog.",
            "category": "research",
            "instructions": "1. Identify the question. 2. Compare reputable sources.",
            "source_url": "https://github.com/aicodedecode/awesome-muse-skills/blob/main/skills/example/SKILL.md",
            "source_license": "MIT",
        },
    )
    assert response.status_code == 201, response.text
    record = response.json()
    assert record["enabled"] is False
    assert record["runtime_tool_id"] is None
    assert record["instructions"].startswith("1. Identify")
    assert record["source_license"] == "MIT"

    assert client.post(f"/api/v1/skills/{skill_id}/enable").status_code == 200
    run = client.post(
        f"/api/v1/skills/{skill_id}/run",
        json={"agent_id": "not-used", "input_text": "Run imported instructions"},
    )
    assert run.status_code == 409
    assert "no approved built-in runtime handler" in run.json()["detail"]


def test_imported_skill_rejects_non_https_source(client: TestClient) -> None:
    response = client.post(
        "/api/v1/skills",
        json={
            "skill_id": f"unsafe-source-{uuid4().hex}",
            "name": "Unsafe Source",
            "description": "Must reject a non-HTTPS attribution URL.",
            "source_url": "javascript:alert(1)",
        },
    )
    assert response.status_code == 422


def test_import_skill_batch_registers_inert_attributed_skills(client: TestClient) -> None:
    response = client.post(
        "/api/v1/skills/import",
        json={
            "skills": [
                {
                    "skill_id": "imported-research-one",
                    "name": "Research Planner",
                    "description": "Creates a research plan.",
                    "category": "research",
                    "instructions": "Compare multiple reliable sources.",
                    "source_url": "https://example.org/skills/research",
                    "source_license": "MIT",
                },
                {
                    "skill_id": "imported-writing-two",
                    "name": "Writing Helper",
                    "description": "Suggests a writing workflow.",
                    "category": "productivity",
                    "instructions": "Draft, revise, and proofread.",
                    "source_url": "https://example.org/skills/writing",
                    "source_license": "Apache-2.0",
                },
            ]
        },
    )
    assert response.status_code == 201, response.text
    records = response.json()
    assert len(records) == 2
    assert all(record["enabled"] is False for record in records)
    assert all(record["runtime_tool_id"] is None for record in records)
    assert {record["source_license"] for record in records} == {"MIT", "Apache-2.0"}


def test_import_skill_batch_rejects_duplicate_ids_without_partial_import(
    client: TestClient,
) -> None:
    payload = {
        "skills": [
            {
                "skill_id": "duplicate-batch-item",
                "name": "First Skill",
                "description": "First duplicate.",
            },
            {
                "skill_id": "duplicate-batch-item",
                "name": "Second Skill",
                "description": "Second duplicate.",
            },
        ]
    }
    response = client.post("/api/v1/skills/import", json=payload)
    assert response.status_code == 422
    assert client.get("/api/v1/skills/duplicate-batch-item").status_code == 404


def test_import_skill_batch_rejects_existing_ids_without_partial_import(
    client: TestClient,
) -> None:
    _register_skill(client, "already-registered")
    response = client.post(
        "/api/v1/skills/import",
        json={
            "skills": [
                {
                    "skill_id": "fresh-skill",
                    "name": "Fresh Skill",
                    "description": "Would otherwise be imported.",
                },
                {
                    "skill_id": "already-registered",
                    "name": "Existing Skill",
                    "description": "Conflicts with existing registry entry.",
                },
            ]
        },
    )
    assert response.status_code == 409
    assert client.get("/api/v1/skills/fresh-skill").status_code == 404


def test_import_skill_batch_is_bounded(client: TestClient) -> None:
    too_many = [
        {
            "skill_id": f"batch-skill-{index}",
            "name": f"Batch Skill {index}",
            "description": "Bounded import test.",
        }
        for index in range(21)
    ]
    response = client.post("/api/v1/skills/import", json={"skills": too_many})
    assert response.status_code == 422


def test_skill_batch_import_rolls_back_on_cross_process_duplicate(tmp_path):
    from app.core.skill_registry import DuplicateSkillError, SkillRegistry
    from app.schemas.skill import SkillCreate

    database = str(tmp_path / "shared-skills.sqlite3")
    first_writer = SkillRegistry(database)
    second_writer = SkillRegistry(database)
    fresh = SkillCreate(
        skill_id="atomic-fresh",
        name="Fresh Skill",
        description="Must roll back if a later insert conflicts.",
    )
    existing = SkillCreate(
        skill_id="atomic-existing",
        name="Existing Skill",
        description="Inserted by another registry instance.",
    )
    second_writer.register(existing)

    with pytest.raises(DuplicateSkillError):
        first_writer.register_many([fresh, existing])

    reloaded = SkillRegistry(database)
    assert reloaded.get("atomic-fresh") is None
    assert reloaded.get("atomic-existing") is not None
