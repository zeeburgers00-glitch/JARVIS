from importlib import import_module
from uuid import uuid4

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

skills_api = import_module("app.api.skills")


@pytest.fixture
def client(monkeypatch: pytest.MonkeyPatch, tmp_path) -> TestClient:
    """Build a test app with an isolated persistent registry."""
    from app.core.skill_registry import SkillRegistry

    monkeypatch.setattr(
        skills_api, "skill_registry", SkillRegistry(str(tmp_path / "skills.sqlite3"))
    )
    test_app = FastAPI()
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
