$ErrorActionPreference = "Stop"

function Write-Step([string]$Message) {
    Write-Host ""
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Invoke-Checked([string]$FilePath, [string[]]$Arguments, [string]$WorkingDirectory) {
    Push-Location $WorkingDirectory
    try {
        & $FilePath @Arguments
        if ($LASTEXITCODE -ne 0) { throw "$FilePath failed with exit code $LASTEXITCODE." }
    }
    finally { Pop-Location }
}

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "../..")).Path
$BackendRoot = Join-Path $RepoRoot "backend"
$DesktopRoot = Join-Path $RepoRoot "desktop"
$VenvPython = Join-Path $BackendRoot ".venv\Scripts\python.exe"
$PidFile = Join-Path $BackendRoot ".orion-backend.pid"

if (-not (Test-Path $BackendRoot) -or -not (Test-Path $DesktopRoot)) {
    throw "Run this installer from a complete ORION/JARVIS source checkout."
}

Write-Step "Checking Windows build prerequisites"
$PyLauncher = Get-Command "py.exe" -ErrorAction SilentlyContinue
$Python = Get-Command "python.exe" -ErrorAction SilentlyContinue
if ($PyLauncher) {
    & $PyLauncher.Source -3.11 --version *> $null
    if ($LASTEXITCODE -eq 0) { $PythonCommand = $PyLauncher.Source; $PythonPrefix = @("-3.11") }
}
if (-not $PythonCommand -and $Python) {
    $VersionText = & $Python.Source --version 2>&1
    if ($VersionText -match "Python 3\.(11|12|13)\.") { $PythonCommand = $Python.Source; $PythonPrefix = @() }
}
if (-not $PythonCommand) {
    throw "Python 3.11, 3.12 or 3.13 is required. Install from https://www.python.org/downloads/windows/."
}

$Node = Get-Command "node.exe" -ErrorAction SilentlyContinue
$Npm = Get-Command "npm.cmd" -ErrorAction SilentlyContinue
if (-not $Node -or -not $Npm) { throw "Install Node.js 22.12+ from https://nodejs.org/ and rerun." }
$NodeVersionText = & $Node.Source --version
if ($NodeVersionText -notmatch "^v(22|24|25|26)\.") { throw "Use Node 22.x or 24.x–26.x. Detected $NodeVersionText." }

Write-Step "Preparing the private local Python backend"
if (-not (Test-Path $VenvPython)) {
    Invoke-Checked $PythonCommand ($PythonPrefix + @("-m", "venv", ".venv")) $BackendRoot
}

$EnvFile = Join-Path $BackendRoot ".env"
$ExampleFile = Join-Path $BackendRoot ".env.example"
if (-not (Test-Path $EnvFile)) {
    Copy-Item $ExampleFile $EnvFile
    Write-Host "Created backend/.env from the example. No provider keys were added."
}
$EnvText = Get-Content -Raw $EnvFile
$CorsMatch = [regex]::Match($EnvText, '(?m)^\s*JARVIS_CORS_ORIGINS\s*=\s*(.*)
Invoke-Checked $VenvPython @("-m", "pip", "install", "--upgrade", "pip") $BackendRoot
Invoke-Checked $VenvPython @("-m", "pip", "install", "-e", ".") $BackendRoot

$BackendAlreadyRunning = $false
try {
    $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
    if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) { $BackendAlreadyRunning = $true }
}
catch { $BackendAlreadyRunning = $false }

if (-not $BackendAlreadyRunning) {
    Write-Step "Starting the JARVIS backend on loopback only"
    $BackendProcess = Start-Process -FilePath $VenvPython -ArgumentList @("-m", "uvicorn", "app.main:app", "--host", "127.0.0.1", "--port", "8000") -WorkingDirectory $BackendRoot -WindowStyle Hidden -PassThru
    Set-Content -Path $PidFile -Value $BackendProcess.Id -Encoding ASCII
    $Ready = $false
    for ($Attempt = 0; $Attempt -lt 40; $Attempt++) {
        Start-Sleep -Seconds 1
        try {
            $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
            if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) { $Ready = $true; break }
        }
        catch {
            if ($BackendProcess.HasExited) { throw "Backend exited during startup. Check backend/.env and Python dependencies." }
        }
    }
    if (-not $Ready) { throw "Backend did not become healthy at http://127.0.0.1:8000/api/v1/health." }
}
else { Write-Host "An ORION/JARVIS API is already responding on 127.0.0.1:8000." }

Write-Step "Building the ORION AI Windows desktop installer"
Invoke-Checked $Npm.Source @("install") $DesktopRoot
Invoke-Checked $Npm.Source @("run", "desktop:package") $DesktopRoot

$Installer = Get-ChildItem (Join-Path $DesktopRoot "release") -Filter "ORION-AI-Setup-*-x64.exe" -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $Installer) { throw "The Windows installer was not produced under desktop/release." }

Write-Step "Launching the ORION AI setup wizard"
$InstallProcess = Start-Process -FilePath $Installer.FullName -Wait -PassThru
if ($InstallProcess.ExitCode -ne 0) { throw "ORION installer exited with code $($InstallProcess.ExitCode)." }

Write-Host ""
Write-Host "ORION AI setup finished." -ForegroundColor Green
Write-Host "Local backend: http://127.0.0.1:8000/api/v1"
Write-Host "Backend PID file: $PidFile"
Write-Host "Desktop installer: $($Installer.FullName)"
Write-Host "Backend is bound to 127.0.0.1 only; it is not exposed to your LAN."
Write-Host "Provider API keys were not created or copied by this installer."
)
if ($CorsMatch.Success) {
    $ExistingOrigins = @()
    try { $ExistingOrigins = @($CorsMatch.Groups[1].Value | ConvertFrom-Json) } catch { $ExistingOrigins = @() }
    if ($ExistingOrigins -notcontains "app://orion") { $ExistingOrigins += "app://orion" }
    $CorsValue = ConvertTo-Json -InputObject $ExistingOrigins -Compress
    $EnvText = [regex]::Replace($EnvText, '(?m)^\s*JARVIS_CORS_ORIGINS\s*=.*
Invoke-Checked $VenvPython @("-m", "pip", "install", "--upgrade", "pip") $BackendRoot
Invoke-Checked $VenvPython @("-m", "pip", "install", "-e", ".") $BackendRoot

$BackendAlreadyRunning = $false
try {
    $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
    if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) { $BackendAlreadyRunning = $true }
}
catch { $BackendAlreadyRunning = $false }

if (-not $BackendAlreadyRunning) {
    Write-Step "Starting the JARVIS backend on loopback only"
    $BackendProcess = Start-Process -FilePath $VenvPython -ArgumentList @("-m", "uvicorn", "app.main:app", "--host", "127.0.0.1", "--port", "8000") -WorkingDirectory $BackendRoot -WindowStyle Hidden -PassThru
    Set-Content -Path $PidFile -Value $BackendProcess.Id -Encoding ASCII
    $Ready = $false
    for ($Attempt = 0; $Attempt -lt 40; $Attempt++) {
        Start-Sleep -Seconds 1
        try {
            $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
            if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) { $Ready = $true; break }
        }
        catch {
            if ($BackendProcess.HasExited) { throw "Backend exited during startup. Check backend/.env and Python dependencies." }
        }
    }
    if (-not $Ready) { throw "Backend did not become healthy at http://127.0.0.1:8000/api/v1/health." }
}
else { Write-Host "An ORION/JARVIS API is already responding on 127.0.0.1:8000." }

Write-Step "Building the ORION AI Windows desktop installer"
Invoke-Checked $Npm.Source @("install") $DesktopRoot
Invoke-Checked $Npm.Source @("run", "desktop:package") $DesktopRoot

$Installer = Get-ChildItem (Join-Path $DesktopRoot "release") -Filter "ORION-AI-Setup-*-x64.exe" -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $Installer) { throw "The Windows installer was not produced under desktop/release." }

Write-Step "Launching the ORION AI setup wizard"
$InstallProcess = Start-Process -FilePath $Installer.FullName -Wait -PassThru
if ($InstallProcess.ExitCode -ne 0) { throw "ORION installer exited with code $($InstallProcess.ExitCode)." }

Write-Host ""
Write-Host "ORION AI setup finished." -ForegroundColor Green
Write-Host "Local backend: http://127.0.0.1:8000/api/v1"
Write-Host "Backend PID file: $PidFile"
Write-Host "Desktop installer: $($Installer.FullName)"
Write-Host "Backend is bound to 127.0.0.1 only; it is not exposed to your LAN."
Write-Host "Provider API keys were not created or copied by this installer."
, "JARVIS_CORS_ORIGINS=$CorsValue")
}
else {
    $EnvText = $EnvText.TrimEnd() + [Environment]::NewLine + 'JARVIS_CORS_ORIGINS=["app://orion"]' + [Environment]::NewLine
}
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($EnvFile, $EnvText, $Utf8NoBom)

Invoke-Checked $VenvPython @("-m", "pip", "install", "--upgrade", "pip") $BackendRoot
Invoke-Checked $VenvPython @("-m", "pip", "install", "-e", ".") $BackendRoot

$BackendAlreadyRunning = $false
try {
    $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
    if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) { $BackendAlreadyRunning = $true }
}
catch { $BackendAlreadyRunning = $false }

if (-not $BackendAlreadyRunning) {
    Write-Step "Starting the JARVIS backend on loopback only"
    $BackendProcess = Start-Process -FilePath $VenvPython -ArgumentList @("-m", "uvicorn", "app.main:app", "--host", "127.0.0.1", "--port", "8000") -WorkingDirectory $BackendRoot -WindowStyle Hidden -PassThru
    Set-Content -Path $PidFile -Value $BackendProcess.Id -Encoding ASCII
    $Ready = $false
    for ($Attempt = 0; $Attempt -lt 40; $Attempt++) {
        Start-Sleep -Seconds 1
        try {
            $Health = Invoke-WebRequest -Uri "http://127.0.0.1:8000/api/v1/health" -TimeoutSec 2
            if ($Health.StatusCode -ge 200 -and $Health.StatusCode -lt 300) { $Ready = $true; break }
        }
        catch {
            if ($BackendProcess.HasExited) { throw "Backend exited during startup. Check backend/.env and Python dependencies." }
        }
    }
    if (-not $Ready) { throw "Backend did not become healthy at http://127.0.0.1:8000/api/v1/health." }
}
else { Write-Host "An ORION/JARVIS API is already responding on 127.0.0.1:8000." }

Write-Step "Building the ORION AI Windows desktop installer"
Invoke-Checked $Npm.Source @("install") $DesktopRoot
Invoke-Checked $Npm.Source @("run", "desktop:package") $DesktopRoot

$Installer = Get-ChildItem (Join-Path $DesktopRoot "release") -Filter "ORION-AI-Setup-*-x64.exe" -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $Installer) { throw "The Windows installer was not produced under desktop/release." }

Write-Step "Launching the ORION AI setup wizard"
$InstallProcess = Start-Process -FilePath $Installer.FullName -Wait -PassThru
if ($InstallProcess.ExitCode -ne 0) { throw "ORION installer exited with code $($InstallProcess.ExitCode)." }

Write-Host ""
Write-Host "ORION AI setup finished." -ForegroundColor Green
Write-Host "Local backend: http://127.0.0.1:8000/api/v1"
Write-Host "Backend PID file: $PidFile"
Write-Host "Desktop installer: $($Installer.FullName)"
Write-Host "Backend is bound to 127.0.0.1 only; it is not exposed to your LAN."
Write-Host "Provider API keys were not created or copied by this installer."
