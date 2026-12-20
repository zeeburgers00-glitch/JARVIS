from typing import Literal

from pydantic import BaseModel, Field

SkillCategory = Literal[
    "productivity", "research", "communication", "device", "developer", "utility"
]
SkillPermission = Literal[
    "network", "files_read", "files_write", "microphone", "camera", "notifications"
]
RuntimeTool = Literal[
    "text.word_count",
    "text.character_count",
    "text.uppercase",
    "text.lowercase",
    "text.trim",
    "text.slugify",
    "text.line_count",
]


class SkillCreate(BaseModel):
    skill_id: str = Field(min_length=2, max_length=64, pattern=r"^[a-z][a-z0-9-]*$")
    name: str = Field(min_length=2, max_length=80)
    description: str = Field(min_length=1, max_length=500)
    category: SkillCategory = "utility"
    version: str = Field(default="1.0.0", pattern=r"^\d+\.\d+\.\d+$")
    required_permissions: list[SkillPermission] = Field(default_factory=list, max_length=6)
    input_schema: dict[str, object] = Field(default_factory=dict)
    runtime_tool_id: RuntimeTool | None = None
    # Imported Agent Skills are stored as inert instructions; registration never executes them.
    instructions: str | None = Field(default=None, max_length=50000)
    source_url: str | None = Field(default=None, max_length=2048, pattern=r"^https://")
    source_license: str | None = Field(default=None, max_length=80)


class SkillRecord(SkillCreate):
    enabled: bool
    created_at: str


class SkillRunRequest(BaseModel):
    agent_id: str = Field(min_length=1, max_length=64)
    input_text: str = Field(min_length=1, max_length=12000)
