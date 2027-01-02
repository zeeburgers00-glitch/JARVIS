# ORION AI — Windows PC Command Center

A Windows desktop app for the existing JARVIS FastAPI backend. The product identity remains **ORION AI**; backend routes, agents, skills, providers, and stored data remain shared with the existing project.

## Windows installer

The GitHub Actions workflow builds a Windows x64 NSIS installer named `ORION-AI-Setup-<version>-x64.exe`. Download it from the **ORION-AI-Windows-Installer** artifact on the successful workflow run for this branch/PR. The installer is currently unsigned, so Windows SmartScreen may show an unknown-publisher warning. No code-signing certificate or paid service is included.

The verified build run is [GitHub Actions run 50661727994](https://github.com/zeeburgers00-glitch/JARVIS/actions/runs/50661727994). Its Windows installer artifact is retained for 30 days from the run.

Install for the current Windows user; the setup wizard offers an install-folder choice and creates Start Menu/Desktop shortcuts. The app opens as a native desktop window and loads the bundled local UI. It does not require a browser or internet connection for the UI itself.

## Backend requirement

The installer packages the PC interface only. The existing Python JARVIS backend must be running separately on the PC (default: `http://127.0.0.1:8000/api/v1`). It is not silently installed, started, or modified by the desktop installer.

From the repository root, open PowerShell:

```powershell
cd backend
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
```

Set the Electron app origin in `backend/.env` (create it from `.env.example` if needed):

```dotenv
JARVIS_CORS_ORIGINS=["app://orion"]
```

Then start the backend:

```powershell
uvicorn app.main:app --host 127.0.0.1 --port 8000
```

Open ORION AI from the Start Menu or Desktop shortcut. In System Settings, enter the existing API bearer token if authentication is enabled. The token remains in app memory for the current session; the backend URL is saved in the app's local storage.

## One-command Windows source installer

From a complete source checkout, open PowerShell in the repository root and run:

```powershell
Set-ExecutionPolicy -Scope Process Bypass
.\deploy\windows\install-orion.ps1
```

The bootstrap checks Python 3.11–3.13 and Node.js 22.x or 24.x–26.x, creates `backend/.venv` if needed, installs backend dependencies, preserves existing provider keys and CORS origins in `backend/.env`, starts the backend on `127.0.0.1:8000`, builds the ORION Windows installer, and launches its setup wizard. This builds from the local checkout; it does not download or run an unsigned installer from a third-party site. Review the script before running it. The backend remains local to this Windows user session. Use `deploy/windows/start-orion-backend.ps1` and `deploy/windows/stop-orion-backend.ps1` to control it later.

## Build the installer locally

Requirements: Windows x64, Node.js 22.12 or newer, npm, Python 3.11+ for the backend.

```powershell
cd desktop
npm install
npm run desktop:package
```

The installer is written to `desktop/release/`.

For UI development in a desktop window, run `npm run desktop:dev`. For browser-only development, use `npm run dev` and open `http://127.0.0.1:5173`.

## Security and limitations

- Electron runs with context isolation, sandboxing, and Node integration disabled.
- External navigation is blocked inside the app window.
- The app communicates with the backend only through its configured API URL.
- The desktop app does not bundle API keys, bypass backend authentication, or auto-enable cloud providers.
- Configure the backend CORS origin as shown above; the API explicitly allows the separate memory-key header for the private Memory Vault.
- Windows installer is unsigned until the owner supplies a code-signing certificate.
- This build targets Windows x64. It does not include macOS/Linux installers.

## Voice and audio controls

Open **System Settings → Voice, sound & ambience** to enable spoken assistant replies, adjust sound level, preview the installed system voice, or enable ORION's original synthesized ambient chord. Voice output and ambient audio are off by default. Ambient audio can be turned off at any time.

The chat microphone button opens **ORION Voice Studio**, powered by TinyASR WebAssembly. It offers the upstream language catalogue, including Urdu (`ur`). On first use, the selected speech model (typically about 30–38 MB) and helper models are downloaded from the official Hugging Face model repository. The speech audio is then processed locally in WebAssembly and the completed transcript is returned to Neural Chat for review; the recording itself is not sent to the model host. TinyASR's Apache-2.0 license and ORION integration notes are included in `desktop/public/tinyasr/`.

Voice Studio is push-to-record, not an always-on wake-word service. Local wake-word detection, speaker/voice identification and Android TinyASR JNI remain future work.

Expressive reply delivery is a small text-keyword heuristic that adjusts the installed system voice's pitch and rate. It does not infer emotions from vocal tone or diagnose anyone. The generated tones and ambient chord are original Web Audio signals; no OpenUltron audio or music assets have been copied.
