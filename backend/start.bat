@echo off
rem JARVIS backend launcher (Windows). Double-click me.
rem First run creates .venv, installs the backend, and copies .env.example to .env.
cd /d %~dp0
if not exist .venv (
    echo Creating Python virtual environment...
    python -m venv .venv
)
call .venv\Scripts\activate.bat
python -m pip install -q -e .
if not exist .env (
    copy .env.example .env >nul
    echo.
    echo Created .env from .env.example - please set JARVIS_API_AUTH_TOKEN in it
    echo ^(any long random text^) before using the phone app on Wi-Fi.
    echo.
)
echo Starting JARVIS backend on http://0.0.0.0:8000  (phone: http://YOUR-PC-IP:8000/api/v1/)
echo Press Ctrl+C to stop.
python -m uvicorn app.main:app --host 0.0.0.0 --port 8000
pause
