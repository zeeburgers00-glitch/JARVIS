from datetime import UTC, datetime, timedelta
from typing import Literal

from pydantic import BaseModel, Field, field_validator

AutomationAction = Literal[
    "open_wifi_settings",
    "open_bluetooth_settings",
    "open_display_settings",
    "open_sound_settings",
    "open_app_settings",
    "open_notification_settings",
    "speak_text",
]
AutomationStatus = Literal["pending_approval", "approved", "cancelled"]


class AutomationPlanCreate(BaseModel):
    action: AutomationAction
    summary: str = Field(min_length=3, max_length=240)
    payload: dict[str, str] = Field(default_factory=dict, max_length=8)

    @field_validator("payload")
    @classmethod
    def validate_payload(cls, value: dict[str, str]) -> dict[str, str]:
        if any(len(key) > 40 or len(item) > 500 for key, item in value.items()):
            raise ValueError("Automation payload fields exceed the allowed size.")
        if any(not key.replace("_", "").isalnum() for key in value):
            raise ValueError("Automation payload keys must be simple identifiers.")
        return value


class AutomationPlan(AutomationPlanCreate):
    plan_id: str
    status: AutomationStatus
    created_at: str
    expires_at: str


def plan_expiry() -> datetime:
    return datetime.now(UTC) + timedelta(minutes=15)
