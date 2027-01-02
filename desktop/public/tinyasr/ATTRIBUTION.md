# TinyASR attribution and integration notes

ORION AI includes the TinyASR browser/WebAssembly frontend and compiled WebAssembly runtime from:

- Project: https://github.com/dkaraush/tinyasr
- License: Apache License 2.0 (see the adjacent LICENSE file)
- Model repository: https://huggingface.co/TelegramMessenger/TinyASR

Changes made for ORION AI:
- Rebranded the page title/header as ORION AI Voice Studio while retaining a visible TinyASR source link.
- Changed the model base URL to the official TinyASR Hugging Face model directory.
- Added a same-origin postMessage bridge that returns the finished transcript to the ORION desktop chat after a recording/file transcription completes.

The speech model files are downloaded on first use from the official model repository and are not copied into this application repository. The model catalog and versions are controlled by the upstream project. Upstream documentation lists its training dataset attribution and third-party notices; consult the upstream repository before redistributing or modifying model artifacts.

The page also downloads Silero VAD at runtime. TinyASR's upstream README identifies Silero VAD as MIT licensed.
