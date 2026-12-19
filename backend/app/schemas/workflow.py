from typing import Literal

from pydantic import BaseModel, Field, model_validator

WorkflowStatus = Literal["draft", "validated"]
WorkflowTool = Literal["text.word_count", "text.character_count"]


class WorkflowStepCreate(BaseModel):
    step_id: str = Field(min_length=2, max_length=40, pattern=r"^[a-z][a-z0-9_-]*$")
    agent_id: str = Field(min_length=1, max_length=64)
    tool_id: WorkflowTool = "text.word_count"
    input_text: str = Field(default="", max_length=12000)
    skill_ids: list[str] = Field(default_factory=list, max_length=20)
    depends_on: list[str] = Field(default_factory=list, max_length=20)


class WorkflowCreate(BaseModel):
    name: str = Field(min_length=2, max_length=100)
    description: str = Field(default="", max_length=500)
    steps: list[WorkflowStepCreate] = Field(min_length=1, max_length=20)

    @model_validator(mode="after")
    def validate_graph_shape(self) -> "WorkflowCreate":
        ids = [step.step_id for step in self.steps]
        if len(ids) != len(set(ids)):
            raise ValueError("Workflow step IDs must be unique.")
        known = set(ids)
        for step in self.steps:
            if step.step_id in step.depends_on:
                raise ValueError("A workflow step cannot depend on itself.")
            if len(step.depends_on) != len(set(step.depends_on)):
                raise ValueError("Dependencies must be unique per step.")
            if len(step.skill_ids) != len(set(step.skill_ids)):
                raise ValueError("Skill IDs must be unique per step.")
            if not set(step.depends_on).issubset(known):
                raise ValueError("Every dependency must reference a workflow step.")
        return self


class WorkflowRecord(WorkflowCreate):
    workflow_id: str
    status: WorkflowStatus
    created_at: str
    validation_errors: list[str] = Field(default_factory=list)
