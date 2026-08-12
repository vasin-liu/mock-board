---
phase: 25-call-log-near-miss
verified: 2026-08-12T01:58:42Z
status: passed
score: 3/3 must-haves verified
overrides_applied: 0
gaps: []
deferred:
  - "Persist near-miss on request_log → LOGN-F01 Future (anti-feature v2.4)"
  - "Always-on near-miss in mock 404 bodies → NEAR-F01 Future"
  - "Historical config versioning for near-miss-as-of-request-time → Future"
  - "FILENAME_CONTAINS / richer file matchers → Future"
---

# Phase 25: Call-log Near-Miss Verification Report

**Phase Goal:** Call-log detail shows near-miss isomorphic with the try-match panel, recomputed on expand with honesty warnings when snapshots are incomplete — without changing live winners.
**Verified:** 2026-08-12T01:58:42Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

Roadmap success criteria (contract) + CONTEXT D-01..D-13 checked in code and automated suites. Plan frontmatter truths merge under these three without reducing scope.

| # | Truth | Status | Evidence |
| --- | ------- | ---------- | -------------- |
| 1 | Expanding a call-log row shows a near-miss section that matches the try-match panel presentation (shared UI) | ✓ VERIFIED | Shared `NearMissSection` in `components/NearMissSection.tsx` (title「接近命中的分支」, hide distance, server failedQuery/Header/Body only); `TryMatchPanel` + `CallLogsPage` both `import { NearMissSection } from './NearMissSection'`; CallLogs mounts with `data-testid="log-near-misses"` (D-01/D-02); Vitest isomorphic + expand matrix green |
| 2 | Near-miss is not stored on `request_log`; recomputation does not alter `BranchSelector` / live match selection | ✓ VERIFIED | Expand always `getLogNearMiss` → `GET /api/logs/{id}/near-miss`; `RequestLogNearMissService.diagnose` uses `NearMissDiagnostics.analyze` only — no `BranchSelector` import/ctor/field; no `repository.save`; `RequestLog` + Flyway + `MockDispatchFilter` freeze via `RequestLogNearMissNoPersistTest`; BranchSelector + TryMatch near-miss suites still green (D-04/D-05/D-06) |
| 3 | When snapshot is missing, truncated, or multipart-opaque, the UI shows a Chinese honesty warning instead of implying a complete diagnosis | ✓ VERIFIED | Server Chinese `warnings[]` triad (`WARN_SNAPSHOT_ABSENT` / `TRUNCATED` / `MULTIPART_OPAQUE`); CallLogs Alert `type=warning` message「接近命中诊断不完整」testid `log-near-miss-honesty`; empty nearMisses + Alert alone valid; multipart summary → `MultipartPartView` never string-CONTAINS (D-08/D-10/D-11/D-12) |

**Score:** 3/3 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
| -------- | ----------- | ------- | ------- |
| `mock-board-ui/src/components/NearMissSection.tsx` | Shared List chrome + optional testid | ✓ VERIFIED | Default `try-match-near-misses`; CallLogs passes `log-near-misses` |
| `mock-board-ui/src/components/NearMissSection.test.tsx` | Isomorphic Vitest | ✓ VERIFIED | Title / branch / hide distance / empty omit / custom testid |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | Import shared section | ✓ VERIFIED | Private duplicate removed |
| `src/main/java/.../SnapshotBodyReconstructor.java` | Multipart summary → BodySnapshot | ✓ VERIFIED | `Result(body, multipartOpaque)`; kind=multipart before string path |
| `src/main/java/.../RequestLogNearMissService.java` | diagnose-from-log recompute | ✓ VERIFIED | analyze only; K from `mock.try-match.near-miss-limit:5` |
| `src/main/java/.../dto/LogNearMissResponse.java` | nearMisses[] + warnings[] | ✓ VERIFIED | Same `NearMissCandidate` shape as try-match |
| `src/main/java/.../RequestLogController.java` | GET `/{id}/near-miss` | ✓ VERIFIED | Read-only recompute |
| `mock-board-ui/src/api/logs.ts` | `getLogNearMiss` client | ✓ VERIFIED | `GET /api/logs/{id}/near-miss` |
| `mock-board-ui/src/components/CallLogsPage.tsx` | Expand Alert + section | ✓ VERIFIED | Always fetch; honesty + config-drift + shared section |
| `RequestLogNearMissNoPersistTest.java` | Entity/Flyway/hot-path freeze | ✓ VERIFIED | No near_miss columns; no NearMissDiagnostics in MockDispatchFilter |
| Supporting Vitest + JUnit suites | D-13 coverage | ✓ VERIFIED | See Behavioral Spot-Checks |

### Key Link Verification

| From | To | Via | Status | Details |
| ---- | -- | --- | ------ | ------ |
| CallLogs expand | `getLogNearMiss(id)` | useEffect on mount | ✓ WIRED | Not gated on `requestSnapshotPresent` |
| FE client | Admin diagnose | `GET /api/logs/{id}/near-miss` | ✓ WIRED | `logs.ts` + controller |
| Snapshot bodyText | `BodySnapshot` | `SnapshotBodyReconstructor` | ✓ WIRED | Multipart parts path vs string path |
| Diagnose service | Ranking | `NearMissDiagnostics.analyze` | ✓ WIRED | Never BranchSelector.select |
| Historical `log.branchId` | Winner exclusion only | `winnerBranchId` arg | ✓ WIRED | Does not reselect live winner |
| Server `warnings[]` | Honesty Alert | CallLogs render | ✓ WIRED | No client ranking / no invented warnings |
| Shared `NearMissSection` | TryMatch + CallLogs | Same module import | ✓ WIRED | No duplicated List markup (Pitfall 7) |

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
| -------- | ------------- | ------ | ------------------ | ------ |
| CallLogs expand | log id | Row expand mount | Diagnose fetch | ✓ FLOWING |
| `RequestLogNearMissService` | MatchRequest + BodySnapshot | Log row + snapshot reconstruct | nearMisses + warnings | ✓ FLOWING |
| `NearMissDiagnostics` | Ranked candidates | Current RoutingTable for endpointId | Same DTO as try-match | ✓ FLOWING |
| CallLogs UI | Alert + NearMissSection | Server response only | Honesty + isomorphic List | ✓ FLOWING |
| Live mock path | BranchSelector winner | Unchanged dispatch | Historical attribution on log | ✓ FLOWING (untouched) |

### Locked Decisions Spot-Check (D-01..D-13)

| Decision | Honored? | Notes |
| -------- | -------- | ----- |
| D-01 shared NearMissSection both surfaces | ✓ | TryMatch + CallLogs import same module |
| D-02 title / hide distance / log-near-misses testid | ✓ | Contract + dual testids |
| D-03 shared Vitest + TryMatch smoke + CallLogs expand | ✓ | NearMissSection / TryMatchPanel / CallLogsPage tests |
| D-04 lazy expand; no Flyway / no persist | ✓ | Always fetch; NoPersist freeze |
| D-05 admin diagnose-from-log; no FE ranking | ✓ | GET + service; FE render-only |
| D-06 never BranchSelector / never mock hot path | ✓ | Service javadoc + freeze test; MockDispatchFilter clean |
| D-07 reuse K budget | ✓ | `@Value mock.try-match.near-miss-limit:5` |
| D-08 multipart summary → MultipartPartView | ✓ | Reconstructor + opaque flag |
| D-09 method/path/Q/H from row+snapshot | ✓ | Absent → empty Q/H + honesty |
| D-10 Chinese Alert triad | ✓ | Absent / truncated / multipart-opaque |
| D-11 Alert ≠ complete diagnosis; empty+Alert OK | ✓ | Vitest empty rules |
| D-12 thin wire server warnings[] | ✓ | LogNearMissResponse Option A |
| D-13 automated coverage; zero new deps | ✓ | Suites below; pom/package untouched |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| Backend Phase 25 + regression gate | `JAVA_HOME=…zulu-jdk21.0.9`; `mvn -q "-Dtest=SnapshotBodyReconstructorTest,RequestLogNearMissServiceTest,RequestLogNearMissNoPersistTest,NearMissDiagnosticsTest,TryMatchServiceTest,BranchSelectorTest" test` | exit 0 (~105s) | ✓ PASS |
| Frontend NearMiss + CallLogs + TryMatch | `cd mock-board-ui; npm test -- NearMissSection CallLogsPage TryMatchPanel` | 3 files / 55 tests passed (~181s) | ✓ PASS |
| JDK baseline | Zulu JDK 21.0.9 via JAVA_HOME | Used for Maven run | ✓ PASS |

### Probe Execution

| Probe | Command | Result | Status |
| ----- | ------- | ------ | ------ |
| — | — | No phase probes declared | SKIP |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| ----------- | ---------- | ----------- | ------ | -------- |
| LOGN-01 | 25-01, 25-04 | Isomorphic near-miss shared UI | ✓ SATISFIED | NearMissSection extract + CallLogs `log-near-misses` mount |
| LOGN-02 | 25-02, 25-03, 25-04, 25-05 | Recompute on expand; never persist; never BranchSelector | ✓ SATISFIED | diagnose API + NoPersist freeze + BranchSelector golden green |
| LOGN-03 | 25-03, 25-04 | Honesty warning for missing/truncated/multipart-opaque | ✓ SATISFIED | Server warnings[] + CallLogs Alert triad Vitest |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| — | — | — | — | None blocking. Zero new Maven/npm deps observed. |

No blocking gaps. Config-drift secondary copy documents that runner-ups reflect **current** rules (acceptable per CONTEXT).

### Human Verification Required

Optional operator UAT (UI hint: yes) via `/gsd-verify-work 25` — expand call-log rows with/without snapshot and confirm honesty Alert + isomorphic near-miss List. Automated Vitest/RTL + backend freeze/parity tests already cover the three roadmap truths; no blocking `<human-check>` in plans.

### Gaps Summary

No blocking gaps. Roadmap success criteria and LOGN-01 / LOGN-02 / LOGN-03 are met in code with automated proof. Deferred surfaces (persist near-miss, mock 404 near-miss, historical config versioning, FILENAME_CONTAINS) stay Future / out of v2.4.

---

_Verified: 2026-08-12T01:58:42Z_
_Verifier: Claude (gsd-verifier)_
