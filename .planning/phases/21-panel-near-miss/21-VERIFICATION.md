---
phase: 21-panel-near-miss
verified: 2026-08-05T09:13:19Z
status: passed
score: 4/4 must-haves verified
behavior_unverified: 0
overrides_applied: 0
re_verification: false
---

# Phase 21: Panel Near-Miss Verification Report

**Phase Goal:** On Try Match miss (or when multiple candidates matter), operators see near-miss branches with Chinese-readable failed assert/rule summaries — without changing live winners or polluting logs/404s.
**Verified:** 2026-08-05T09:13:19Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
| --- | ------- | ---------- | -------------- |
| 1 | After Try Match evaluate on a miss (or when multiple candidates matter), the panel lists near-miss branches within a server-enforced candidate budget | ✓ VERIFIED | `TryMatchService.evaluate` → `NearMissDiagnostics.analyze(..., nearMissLimit)`; yml `near-miss-limit` default 5; unit `capsCandidatesAtKAfterSort` + `evaluate_hit/miss_returnsNearMissesCappedAtK`; UI `NearMissSection` under `try-match-near-misses` + Vitest title case |
| 2 | Each near-miss entry shows failed assert/rule summaries in Chinese-readable form, including OR-group (组内且 / 组间或) semantics where applicable | ✓ VERIFIED | `BodyMatcher.diagnoseJsonAssert` best OR group + summaries; `QueryMatcher`/`HeaderMatcher.failedRules`; panel renders server `summary`/`failedQuery`/`failedHeader`; BodyMatcherTest `diagnoseJsonAssert_orGroupSummariesIncludeChineseZuNeiAndZuJianVocabulary`; Vitest OR copy case |
| 3 | Near-miss diagnostics appear only in the Try Match panel response — they are not persisted on call logs and not injected into mock-plane 404 bodies | ✓ VERIFIED | Sole `NearMissDiagnostics` call site in `TryMatchService`; no `RequestLogWriter`/`MockDispatchFilter` deps; `rg NearMiss` on `MockDispatchFilter` + `CallLogsPage` → no matches; ctor isolation test asserts no log/dispatch/render beans |
| 4 | Near-miss ranking/diagnostics never change which branch wins live matching (`BranchSelector` / winner path unchanged) | ✓ VERIFIED | `BranchSelector` has zero NearMiss/distance refs; distance diagnostic-only in `NearMissDiagnostics`; `booleanWinnerGolden_flippingOneFailingAssertMakesThatBranchWin_nearMissDoesNotAlter` + BranchSelectorTest green |

**Score:** 4/4 truths verified (0 present, behavior-unverified)

### Required Artifacts

| Artifact | Expected | Status | Details |
| -------- | ----------- | ------ | ------- |
| `src/main/java/com/mockboard/engine/matching/QueryMatcher.java` | `failedRules` sharing `matchesRule` | ✓ VERIFIED | Additive API; parity with boolean `matches` |
| `src/main/java/com/mockboard/engine/matching/HeaderMatcher.java` | `failedRules` sharing `matchesRule` | ✓ VERIFIED | Same pattern as Query |
| `src/main/java/com/mockboard/admin/dto/FailedAssertDetail.java` | Structured failed assert DTO | ✓ VERIFIED | `groupIndex` + `assertFailure` / `bodyTypeFailure` |
| `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` | `diagnoseJsonAssert` + OR summaries | ✓ VERIFIED | Shared `evalOne`; 组间或 / 组内且 |
| `src/main/java/com/mockboard/admin/dto/NearMissCandidate.java` | D-08 panel DTO | ✓ VERIFIED | distance + failedQuery/Header/Body |
| `src/main/java/com/mockboard/engine/matching/NearMissDiagnostics.java` | Ranking + K budget | ✓ VERIFIED | ε=0.001 + BRANCH_ORDER; winner exclusion |
| `src/main/java/com/mockboard/admin/dto/TryMatchResponse.java` | Additive `nearMisses` | ✓ VERIFIED | null → `List.of()` |
| `src/main/java/com/mockboard/admin/TryMatchService.java` | Sole diagnostics call site | ✓ VERIFIED | Hit + miss paths; no log/dispatch beans |
| `src/main/resources/application.yml` | `near-miss-limit` default 5 | ✓ VERIFIED | `${MOCK_TRY_MATCH_NEAR_MISS_LIMIT:5}` |
| `mock-board-ui/src/api/tryMatch.ts` | Client NearMiss types | ✓ VERIFIED | `NearMissCandidate` + `nearMisses?` |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | List `接近命中的分支` | ✓ VERIFIED | `try-match-near-misses`; distance not rendered |

### Key Link Verification

| From | To | Via | Status | Details |
| ---- | --- | ---- | ------ | ------- |
| `failedRules` | `matchesRule` | Shared private eval (D-06) | ✓ WIRED | Query + Header |
| `diagnoseJsonAssert` | `evalOne` | Same assert eval as `jsonAssert` (D-06) | ✓ WIRED | Flat + assertGroups |
| `NearMissDiagnostics.analyze` | matcher diagnose helpers | Assemble failed dims + distance | ✓ WIRED | Q/H `failedRules` + Body `diagnose` |
| distance sort | `BranchScorer.specificityScore` + `BRANCH_ORDER` | ε tie-break (D-05) | ✓ WIRED | Comparator in analyze |
| `TryMatchService.evaluate` | `NearMissDiagnostics.analyze` | After matchContext; never from filter | ✓ WIRED | Sole call site |
| `nearMissLimit` `@Value` | `analyze(..., limit)` | yml default 5 (D-04) | ✓ WIRED | Ctor inject |
| `TryMatchResponse.nearMisses` | `TryMatchPanel` List | Render-only; title 接近命中的分支 | ✓ WIRED | `NearMissSection` |

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
| -------- | ------------- | ------ | ------------------ | ------ |
| TryMatchPanel NearMissSection | `nearMisses` | evaluate API → `TryMatchResponse.nearMisses` | Server ranking + diagnose summaries | ✓ FLOWING |
| NearMissCandidate.failedBody | `summary` | `BodyMatcher.diagnoseJsonAssert` | Real assert eval + Chinese OR copy | ✓ FLOWING |
| TryMatchService nearMisses | analyze result | Scoped endpoints + MatchRequest | Live/draft/endpoint scoped lists | ✓ FLOWING |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| Near-miss unit suite | `mvn -q "-Dtest=NearMissDiagnosticsTest,TryMatchServiceTest,BranchSelectorTest,BodyMatcherTest,QueryMatcherTest,HeaderMatcherTest" test` (JDK 21) | exit 0 | ✓ PASS |
| Try Match panel Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx` | PASS (18) FAIL (0) | ✓ PASS |
| Isolation | `rg NearMiss` on `MockDispatchFilter` + `CallLogsPage` | no matches | ✓ PASS |

### Probe Execution

| Probe | Command | Result | Status |
| ----- | ------- | ------ | ------ |
| — | — | No phase-declared probes | SKIPPED |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| ----------- | ---------- | ----------- | ------ | -------- |
| NEAR-01 | 21-00, 21-03, 21-04, 21-05 | Panel lists near-miss within server K | ✓ SATISFIED | analyze limit + service wire + panel List |
| NEAR-02 | 21-01, 21-02, 21-05 | Chinese failed-assert/rule summaries incl 组内且/组间或 | ✓ SATISFIED | diagnose + failedRules + Vitest OR |
| NEAR-03 | 21-04, 21-05 | Panel-only — not logs/404 | ✓ SATISFIED | Sole call site; isolation greps |
| NEAR-04 | 21-01…04 | Ranking never changes BranchSelector winners | ✓ SATISFIED | Golden winner test + no BranchSelector refs |

No orphaned Phase 21 requirements.

### Locked decisions (D-01…D-11) spot-check

| Decision | Status | Notes |
| -------- | ------ | ----- |
| D-01 panel-only / evaluate path | ✓ | TryMatchService sole call site |
| D-02 always attach capped nearMisses | ✓ | Hit + miss paths |
| D-03 distance not engine score | ✓ | BranchSelector untouched |
| D-04 K default 5 | ✓ | yml + tests |
| D-05 distance − ε specificity + BRANCH_ORDER | ✓ | NearMissDiagnostics |
| D-06 shared matchesRule / evalOne | ✓ | Query/Header/Body |
| D-07 组内且 / 组间或 | ✓ | BodyMatcher + Vitest |
| D-08 NearMissCandidate shape | ✓ | DTO + TS types |
| D-09 UI title; CallLogs untouched | ✓ | 接近命中的分支; CallLogsPage no NearMiss |
| D-10 hide distance in UI | ✓ | comment + no distance render |
| D-11 Wave 0 stubs → green | ✓ | Named tests enabled and passing |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| — | — | No TBD/FIXME/XXX in Phase 21 feature files scanned | — | — |

### Human Verification Required

None. Roadmap truths are behaviorally covered by unit + Vitest. Isolation confirmed by absence of NearMiss on dispatch/logs surfaces.

### Gaps Summary

No gaps. Phase 21 goal achieved in codebase.

---

_Verified: 2026-08-05T09:13:19Z_
_Verifier: Claude (gsd-verifier)_
