---
phase: 22-confirmed-live-send
plan: 01
subsystem: api
tags: [live-send, confirm, draft-reject, timeout, try-match, D-01, D-02, D-04, D-08]

requires:
  - phase: 22-confirmed-live-send
    provides: Wave 0 @Disabled TryMatchLiveSenderTest gate stubs (22-00)
provides:
  - TryMatchLiveRequest/Response DTOs separate from evaluate (D-01)
  - TryMatchLiveSender confirm + validateSavedOnly + timeout clamp (D-02/D-04/D-08)
  - mock.try-match.live-timeout-ms default 5000
  - Enabled TryMatchLiveSenderTest gate cases (loopback/preview still @Disabled)
affects: [22-02, 22-03, 22-04]

tech-stack:
  added: []
  patterns:
    - "Live DTOs omit draft/scope/endpointId; @JsonIgnoreProperties(ignoreUnknown=false)"
    - "Boolean.TRUE.equals(confirm) + validateSavedOnly(JsonNode) Chinese IAE → GlobalExceptionHandler 400"
    - "effectiveTimeoutMs: null/negative → yml default 5000; clamp ≤30000"
    - "send() gate-then-IllegalStateException until 22-02 loopback"

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/TryMatchLiveRequest.java
    - src/main/java/com/mockboard/admin/dto/TryMatchLiveResponse.java
    - src/main/java/com/mockboard/admin/TryMatchLiveSender.java
  modified:
    - src/main/resources/application.yml
    - src/test/java/com/mockboard/admin/TryMatchLiveSenderTest.java

key-decisions:
  - "validateSavedOnly(JsonNode) for D-04 IAE unit AC; DTO ignoreUnknown=false for HTTP unknown draft/scope keys"
  - "requestLogId nullable always soft (P2); no sync log hard-require"
  - "LIVE-02 remains Pending in REQUIREMENTS — dirty CTA + HTTP ProblemDetail ITs land in 22-02/22-04"
  - "Loopback RestClient deferred; send throws IllegalStateException after gates (22-02)"

patterns-established:
  - "Separate live request/response records; reuse TryMatchRequest.Sample only"
  - "Gate unit tests without Tomcat; leave loopback/preview @Disabled until sender body exists"

requirements-completed: [LIVE-02]

coverage:
  - id: D1
    description: TryMatchLiveRequest/Response exist; no draft/scope fields; confirm + sample + timeoutMs
    requirement: LIVE-02
    verification:
      - kind: unit
        ref: mvn -q -DskipTests compile + draft/scope absence assert
        status: pass
    human_judgment: false
  - id: D2
    description: confirm missing/false → IllegalArgumentException Chinese detail; draft/scope → IAE
    requirement: LIVE-02
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=TryMatchLiveSenderTest" test
        status: pass
    human_judgment: false
  - id: D3
    description: live-timeout-ms default 5000; effectiveTimeoutMs clamp ≤30000; TryMatchService untouched
    requirement: LIVE-02
    verification:
      - kind: unit
        ref: TryMatchLiveSenderTest#timeoutMs_clampedToHardCapAndDefaultsWhenAbsent + yml key
        status: pass
    human_judgment: false

duration: 12min
completed: 2026-08-05
status: complete
---

# Phase 22 Plan 01: Live DTOs + Confirm/Draft/Timeout Gates Summary

**TryMatchLiveRequest/Response + TryMatchLiveSender gates enforce confirm:true, reject draft/scope misuse, and clamp live-timeout-ms (default 5000, ≤30s) before loopback lands.**

## Performance

- **Duration:** 12 min
- **Started:** 2026-08-05T11:54:00Z
- **Completed:** 2026-08-05T12:06:00Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- Added live-only DTOs separate from evaluate (D-01); no draft/scope/endpointId; `ignoreUnknown=false`
- `TryMatchLiveSender` enforces `Boolean.TRUE.equals(confirm)`, `validateSavedOnly` for draft/scope=draft (Chinese IAE), and timeout default/clamp (D-02/D-04/D-08)
- `mock.try-match.live-timeout-ms` default 5000 via env `MOCK_TRY_MATCH_LIVE_TIMEOUT_MS`
- Enabled Wave 0 confirm/draft/timeout unit tests; left loopback-host and preview-truncate `@Disabled` for 22-02
- `TryMatchService.evaluate` untouched; zero new Maven deps; no controller loopback yet

## Task Commits

Each task was committed atomically:

1. **Task 1: Add TryMatchLiveRequest/Response DTOs** - `d5d26bd` (feat)
2. **Task 2: TryMatchLiveSender confirm/draft/timeout gates + yml** - `35910da` (feat)

**Plan metadata:** docs(22-01) close-out commit (SUMMARY + STATE + ROADMAP)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/dto/TryMatchLiveRequest.java` — confirm + sample + optional timeoutMs
- `src/main/java/com/mockboard/admin/dto/TryMatchLiveResponse.java` — status/contentType/bodyPreview/durationMs/warnings + soft requestLogId
- `src/main/java/com/mockboard/admin/TryMatchLiveSender.java` — gates + stub post-gate throw
- `src/main/resources/application.yml` — live-timeout-ms:5000
- `src/test/java/com/mockboard/admin/TryMatchLiveSenderTest.java` — enabled gate cases

## Decisions Made

- Prefer typed DTO + `validateSavedOnly(JsonNode)` so unit AC gets Chinese IAE at same rigor as confirm; HTTP unknown-key 400 via `ignoreUnknown=false` in 22-02
- Soft `requestLogId` field present but always null until optional P2 sync discovery
- Do not mark LIVE-02 complete in REQUIREMENTS yet — server gates only; dirty/create disable + ProblemDetail ITs remain

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## Known Stubs

| Stub | File | Reason |
|------|------|--------|
| `send()` throws after gates | TryMatchLiveSender.java | Loopback RestClient in 22-02 |
| `@Disabled` loopback/preview tests | TryMatchLiveSenderTest.java | Enable in 22-02 |
| No `/try-match/live` controller | — | Deferred to 22-02 |

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for 22-02 (controller loopback + RestClient + enable HTTP ITs / remaining sender tests)
- No blockers; BranchSelector / Phase 21 near-miss untouched

## Self-Check: PASSED

- [x] TryMatchLiveRequest.java / TryMatchLiveResponse.java exist with required fields
- [x] Live request source has no draft/scope component names (automated assert)
- [x] confirm missing/false → IAE; draft/scope → IAE; timeout clamp ≤30000
- [x] application.yml live-timeout-ms default 5000
- [x] TryMatchService.java untouched
- [x] `mvn -q "-Dtest=TryMatchLiveSenderTest" test` green
- [x] `git log --grep=22-01` returns task commits

---
*Phase: 22-confirmed-live-send*
*Completed: 2026-08-05*
