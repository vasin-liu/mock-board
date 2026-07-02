# Start mock-board backend and Vite admin UI in separate windows.
# Uses dedicated ports 18080/18081 by default so a foreign app on 8080 cannot hijack /api.
# Requires: JDK 21 (JAVA_HOME), Node 20.19+, Maven on PATH.
#
# Override ports (optional):
#   $env:SERVER_PORT="8080"; $env:MOCK_PORT="8081"; .\scripts\start-dev.ps1
#
# Local PostgreSQL联调 (starts compose postgres service, activates postgres profile):
#   .\scripts\start-dev.ps1 -Postgres

param(
  [switch]$Postgres
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")

# Process-scoped JDK 21 (same paths as build.ps1 / toolchains.xml). Spring Boot 4.1
# requires Java 17+; a global JAVA_HOME on JDK 8 breaks `mvn spring-boot:run`.
$graal = 'E:\Home\vasin.GENSOKYO\sdk\graalvm-jdk-21.0.11+9.1'
$zulu  = 'E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'
if (Test-Path (Join-Path $graal 'bin\java.exe')) {
  $jdkHome = $graal
} elseif (Test-Path (Join-Path $zulu 'bin\java.exe')) {
  $jdkHome = $zulu
} else {
  Write-Host "ERROR: No JDK 21 found at '$graal' or '$zulu'. Install JDK 21 or adjust scripts/start-dev.ps1." -ForegroundColor Red
  exit 1
}
if ($env:JAVA_HOME -and $env:JAVA_HOME -ne $jdkHome) {
  Write-Host "Note: Using JDK 21 at $jdkHome (ignoring JAVA_HOME=$env:JAVA_HOME for this session)." -ForegroundColor Yellow
}
$env:JAVA_HOME = $jdkHome
$env:PATH = "$jdkHome\bin;$env:PATH"
$toolchains = Join-Path $RepoRoot 'toolchains.xml'
$mvnw = Join-Path $RepoRoot 'mvnw.cmd'
$mvnCmd = if (Test-Path $mvnw) { "& '$mvnw' -t '$toolchains' spring-boot:run" } else { "mvn -t '$toolchains' spring-boot:run" }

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

function Wait-PostgresReady {
  param([int]$Port = 5432, [int]$MaxSeconds = 30)
  for ($elapsed = 0; $elapsed -lt $MaxSeconds; $elapsed += 2) {
    if (Test-PortInUse -Port $Port) {
      return $true
    }
    Start-Sleep -Seconds 2
  }
  return $false
}

function Get-ComposeCommand {
  $docker = Get-Command docker -ErrorAction SilentlyContinue
  if ($docker) {
    return @{ Exe = 'docker'; Args = @('compose') }
  }
  $podman = Get-Command podman -ErrorAction SilentlyContinue
  if ($podman) {
    return @{ Exe = 'podman'; Args = @('compose') }
  }
  return $null
}

$pgEnvLines = ''
if ($Postgres) {
  $composeFile = Join-Path $RepoRoot 'docker-compose.yml'
  if (-not (Test-Path $composeFile)) {
    Write-Host "ERROR: -Postgres requires docker-compose.yml at repo root." -ForegroundColor Red
    exit 1
  }
  $compose = Get-ComposeCommand
  if (-not $compose) {
    Write-Host "ERROR: -Postgres requires docker compose or podman compose on PATH." -ForegroundColor Red
    Write-Host "Install Docker/Podman or run 'podman machine start' on Windows." -ForegroundColor Yellow
    exit 1
  }
  Write-Host "Starting PostgreSQL via $($compose.Exe) compose up postgres -d..." -ForegroundColor Cyan
  Push-Location $RepoRoot
  try {
    & $compose.Exe @($compose.Args + @('up', 'postgres', '-d'))
    if ($LASTEXITCODE -ne 0) {
      Write-Host "ERROR: compose up postgres failed. Try 'podman machine start' or install compose." -ForegroundColor Red
      exit 1
    }
  } finally {
    Pop-Location
  }
  Write-Host "Waiting for PostgreSQL on localhost:5432 (up to 30s)..."
  if (-not (Wait-PostgresReady -Port 5432 -MaxSeconds 30)) {
    Write-Host "ERROR: PostgreSQL did not become ready on port 5432." -ForegroundColor Red
    Write-Host "Check compose logs: $($compose.Exe) $($compose.Args -join ' ') logs postgres" -ForegroundColor Yellow
    exit 1
  }
  $pgEnvLines = @"
`$env:SPRING_PROFILES_ACTIVE='postgres'
if (-not `$env:SPRING_DATASOURCE_URL) { `$env:SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5432/mockboard' }
if (-not `$env:SPRING_DATASOURCE_USERNAME) { `$env:SPRING_DATASOURCE_USERNAME='mockboard' }
if (-not `$env:SPRING_DATASOURCE_PASSWORD) { `$env:SPRING_DATASOURCE_PASSWORD='mockboard' }
"@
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
`$env:JAVA_HOME='$jdkHome'
`$env:PATH='$jdkHome\bin;' + `$env:PATH
`$env:SERVER_PORT='$ServerPort'
`$env:MOCK_PORT='$MockPort'
$pgEnvLines
Write-Host 'mock-board backend on ports $ServerPort / $MockPort (JDK 21)$(if ($Postgres) { ', postgres profile' } else { '' })'
$mvnCmd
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
