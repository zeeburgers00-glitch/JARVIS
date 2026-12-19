from fastapi import APIRouter, HTTPException, status

from app.core.automation_manager import automation_manager
from app.schemas.automation import AutomationPlan, AutomationPlanCreate

router = APIRouter(prefix="/automation/plans", tags=["user-authorized automation"])


@router.post("", response_model=AutomationPlan, status_code=status.HTTP_201_CREATED)
def create_plan(payload: AutomationPlanCreate) -> AutomationPlan:
    return automation_manager.create(payload)


@router.get("", response_model=list[AutomationPlan])
def list_plans() -> list[AutomationPlan]:
    return automation_manager.list()


@router.get("/{plan_id}", response_model=AutomationPlan)
def get_plan(plan_id: str) -> AutomationPlan:
    plan = automation_manager.get(plan_id)
    if plan is None:
        raise HTTPException(status_code=404, detail="Automation plan not found.")
    return plan


@router.post("/{plan_id}/approve", response_model=AutomationPlan)
def approve_plan(plan_id: str) -> AutomationPlan:
    plan = automation_manager.approve(plan_id)
    if plan is None:
        raise HTTPException(
            status_code=409,
            detail="Plan is missing, expired, or no longer awaiting approval.",
        )
    return plan


@router.post("/{plan_id}/cancel", response_model=AutomationPlan)
def cancel_plan(plan_id: str) -> AutomationPlan:
    plan = automation_manager.cancel(plan_id)
    if plan is None:
        raise HTTPException(status_code=404, detail="Active automation plan not found.")
    return plan
