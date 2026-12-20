import pytest

from app.core.config import Settings
from app.core.media_generation import MediaGenerationError
from app.core.media_output import (
    ALLOWED_MEDIA_TYPES,
    MAX_MEDIA_OUTPUT_BYTES,
    MediaOutputError,
    fetch_media_output,
    validate_media_reference,
)


@pytest.mark.parametrize(
    ("filename", "subfolder", "output_type"),
    [
        ("../secret.png", "", "output"),
        ("nested/file.png", "", "output"),
        ("image.png", "../private", "output"),
        ("image.png", "/absolute", "output"),
        ("image.png", "", "input"),
        ("", "", "output"),
    ],
)
def test_media_reference_rejects_unsafe_values(filename, subfolder, output_type):
    with pytest.raises(MediaOutputError):
        validate_media_reference(filename, subfolder, output_type)


def test_media_reference_accepts_nested_output_folder():
    validate_media_reference("render.png", "jarvis/session-1", "output")


def test_media_preview_limits_and_content_allowlist_are_explicit():
    assert MAX_MEDIA_OUTPUT_BYTES == 50 * 1024 * 1024
    assert "image/png" in ALLOWED_MEDIA_TYPES
    assert "video/mp4" in ALLOWED_MEDIA_TYPES


@pytest.mark.anyio
async def test_media_output_requires_local_comfyui():
    with pytest.raises(MediaGenerationError, match="disabled"):
        await fetch_media_output(Settings(), "render.png")
