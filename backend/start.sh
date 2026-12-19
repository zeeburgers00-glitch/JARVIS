#!/bin/sh
# JARVIS backend launcher (Linux/macOS). Run: ./start.sh
# First run creates .venv, installs the backend, and copies .env.example to .env.
set -e
cd "$(dirname "$0")"
if [ ! -d .venv ]; then
    echo "Creating Python virtual environment..."
    python3 -m venv .venv
fi
# shellcheck disable=SC1091
. .venv/bin/activate
python -m pip install -q -e .
if [ ! -f .env ]; then
    cp .env.example .env
    echo "Created .env from .env.example - please set JARVIS_API_AUTH_TOKEN in it"
    echo "(any long random text) before using the phone app on Wi-Fi."
fi
echo "Starting JARVIS backend on http://0.0.0.0:8000  (phone: http://YOUR-PC-IP:8000/api/v1/)"
echo "Press Ctrl+C to stop."
exec python -m uvicorn app.main:app --host 0.0.0.0 --port 8000
