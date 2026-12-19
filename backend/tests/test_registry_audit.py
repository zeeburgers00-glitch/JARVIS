from app.core.agent_factory import AgentFactory
from app.core.skill_registry import SkillRegistry
from app.schemas.agent import AgentCreate
from app.schemas.skill import SkillCreate


def test_registry_changes_write_metadata_only_audit_events(tmp_path) -> None:
    database = tmp_path / "registries.sqlite3"
    agents = AgentFactory(str(database))
    skills = SkillRegistry(str(database))

    agent = agents.create(
        AgentCreate(
            name="Audited Agent",
            system_prompt="Summarize supplied material.",
            task_type="summarization",
        )
    )
    agents.set_status(agent.id, "paused")
    agents.delete(agent.id)

    skill = skills.register(
        SkillCreate(
            skill_id="audited-skill",
            name="Audited Skill",
            description="A declarative skill for audit coverage.",
            required_permissions=["network"],
        )
    )
    skills.set_enabled(skill.skill_id, True)
    skills.set_enabled(skill.skill_id, False)
    skills.delete(skill.skill_id)

    events = agents._store.list_audit_events(limit=50)
    actions = [
        (event["resource_type"], event["action"], event["resource_id"])
        for event in reversed(events)
    ]

    assert actions == [
        ("agents", "created", agent.id),
        ("agents", "updated", agent.id),
        ("agents", "deleted", agent.id),
        ("skills", "created", skill.skill_id),
        ("skills", "updated", skill.skill_id),
        ("skills", "updated", skill.skill_id),
        ("skills", "deleted", skill.skill_id),
    ]
    assert all(event["actor"] == "local_api_unverified" for event in events)
    assert all(set(event) == {
        "event_id", "occurred_at", "actor", "action", "resource_type", "resource_id"
    } for event in events)
    assert len(agents._store.list_audit_events(limit=0)) == 1
    assert len(agents._store.list_audit_events(limit=1000)) == 7
