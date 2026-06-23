# Stop mock-board backend processes started via mvn spring-boot:run in this repo.
# Safe to run before a fresh start-dev.ps1 when you see H2 file-lock errors.

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")

$targets = Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
  Where-Object {
    $_.CommandLine -and (
      ($_.CommandLine -like "*${RepoRoot}*spring-boot:run*") -or
      ($_.CommandLine -like "*com.mockboard.MockBoardApplication*")
    )
  }

if (-not $targets) {
  Write-Host "No mock-board Java processes found." -ForegroundColor Yellow
  exit 0
}

foreach ($proc in $targets) {
  Write-Host "Stopping PID $($proc.ProcessId) ..."
  Stop-Process -Id $proc.ProcessId -Force -ErrorAction SilentlyContinue
}

Start-Sleep -Seconds 2
Write-Host "Done. H2 lock on data/mockboard.mv.db should be released." -ForegroundColor Green
