---
phase: 22-confirmed-live-send
plan: 02
subsystem: api
tags: [live-send, loopback, RestClient, try-match, request-log, D-01, D-07, D-08, D-09, D-10]

requires:
  - phase: 22-confirmed-live-send
    provides: TryMatchLiveRequest/Response + confirm/draft/timeout gates (22-01)
provides:
  - TryMatchLiveSender RestClient loopback to 127.0.0.1:{mock.port} (D-07)
  - POST /api/endpoints/try-match/live controller route (D-01)
  - Body preview truncate ≤8192 + timeout → 200+warnings (D-08/D-09)
  - Enabled TryMatchApiTest live contracts (confirm/draft/log/fault/parity/LIVE-04)
affects: [22-03, 22-04]

tech-stack:
  added: []
  patterns:
    - "RestClient + SimpleClientHttpRequestFactory connect 2s / read=effectiveTimeoutMs"
    - "Fixed host 127.0.0.1; port from @Value mock.port only (SSRF-safe)"
    - "ResourceAccessException → TryMatchLiveResponse warnings; admin HTTP 200"
    - "Controller JsonNode → validateSavedOnly → convertValue → send (Chinese draft reject)"
    - "Live log assert via flush-interval-ms=50 + waitForPersistedLog poll"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/admin/TryMatchLiveSender.java
    - src/main/java/com/mockboard/admin/TryMatchController.java
    - src/test/java/com/mockboard/admin/TryMatchLiveSenderTest.java
    - src/test/java/com/mockboard/admin/TryMatchApiTest.java

key-decisions:
  - "Controller binds JsonNode first so validateSavedOnly yields Chinese 400 for draft/scope before typed convert"
  - "requestLogId remains soft null (P2); live response does not sync-discover log id"
  - "Cheap LIVE-03 IT uses delayMs=150 + status 503 under timeoutMs=5000"
  - "LIVE-02 stays Pending in REQUIREMENTS until dirty/create CTA (22-04); server confirm/draft HTTP covered here"

patterns-established:
  - "Loopback helpers package-visible (loopbackBaseUrl/buildLoopbackUri/truncateBodyPreview) for unit AC without Tomcat"
  - "exchange() captures any mock status; never retrieve()-throw on 4xx/5xx mock responses"

requirements-completed: [LIVE-02, LIVE-03, LIVE-04]

duration: 14min
completed: 2026-08-05
status: complete
---

# Phase 22 Plan 02: Loopback RestClient + Live Controller Summary

**Confirmed live send via RestClient to `127.0.0.1:{mock.port}` through MockDispatchFilter, with separate `/try-match/live`, confirm/draft 400 gates, log writes, and evaluate-still-dry ITs.**

## Performance

- **Duration:** 14 min
- **Started:** 2026-08-05T12:14:24Z
- **Completed:** 2026-08-05T12:28:16Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- `TryMatchLiveSender` issues SSRF-safe loopback RestClient; truncates bodyPreview ≤8192; maps timeout/`ResourceAccessException` to warnings (admin stays 200)
- `TryMatchController` exposes `POST /api/endpoints/try-match/live`; evaluate `POST /try-match` unchanged
- Enabled Wave 0 API stubs: confirm 400, draft/scope 400, live log write, delay+503 fault, LIVE-04 dry evaluate, D-10 branchId parity
- `TryMatchService.evaluate` / BranchSelector / Phase 21 near-miss untouched; zero new Maven deps

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement loopback RestClient send + preview truncate** - `8457107` (feat)
2. **Task 2: Controller route + TryMatchApiTest live contracts** - `3e8c1a4` (feat)

**Plan metadata:** docs(22-02) close-out commit (SUMMARY + STATE + ROADMAP)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/TryMatchLiveSender.java` — RestClient loopback + truncate + timeout warnings
- `src/main/java/com/mockboard/admin/TryMatchController.java` — `/try-match/live` + JsonNode draft gate
- `src/test/java/com/mockboard/admin/TryMatchLiveSenderTest.java` — enabled loopback/preview/unreachable warnings
- `src/test/java/com/mockboard/admin/TryMatchApiTest.java` — live HTTP contracts + flush-interval-ms=50

## Decisions Made

- Prefer JsonNode → `validateSavedOnly` → `convertValue` so draft/scope misuse returns Chinese ProblemDetail (same rigor as unit gates), not only Jackson English unrecognized-field text
- Soft `requestLogId` stays null; ITs poll `RequestLogRepository` asynchronously
- LIVE-03 cheap fault fixture: short delay + HTTP 503 under generous live timeout

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] JsonNode bind for Chinese draft/scope HTTP detail**
- **Found during:** Task 2 (controller + draft IT)
- **Issue:** `@RequestBody TryMatchLiveRequest` + `ignoreUnknown=false` alone yields English Jackson ProblemDetail for unknown `draft`/`scope` keys
- **Fix:** Bind `JsonNode`, call `validateSavedOnly`, then `convertValue` to typed request
- **Files modified:** `TryMatchController.java`
- **Verification:** `live_draftPayloadOrScopeDraft_returns400ProblemDetail` asserts body contains `草稿`
- **Committed in:** `3e8c1a4` (Task 2)

---

**Total deviations:** 1 auto-fixed (1 missing critical)
**Impact on plan:** Improves LIVE-02/D-04 HTTP contract clarity; no scope creep.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for 22-03 (panel Modal + secondary live CTA / `postTryMatchLive`)
- Server live path complete; dirty/create disable remains 22-04 for full LIVE-02 UI slice
- No blockers; evaluate dry + BranchSelector semantics preserved

## Self-Check: PASSED

- [x] `TryMatchController` exposes `POST /api/endpoints/try-match/live`
- [x] Sender URLs host `127.0.0.1` + configured `mock.port` only
- [x] bodyPreview truncated at 8192; timeout path returns warnings
- [x] confirm / draft/scope → 400 ProblemDetail
- [x] confirmed live increases `request_log`; evaluate does not
- [x] delay+503 under live covered; branchId parity IT green
- [x] `TryMatchService` has no MockDispatchFilter / RequestLogWriter
- [x] `mvn -q "-Dtest=TryMatchApiTest,TryMatchLiveSenderTest,TryMatchServiceTest" test` green
- [x] `git log --grep=22-02` returns task commits

---
*Phase: 22-confirmed-live-send*
*Completed: 2026-08-05*
