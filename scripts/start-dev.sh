#!/usr/bin/env bash
# Start mock-board backend and Vite admin UI.
# Default ports 18080/18081 avoid conflicts with other apps on 8080.

set -euo pipefail
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"

if [[ -z "${JAVA_HOME:-}" ]]; then
  echo "ERROR: Set JAVA_HOME to your JDK 21 installation." >&2
  exit 1
fi

SERVER_PORT="${SERVER_PORT:-18080}"
MOCK_PORT="${MOCK_PORT:-18081}"
ADMIN_BASE="http://localhost:${SERVER_PORT}"

wait_for_api() {
  local url="${ADMIN_BASE}/api/endpoints"
  local max="${1:-180}"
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

echo "Starting mock-board backend (admin :${SERVER_PORT}, mock :${MOCK_PORT})..."
(
  cd "$REPO_ROOT"
  export SERVER_PORT MOCK_PORT
  mvn -q spring-boot:run
) &
BACKEND_PID=$!

echo "Waiting for ${ADMIN_BASE}/api/endpoints (up to 180s)..."
if ! wait_for_api 180; then
  echo "ERROR: mock-board API did not become ready." >&2
  kill "$BACKEND_PID" 2>/dev/null || true
  exit 1
fi

echo "Starting Vite dev server (proxy /api -> ${ADMIN_BASE})..."
(
  cd "$REPO_ROOT/mock-board-ui"
  export VITE_API_PROXY="$ADMIN_BASE"
  npm run dev
) &
VITE_PID=$!

trap 'kill $BACKEND_PID $VITE_PID 2>/dev/null || true' EXIT INT TERM

echo ""
echo "Ready:"
echo "  Admin UI:   http://localhost:5173"
echo "  Admin API:  ${ADMIN_BASE}/api/endpoints"
echo "  Mock plane: http://localhost:${MOCK_PORT}/<path>"
echo ""
echo "Press Ctrl+C to stop both servers."

wait
