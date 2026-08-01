---
phase: 18-try-match-dry-run
plan: 03
subsystem: admin
tags: [TryMatchController, RestClient, try-match, TRY-01, TRY-02, TRY-03, TRY-05, D-01, D-03]

requires:
  - phase: 18-try-match-dry-run
    plan: 02
    provides: TryMatchService + TryMatchRequest/Response DTOs
provides:
  - Collection-level POST /api/endpoints/try-match (D-01)
  - RestClient RANDOM_PORT IT for draft/endpoint scopes, no log write, mock-plane branchId parity, body/method validation (D-03, D-12, TRY-05)
affects: [18-try-match-dry-run wave 4 TryMatchPanel frontend]

tech-stack:
  added: []
  patterns:
    - "TryMatchController @RequestMapping(/api/endpoints) + @PostMapping(/try-match) — separate controller, not /{id}/try-match"
    - "TryMatchApiTest: RestClient RANDOM_PORT + isolated h2:mem + lowered request-body-max-bytes for T-18-01"

key-files:
  created:
    - src/main/java/com/mockboard/admin/TryMatchController.java
    - src/test/java/com/mockboard/admin/TryMatchApiTest.java
  modified: []

key-decisions:
  - "Isolated jdbc:h2:mem for TryMatchApiTest to avoid file-H2 lock when a local server holds data/mockboard.mv.db"
  - "DynamicPropertySource mock.matching.request-body-max-bytes=64 so oversized-body IT stays cheap"
  - "Parity via distinctive vip query-branch body on mock.port then compare try-match branchId (no log wait)"

patterns-established:
  - "Pattern: collection-level admin dry-run beside MockEndpointController without MockDispatchFilter injection"
  - "Pattern: RestClient admin + mockPort clients for branchId parity (D-03)"

requirements-completed: [TRY-01, TRY-02, TRY-03, TRY-05]

coverage:
  - id: D1
    description: POST /api/endpoints/try-match draft scope returns matched + branchId + AttributionPayload
    requirement: TRY-01
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/admin/TryMatchApiTest.java#draftScope_matchingSample_returnsHitWithAttribution
        status: pass
    human_judgment: false
  - id: D2
    description: Endpoint scope after admin create returns scopeUsed endpoint
    requirement: TRY-02
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/admin/TryMatchApiTest.java#endpointScope_afterCreate_returnsEndpointScopeUsed
        status: pass
    human_judgment: false
  - id: D3
    description: Successful try-match leaves RequestLogRepository.count unchanged
    requirement: TRY-05
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/admin/TryMatchApiTest.java#tryMatch_doesNotWriteRequestLog
        status: pass
    human_judgment: false
  - id: D4
    description: Dry-run branchId equals mock-plane winning branch for same query sample
    requirement: TRY-05
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/admin/TryMatchApiTest.java#dryRunBranchId_matchesMockPlaneHit
        status: pass
    human_judgment: false
  - id: D5
    description: Oversized sample body and missing method/path return 400 ProblemDetail
    requirement: TRY-05
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/admin/TryMatchApiTest.java#oversizedSampleBody_returns400ProblemDetail
        status: pass
      - kind: integration
        ref: src/test/java/com/mockboard/admin/TryMatchApiTest.java#missingSampleMethodOrPath_returns400
        status: pass
    human_judgment: false

duration: 15min
completed: 2026-08-01
status: complete
---

# Phase 18 Plan 03: TryMatchController + RestClient IT Summary

**Exposed `POST /api/endpoints/try-match` with RestClient ITs proving draft/endpoint scopes, no log write, and branchId parity vs mock plane**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-08-01T00:29:00Z
- **Completed:** 2026-08-01T00:38:53Z
- **Tasks:** 2 (RED then GREEN)
- **Files modified:** 2 (+ SUMMARY)

## Accomplishments

- Added `TryMatchController` — collection-level `POST /try-match` under `/api/endpoints`, delegates to match-only `TryMatchService`
- Added `TryMatchApiTest` (6) — draft hit + attribution, endpoint scope, RequestLog count unchanged, mock-plane parity, oversized body 400, missing method/path 400
- Zero Flyway / pom.xml changes; controller never touches `MockDispatchFilter`

## Task Commits

Single atomic commit for this plan (per executor instructions):

1. **Task 1+2: RED/GREEN TryMatchController + RestClient IT** - `feat(18-03): expose POST try-match with RestClient parity IT`

**Plan metadata:** included in same commit as SUMMARY

## Files Created/Modified

- `src/main/java/com/mockboard/admin/TryMatchController.java` - Collection-level try-match endpoint (D-01)
- `src/test/java/com/mockboard/admin/TryMatchApiTest.java` - RestClient contract + parity + no-log (D-12)
- `.planning/phases/18-try-match-dry-run/18-03-SUMMARY.md` - This summary

## Decisions Made

- Use isolated `h2:mem` for the IT class so file-H2 lock from a running local server does not flake context load
- Cap body bytes to 64 via DynamicPropertySource for the DoS/size IT (same property as production)
- Parity asserts known vip branchId after distinctive mock-plane body, rather than waiting on async logs

## Deviations from Plan

- **TryMatchApiTest** uses in-memory H2 + Flyway placeholder (like `RequestLogIT`) instead of the shared file DB used by `MockEndpointApiTest` — required for reliable context load when `data/mockboard.mv.db` is locked.

**Total deviations:** 1
**Impact on plan:** Positive — same RestClient RANDOM_PORT contract; more isolation

## Issues Encountered

- First run failed: H2 file DB locked by a local Java process. Fixed by mem datasource override.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Ready for plan 04 TryMatchPanel frontend consuming `POST /api/endpoints/try-match`.

## Verification

```text
mvn -Dtest=TryMatchApiTest,TryMatchServiceTest,EndpointIndexerTest test  (JAVA_HOME=zulu-jdk21.0.9)
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## Self-Check: PASSED

- [x] TryMatchController maps POST /api/endpoints/try-match (not /{id}/try-match)
- [x] TryMatchApiTest uses RestClient RANDOM_PORT (no MockMvc)
- [x] TryMatchApiTest + TryMatchServiceTest + EndpointIndexerTest green (17 tests)
- [x] No Flyway / pom.xml changes
- [x] Controller does not call MockDispatchFilter

---
*Phase: 18-try-match-dry-run*
*Completed: 2026-08-01*
