$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
$BackendRoot = Join-Path $RepoRoot "backend"
$Python = Join-Path $BackendRoot ".venv\Scripts\python.exe"
$PidFile = Join-Path $BackendRoot ".orion-backend.pid"
if (-not (Test-Path $Python)) { throw "Backend venv not found. Run deploy/windows/install-orion.ps1 first." }
try {
    $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
    if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) {
        Write-Host "ORION backend is already running at http://127.0.0.1:8000"
        exit 0
    }
} catch {}
$Process = Start-Process -FilePath $Python -ArgumentList @("-m", "uvicorn", "app.main:app", "--host", "127.0.0.1", "--port", "8000") -WorkingDirectory $BackendRoot -WindowStyle Hidden -PassThru
Set-Content -Path $PidFile -Value $Process.Id -Encoding ASCII
for ($Attempt = 0; $Attempt -lt 40; $Attempt++) {
    Start-Sleep -Seconds 1
    try {
        $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
        if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) {
            Write-Host "ORION backend is ready at http://127.0.0.1:8000"
            exit 0
        }
    } catch {
        if ($Process.HasExited) { throw "ORION backend exited during startup. Check backend/.env." }
    }
}
throw "ORION backend did not become healthy. Check backend/.env."
