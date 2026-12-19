from fastapi import APIRouter, HTTPException, Response, status

from app.core.workflow_executor import workflow_executor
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


@router.post("/{workflow_id}/run")
def run_workflow(workflow_id: str) -> dict[str, object]:
    try:
        result = workflow_executor.run(workflow_id)
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc
    if result is None:
        raise HTTPException(status_code=404, detail="Workflow not found.")
    return result


@router.delete("/{workflow_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_workflow(workflow_id: str) -> Response:
    deleted = workflow_orchestrator.delete(workflow_id)
    if not deleted:
        raise HTTPException(status_code=404, detail="Workflow not found.")
    return Response(status_code=status.HTTP_204_NO_CONTENT)
