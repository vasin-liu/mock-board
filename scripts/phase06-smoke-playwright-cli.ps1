# Phase 6 playwright-cli smoke gate (D-41).
# Requires: dev stack on 18080/18081 (see scripts/start-dev.ps1), built SPA in static resources,
#           playwright-cli global or npx @playwright/cli.
# Exit 0 when all journeys pass; non-zero on any failure.

$ErrorActionPreference = 'Stop'
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot '..')

$ServerPort = if ($env:SERVER_PORT) { $env:SERVER_PORT } else { '18080' }
$MockPort = if ($env:MOCK_PORT) { $env:MOCK_PORT } else { '18081' }
$AdminBase = if ($env:ADMIN_BASE) { $env:ADMIN_BASE } else { "http://127.0.0.1:$ServerPort" }
$MockBase = if ($env:MOCK_PLANE_BASE_URL) { $env:MOCK_PLANE_BASE_URL } else { "http://127.0.0.1:$MockPort" }
$UiPort = if ($env:VITE_PORT) { $env:VITE_PORT } else { '15173' }

function Write-Step([string]$Message) {
  Write-Host "[phase06-smoke] $Message" -ForegroundColor Cyan
}

function Fail([string]$Message) {
  Write-Host "[phase06-smoke] FAIL: $Message" -ForegroundColor Red
  exit 1
}

function Test-HttpOk([string]$Url, [int]$TimeoutSec = 5) {
  try {
    $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec $TimeoutSec
    return $response.StatusCode -ge 200 -and $response.StatusCode -lt 300
  } catch {
    return $false
  }
}

function Resolve-PlaywrightCli {
  $global = Get-Command playwright-cli -ErrorAction SilentlyContinue
  if ($global) { return 'playwright-cli' }
  $npx = Get-Command npx -ErrorAction SilentlyContinue
  if ($npx) { return 'npx --yes @playwright/cli@latest' }
  Fail 'playwright-cli not found. Install: npm install -g @playwright/cli@latest'
}

Write-Step "Readiness: admin API $AdminBase/api/endpoints"
if (-not (Test-HttpOk "$AdminBase/api/endpoints")) {
  Fail "Admin API not ready at $AdminBase. Run scripts/start-dev.ps1 or spring-boot:run on ports $ServerPort/$MockPort."
}

Write-Step "Readiness: admin UI $AdminBase"
if (-not (Test-HttpOk $AdminBase)) {
  Fail "Admin UI not reachable at $AdminBase. Run npm run build in mock-board-ui if using embedded static assets."
}

Write-Step "Readiness: mock plane $MockBase (optional dev UI port $UiPort)"
if (-not (Test-HttpOk "$MockBase/__health_probe_smoke__")) {
  # mock plane returns 404 for unknown paths — that still proves the listener is up
  try {
    Invoke-WebRequest -Uri "$MockBase/__health_probe_smoke__" -UseBasicParsing -TimeoutSec 5 | Out-Null
  } catch {
    if ($_.Exception.Response.StatusCode.value__ -ne 404) {
      Fail "Mock plane not reachable at $MockBase"
    }
  }
}

$cli = Resolve-PlaywrightCli
$journeyScript = Join-Path $RepoRoot 'scripts\phase06-smoke-journey.js'
if (-not (Test-Path $journeyScript)) {
  Fail "Missing $journeyScript"
}

$env:ADMIN_BASE = $AdminBase
$suffix = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()

function New-JourneyScript([string]$Journey) {
  $template = Get-Content -Path $journeyScript -Raw
  return $template `
    -replace '@ADMIN_BASE@', $AdminBase `
    -replace '@JOURNEY@', $Journey `
    -replace '@SMOKE_SUFFIX@', "$suffix-$Journey"
}

function Invoke-SmokeJourney([string]$Journey, [int]$ExpectedStatus, [int]$MinElapsedMs) {
  Write-Step "Journey: $Journey"

  $tempScript = Join-Path $env:TEMP "phase06-smoke-$Journey-$suffix.js"
  (New-JourneyScript -Journey $Journey) | Set-Content -Path $tempScript -Encoding utf8NoBOM

  $openCmd = "$cli open `"$AdminBase`""
  Invoke-Expression $openCmd | Out-Null
  if ($LASTEXITCODE -ne 0) { Fail "playwright-cli open failed for $Journey" }

  $runCmd = "$cli run-code --filename=`"$tempScript`""
  $raw = Invoke-Expression $runCmd 2>&1 | Out-String
  if ($LASTEXITCODE -ne 0) {
    Invoke-Expression "$cli close" | Out-Null
    Fail "playwright-cli run-code failed for ${Journey}: $raw"
  }

  if ($raw -match '(?ms)### Result\s*\r?\n([^\r\n]+)') {
    $parsed = ($Matches[1].Trim()) | ConvertFrom-Json
    $result = if ($parsed -is [string]) { $parsed | ConvertFrom-Json } else { $parsed }
  } else {
    Invoke-Expression "$cli close" | Out-Null
    Fail "No JSON result from journey $Journey. Output: $raw"
  }
  $path = $result.path
  $expectedBody = $result.body

  Start-Sleep -Milliseconds 300

  $sw = [System.Diagnostics.Stopwatch]::StartNew()
  $curl = Get-Command curl.exe -ErrorAction SilentlyContinue
  if ($curl) {
    $tmp = Join-Path $env:TEMP "phase06-smoke-body-$suffix-$Journey.txt"
    $statusText = & curl.exe -s -o $tmp -w '%{http_code}' --connect-timeout 30 "$MockBase$path"
    $status = [int]$statusText
    $body = if (Test-Path $tmp) { Get-Content -Path $tmp -Raw } else { '' }
    Remove-Item -Path $tmp -Force -ErrorAction SilentlyContinue
  } else {
    try {
      $response = Invoke-WebRequest -Uri "$MockBase$path" -UseBasicParsing -TimeoutSec 30 -SkipHttpErrorCheck
      $status = [int]$response.StatusCode
      $body = $response.Content
    } catch {
      Invoke-Expression "$cli close" | Out-Null
      Fail "Mock request failed for ${Journey}: $($_.Exception.Message)"
    }
  }
  $sw.Stop()

  Invoke-Expression "$cli close" | Out-Null

  if ($status -ne $ExpectedStatus) {
    Fail "${Journey}: expected HTTP $ExpectedStatus got $status body=$body"
  }
  if ($body -ne $expectedBody) {
    Fail "${Journey}: unexpected body '$body' (expected '$expectedBody')"
  }
  if ($MinElapsedMs -gt 0 -and $sw.ElapsedMilliseconds -lt $MinElapsedMs) {
    Fail "${Journey}: elapsed ${($sw.ElapsedMilliseconds)}ms < ${MinElapsedMs}ms minimum"
  }
  Write-Host "[phase06-smoke] OK $Journey path=$path status=$status elapsed=$($sw.ElapsedMilliseconds)ms" -ForegroundColor Green
}

Invoke-SmokeJourney -Journey 'delay' -ExpectedStatus 200 -MinElapsedMs 350
Invoke-SmokeJourney -Journey 'error' -ExpectedStatus 500 -MinElapsedMs 0
Invoke-SmokeJourney -Journey 'overlay' -ExpectedStatus 500 -MinElapsedMs 350

Write-Host '[phase06-smoke] All journeys passed.' -ForegroundColor Green
exit 0
