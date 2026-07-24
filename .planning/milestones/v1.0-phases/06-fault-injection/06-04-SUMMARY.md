---
phase: 06-fault-injection
plan: 04
subsystem: qa-gate
tags: [fault-injection, e2e, playwright-cli, validation, d-35-gate]
requires:
  - phase: 06-fault-injection
    plan: 01
  - phase: 06-fault-injection
    plan: 02
  - phase: 06-fault-injection
    plan: 03
provides:
  - Playwright faults.spec.ts (delay, 500, overlay, edit echo)
  - e2e/helpers/endpoint.ts delayMs helpers
  - playwright-cli smoke scripts (ps1 + sh)
  - Full D-01–D-43 validation matrix with D-35 gate evidence
tech-stack:
  added: []
  patterns: [Playwright request timing assertions, playwright-cli run-code journeys, curl for non-2xx mock verification]
key-files:
  created:
    - mock-board-ui/e2e/faults.spec.ts
    - scripts/phase06-smoke-playwright-cli.ps1
    - scripts/phase06-smoke-playwright-cli.sh
    - scripts/phase06-smoke-journey.js
  modified:
    - mock-board-ui/e2e/helpers/endpoint.ts
    - .planning/phases/06-fault-injection/06-VALIDATION.md
    - src/test/java/com/mockboard/dispatch/FaultDispatchIT.java
requirements-completed: [FAULT-01, FAULT-02, FAULT-03]
completed: 2026-06-30
---

# Plan 06-04 Summary

**Phase 6 gate slice: Playwright fault journeys, playwright-cli smoke parity, and D-35 validation closure.**

## Accomplishments

- Added `e2e/faults.spec.ts` with four D-40 journeys: delay timing, status 500, delay+500 overlay, edit `delayMs` echo
- Extended `e2e/helpers/endpoint.ts` with `setBranchDelay` and `delayMs` in `fillBranchResponse`
- Added `scripts/phase06-smoke-playwright-cli.ps1` + `.sh` with stack readiness checks and three playwright-cli journeys (exit code on failure)
- Maintained `06-VALIDATION.md` with full D-01–D-43 traceability matrix and recorded D-35 gate run

## Tests added

| Artifact | Covers |
|----------|--------|
| `faults.spec.ts` @delay | D-40 delay timing + body |
| `faults.spec.ts` @error | D-40 / FAULT-02 status 500 + body |
| `faults.spec.ts` @overlay | D-14 / D-40 delay + 500 overlay |
| `faults.spec.ts` @echo | D-40 edit drawer `delayMs` persistence |
| `phase06-smoke-playwright-cli.*` | D-41 CLI smoke parity |
| `FaultDispatchIT` catchall cleanup | D-03 global fallback IT stability (shared DB pollution) |

## D-35 Gate (2026-06-30)

| Command | Result |
|---------|--------|
| `mvn test` | ✅ exit 0 |
| `mvn verify` | ✅ exit 0 |
| `cd mock-board-ui && npm test` | ✅ exit 0 (39 tests) |
| `cd mock-board-ui && npm run test:e2e -- e2e/faults.spec.ts` | ✅ exit 0 (4 tests) |
| `scripts/phase06-smoke-playwright-cli.ps1` | ✅ exit 0 (3 journeys) |

## Deviations

- Smoke scripts use `playwright-cli run-code --filename` with `@ADMIN_BASE@` placeholder substitution (not `process.env` — unavailable in run-code sandbox)
- Windows smoke uses `curl.exe` for mock-plane 4xx/5xx body capture (Invoke-WebRequest error handling unreliable for 500)
- `FaultDispatchIT.globalFallbackPathReturnsImmediatelyWithoutDelay` clears `ANY /**` catchall pollution from shared IT DB before asserting global fallback (same pattern as `MockDispatchIT`)

## Blockers

None — D-35 gate green.
