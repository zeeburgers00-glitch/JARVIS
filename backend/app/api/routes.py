from fastapi import APIRouter, HTTPException, status

from app.api.agents import router as agents_router
from app.api.ai import router as ai_router
from app.api.automation import router as automation_router
from app.api.skills import router as skills_router
from app.api.workflows import router as workflows_router
from app.core.config import get_settings
from app.core.device_registry import DeviceRegistry
from app.schemas.device import (
    DeviceCapabilities,
    DeviceRegistration,
    RegisteredDevice,
)
from app.schemas.diagnostics import DiagnosticsReport

router = APIRouter()
router.include_router(ai_router)
router.include_router(automation_router)
router.include_router(agents_router)
router.include_router(skills_router)
router.include_router(workflows_router)

device_registry = DeviceRegistry(get_settings().registry_db_path)


@router.get("/health", tags=["system"])
def health() -> dict[str, str]:
    return {"status": "ok"}


@router.get("/version", tags=["system"])
def version() -> dict[str, str]:
    settings = get_settings()
    return {"name": settings.app_name, "version": "0.1.0", "environment": settings.environment}


@router.post(
    "/device/register",
    tags=["device"],
    response_model=RegisteredDevice,
)
def register_device(payload: DeviceRegistration) -> RegisteredDevice:
    return device_registry.register(payload)


@router.get(
    "/device/registered",
    tags=["device"],
    response_model=list[RegisteredDevice],
)
def list_registered_devices() -> list[RegisteredDevice]:
    return device_registry.list()


@router.delete(
    "/device/register/{device_id}",
    tags=["device"],
    status_code=status.HTTP_204_NO_CONTENT,
)
def forget_device(device_id: str) -> None:
    from uuid import UUID

    try:
        parsed_id = UUID(device_id)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail="Invalid device ID.") from exc
    if not device_registry.delete(parsed_id):
        raise HTTPException(status_code=404, detail="Device registration not found.")


@router.get("/device/capabilities", tags=["device"])
def device_capabilities() -> DeviceCapabilities:
    return DeviceCapabilities(
        supported_modes=["lite", "standard"],
        cloud_models_enabled=False,
        local_inference_supported=True,
    )


@router.get("/config", tags=["system"])
def public_config() -> dict[str, object]:
    return {"api_version": "v1", "features": {"diagnostics": True, "agent_execution": False}}


@router.post("/diagnostics", tags=["diagnostics"])
def diagnostics(payload: DiagnosticsReport) -> dict[str, str]:
    return {"status": "received", "report_type": payload.report_type}
