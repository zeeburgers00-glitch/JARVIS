from fastapi import APIRouter, HTTPException, Query, status

from app.core.task_runtime import task_runtime
from app.schemas.task import TaskCreate, TaskRecord

router = APIRouter(prefix="/tasks", tags=["agent tasks"])


@router.post("", response_model=TaskRecord, status_code=status.HTTP_201_CREATED)
def create_task(payload: TaskCreate) -> TaskRecord:
    try:
        return task_runtime.create(payload)
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc


@router.get("", response_model=list[TaskRecord])
def list_tasks(limit: int = Query(default=50, ge=1, le=200)) -> list[TaskRecord]:
    return task_runtime.list(limit)


@router.get("/{task_id}", response_model=TaskRecord)
def get_task(task_id: str) -> TaskRecord:
    task = task_runtime.get(task_id)
    if task is None:
        raise HTTPException(status_code=404, detail="Task not found.")
    return task


@router.post("/{task_id}/run", response_model=TaskRecord)
def run_task(task_id: str) -> TaskRecord:
    try:
        task = task_runtime.run(task_id)
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc
    if task is None:
        raise HTTPException(status_code=404, detail="Task not found.")
    return task


@router.post("/{task_id}/cancel", response_model=TaskRecord)
def cancel_task(task_id: str) -> TaskRecord:
    try:
        task = task_runtime.cancel(task_id)
    except ValueError as exc:
        raise HTTPException(status_code=409, detail=str(exc)) from exc
    if task is None:
        raise HTTPException(status_code=404, detail="Task not found.")
    return task
