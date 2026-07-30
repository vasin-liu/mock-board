# Phase 15 — Deferred Items

## Pre-existing (out of scope for 15-01)

| Item | Notes |
|------|-------|
| `mock-board-ui/src/components/EndpointDrawer.test.tsx:963` — `tsc` TS2345: `{ ok: true }` missing `endpoint` on `UpdateEndpointResult` | Discovered during 15-01 Task 1 verify (`npx tsc -p tsconfig.app.json --noEmit`). Unrelated to `matchSummaries` / QH-03. No `matchSummaries` TS errors. Fix in a later chore or COMPAT phase if suite gate requires clean `tsc`. |
