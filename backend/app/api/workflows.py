from fastapi import APIRouter, HTTPException, status

from app.core.workflow_orchestrator import workflow_orchestrator
from app.schemas.workflow import WorkflowCreate, WorkflowRecord

router = APIRouter(prefix="/workflows", tags=["multi-agent workflows"])


@router.post("", response_model=WorkflowRecord, status_code=status.HTTP_201_CREATED)
def create_workflow(payload: WorkflowCreate) -> WorkflowRecord:
    return workflow_orchestrator.create(payload)


@router.get("", response_model=list[WorkflowRecord])
def list_workflows() -> list[WorkflowRecord]:
    return workflow_orchestrator.list()


@router.get("/{workflow_id}", response_model=WorkflowRecord)
def get_workflow(workflow_id: str) -> WorkflowRecord:
    workflow = workflow_orchestrator.get(workflow_id)
    if workflow is None:
        raise HTTPException(status_code=404, detail="Workflow not found.")
    return workflow


@router.post("/{workflow_id}/validate", response_model=WorkflowRecord)
def validate_workflow(workflow_id: str) -> WorkflowRecord:
    workflow = workflow_orchestrator.revalidate(workflow_id)
    if workflow is None:
        raise HTTPException(status_code=404, detail="Workflow not found.")
    return workflow
