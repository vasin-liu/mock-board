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

if (Test-PortInUse -Port ([int]$ServerPort)) {
  Write-Host "ERROR: Port $ServerPort is already in use. Stop the other process or set SERVER_PORT." -ForegroundColor Red
  exit 1
}

if ((Test-PortInUse -Port 8080) -and $ServerPort -eq "8080") {
  Write-Host "WARN: Port 8080 is in use — another app may be running (not mock-board)." -ForegroundColor Yellow
}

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
  Write-Host "If port 8080 is occupied by another service, keep the default 18080 or free the port." -ForegroundColor Yellow
  exit 1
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
Write-Host "Close the two terminal windows to stop the servers."
