---
phase: 18-try-match-dry-run
plan: 02
subsystem: admin
tags: [TryMatchService, DTOs, matchContext, AttributionBuilder, TRY-01, TRY-02, TRY-05]

requires:
  - phase: 18-try-match-dry-run
    plan: 01
    provides: Shared EndpointIndexer.index for draft ephemeral tables
provides:
  - TryMatchRequest / TryMatchResponse admin DTOs (D-01)
  - Match-only TryMatchService over matchContext + AttributionBuilder (D-02)
  - Draft ephemeral single-endpoint table; endpoint-scoped registry filter; live full table (D-04, D-05)
  - Unit coverage for scopes, attribution, body cap, missing fields
affects: [18-try-match-dry-run wave 3 TryMatchController IT]

tech-stack:
  added: []
  patterns:
    - "TryMatchService(RouteRegistry, ObjectMapper, maxBytes) — no dispatch/delay/render/log collaborators"
    - "scope draft → EndpointIndexer + RoutingTable(List.of(ep)); endpoint → filter current().endpoints(); live → full table"
    - "IllegalArgumentException Chinese details for oversized body / missing method|path → GlobalExceptionHandler ProblemDetail"

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/TryMatchRequest.java
    - src/main/java/com/mockboard/admin/dto/TryMatchResponse.java
    - src/main/java/com/mockboard/admin/TryMatchService.java
    - src/test/java/com/mockboard/admin/TryMatchServiceTest.java
  modified:
    - src/main/java/com/mockboard/engine/routing/RoutingTable.java

key-decisions:
  - "RoutingTable.endpoints() public accessor for endpoint-scope filter without RouteRegistry API churn"
  - "branchName resolved from draft MockConfig.responses by branchId; null for endpoint/live (IndexedBranch has no name)"
  - "Empty/disabled draft → IllegalArgumentException 试匹配草稿没有可启用的响应分支 (Pitfall 7)"

patterns-established:
  - "Pattern: evaluate-only admin service builds MatchRequest like MockDispatchFilter helpers then calls matchContext only"
  - "Pattern: Chinese IllegalArgumentException messages for try-match validation (body cap / missing fields)"

requirements-completed: [TRY-01, TRY-02, TRY-03, TRY-05]

coverage:
  - id: D1
    description: Draft scope hit returns matched + branchId + AttributionPayload + scopeUsed draft
    requirement: TRY-01
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/admin/TryMatchServiceTest.java#draftScope_matchingSample_returnsHitWithAttribution
        status: pass
    human_judgment: false
  - id: D2
    description: Path miss uses AttributionBuilder.buildStatic(NO_MATCH)
    requirement: TRY-03
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/admin/TryMatchServiceTest.java#draftScope_pathMismatch_returnsNoMatchAttribution
        status: pass
    human_judgment: false
  - id: D3
    description: Endpoint scope filters registry to endpointId (ignores sibling priority)
    requirement: TRY-02
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/admin/TryMatchServiceTest.java#endpointScope_filtersRegistryToEndpointId
        status: pass
    human_judgment: false
  - id: D4
    description: Oversized sample body / missing method|path reject with Chinese IllegalArgumentException
    requirement: TRY-05
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/admin/TryMatchServiceTest.java#sampleBodyLargerThanMaxBytes_throwsChineseSizeLimit
        status: pass
      - kind: unit
        ref: src/test/java/com/mockboard/admin/TryMatchServiceTest.java#missingSampleMethodOrPath_throwsChineseMissingField
        status: pass
    human_judgment: false

duration: 12min
completed: 2026-08-01
status: complete
---

# Phase 18 Plan 02: TryMatch DTOs + match-only Service Summary

**Match-only `TryMatchService` + DTOs evaluate draft/endpoint scopes via shared `matchContext` and `AttributionBuilder` with body-size rejection (D-01..D-07, TRY-05)**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-08-01T00:13:00Z
- **Completed:** 2026-08-01T00:26:13Z
- **Tasks:** 2 (RED then GREEN)
- **Files modified:** 5 (+ SUMMARY)

## Accomplishments

- Added `TryMatchRequest` / `TryMatchResponse` under `admin.dto` (sample + scope + draft/endpointId; hit/miss + attribution + warnings)
- Implemented `TryMatchService.evaluate` — MatchRequest parity helpers, draft ephemeral table via `EndpointIndexer`, endpoint filter, live full table; no dispatch/delay/render/log
- `RoutingTable.endpoints()` accessor for scoped filtering
- `TryMatchServiceTest` (6) covering draft hit/miss, endpoint filter, body cap, missing fields, query-rule branch

## Task Commits

Single atomic commit for this plan (per executor instructions):

1. **Task 1+2: RED/GREEN TryMatchService + DTOs** - `feat(18-02): add match-only TryMatchService and DTOs`

**Plan metadata:** included in same commit as SUMMARY

## Files Created/Modified

- `src/main/java/com/mockboard/admin/dto/TryMatchRequest.java` - Request contract (D-01)
- `src/main/java/com/mockboard/admin/dto/TryMatchResponse.java` - Response contract (D-01, D-06)
- `src/main/java/com/mockboard/admin/TryMatchService.java` - Match-only orchestration (D-02)
- `src/main/java/com/mockboard/engine/routing/RoutingTable.java` - `endpoints()` for endpoint scope
- `src/test/java/com/mockboard/admin/TryMatchServiceTest.java` - Unit coverage
- `.planning/phases/18-try-match-dry-run/18-02-SUMMARY.md` - This summary

## Decisions Made

- Exposed `RoutingTable.endpoints()` rather than adding a `RouteRegistry.forEndpoint` helper — keeps registry rebuild side effects untouched
- `branchName` only populated when draft `MockConfig` is present (indexer does not carry display names)
- Prefer 400 via `IllegalArgumentException` when draft indexes empty (no enabled branches)

## Deviations from Plan

- **RoutingTable.java** modified (not listed in plan `files_modified`) to expose `endpoints()` — required for D-05 endpoint-scope filter without reflection.

**Total deviations:** 1
**Impact on plan:** Positive — unblocks endpoint scope; no API surface for controller yet

## Issues Encountered

None — set `JAVA_HOME` to Zulu JDK 21.0.9 for Maven (shell default was JDK 8). PowerShell requires quoting `-Dtest=A,B`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Ready for plan 03 HTTP controller + MockMvc/IT. No Flyway, no Maven deps, no controller in this plan.

## Verification

```text
mvn -Dtest=TryMatchServiceTest,EndpointIndexerTest test  (JAVA_HOME=zulu-jdk21.0.9)
Tests run: 11, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## Self-Check: PASSED

- [x] TryMatchRequest / TryMatchResponse exist under admin.dto
- [x] TryMatchService calls matchContext + AttributionBuilder; no MockDispatchFilter / DelayScheduler / render / RequestLogWriter
- [x] TryMatchServiceTest + EndpointIndexerTest green (11 tests)
- [x] No Flyway / pom.xml changes
- [x] Chinese IllegalArgumentException messages for body cap and missing method/path

---
*Phase: 18-try-match-dry-run*
*Completed: 2026-08-01*
