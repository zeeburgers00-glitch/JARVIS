from fastapi import APIRouter, HTTPException

from app.core.config import get_settings
from app.core.media_generation import (
    MediaGenerationError,
    get_generation_status,
    submit_generation,
)
from app.schemas.media import (
    MediaGenerationAccepted,
    MediaGenerationRequest,
    MediaGenerationStatus,
)

router = APIRouter(prefix="/media", tags=["image and video generation"])


@router.post("/generate", response_model=MediaGenerationAccepted)
async def generate_media(payload: MediaGenerationRequest) -> MediaGenerationAccepted:
    try:
        return await submit_generation(get_settings(), payload)
    except MediaGenerationError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc


@router.get("/generations/{prompt_id}", response_model=MediaGenerationStatus)
async def media_generation_status(prompt_id: str) -> MediaGenerationStatus:
    if len(prompt_id) > 128 or not prompt_id.replace("-", "").replace("_", "").isalnum():
        raise HTTPException(status_code=422, detail="Invalid ComfyUI prompt ID.")
    try:
        return await get_generation_status(get_settings(), prompt_id)
    except MediaGenerationError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc
