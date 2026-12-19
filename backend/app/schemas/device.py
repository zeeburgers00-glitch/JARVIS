from uuid import UUID

from pydantic import BaseModel, Field


class DeviceRegistration(BaseModel):
    device_id: UUID
    device_label: str = Field(default="Android device", min_length=1, max_length=80)
    android_api_level: int | None = Field(default=None, ge=23, le=100)
    app_version: str = Field(default="0.2.0", min_length=1, max_length=30)


class RegisteredDevice(DeviceRegistration):
    created_at: str
    last_seen_at: str


class DeviceCapabilities(BaseModel):
    supported_modes: list[str]
    cloud_models_enabled: bool
    local_inference_supported: bool
