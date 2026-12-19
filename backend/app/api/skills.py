from fastapi import APIRouter, HTTPException, status

from app.core.permission_review import (
    SkillPermissionReview,
    build_skill_permission_review,
)
from app.core.skill_registry import DuplicateSkillError, skill_registry
from app.schemas.skill import SkillCreate, SkillRecord

router = APIRouter(prefix="/skills", tags=["skills"])


@router.post("", response_model=SkillRecord, status_code=status.HTTP_201_CREATED)
def register_skill(payload: SkillCreate) -> SkillRecord:
    try:
        return skill_registry.register(payload)
    except DuplicateSkillError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc


@router.get("", response_model=list[SkillRecord])
def list_skills() -> list[SkillRecord]:
    return skill_registry.list()


@router.get("/{skill_id}/permissions", response_model=SkillPermissionReview)
def review_skill_permissions(skill_id: str) -> SkillPermissionReview:
    skill = skill_registry.get(skill_id)
    if skill is None:
        raise HTTPException(status_code=404, detail="Skill not found.")
    return build_skill_permission_review(skill)


@router.get("/{skill_id}", response_model=SkillRecord)
def get_skill(skill_id: str) -> SkillRecord:
    skill = skill_registry.get(skill_id)
    if skill is None:
        raise HTTPException(status_code=404, detail="Skill not found.")
    return skill


@router.post("/{skill_id}/enable", response_model=SkillRecord)
def enable_skill(skill_id: str) -> SkillRecord:
    skill = skill_registry.set_enabled(skill_id, True)
    if skill is None:
        raise HTTPException(status_code=404, detail="Skill not found.")
    return skill


@router.post("/{skill_id}/disable", response_model=SkillRecord)
def disable_skill(skill_id: str) -> SkillRecord:
    skill = skill_registry.set_enabled(skill_id, False)
    if skill is None:
        raise HTTPException(status_code=404, detail="Skill not found.")
    return skill


@router.delete("/{skill_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_skill(skill_id: str) -> None:
    skill = skill_registry.get(skill_id)
    if skill is None:
        raise HTTPException(status_code=404, detail="Skill not found.")
    if skill.enabled:
        raise HTTPException(status_code=409, detail="Disable the skill before deleting it.")
    skill_registry.delete(skill_id)
