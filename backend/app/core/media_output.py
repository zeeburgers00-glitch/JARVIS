from pathlib import PurePosixPath

import httpx

from app.core.config import Settings
from app.core.media_generation import MediaGenerationError, _local_comfyui_url

MAX_MEDIA_OUTPUT_BYTES = 50 * 1024 * 1024
ALLOWED_MEDIA_TYPES = {
    "image/jpeg",
    "image/png",
    "image/webp",
    "image/gif",
    "video/mp4",
    "video/webm",
}


class MediaOutputError(ValueError):
    """A requested ComfyUI output reference is invalid or unsupported."""


def validate_media_reference(filename: str, subfolder: str, output_type: str) -> None:
    if (
        not filename
        or len(filename) > 255
        or filename in {".", ".."}
        or "/" in filename
        or "\\\\" in filename
        or any(ord(char) < 32 for char in filename)
    ):
        raise MediaOutputError("Invalid media filename.")
    folder = PurePosixPath(subfolder)
    if (
        len(subfolder) > 512
        or "\\\\" in subfolder
        or folder.is_absolute()
        or any(part in {".", ".."} for part in folder.parts)
        or any(ord(char) < 32 for char in subfolder)
    ):
        raise MediaOutputError("Invalid media subfolder.")
    if output_type not in {"output", "temp"}:
        raise MediaOutputError("Media type must be output or temp.")


async def fetch_media_output(
    settings: Settings,
    filename: str,
    subfolder: str = "",
    output_type: str = "output",
) -> tuple[bytes, str]:
    validate_media_reference(filename, subfolder, output_type)
    base_url = _local_comfyui_url(settings)
    try:
        async with httpx.AsyncClient(timeout=60.0) as client:
            response = await client.get(
                f"{base_url}/view",
                params={"filename": filename, "subfolder": subfolder, "type": output_type},
            )
            response.raise_for_status()
    except httpx.HTTPError as exc:
        raise MediaGenerationError(
            "Could not retrieve the generated file from local ComfyUI."
        ) from exc

    content_type = response.headers.get("content-type", "").split(";", 1)[0].lower()
    if content_type not in ALLOWED_MEDIA_TYPES:
        raise MediaOutputError("ComfyUI returned an unsupported media content type.")
    if len(response.content) > MAX_MEDIA_OUTPUT_BYTES:
        raise MediaOutputError("Generated media exceeds the 50 MiB preview limit.")
    return response.content, content_type
