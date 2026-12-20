from fastapi import APIRouter

from app.core.assistant_preferences import preferences_store
from app.schemas.preferences import AssistantPreferences

router = APIRouter(prefix="/settings/assistant", tags=["assistant settings"])


@router.get("/persona", response_model=AssistantPreferences)
def get_assistant_persona() -> AssistantPreferences:
    return preferences_store.get()


@router.put("/persona", response_model=AssistantPreferences)
def update_assistant_persona(payload: AssistantPreferences) -> AssistantPreferences:
    return preferences_store.update(payload)
