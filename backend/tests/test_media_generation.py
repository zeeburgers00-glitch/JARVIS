import json

import pytest

from pydantic import ValidationError

from app.core.config import Settings
from app.core.media_generation import (
    MediaGenerationError,
    _local_comfyui_url,
    load_workflow,
)
from app.schemas.media import MediaGenerationRequest


def test_local_comfyui_is_disabled_by_default():
    with pytest.raises(MediaGenerationError, match="disabled"):
        _local_comfyui_url(Settings())


def test_comfyui_bridge_rejects_non_loopback_hosts():
    settings = Settings(comfyui_enabled=True, comfyui_base_url="http://example.com:8188")
    with pytest.raises(MediaGenerationError, match="loopback"):
        _local_comfyui_url(settings)


def test_workflow_prompt_placeholder_is_replaced(tmp_path):
    workflow_path = tmp_path / "image-api.json"
    workflow_path.write_text(json.dumps({
        "1": {"class_type": "CLIPTextEncode", "inputs": {"text": "__JARVIS_PROMPT__"}}
    }), encoding="utf-8")
    settings = Settings(comfyui_enabled=True, comfyui_image_workflow_path=str(workflow_path))
    workflow = load_workflow(settings, "image", "A cinematic blue orb")
    assert workflow["1"]["inputs"]["text"] == "A cinematic blue orb"


def test_workflow_without_prompt_placeholder_is_rejected(tmp_path):
    workflow_path = tmp_path / "image-api.json"
    workflow_path.write_text(json.dumps({"1": {"inputs": {"text": "fixed"}}}), encoding="utf-8")
    settings = Settings(comfyui_enabled=True, comfyui_image_workflow_path=str(workflow_path))
    with pytest.raises(MediaGenerationError, match="placeholder"):
        load_workflow(settings, "image", "Make an image")


def test_video_workflow_is_separate_from_image_workflow(tmp_path):
    image = tmp_path / "image.json"
    video = tmp_path / "video.json"
    image.write_text(json.dumps({"1": "__JARVIS_PROMPT__"}), encoding="utf-8")
    video.write_text(json.dumps({"2": "__JARVIS_PROMPT__"}), encoding="utf-8")
    settings = Settings(
        comfyui_enabled=True,
        comfyui_image_workflow_path=str(image),
        comfyui_video_workflow_path=str(video),
    )
    assert "1" in load_workflow(settings, "image", "still")
    assert "2" in load_workflow(settings, "video", "motion")


def test_media_request_limits_prompt_length():
    with pytest.raises(ValidationError):
        MediaGenerationRequest(media_type="image", prompt="x" * 4001)
