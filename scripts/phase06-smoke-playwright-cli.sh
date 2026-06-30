#!/usr/bin/env bash
# Phase 6 playwright-cli smoke gate (D-41).
# Requires: dev stack on 18080/18081, built SPA, playwright-cli or npx @playwright/cli.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SERVER_PORT="${SERVER_PORT:-18080}"
MOCK_PORT="${MOCK_PORT:-18081}"
ADMIN_BASE="${ADMIN_BASE:-http://127.0.0.1:${SERVER_PORT}}"
MOCK_BASE="${MOCK_PLANE_BASE_URL:-http://127.0.0.1:${MOCK_PORT}}"
JOURNEY_SCRIPT="${REPO_ROOT}/scripts/phase06-smoke-journey.js"

step() { echo "[phase06-smoke] $*"; }
fail() { echo "[phase06-smoke] FAIL: $*" >&2; exit 1; }

http_ok() {
  local url="$1"
  local code
  code="$(curl -s -o /dev/null -w '%{http_code}' --connect-timeout 5 "$url" || true)"
  [[ "$code" =~ ^2 ]]
}

resolve_cli() {
  if command -v playwright-cli >/dev/null 2>&1; then
    echo "playwright-cli"
  elif command -v npx >/dev/null 2>&1; then
    echo "npx --yes @playwright/cli@latest"
  else
    fail "playwright-cli not found. Install: npm install -g @playwright/cli@latest"
  fi
}

step "Readiness: admin API ${ADMIN_BASE}/api/endpoints"
http_ok "${ADMIN_BASE}/api/endpoints" || fail "Admin API not ready at ${ADMIN_BASE}"

step "Readiness: admin UI ${ADMIN_BASE}"
http_ok "${ADMIN_BASE}" || fail "Admin UI not reachable at ${ADMIN_BASE}"

step "Readiness: mock plane ${MOCK_BASE}"
mock_code="$(curl -s -o /dev/null -w '%{http_code}' --connect-timeout 5 "${MOCK_BASE}/__health_probe_smoke__" || true)"
[[ "$mock_code" == "404" || "$mock_code" =~ ^2 ]] || fail "Mock plane not reachable at ${MOCK_BASE}"

[[ -f "$JOURNEY_SCRIPT" ]] || fail "Missing ${JOURNEY_SCRIPT}"

CLI="$(resolve_cli)"
SMOKE_SUFFIX="${SMOKE_SUFFIX:-$(date +%s%3N)}"

render_journey_script() {
  local journey="$1"
  sed -e "s|@ADMIN_BASE@|${ADMIN_BASE}|g" \
      -e "s|@JOURNEY@|${journey}|g" \
      -e "s|@SMOKE_SUFFIX@|${SMOKE_SUFFIX}-${journey}|g" \
      "${JOURNEY_SCRIPT}"
}

run_journey() {
  local journey="$1"
  local expected_status="$2"
  local min_elapsed_ms="$3"

  step "Journey: ${journey}"
  temp_script="$(mktemp)"
  render_journey_script "${journey}" > "${temp_script}"

  $CLI open "${ADMIN_BASE}" >/dev/null

  raw="$($CLI run-code --filename="${temp_script}" 2>&1)" || {
    rm -f "${temp_script}"
    $CLI close >/dev/null 2>&1 || true
    fail "playwright-cli run-code failed for ${journey}: ${raw}"
  }
  rm -f "${temp_script}"

  json_line="$(printf '%s\n' "$raw" | awk '/^### Result$/{getline; print; exit}')"
  if [[ -z "$json_line" ]]; then
    fail "No JSON result from journey ${journey}: ${raw}"
  fi
  parsed="$(printf '%s' "$json_line" | node -e "let s=require('fs').readFileSync(0,'utf8').trim(); if(s.startsWith('\"')) s=JSON.parse(s); const o=typeof s==='string'?JSON.parse(s):s; process.stdout.write(o.path+'\t'+o.body);")"
  path="${parsed%%$'\t'*}"
  expected_body="${parsed#*$'\t'}"
  [[ -n "$path" && -n "$expected_body" ]] || fail "Could not parse journey result: ${json_line}"

  sleep 0.3
  start_ms="$(date +%s%3N)"
  response_file="$(mktemp)"
  status="$(curl -s -o "$response_file" -w '%{http_code}' --connect-timeout 30 "${MOCK_BASE}${path}")"
  end_ms="$(date +%s%3N)"
  body="$(cat "$response_file")"
  rm -f "$response_file"
  elapsed=$((end_ms - start_ms))

  $CLI close >/dev/null 2>&1 || true

  [[ "$status" == "$expected_status" ]] || fail "${journey}: expected HTTP ${expected_status} got ${status} body=${body}"
  [[ "$body" == "$expected_body" ]] || fail "${journey}: unexpected body '${body}'"
  if [[ "$min_elapsed_ms" -gt 0 && "$elapsed" -lt "$min_elapsed_ms" ]]; then
    fail "${journey}: elapsed ${elapsed}ms < ${min_elapsed_ms}ms minimum"
  fi
  step "OK ${journey} path=${path} status=${status} elapsed=${elapsed}ms"
}

run_journey delay 200 350
run_journey error 500 0
run_journey overlay 500 350

step "All journeys passed."
exit 0
