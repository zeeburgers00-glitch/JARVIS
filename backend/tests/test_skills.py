from importlib import import_module

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

skills_api = import_module("app.api.skills")


@pytest.fixture
def client(monkeypatch: pytest.MonkeyPatch) -> TestClient:
    """Build a fresh test app with an isolated skills registry."""
    from app.core.skill_registry import SkillRegistry

    monkeypatch.setattr(skills_api, "skill_registry", SkillRegistry())
    test_app = FastAPI()
    test_app.include_router(skills_api.router, prefix="/api/v1")
    return TestClient(test_app)


def _register_skill(client: TestClient, skill_id: str = "web-search") -> dict:
    response = client.post(
        "/api/v1/skills",
        json={
            "skill_id": skill_id,
            "name": "Web Search",
            "description": "Searches approved public information sources.",
            "category": "research",
            "required_permissions": ["network"],
            "input_schema": {"type": "object", "properties": {"query": {"type": "string"}}},
        },
    )
    assert response.status_code == 201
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
    skill = _register_skill(client, "calendar-helper")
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
    _register_skill(client, "duplicate-skill")
    duplicate = client.post(
        "/api/v1/skills",
        json={
            "skill_id": "duplicate-skill",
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
            "skill_id": "bad-permission",
            "name": "Bad Permission",
            "description": "Must reject unknown permissions",
            "required_permissions": ["root_access"],
        },
    )
    assert invalid.status_code == 422
