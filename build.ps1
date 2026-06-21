#!/usr/bin/env pwsh
# mock-board build entrypoint (Windows / PowerShell).
# Sets a PROCESS-SCOPED JAVA_HOME pointing at GraalVM-for-JDK 21 (D-10) so Maven core and
# the Spring Boot 4.1 plugin run on JDK 21. Never writes to the registry or the user's
# persistent environment. Falls back to Azul Zulu 21 if GraalVM is unavailable.
#
# Usage: ./build.ps1 <maven args>   e.g.  ./build.ps1 -q -DskipTests compile
$ErrorActionPreference = 'Stop'

$graal = 'E:\Home\vasin.GENSOKYO\sdk\graalvm-jdk-21.0.11+9.1'
$zulu  = 'E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'

if (Test-Path (Join-Path $graal 'bin\java.exe')) {
    $jdkHome = $graal
} elseif (Test-Path (Join-Path $zulu 'bin\java.exe')) {
    $jdkHome = $zulu
} else {
    Write-Error "No JDK 21 found at '$graal' or '$zulu'. Install GraalVM-for-JDK 21 or adjust build.ps1."
    exit 1
}

$env:JAVA_HOME = $jdkHome
$env:PATH = "$jdkHome\bin;$env:PATH"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Definition
$mvnw = Join-Path $scriptDir 'mvnw.cmd'

if (Test-Path $mvnw) {
    & $mvnw -t (Join-Path $scriptDir 'toolchains.xml') @args
} else {
    # mvnw wrapper not generated yet (first bootstrap) — fall back to PATH `mvn`.
    & mvn -t (Join-Path $scriptDir 'toolchains.xml') @args
}
exit $LASTEXITCODE
