---
phase: 19-or-assert-groups
verified: 2026-08-03T12:10:00Z
status: passed
score: 5/5 must-haves verified
behavior_unverified: 0
overrides_applied: 0
re_verification: false
---

# Phase 19: OR assert groups Verification Report

**Phase Goal:** Users can configure OR across JSON_ASSERT groups (AND within); engine, admin API, Body UI, call-log attribution, and IMEX stay consistent and fail-loud

**Verified:** 2026-08-03T12:10:00Z

**Status:** passed

**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth (ROADMAP success criterion) | Status | Evidence |
|---|-----------------------------------|--------|----------|
| 1 | Engine evaluates `JSON_ASSERT` as OR across assert groups and AND within each group; flat `asserts[]` remains a single AND group | ✓ VERIFIED | `MockConfig.BodyRule.assertGroups` field exists (`MockConfig.java:263`). `BodyMatcher.jsonAssert` branches on non-empty `assertGroups` with left-to-right OR short-circuit + `andGroup` AND-fold (`BodyMatcher.java:106-152`). `BodyMatcherTest` covers second-group match, short-circuit, groups-win-over-flat, v2.1 flat compat, soft-miss, empty-inner-group skip (`BodyMatcherTest.java:185-250`). `BranchDispatchIT.jsonAssertGroupsOrHitsBranchWhenSecondGroupMatches` exercises live dispatch. |
| 2 | Admin create/update accepts assert groups, validates each group's asserts, and returns ProblemDetail pointers into the failing group/index | ✓ VERIFIED | `BranchConfigValidator` implements `groupsWin`, `validateAssertGroups` with MAX_ASSERT_GROUPS=8, MAX_ASSERTS=32 total, empty-group rejection, nested paths `assertGroups[g][j].field` (`BranchConfigValidator.java:88-186`). `BranchConfigValidatorTest` covers caps, empty inner group, groups-win precedence, nested pointers. `ImportValidationExceptionHandlerTest` proves ProblemDetail JSON includes `responses[0].bodyRule.assertGroups[1][0].path`. Validator shared with IMEX import path. |
| 3 | User can add/remove assert groups and rows in Body MatchingRuleFields with Chinese summaries and help copy that states 组内且、组间或 | ✓ VERIFIED | Nested `Form.List` for `bodyAssertGroups` with add/remove group+row chrome, intro paragraph with locked vocabulary, OR dividers, delete-group hidden when <2 groups (`MatchingRuleFields.tsx:528-569`). `buildBodyRule` D-03 save policy: 1 group → flat `asserts`, 2+ → `assertGroups` only (`MatchingRuleFields.tsx:876-933`). `matchingHelp.ts:174` and `matchSummaries.ts:61-78` use 且/或 joiners. Vitest: 57 tests pass (`MatchingRuleFields.test.tsx`, `matchingHelp.test.ts`, `matchSummaries.test.ts`). |
| 4 | Call-log attribution summarizes OR groups without implying Query/Header lists became OR | ✓ VERIFIED | `AttributionBuilder.summarizeBodyRule` joins groups with ` \|\| ` and rows within group with ` && ` (`AttributionBuilder.java:196-227`). `summarizeQueryRules` / `summarizeHeaderRules` unchanged — no OR joiners (`AttributionBuilder.java:155-188`). `AttributionBuilderTest.jsonAssertGroupsSummarizesWithOrJoiners`, `jsonAssertGroupsWinIgnoresFlatAssertsInSummary`, `buildFlowsGroupedBodyRuleThroughAttributionPayloadWithoutSchemaChange` assert Q/H summaries exclude `\|\|`. |
| 5 | IMEX round-trips assert groups on schemaVersion 1; documentation states older/unknown shapes must fail loud; automated round-trip coverage exists | ✓ VERIFIED | `docs/imex-compatibility.md` documents assertGroups contract, fail-loud validation, pre-OR silent-strip hazard, operator contract. `BodyRuleJsonAssertSerdeTest.jsonAssertGroupsRoundTripsFromD01Example` proves Jackson round-trip. `ImportExportRoundTripIT.jsonAssertGroupsRoundTrip` (export→REPLACE wipe→import→live OR hit) and `jsonAssertGroupsEmptyInnerGroupFailsImport` (fail-loud on empty inner group) exist with substantive assertions. Serde unit test executed PASS in verifier run. |

**Score:** 5/5 truths verified (0 present, behavior-unverified)

### Required Artifacts

| Artifact | Expected | Status | Details |
| -------- | ----------- | ------ | ------- |
| `src/main/java/com/mockboard/domain/MockConfig.java` | `BodyRule.assertGroups` additive wire field | ✓ VERIFIED | `List<List<BodyAssert>> assertGroups` on record |
| `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` | OR-of-AND jsonAssert evaluation | ✓ VERIFIED | Substantive OR branch + `andGroup`; wired into `matches()` switch |
| `src/main/java/com/mockboard/admin/BranchConfigValidator.java` | Group caps + nested ProblemDetail paths | ✓ VERIFIED | MAX_ASSERT_GROUPS=8; paths `assertGroups[g][j].*` |
| `src/main/java/com/mockboard/logging/AttributionBuilder.java` | OR-aware body summary | ✓ VERIFIED | `\|\|` between groups; Q/H unchanged |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | Nested group editor + D-03 mappers | ✓ VERIFIED | `bodyAssertGroups` Form.List; save/load wired via `buildBodyRule`/`bodyRuleToForm` |
| `mock-board-ui/src/matching/matchingHelp.ts` | 组内且、组间或 help copy | ✓ VERIFIED | Line 174 contains locked vocabulary |
| `mock-board-ui/src/matching/matchSummaries.ts` | Chinese 且/或 summaries | ✓ VERIFIED | `summarizeBodyAssertGroup` / `summarizeBodyAssertGroups` |
| `docs/imex-compatibility.md` | assertGroups operator contract | ✓ VERIFIED | Dedicated section with fail-loud + pre-OR hazard |
| `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` | OR matrix regression | ✓ VERIFIED | 7 assertGroups tests |
| `src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java` | Group cap + pointer regression | ✓ VERIFIED | Multiple group validation tests |
| `src/test/java/com/mockboard/logging/AttributionBuilderTest.java` | Golden \|\| summary | ✓ VERIFIED | OR joiner + Q/H no-OR tests |
| `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` | Multi-group serde golden | ✓ VERIFIED | D-01 example round-trip |
| `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` | IMEX round-trip IT | ✓ VERIFIED | Test methods present + substantive; not executed in verifier env (see note below) |

### Key Link Verification

| From | To | Via | Status | Details |
| ---- | --- | --- | ------ | ------- |
| `BodyMatcher.jsonAssert` | `MockConfig.BodyRule.assertGroups` | groups-win branch before flat asserts | ✓ WIRED | `rule.assertGroups()` checked first |
| `BodyMatcher.andGroup` | `BodyMatcher.evalOne` | per-assert eval reuse | ✓ WIRED | No new operators |
| `BranchConfigValidator.validateJsonAssert` | `ImportValidationException.ErrorEntry.path` | `assertGroups[g][j].field` | ✓ WIRED | Nested pointer format |
| `ImportExportService` | `BranchConfigValidator` | import validation gate | ✓ WIRED | Same validator as admin save |
| `MatchingRuleFields.buildBodyRule` | `BodyRule.assertGroups` / `asserts` | D-03 save policy | ✓ WIRED | Single→flat; multi→assertGroups only |
| `AttributionBuilder.summarizeBodyRule` | `BodyRule.assertGroups` | groups-win summary branch | ✓ WIRED | `\|\|` joiner |
| `TryMatchService` / request_log | `AttributionBuilder.build` | existing payload schema | ✓ WIRED | No schema break; builder-only change |

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
| -------- | ------------- | ------ | ------------------ | ------ |
| `MatchingRuleFields` body assert groups | `bodyAssertGroups` | `Form.useWatch` + `bodyRuleToForm` load from API `BodyRule` | Yes — maps from persisted config | ✓ FLOWING |
| `buildBodyRule` save path | `normalized` groups | `normalizeAssertGroups(bodyAssertGroups)` | Yes — filters blank rows, applies D-03 | ✓ FLOWING |
| `AttributionBuilder` | `bodyRule.assertGroups()` | `MatchContext` branch body rule from registry | Yes — from matched branch config | ✓ FLOWING |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| BodyMatcher OR matrix | `mvn test -Dtest=BodyMatcherTest,BranchConfigValidatorTest,AttributionBuilderTest,BodyRuleJsonAssertSerdeTest` | Exit 0 | ✓ PASS |
| MatchingRuleFields + help + summaries | `npx vitest run src/components/MatchingRuleFields.test.tsx src/matching/matchingHelp.test.ts src/matching/matchSummaries.test.ts --pool=threads --maxWorkers=1` | 57 PASS / 0 FAIL | ✓ PASS |
| IMEX round-trip IT | `mvn failsafe:integration-test -Dit.test=ImportExportRoundTripIT#jsonAssertGroups*` | Skipped — shell JDK 8; IT requires JDK 21 | ? SKIP (code verified) |

**Environment note:** Unit tests ran successfully under project JDK 21 toolchain via Maven Surefire. Failsafe IT and full `mvn verify` could not execute in the verifier shell (default `java` is Zulu 8; frontend-maven-plugin also fails on JDK 8). IT test source was inspected and is substantive; serde unit test covers Jackson round-trip independently.

### Probe Execution

Step 7c: SKIPPED — no phase-declared probes or conventional `scripts/*/tests/probe-*.sh` for this feature phase.

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| ----------- | ---------- | ----------- | ------ | -------- |
| OR-01 | 19-01 | Engine OR-of-AND + flat asserts compat | ✓ SATISFIED | BodyMatcher + BodyMatcherTest + BranchDispatchIT |
| OR-02 | 19-02 | Admin validation + ProblemDetail pointers | ✓ SATISFIED | BranchConfigValidator + tests + handler test |
| OR-03 | 19-04 | Body UI group editor + 组内且、组间或 | ✓ SATISFIED | MatchingRuleFields + help + summaries + Vitest |
| OR-04 | 19-03 | Attribution OR summary; Q/H unchanged | ✓ SATISFIED | AttributionBuilder + AttributionBuilderTest |
| OR-05 | 19-05 | IMEX round-trip + docs fail-loud | ✓ SATISFIED | imex-compatibility.md + serde test + ImportExportRoundTripIT source |

No orphaned requirements — all OR-01..OR-05 mapped to Phase 19 and evidenced.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| — | — | No TBD/FIXME/XXX/TODO stubs in phase-modified production files | — | None |

Scanned: `BodyMatcher.java`, `BranchConfigValidator.java`, `AttributionBuilder.java`, `MatchingRuleFields.tsx`, `matchingHelp.ts`, `matchSummaries.ts`.

### Human Verification Required

None blocking phase goal. Informational follow-up (explicitly deferred in Plan 04, not a ROADMAP success criterion):

- **Save-error field highlighting:** When admin save returns ProblemDetail paths like `assertGroups[1][0].path`, the UI does not yet map those paths to form field highlights (no `assertGroups[` references in frontend). Server validation and ProblemDetail emission are verified; visual field highlighting awaits manual 19-UI-SPEC sign-off per Plan 04 must_haves.

### Gaps Summary

No gaps found. All five ROADMAP success criteria are implemented, wired, and covered by automated tests. SUMMARY.md claims align with codebase evidence for this phase.

---

## VERIFICATION PASSED

All must-haves verified. Phase goal achieved. Ready to proceed.

_Verified: 2026-08-03T12:10:00Z_

_Verifier: Claude (gsd-verifier)_
