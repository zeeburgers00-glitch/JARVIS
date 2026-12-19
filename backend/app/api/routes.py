from fastapi import APIRouter

from app.api.agents import router as agents_router
from app.api.ai import router as ai_router
from app.api.automation import router as automation_router
from app.api.skills import router as skills_router
from app.api.workflows import router as workflows_router
from app.core.config import get_settings
from app.schemas.device import DeviceCapabilities, DeviceRegistration
from app.schemas.diagnostics import DiagnosticsReport

router = APIRouter()
router.include_router(ai_router)
router.include_router(automation_router)
router.include_router(agents_router)
router.include_router(skills_router)
router.include_router(workflows_router)


@router.get("/health", tags=["system"])
def health() -> dict[str, str]:
    return {"status": "ok"}


@router.get("/version", tags=["system"])
def version() -> dict[str, str]:
    settings = get_settings()
    return {"name": settings.app_name, "version": "0.1.0", "environment": settings.environment}


@router.post("/device/register", tags=["device"])
def register_device(payload: DeviceRegistration) -> dict[str, str]:
    # Phase 1 intentionally avoids persistent device identity or personal identifiers.
    return {"status": "accepted", "device_label": payload.device_label}


@router.get("/device/capabilities", tags=["device"])
def device_capabilities() -> DeviceCapabilities:
    # Client reports its own capabilities; server returns a conservative baseline.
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
    # Do not persist diagnostic payloads in Phase 1.
    return {"status": "received", "report_type": payload.report_type}
