from uuid import UUID

from fastapi import APIRouter, HTTPException, status

from app.api.agent_loop import router as agent_loop_router
from app.api.agent_runs import router as agent_runs_router
from app.api.agents import router as agents_router
from app.api.ai import router as ai_router
from app.api.assessments import router as assessments_router
from app.api.automation import router as automation_router
from app.api.brain import router as brain_router
from app.api.business import router as business_router
from app.api.knowledge import router as knowledge_router
from app.api.learning import router as learning_router
from app.api.memory import router as memory_router
from app.api.skills import router as skills_router
from app.api.task_chains import router as task_chains_router
from app.api.tasks import router as tasks_router
from app.api.tools import router as tools_router
from app.api.trading import router as trading_router
from app.api.whatsapp import router as whatsapp_router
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
router.include_router(business_router)
router.include_router(brain_router)
router.include_router(agents_router)
router.include_router(agent_runs_router)
router.include_router(agent_loop_router)
router.include_router(skills_router)
router.include_router(workflows_router)
router.include_router(tasks_router)
router.include_router(task_chains_router)
router.include_router(tools_router)
router.include_router(trading_router)
router.include_router(learning_router)
router.include_router(assessments_router)
router.include_router(memory_router)
router.include_router(knowledge_router)
router.include_router(whatsapp_router)

device_registry = DeviceRegistry(get_settings().registry_db_path)


@router.get("/health", tags=["system"])
def health() -> dict[str, str]:
    return {"status": "ok"}


@router.get("/version", tags=["system"])
def version() -> dict[str, str]:
    settings = get_settings()
    return {
        "name": settings.app_name,
        "version": settings.app_version,
        "environment": settings.environment,
    }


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
def forget_device(device_id: UUID) -> None:
    if not device_registry.delete(device_id):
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
    return {
        "api_version": "v1",
        "features": {
            "diagnostics": True,
            "agent_execution": True,
            "bounded_tool_gateway": True,
            "external_actions": False,
            "device_control": False,
        },
    }


@router.post("/diagnostics", tags=["diagnostics"])
def diagnostics(payload: DiagnosticsReport) -> dict[str, str]:
    return {"status": "received", "report_type": payload.report_type}
