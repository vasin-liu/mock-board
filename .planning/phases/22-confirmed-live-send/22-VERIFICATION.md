---
phase: 22-confirmed-live-send
verified: 2026-08-05T14:21:04.586Z
status: passed
score: 4/4 must-haves verified
overrides_applied: 0
re_verification: false
---

# Phase 22: Confirmed Live Send Verification Report

**Phase Goal:** Operators can explicitly confirm a live send to the local mock plane from Try Match, while evaluate-only remains the default with zero mock-plane side effects.
**Verified:** 2026-08-05T14:21:04.586Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
| --- | ------- | ---------- | -------------- |
| 1 | Try Match remains evaluate-only by default; live send requires an explicit secondary confirmation that lists side effects (logs, faults/delays, scripts) | ✓ VERIFIED | Separate `POST /try-match` vs `/try-match/live` (`TryMatchController`); primary CTA `运行试匹配` + title `试匹配（不发真实请求）` unchanged; secondary danger `真发到 Mock 面` opens Modal with `将写入调用日志` / `可能触发延迟 / 超时 / RST / 畸形故障` / `将执行模板或脚本` before `postTryMatchLive`; Vitest Modal/CTA cases green |
| 2 | Live send is rejected unless the server receives an explicit confirm flag; unsaved/dirty draft forms disable live send (live uses saved registry only; evaluate stays draft-first) | ✓ VERIFIED | `Boolean.TRUE.equals(confirm)` + `validateSavedOnly` reject draft/`scope=draft` → 400 (`TryMatchLiveSender` / `TryMatchApiTest.live_confirm*` / `live_draft*`); UI `formDirty`/`endpointId` gate + EndpointDrawer `formDirty` useState wiring; evaluate still accepts `scope=draft` |
| 3 | Confirmed live send hits the local mock plane (loopback), writes call logs, and can trigger configured faults — result can be correlated with the evaluate branch id for parity checks | ✓ VERIFIED | `RestClient` → `http://127.0.0.1:{mock.port}` only (`LOOPBACK_HOST`); `confirmedLive_writesRequestLogRow` + `confirmedLive_withDelayOrFaultUnderTimeout_*` (503); `afterSave_evaluateBranchId_equalsLiveLogBranchId_equalsMockPortHit`; panel `已保存配置 · mock 面` + parity helper |
| 4 | Evaluate-only path continues to produce zero mock-plane traffic and zero new call-log writes (Phase 18 contract preserved) | ✓ VERIFIED | `TryMatchService` has no RestClient/MockDispatchFilter/RequestLogWriter; `tryMatch_doesNotWriteRequestLog` + `evaluatePost_stillLeavesRequestLogCountUnchanged`; SPA never fetches mock.port (admin `/try-match/live` only) |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
| -------- | ----------- | ------ | ------- |
| `src/main/java/com/mockboard/admin/dto/TryMatchLiveRequest.java` | Live request separate from evaluate; `confirm` | ✓ VERIFIED | `confirm` + `sample` + optional `timeoutMs`; `ignoreUnknown=false`; no draft/scope fields |
| `src/main/java/com/mockboard/admin/dto/TryMatchLiveResponse.java` | Live echo + soft log id | ✓ VERIFIED | status/contentType/bodyPreview/durationMs/requestLogId/warnings |
| `src/main/java/com/mockboard/admin/TryMatchLiveSender.java` | Confirm/draft gates + loopback RestClient | ✓ VERIFIED | `Boolean.TRUE.equals`; `127.0.0.1`; timeout clamp ≤30000; preview truncate 8192 |
| `src/main/java/com/mockboard/admin/TryMatchController.java` | `POST /try-match/live` mapping | ✓ VERIFIED | JsonNode → `validateSavedOnly` → convert → `send` |
| `src/main/resources/application.yml` | `live-timeout-ms` default 5000 | ✓ VERIFIED | `mock.try-match.live-timeout-ms: ${MOCK_TRY_MATCH_LIVE_TIMEOUT_MS:5000}` |
| `mock-board-ui/src/api/tryMatch.ts` | `postTryMatchLive` | ✓ VERIFIED | `fetch('/api/endpoints/try-match/live')`; confirm typed |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | Secondary CTA + Modal + live result | ✓ VERIFIED | `try-match-live` / `try-match-live-modal` / `try-match-live-result` |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | `formDirty` → panel | ✓ VERIFIED | `useState` + `formDirty={formDirty}`; create omits `endpointId` |
| `src/test/java/com/mockboard/admin/TryMatchLiveSenderTest.java` | Unit gates | ✓ VERIFIED | 6 tests green |
| `src/test/java/com/mockboard/admin/TryMatchApiTest.java` | Live API + LIVE-04 regression | ✓ VERIFIED | 13 tests green (incl. live + evaluate dry) |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | Modal/dirty/in-flight/result | ✓ VERIFIED | Phase 22 describe; suite 25/25 |

### Key Link Verification

| From | To | Via | Status | Details |
| ---- | --- | ---- | ------- | ------- |
| `POST /try-match` | `TryMatchService.evaluate` | Dry-run only | ✓ WIRED | Unchanged evaluate mapping |
| `POST /try-match/live` | `TryMatchLiveSender.send` | confirm + saved-only then RestClient | ✓ WIRED | Controller JsonNode path |
| `TryMatchLiveSender` | `MockDispatchFilter` | `http://127.0.0.1:{mock.port}{path}` | ✓ WIRED | Loopback host fixed; no client URL |
| Confirmed live | `request_log` | Same async filter writer path | ✓ WIRED | IT asserts row + branchId |
| Modal OK | `postTryMatchLive` | `confirm:true` once | ✓ WIRED | Vitest no-call until OK; in-flight guard |
| EndpointDrawer Form dirty | `TryMatchPanel.formDirty` | useState re-render | ✓ WIRED | Create-mode no endpointId |
| Live result | evaluate outcome | Side-by-side parity helper | ✓ WIRED | `try-match-live-result` beside evaluate |

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
| -------- | ------------- | ------ | ------------------ | ------ |
| TryMatchPanel live result | `liveResult` | `postTryMatchLive` → `TryMatchLiveResponse` | Real loopback status/body/duration/warnings | ✓ FLOWING |
| Live CTA enablement | `formDirty` / `endpointId` | EndpointDrawer Form `onValuesChange` + edit id | Real dirty/create gates | ✓ FLOWING |
| Confirm gate | `request.confirm` | JSON body → `Boolean.TRUE.equals` | Rejects missing/false | ✓ FLOWING |
| Call log after live | `RequestLog.branchId` | Mock plane dispatch writer | IT polls repository after live | ✓ FLOWING |
| Evaluate path | match attribution | In-memory `RoutingTable` only | No mock-plane / no log write | ✓ FLOWING (dry) |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| Live sender + API ITs | `mvn "-Dtest=TryMatchLiveSenderTest,TryMatchApiTest" test` (JAVA_HOME=zulu-jdk21.0.9) | TryMatchLiveSenderTest 6/0/0; TryMatchApiTest 13/0/0; exit 0 | ✓ PASS |
| Try Match panel Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | PASS (25) FAIL (0) | ✓ PASS |
| Hard constraint: separate live + dry evaluate | Controller mappings + service has zero RestClient/dispatch | Confirmed by source | ✓ PASS |
| Hard constraint: loopback only | `LOOPBACK_HOST = "127.0.0.1"`; unit `loopbackBaseHost_fixedTo127001_neverClientUrl` | Confirmed | ✓ PASS |
| Hard constraint: zero new deps; BranchSelector/near-miss untouched | No phase-22 commits to `pom.xml` / `package.json`; `BranchSelector` last feature commit `162982a` (phase 04) | Confirmed | ✓ PASS |

### Probe Execution

| Probe | Command | Result | Status |
| ----- | ------- | ------ | ------ |
| — | — | No phase-declared probes | SKIPPED |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| ----------- | ---------- | ----------- | ------ | -------- |
| LIVE-01 | 22-00, 22-03, 22-04 | Evaluate default; secondary confirm Modal lists side effects | ✓ SATISFIED | Panel + Vitest Modal/CTA; evaluate primary unchanged |
| LIVE-02 | 22-01, 22-02, 22-03, 22-04 | confirm flag; dirty/create disable; saved registry only | ✓ SATISFIED | Sender gates + API 400s + formDirty wiring |
| LIVE-03 | 22-02, 22-04 | Loopback live → logs/faults; branchId parity | ✓ SATISFIED | RestClient loopback ITs + live result UI |
| LIVE-04 | 22-02 | Evaluate zero mock traffic / zero new logs | ✓ SATISFIED | Dual evaluate log-count regressions + dry service |

### Hard Constraints (phase brief)

| Constraint | Status | Evidence |
| ---------- | ------ | -------- |
| `POST /try-match/live` separate; evaluate dry | ✓ | Two `@PostMapping`s; evaluate → `evaluate()` only |
| `confirm:true`; saved-only; dirty/create disables live | ✓ | Server + UI gates tested |
| RestClient `127.0.0.1:{mock.port}` only | ✓ | Fixed host constant; no client host field |
| Zero new deps; BranchSelector / near-miss untouched | ✓ | No dep churn in phase-22 commits; BranchSelector/NearMiss not edited for live |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| — | — | No TBD/FIXME/XXX in phase-22 live artifacts | — | — |
| `TryMatchPanel.tsx` / `EndpointDrawer.tsx` | various | AntD `placeholder=` on inputs | ℹ️ Info | Form UX placeholders — not stubs |
| `TryMatchLiveSender.send` | returns `requestLogId=null` | Soft log id always null in v2.3 | ℹ️ Info | P2 deferred per CONTEXT/UI-SPEC; not a blocker |

### Warnings (non-blocking)

| # | Warning | Severity | Notes |
| --- | ------- | -------- | ----- |
| 1 | `EndpointDrawer.test.tsx` has a known flake on an unrelated `faultMode` timeout case | ⚠️ WARNING | Phase-22 formDirty/live wiring case exists; TryMatchPanel live suite 25/25 green — do not treat EndpointDrawer flake as LIVE blocker |
| 2 | Soft `requestLogId` /「打开调用日志」deep-link deferred | ℹ️ Info | Explicit P2; Vitest asserts no deep-link copy |

### Human Verification Required

None — UI contract (titles, Modal bullets, dirty disable, live result label/parity) covered by Vitest; server contracts by MockMvc/unit ITs. Follows Phase 21 verifier pattern for panel UX with automated copy/behavior coverage.

### Gaps Summary

No gaps. All four roadmap success criteria and LIVE-01..04 are evidenced in code and spot-checked tests.

---

_Verified: 2026-08-05T14:21:04.586Z_
_Verifier: Claude (gsd-verifier)_
