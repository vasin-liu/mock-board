# Start mock-board backend and Vite admin UI in separate windows.
# Uses dedicated ports 18080/18081 by default so a foreign app on 8080 cannot hijack /api.
# Requires: JDK 21 (JAVA_HOME), Node 20.19+, Maven on PATH.
#
# Override ports (optional):
#   $env:SERVER_PORT="8080"; $env:MOCK_PORT="8081"; .\scripts\start-dev.ps1

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")

if (-not $env:JAVA_HOME) {
  Write-Host "ERROR: Set JAVA_HOME to your JDK 21 installation before running this script." -ForegroundColor Red
  exit 1
}

$ServerPort = if ($env:SERVER_PORT) { $env:SERVER_PORT } else { "18080" }
$MockPort = if ($env:MOCK_PORT) { $env:MOCK_PORT } else { "18081" }
$AdminBase = "http://localhost:$ServerPort"

function Test-PortInUse {
  param([int]$Port)
  try {
    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $Port)
    $listener.Start()
    $listener.Stop()
    return $false
  } catch {
    return $true
  }
}

function Wait-MockBoardReady {
  param([string]$Base, [int]$MaxSeconds = 180)
  $endpoints = "$Base/api/endpoints"
  for ($elapsed = 0; $elapsed -lt $MaxSeconds; $elapsed += 2) {
    try {
      $response = Invoke-WebRequest -Uri $endpoints -UseBasicParsing -TimeoutSec 3
      if ($response.StatusCode -eq 200) {
        return $true
      }
    } catch {
      Start-Sleep -Seconds 2
    }
  }
  return $false
}

if (Wait-MockBoardReady -Base $AdminBase -MaxSeconds 3) {
  Write-Host "mock-board already running on $AdminBase — reusing existing backend." -ForegroundColor Green
  $skipBackend = $true
} elseif (Test-PortInUse -Port ([int]$ServerPort)) {
  Write-Host "ERROR: Port $ServerPort is in use but /api/endpoints is not mock-board." -ForegroundColor Red
  Write-Host "Run .\scripts\stop-dev.ps1 then retry, or set SERVER_PORT to a free port." -ForegroundColor Yellow
  exit 1
} else {
  $skipBackend = $false
}

if (-not $skipBackend) {
Write-Host "Starting mock-board backend (admin :$ServerPort, mock :$MockPort)..." -ForegroundColor Cyan
Start-Process pwsh -ArgumentList @(
  "-NoExit",
  "-Command",
  @"
Set-Location '$RepoRoot'
`$env:JAVA_HOME='$env:JAVA_HOME'
`$env:SERVER_PORT='$ServerPort'
`$env:MOCK_PORT='$MockPort'
Write-Host 'mock-board backend on ports $ServerPort / $MockPort'
mvn spring-boot:run
"@
)

Write-Host "Waiting for GET $AdminBase/api/endpoints (up to 180s)..."
if (-not (Wait-MockBoardReady -Base $AdminBase)) {
  Write-Host "ERROR: mock-board API did not become ready. Check the backend window for errors." -ForegroundColor Red
  Write-Host "H2 file lock? Run .\scripts\stop-dev.ps1 to stop stray Java processes, then retry." -ForegroundColor Yellow
  exit 1
}
}

Write-Host "Starting Vite dev server (proxy /api -> $AdminBase)..." -ForegroundColor Cyan
Start-Process pwsh -ArgumentList @(
  "-NoExit",
  "-Command",
  @"
Set-Location '$RepoRoot\mock-board-ui'
`$env:VITE_API_PROXY='$AdminBase'
Write-Host 'mock-board-ui (Vite) — API proxy: $AdminBase'
npm run dev
"@
)

Write-Host ""
Write-Host "Ready:" -ForegroundColor Green
Write-Host "  Admin UI:   http://localhost:5173"
Write-Host "  Admin API:  $AdminBase/api/endpoints"
Write-Host "  Mock plane: http://localhost:$MockPort/<path>"
Write-Host ""
Write-Host "Close the terminal windows to stop the servers (or run .\scripts\stop-dev.ps1 for backend)."
