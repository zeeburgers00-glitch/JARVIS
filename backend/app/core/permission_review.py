from typing import Literal

from pydantic import BaseModel

from app.schemas.skill import SkillPermission, SkillRecord

PermissionRisk = Literal["low", "medium", "high"]


class PermissionReviewItem(BaseModel):
    permission: SkillPermission
    risk_level: PermissionRisk
    requires_explicit_approval: bool = True
    description: str


class SkillPermissionReview(BaseModel):
    skill_id: str
    enabled: bool
    requested_permissions: list[PermissionReviewItem]
    review_required: bool
    execution_allowed: Literal[False] = False
    note: str = (
        "This is a review summary only. No permission is granted and skill execution "
        "is disabled."
    )


_PERMISSION_DETAILS: dict[SkillPermission, tuple[PermissionRisk, str]] = {
    "network": ("medium", "May communicate with remote services or send data over a network."),
    "files_read": ("medium", "May read user-selected files; access must be scoped to approved paths."),
    "files_write": ("high", "May modify or create files and requires per-action user approval."),
    "microphone": ("high", "May capture audio and requires a visible, user-initiated session."),
    "camera": ("high", "May capture images or video and requires a visible, user-initiated session."),
    "notifications": ("low", "May display notifications; notification content should avoid sensitive data."),
}


def build_skill_permission_review(skill: SkillRecord) -> SkillPermissionReview:
    """Describe declared permissions without granting them or enabling execution."""
    requested = [
        PermissionReviewItem(
            permission=permission,
            risk_level=_PERMISSION_DETAILS[permission][0],
            description=_PERMISSION_DETAILS[permission][1],
        )
        for permission in skill.required_permissions
    ]
    return SkillPermissionReview(
        skill_id=skill.skill_id,
        enabled=skill.enabled,
        requested_permissions=requested,
        review_required=bool(requested),
    )
