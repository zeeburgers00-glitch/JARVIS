$ErrorActionPreference = "Stop"
$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
$BackendRoot = Join-Path $RepoRoot "backend"
$Python = Join-Path $BackendRoot ".venv\Scripts\python.exe"
$PidFile = Join-Path $BackendRoot ".orion-backend.pid"
if (-not (Test-Path $PidFile)) {
    Write-Host "No ORION backend PID file was found. No process was stopped."
    exit 0
}
$ProcessId = [int](Get-Content $PidFile -Raw).Trim()
$ProcessInfo = Get-CimInstance Win32_Process -Filter "ProcessId=$ProcessId" -ErrorAction SilentlyContinue
if ($ProcessInfo -and $ProcessInfo.ExecutablePath -eq $Python -and $ProcessInfo.CommandLine -match "uvicorn app.main:app") {
    Stop-Process -Id $ProcessId -Force
    Write-Host "Stopped ORION backend process $ProcessId."
} else {
    Write-Host "PID $ProcessId is not the expected ORION backend process; it was not stopped."
}
Remove-Item $PidFile -Force -ErrorAction SilentlyContinue
