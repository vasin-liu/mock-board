# Start mock-board backend (8080 + 8081) and Vite admin UI (5173) in separate windows.
# Requires: JDK 21 (JAVA_HOME), Node 20.19+, Maven on PATH.

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")

if (-not $env:JAVA_HOME) {
  Write-Host "ERROR: Set JAVA_HOME to your JDK 21 installation before running this script." -ForegroundColor Red
  exit 1
}

function Wait-BackendHealth {
  param([string]$Url = "http://localhost:8080/actuator/health", [int]$MaxSeconds = 120)
  for ($elapsed = 0; $elapsed -lt $MaxSeconds; $elapsed += 2) {
    try {
      $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3
      if ($response.StatusCode -eq 200) {
        return $true
      }
    } catch {
      Start-Sleep -Seconds 2
    }
  }
  return $false
}

Write-Host "Starting backend (admin :8080, mock :8081)..." -ForegroundColor Cyan
Start-Process pwsh -ArgumentList @(
  "-NoExit",
  "-Command",
  "Set-Location '$RepoRoot'; `$env:JAVA_HOME='$env:JAVA_HOME'; Write-Host 'mock-board backend'; mvn spring-boot:run"
)

Write-Host "Waiting for backend health (up to 120s)..."
if (-not (Wait-BackendHealth)) {
  Write-Host "WARN: Backend health check timed out. Vite will still start — check the backend window." -ForegroundColor Yellow
}

Write-Host "Starting Vite dev server..." -ForegroundColor Cyan
Start-Process pwsh -ArgumentList @(
  "-NoExit",
  "-Command",
  "Set-Location '$RepoRoot\mock-board-ui'; Write-Host 'mock-board-ui (Vite)'; npm run dev"
)

Write-Host ""
Write-Host "Ready:" -ForegroundColor Green
Write-Host "  Admin UI:   http://localhost:5173"
Write-Host "  Admin API:  http://localhost:8080/api/endpoints"
Write-Host "  Mock plane: http://localhost:8081/<path>"
Write-Host ""
Write-Host "Close the two terminal windows to stop the servers."
