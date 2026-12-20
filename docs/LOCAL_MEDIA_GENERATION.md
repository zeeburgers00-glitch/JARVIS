# Local Image & Video Generation

JARVIS includes an optional bridge to [ComfyUI](https://github.com/Comfy-Org/ComfyUI), an open-source node-based image/video generation UI and API.

## What is included

- Android Image & Video Studio sends a prompt to the backend.
- FastAPI accepts only a media type and prompt; clients cannot submit arbitrary workflow JSON.
- The backend loads owner-configured workflow files and replaces only the exact `__JARVIS_PROMPT__` placeholder.
- The bridge calls a ComfyUI server bound to loopback only (`127.0.0.1`, `localhost`, or `::1`).
- The app can poll a generation ID and display output filenames; the generated media remains in ComfyUI's configured output folder.
- The authenticated backend can proxy a generated image/video using `GET /api/v1/media/output?filename=...`. The proxy accepts only safe output references, serves a small media MIME allowlist, and limits previews to 50 MiB.

## Setup

1. Install ComfyUI from its official repository: https://github.com/Comfy-Org/ComfyUI
2. Start it on the same PC as the JARVIS backend, bound to loopback (normally `127.0.0.1:8188`).
3. Install/download a compatible image checkpoint in ComfyUI. Create an image workflow, export it in **API format**, and replace the positive text prompt node's text with the exact string `__JARVIS_PROMPT__`.
4. Save the API workflow as `backend/workflows/jarvis-image-api.json`.
5. For video, install a compatible ComfyUI video workflow/model. The [LTX-Video ComfyUI integration](https://github.com/Lightricks/ComfyUI-LTXVideo) is one open-source starting point. Export a separate API-format workflow and put `__JARVIS_PROMPT__` in its positive prompt node. Save it as `backend/workflows/jarvis-video-api.json`.
6. Copy the relevant optional values from `backend/.env.example` into the ignored `backend/.env` file:

```dotenv
JARVIS_COMFYUI_ENABLED=true
JARVIS_COMFYUI_BASE_URL=http://127.0.0.1:8188
JARVIS_COMFYUI_IMAGE_WORKFLOW_PATH=workflows/jarvis-image-api.json
JARVIS_COMFYUI_VIDEO_WORKFLOW_PATH=workflows/jarvis-video-api.json
```

7. Restart the backend. Open **Image & Video Studio** in the Android app, choose Image or Video, enter a prompt, and generate. Use **Check generation status** to see completion and output filenames.

The workflow files are local configuration and are not committed to GitHub because they depend on the exact model, nodes, and versions installed on the owner's machine.

## API

- `POST /api/v1/media/generate` with `{"media_type":"image","prompt":"..."}` or `media_type:"video"`.
- `GET /api/v1/media/generations/{prompt_id}` to poll status and output filenames.
- `GET /api/v1/media/output?filename=...&subfolder=...&type=output` to preview/download an output through the authenticated JARVIS backend. The endpoint rejects traversal, unsupported types, and files over 50 MiB.

## Cost, hardware, and quality

ComfyUI is free/open source, but model weights, disk space, and compute are separate requirements. Image generation on a CPU-only 2nd-generation Intel i5 may be extremely slow or impractical. Modern video generation is substantially heavier and generally needs a supported GPU with significant VRAM; it is not realistic to promise usable video generation on the current CPU-only PC. The bridge does not download large models automatically or send prompts to a paid hosted service. A free hosted API is never assumed to be unlimited or permanently free.

Keep ComfyUI bound to loopback. Do not expose its API to the public internet. Install custom nodes only from sources you trust: ComfyUI custom nodes execute code in the local ComfyUI process.
