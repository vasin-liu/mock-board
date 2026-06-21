#!/usr/bin/env bash
# mock-board build entrypoint (Unix / CI).
# Sets a PROCESS-SCOPED JAVA_HOME pointing at GraalVM-for-JDK 21 (D-10) so Maven core and
# the Spring Boot 4.1 plugin run on JDK 21. In CI, the runner's setup-java already exports a
# JDK 21 JAVA_HOME, so this script only sets it when unset/invalid (does not clobber the runner).
#
# Usage: ./build.sh <maven args>   e.g.  ./build.sh -q -DskipTests compile
set -euo pipefail

GRAAL='E:/Home/vasin.GENSOKYO/sdk/graalvm-jdk-21.0.11+9.1'
ZULU='E:/Home/vasin.GENSOKYO/sdk/zulu-jdk21.0.9'

if [ -z "${JAVA_HOME:-}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
  if [ -x "${GRAAL}/bin/java" ]; then
    export JAVA_HOME="${GRAAL}"
  elif [ -x "${ZULU}/bin/java" ]; then
    export JAVA_HOME="${ZULU}"
  else
    echo "No JDK 21 found (JAVA_HOME unset and neither GraalVM nor Zulu present)." >&2
    exit 1
  fi
fi
export PATH="${JAVA_HOME}/bin:${PATH}"

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [ -x "${DIR}/mvnw" ]; then
  exec "${DIR}/mvnw" -t "${DIR}/toolchains.xml" "$@"
else
  exec mvn -t "${DIR}/toolchains.xml" "$@"
fi
