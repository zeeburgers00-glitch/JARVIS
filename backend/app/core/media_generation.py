import json
from pathlib import Path
from urllib.parse import urlparse

import httpx

from app.core.config import Settings
from app.schemas.media import (
    MediaGenerationAccepted,
    MediaGenerationRequest,
    MediaGenerationStatus,
    MediaOutput,
)


class MediaGenerationError(ValueError):
    """A local media-generation request could not be safely completed."""


def _local_comfyui_url(settings: Settings) -> str:
    if not settings.comfyui_enabled:
        raise MediaGenerationError("Local ComfyUI is disabled in backend configuration.")
    parsed = urlparse(settings.comfyui_base_url)
    if parsed.scheme != "http" or parsed.hostname not in {"127.0.0.1", "localhost", "::1"}:
        raise MediaGenerationError("ComfyUI must use an HTTP loopback URL (localhost) for this local-only bridge.")
    if parsed.username or parsed.password or parsed.query or parsed.fragment:
        raise MediaGenerationError("ComfyUI base URL must not contain credentials, query parameters, or fragments.")
    return settings.comfyui_base_url.rstrip("/")


def _workflow_path(settings: Settings, media_type: str) -> str | None:
    return (
        settings.comfyui_image_workflow_path
        if media_type == "image"
        else settings.comfyui_video_workflow_path
    )


def _inject_prompt(value: object, prompt: str) -> tuple[object, bool]:
    found = False
    if isinstance(value, dict):
        result = {}
        for key, child in value.items():
            replaced, child_found = _inject_prompt(child, prompt)
            result[key] = replaced
            found = found or child_found
        return result, found
    if isinstance(value, list):
        result = []
        for child in value:
            replaced, child_found = _inject_prompt(child, prompt)
            result.append(replaced)
            found = found or child_found
        return result, found
    if isinstance(value, str) and value == "__JARVIS_PROMPT__":
        return prompt, True
    return value, False


def load_workflow(settings: Settings, media_type: str, prompt: str) -> dict[str, object]:
    configured_path = _workflow_path(settings, media_type)
    if not configured_path:
        raise MediaGenerationError(f"No local ComfyUI {media_type} workflow is configured.")
    path = Path(configured_path).expanduser()
    try:
        workflow = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise MediaGenerationError(f"Could not read the configured {media_type} workflow JSON.") from exc
    if not isinstance(workflow, dict):
        raise MediaGenerationError("ComfyUI workflow must be a JSON object in API format.")
    workflow, found = _inject_prompt(workflow, prompt)
    if not found:
        raise MediaGenerationError("Workflow must contain the exact __JARVIS_PROMPT__ placeholder in its positive prompt node.")
    return workflow


async def submit_generation(
    settings: Settings,
    payload: MediaGenerationRequest,
) -> MediaGenerationAccepted:
    base_url = _local_comfyui_url(settings)
    workflow = load_workflow(settings, payload.media_type, payload.prompt)
    try:
        async with httpx.AsyncClient(timeout=30.0) as client:
            response = await client.post(f"{base_url}/prompt", json={"prompt": workflow})
            response.raise_for_status()
            data = response.json()
    except (httpx.HTTPError, ValueError) as exc:
        raise MediaGenerationError("ComfyUI did not accept the generation request. Check that the local server is running.") from exc
    prompt_id = data.get("prompt_id") if isinstance(data, dict) else None
    if not isinstance(prompt_id, str) or not prompt_id:
        raise MediaGenerationError("ComfyUI returned no prompt ID.")
    return MediaGenerationAccepted(
        provider="comfyui",
        media_type=payload.media_type,
        prompt_id=prompt_id,
        status="queued",
    )


async def get_generation_status(settings: Settings, prompt_id: str) -> MediaGenerationStatus:
    base_url = _local_comfyui_url(settings)
    try:
        async with httpx.AsyncClient(timeout=15.0) as client:
            response = await client.get(f"{base_url}/history/{prompt_id}")
            response.raise_for_status()
            data = response.json()
    except (httpx.HTTPError, ValueError) as exc:
        raise MediaGenerationError("Could not read generation status from local ComfyUI.") from exc

    entry = data.get(prompt_id) if isinstance(data, dict) else None
    if not isinstance(entry, dict):
        return MediaGenerationStatus(provider="comfyui", prompt_id=prompt_id, status="unknown")
    outputs: list[MediaOutput] = []
    for node in (entry.get("outputs") or {}).values():
        if not isinstance(node, dict):
            continue
        for key in ("images", "gifs", "videos"):
            for item in node.get(key, []) or []:
                if isinstance(item, dict) and isinstance(item.get("filename"), str):
                    outputs.append(MediaOutput(
                        filename=item["filename"],
                        subfolder=str(item.get("subfolder", "")),
                        media_type=str(item.get("type", "output")),
                    ))
    return MediaGenerationStatus(
        provider="comfyui",
        prompt_id=prompt_id,
        status="completed" if entry.get("outputs") else "running",
        outputs=outputs,
    )
