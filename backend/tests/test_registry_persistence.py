import os
import stat

import pytest

from app.core.agent_factory import AgentFactory
from app.core.skill_registry import SkillRegistry
from app.schemas.agent import AgentCreate
from app.schemas.skill import SkillCreate


def test_agent_registry_survives_factory_restart(tmp_path) -> None:
    database = tmp_path / "registries.sqlite3"
    factory = AgentFactory(str(database))
    created = factory.create(
        AgentCreate(
            name="Persistent Researcher",
            system_prompt="Summarize provided sources.",
            task_type="summarization",
        )
    )
    factory.set_status(created.id, "paused")

    restored = AgentFactory(str(database))
    record = restored.get(created.id)

    assert record is not None
    assert record.name == "Persistent Researcher"
    assert record.status == "paused"


def test_skill_registry_survives_registry_restart(tmp_path) -> None:
    database = tmp_path / "registries.sqlite3"
    registry = SkillRegistry(str(database))
    created = registry.register(
        SkillCreate(
            skill_id="persistent-search",
            name="Persistent Search",
            description="Stores a declarative search skill manifest.",
            category="research",
            required_permissions=["network"],
        )
    )
    registry.set_enabled(created.skill_id, True)

    restored = SkillRegistry(str(database))
    record = restored.get(created.skill_id)

    assert record is not None
    assert record.name == "Persistent Search"
    assert record.enabled is True
    assert record.required_permissions == ["network"]

@pytest.mark.skipif(os.name != "posix", reason="POSIX file permissions only")
def test_registry_database_is_owner_only(tmp_path) -> None:
    database = tmp_path / "private.sqlite3"
    AgentFactory(str(database))
    assert stat.S_IMODE(database.stat().st_mode) == 0o600
