---
phase: 10-extended-faults
plan: 01
subsystem: api
tags: [faultMode, validation, ResponseBranch, IndexedBranch, MatchResult, BeanValidation]

requires:
  - phase: 06-fault-injection
    provides: delayMs flat field, BranchConfigValidator, DelayScheduler spine
provides:
  - Flat FaultMode/TimeoutStyle/MalformedPreset enums on ResponseBranch
  - IndexedBranch + MatchResult + RouteRegistry fault field pass-through
  - BranchConfigValidator cross-field matrix (D-04/D-06)
  - MockEndpointApiTest reject/accept matrix for FAULT-04/05/06 save gates
affects: [10-02-malformed-tomcat, 10-03-dispatch, 10-04-logs-live, 10-05-ui]

tech-stack:
  added: []
  patterns:
    - Flat nullable fault fields after delayMs (no nested fault{})
    - @JsonProperty snake_case wire names matching BodyMode
    - IllegalArgumentException validation → 400 (no soft-clamp)

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/admin/BranchConfigValidator.java
    - src/main/java/com/mockboard/admin/EndpointMigrationRunner.java
    - src/main/java/com/mockboard/engine/matching/IndexedBranch.java
    - src/main/java/com/mockboard/engine/matching/MatchResult.java
    - src/main/java/com/mockboard/engine/routing/RouteRegistry.java
    - src/test/java/com/mockboard/admin/MockEndpointApiTest.java

key-decisions:
  - "Kept enums nested on MockConfig with @JsonProperty wire names timeout/connection_reset/malformed"
  - "Task 1 RED used Map/JSON payloads so tests compile before domain arity exists"

patterns-established:
  - "Pattern: ResponseBranch → IndexedBranch → MatchResult → RouteRegistry for new flat fields"
  - "Pattern: BranchConfigValidator matrix Required/Forbidden per faultMode"

requirements-completed: [FAULT-04, FAULT-05, FAULT-06]

duration: 25min
completed: 2026-07-21
---

# Phase 10 Plan 01: Flat faultMode model + validation Summary

**Flat `faultMode`/`timeoutStyle`/`malformedPreset` on ResponseBranch with LIVE-01 index threading and save-time cross-field rejection (D-01–D-06)**

## Performance

- **Duration:** 25 min
- **Started:** 2026-07-21T06:26:33Z
- **Completed:** 2026-07-21T06:50:00Z
- **Tasks:** 2
- **Files modified:** 19

## Accomplishments

- Added `FaultMode`, `TimeoutStyle`, `MalformedPreset` enums and nullable fields on `ResponseBranch` (no Flyway)
- Threaded fault fields through `IndexedBranch`, `MatchResult.from`, and `RouteRegistry.toIndexedEndpoint`
- Enforced RESEARCH Pattern 5 matrix in `BranchConfigValidator` (reject illegal combos with clear messages)
- API reject/accept matrix in `MockEndpointApiTest` covering timeout/RST/malformed + omit/null

## Task Commits

Each task was committed atomically:

1. **Task 1: RED API tests for faultMode validation matrix** - `ee20005` (test)
2. **Task 2: Implement enums, fields, index threading, validator** - `20e5afc` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `src/main/java/com/mockboard/domain/MockConfig.java` — enums + ResponseBranch fault fields + OpenAPI schema
- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — cross-field faultMode matrix
- `src/main/java/com/mockboard/admin/EndpointMigrationRunner.java` — constructor arity + preserve fault fields on migrate
- `src/main/java/com/mockboard/engine/matching/IndexedBranch.java` — fault accessors
- `src/main/java/com/mockboard/engine/matching/MatchResult.java` — fault snapshot for dispatch
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — `rb.faultMode()` pass-through
- `src/test/java/com/mockboard/admin/MockEndpointApiTest.java` — reject/accept matrix
- Test fixtures across FaultDispatch*/BranchDispatch*/Script*/matching/logging — trailing null arity

## Decisions Made

- Nested enums on `MockConfig` with exact wire names from D-02/D-05/D-09
- RED tests posted raw JSON Maps so Task 1 could fail without domain symbols first

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] Left FAULT-04/05/06 Pending in REQUIREMENTS.md**
- **Found during:** Close-out (requirements.mark-complete)
- **Issue:** Plan frontmatter lists FAULT-04/05/06 but this plan only delivers the data/validation contract; dispatch behavior lands in later plans
- **Fix:** Reverted REQUIREMENTS checkboxes to Pending after gsd-tools mark-complete
- **Files modified:** `.planning/REQUIREMENTS.md`
- **Verification:** FAULT-04/05/06 show `[ ]` / Pending
- **Committed in:** `4576cb3`

---

**Total deviations:** 1 auto-fixed (requirements tracking)
**Impact on plan:** No code scope change; avoids falsely closing phase requirements early.

## Issues Encountered

- PowerShell bulk-replace briefly inserted literal `` `r`n `` into a few fixtures; fixed before GREEN compile
- Pre-existing dirty edits on `BranchDispatchIT` / `ScriptSandboxIT` left unstaged (arity-only committed; WIP restored to working tree)

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Contract + indexing ready for 10-02 (malformed factory / Tomcat close-RST) and 10-03 (dispatch executors)
- No Flyway migration added

## Verification

- `./mvnw.cmd -t toolchains.xml -q test` — EXIT=0 (full Surefire green)
- No new files under `src/main/resources/db/migration` for fault columns

## Self-Check: PASSED

---
*Phase: 10-extended-faults*
*Completed: 2026-07-21*
