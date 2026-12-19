from datetime import UTC, datetime, timedelta
from typing import Literal

from pydantic import BaseModel, Field, field_validator, model_validator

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

    @model_validator(mode="after")
    def validate_action_payload(self) -> "AutomationPlanCreate":
        if self.action == "speak_text":
            if set(self.payload) != {"text"} or not self.payload["text"].strip():
                raise ValueError("speak_text requires exactly one non-empty text field.")
        elif self.payload:
            raise ValueError("This settings action does not accept a payload.")
        return self


class AutomationPlan(AutomationPlanCreate):
    plan_id: str
    status: AutomationStatus
    created_at: str
    expires_at: str


def plan_expiry() -> datetime:
    return datetime.now(UTC) + timedelta(minutes=15)


class AutomationApproval(BaseModel):
    approval_token: str = Field(min_length=32, max_length=128)


class AutomationPlanCreated(AutomationPlan):
    approval_token: str
