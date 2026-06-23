#!/usr/bin/env bash
# Start mock-board backend (8080 + 8081) and Vite admin UI (5173).
# Requires: JDK 21 (JAVA_HOME), Node 20.19+, Maven on PATH.

set -euo pipefail
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"

if [[ -z "${JAVA_HOME:-}" ]]; then
  echo "ERROR: Set JAVA_HOME to your JDK 21 installation." >&2
  exit 1
fi

wait_for_health() {
  local url="${1:-http://localhost:8080/actuator/health}"
  local max="${2:-120}"
  local i=0
  while (( i < max )); do
    if curl -sf "$url" >/dev/null 2>&1; then
      return 0
    fi
    sleep 2
    (( i += 2 ))
  done
  return 1
}

echo "Starting backend (admin :8080, mock :8081)..."
(
  cd "$REPO_ROOT"
  mvn -q spring-boot:run
) &
BACKEND_PID=$!

echo "Waiting for backend health (up to 120s)..."
if ! wait_for_health; then
  echo "WARN: Backend health check timed out." >&2
fi

echo "Starting Vite dev server..."
(
  cd "$REPO_ROOT/mock-board-ui"
  npm run dev
) &
VITE_PID=$!

trap 'kill $BACKEND_PID $VITE_PID 2>/dev/null || true' EXIT INT TERM

echo ""
echo "Ready:"
echo "  Admin UI:   http://localhost:5173"
echo "  Admin API:  http://localhost:8080/api/endpoints"
echo "  Mock plane: http://localhost:8081/<path>"
echo ""
echo "Press Ctrl+C to stop both servers."

wait
