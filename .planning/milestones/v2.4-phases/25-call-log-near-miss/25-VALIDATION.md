---
phase: 25
slug: call-log-near-miss
status: ready
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-12
updated: 2026-08-12
---

# Phase 25 — Validation Strategy

> Per-phase validation contract. Task IDs mapped from `25-0N-PLAN.md` (planner finalized 2026-08-12).

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest + RTL (FE); JUnit Jupiter 6 + AssertJ (BE) |
| **Config file** | `mock-board-ui/package.json`; `pom.xml` surefire |
| **Quick run (FE)** | `cd mock-board-ui; npm test -- NearMissSection CallLogsPage TryMatchPanel` |
| **Quick run (BE)** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q "-Dtest=SnapshotBodyReconstructorTest,RequestLogNearMissServiceTest,RequestLogNearMissNoPersistTest,TryMatchServiceTest,BranchSelectorTest,NearMissDiagnosticsTest" test` |
| **Full suite** | FE green + `mvn -q verify` |
| **Estimated runtime** | ~60–120s quick; ~120–300s full |

---

## Sampling Rate

- **Per task:** targeted Vitest / surefire for touched seam
- **Per wave:** Wave 1 NearMissSection+TryMatchPanel; Wave 2 reconstructor+diagnose service; Wave 3 CallLogs honesty; Wave 4 BranchSelector+no-persist gate
- **Phase gate:** ROADMAP success criteria 1–3 true; BranchSelector golden untouched
- **Max feedback latency:** 120s quick subset

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 25-01-T1 | 01 | 1 | LOGN-01 | T-25-UI | Shared NearMissSection extract + isomorphic Vitest | Vitest | `npm test -- NearMissSection` | ❌ create | ⬜ pending |
| 25-01-T2 | 01 | 1 | LOGN-01 | — | TryMatchPanel import; smoke under try-match-near-misses | Vitest | `npm test -- NearMissSection TryMatchPanel` | ✅ extend | ⬜ pending |
| 25-02-T1 | 02 | 2 | LOGN-02 | T-25-MIME | SnapshotBodyReconstructor kind=multipart first | unit | `mvn -Dtest=SnapshotBodyReconstructorTest test` | ❌ create | ⬜ pending |
| 25-02-T2 | 02 | 2 | LOGN-02 | T-25-Lie | Reconstruct matrix: string/multipart/opaque/blank | unit | `mvn -Dtest=SnapshotBodyReconstructorTest test` | ❌ create | ⬜ pending |
| 25-03-T1 | 03 | 2 | LOGN-02 | T-25-Sel | GET diagnose-from-log; analyze only; no BranchSelector | unit | `mvn -Dtest=RequestLogNearMissServiceTest test` | ❌ create | ⬜ pending |
| 25-03-T2 | 03 | 2 | LOGN-02, LOGN-03 | T-25-Pers / T-25-Lie | Honesty triad; no save; multipart not string-CONTAINS | unit | `mvn -Dtest=RequestLogNearMissServiceTest,SnapshotBodyReconstructorTest test` | ❌ create | ⬜ pending |
| 25-04-T1 | 04 | 3 | LOGN-01, LOGN-02 | — | getLogNearMiss + CallLogs expand shared section | Vitest | `npm test -- CallLogsPage NearMissSection` | ✅ extend | ⬜ pending |
| 25-04-T2 | 04 | 3 | LOGN-01, LOGN-03 | T-25-Lie | Expand honesty Alert matrix + empty rules | Vitest | `npm test -- CallLogsPage NearMissSection TryMatchPanel` | ✅ extend | ⬜ pending |
| 25-05-T1 | 05 | 4 | LOGN-02 | T-25-Pers | No near-miss columns; MockDispatchFilter no diagnostics | unit | `mvn -Dtest=RequestLogNearMissNoPersistTest test` | ❌ create | ⬜ pending |
| 25-05-T2 | 05 | 4 | LOGN-02 | T-25-Sel | BranchSelector + TryMatch near-miss regression green | unit | `mvn -Dtest=BranchSelectorTest,TryMatchServiceTest,NearMissDiagnosticsTest,RequestLogNearMissServiceTest,RequestLogNearMissNoPersistTest,SnapshotBodyReconstructorTest test` | ✅ keep | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] Extract `NearMissSection` module + shared Vitest → **25-01-T1 / 25-01-T2**
- [x] Multipart summary reconstruction helper → **25-02-T1 / 25-02-T2**
- [x] diagnose-from-log admin endpoint + tests → **25-03-T1 / 25-03-T2**
- [x] CallLogs honesty Alert testids + expand Vitest → **25-04-T1 / 25-04-T2**
- [x] No-persist / BranchSelector freeze → **25-05-T1 / 25-05-T2**
- [x] Framework install: **none**

*Existing Vitest + JUnit cover frameworks; Wave 0 gaps are covered by plans 01–05.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual Alert placement in expand panel | LOGN-03 | Spacing | Expand log with truncated snapshot; Alert above near-miss list per UI-SPEC |

*Interactive fetch/render remains automated.*

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 deps
- [x] Sampling continuity OK
- [x] Wave 0 covers MISSING refs
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` after plans map

**Approval:** planner finalized 2026-08-12 — ready for `/gsd-execute-phase 25`
