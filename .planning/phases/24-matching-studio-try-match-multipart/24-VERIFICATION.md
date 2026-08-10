---
phase: 24-matching-studio-try-match-multipart
verified: 2026-08-10T18:16:31Z
status: passed
score: 3/3 must-haves verified
overrides_applied: 0
gaps: []
deferred:
  - "Call-log isomorphic near-miss + NearMissSection extract → Phase 25 (D-12 / LOGN-*)"
  - "FILENAME_CONTAINS / REGEX multipart ops → Future (D-11)"
---

# Phase 24: Matching Studio + Try-match Multipart Verification Report

**Phase Goal:** Operators can configure multipart field rules in Matching Studio (Chinese summary/help) and verify them via try-match evaluate with the same semantics as live mock.
**Verified:** 2026-08-10T18:16:31Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

Roadmap success criteria (contract) + CONTEXT D-01..D-13 checked in code and automated suites. Plan frontmatter truths merge under these three without reducing scope.

| # | Truth | Status | Evidence |
| --- | ------- | ---------- | -------------- |
| 1 | User can add/edit/remove multipart field rules on a branch in Matching Studio and save | ✓ VERIFIED | `MatchingRuleFields` third Body tier `multipart` → wire `MULTIPART_FIELDS` + `multipartFields[]` (D-01/D-05); compact name/op/value rows with PRESENT\|EQUALS\|CONTAINS\|FILENAME_EQUALS (D-02); `EndpointDrawer` blocks empty field list with Chinese error before save; Vitest mapper + UI round-trip green in `MatchingRuleFields.test.tsx` |
| 2 | UI shows Chinese summary/help for multipart field ops consistent with engine semantics | ✓ VERIFIED | `MULTIPART_FIELD_OP_HELP` shortLabels 存在/等于/包含/文件名等于; `summarizeMultipartField` mirrors engine verbs; `getBodyTabHelp()` documents three tiers, AND + first-part-wins, caps 32/64KiB, soft-miss, no binary / no raw MIME CONTAINS; no `不支持 Body 匹配` / no `FILENAME_CONTAINS` (D-03/D-04/D-11); `matchingHelp.test.ts` + `matchSummaries.test.ts` green |
| 3 | Try-match evaluate with a multipart sample reports the same hit/miss outcome as an equivalent live mock request | ✓ VERIFIED | `TryMatchRequest.Sample.parts` → `TryMatchService.toBodySnapshot` builds parts-aware `BodySnapshot` (decodedText/rawBytes null; no MIME parse); evaluate reuses `BranchSelector` → `BodyMatcher` only (D-06/D-07/D-09); `TryMatchServiceTest.evaluate_multipartPartsSample_hitsSameBranchAsBodyMatcherFixture` + mismatch Chinese diagnose + over-cap soft-miss; FE `TryMatchPanel` posts `parts` + upserts `multipart/form-data`; live send uses real `MultiValueMap` multipart (D-10) — `TryMatchLiveSenderTest` asserts never string body when parts present |

**Score:** 3/3 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
| -------- | ----------- | ------- | ------- |
| `mock-board-ui/src/api/endpoints.ts` | `MULTIPART_FIELDS` + MultipartFieldOp (4 ops) | ✓ VERIFIED | No FILENAME_CONTAINS |
| `mock-board-ui/src/api/tryMatch.ts` | `TryMatchSample.parts` additive | ✓ VERIFIED | Wire key `parts` |
| `src/main/java/.../dto/TryMatchRequest.java` | `Sample` + `SamplePart` record | ✓ VERIFIED | name/file/submittedFilename/textValue |
| `mock-board-ui/src/matching/matchingHelp.ts` | `MULTIPART_FIELD_OP_HELP` + body-tab rewrite | ✓ VERIFIED | Caps + honesty; stale unsupported copy gone |
| `mock-board-ui/src/matching/matchSummaries.ts` | `summarizeMultipartField` | ✓ VERIFIED | Locked Chinese verbs |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | multipart tier + Form.List + mappers | ✓ VERIFIED | `buildBodyRule` / `bodyRuleToForm` round-trip |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | Empty multipart list blocked | ✓ VERIFIED | Chinese `message.error` on save |
| `src/main/java/.../TryMatchService.java` | Parts-aware `toBodySnapshot` + yml caps | ✓ VERIFIED | `@Value` multipart-max-parts/part-bytes; overflow soft-miss |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | Body mode Segmented + parts builder | ✓ VERIFIED | `LIVE_MULTIPART_SUPPORTED=true`; no extracted NearMissSection file (D-12) |
| `src/main/java/.../TryMatchLiveSender.java` | Real multipart live entity | ✓ VERIFIED | `MediaType.MULTIPART_FORM_DATA` + `toMultipartForm` |
| Supporting Vitest + JUnit suites | D-13 coverage | ✓ VERIFIED | See Behavioral Spot-Checks |

### Key Link Verification

| From | To | Via | Status | Details |
| ---- | -- | --- | ------ | ------- |
| Studio `bodyTier: multipart` | Admin `BodyRule.type=MULTIPART_FIELDS` | `buildBodyRule` / save path | ✓ WIRED | Exclusive vs whole / path_assert |
| `MULTIPART_FIELD_OP_HELP` | Op Select + Collapse help | `optionsFromHelp` pattern | ✓ WIRED | Enum-synced Vitest |
| `summarizeMultipartField` | Per-row Chinese summary | Form.List watch | ✓ WIRED | PRESENT hides value |
| `TryMatchPanel` parts Form.List | `POST /try-match` Sample.parts | `buildSampleFromForm` | ✓ WIRED | Clears parts on 原文; CT upsert |
| `TryMatchService.toBodySnapshot` | `BodySnapshot.MultipartPartView` | SamplePart map | ✓ WIRED | Never MIME-parses `body` string |
| Evaluate pipeline | `BodyMatcher` | `BranchSelector` only | ✓ WIRED | No parallel matcher |
| Cap keys | Same as mock plane | `@Value mock.matching.*` | ✓ WIRED | PART_COUNT / PART_BYTES / TOTAL_BYTES soft-miss |
| `TryMatchLiveSender` | Loopback multipart | `MultiValueMap` body | ✓ WIRED | Never `spec.body(string)` when parts present |

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
| -------- | ------------- | ------ | ------------------ | ------ |
| Matching Studio | `multipartFields[]` | Operator Form.List | Saved branch BodyRule | ✓ FLOWING |
| Try-match UI | `Sample.parts` | Multipart 部件 builder | Evaluate / live payload | ✓ FLOWING |
| `TryMatchService` | `BodySnapshot.multipartParts` | SamplePart → MultipartPartView | MatchRequest for BranchSelector | ✓ FLOWING |
| `BodyMatcher` | hit/miss + Chinese diagnose | Same engine as live mock | Near-miss failedBody details | ✓ FLOWING |
| `TryMatchLiveSender` | Multipart HTTP entity | Sample.parts → form fields | Real mock.port request | ✓ FLOWING |

### Locked Decisions Spot-Check (D-01..D-13)

| Decision | Honored? | Notes |
| -------- | -------- | ----- |
| D-01 third bodyTier multipart | ✓ | Segmented Multipart 字段 |
| D-02 compact rows + 4 ops AND | ✓ | PRESENT hides value |
| D-03 Chinese summary + OP_HELP | ✓ | shortLabels locked |
| D-04 rewrite body-tab help | ✓ | No unsupported claim |
| D-05 mapper round-trip + empty block | ✓ | Drawer + tests |
| D-06 structured Sample.parts | ✓ | Wire key `parts` |
| D-07 parts-aware BodySnapshot + caps | ✓ | Soft-miss overflow |
| D-08 panel parts builder + CT | ✓ | Segmented 原文\|Multipart |
| D-09 BodyMatcher parity only | ✓ | Fixture parity test |
| D-10 live real multipart / no lie | ✓ | MultiValueMap + tests |
| D-11 no FILENAME_CONTAINS | ✓ | Help + types + tests |
| D-12 no NearMissSection extract | ✓ | Local panel fn only; no shared file |
| D-13 required automated coverage | ✓ | Suites below green |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| Backend try-match multipart suite | `JAVA_HOME=…zulu-jdk21.0.9`; `mvn -q "-Dtest=TryMatchServiceTest,TryMatchLiveSenderTest,TryMatchRequestSamplePartsSerdeTest" test` | exit 0 (~93s) | ✓ PASS |
| Frontend Studio + try-match suite | `cd mock-board-ui; npm test -- MatchingRuleFields matchingHelp matchSummaries TryMatchPanel` | 4 files / 103 tests passed (~344s) | ✓ PASS |
| JDK baseline | Zulu JDK 21.0.9 via JAVA_HOME | Used for Maven run | ✓ PASS |

### Probe Execution

| Probe | Command | Result | Status |
| ----- | ------- | ------ | ------ |
| — | — | No phase probes declared | SKIP |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| ----------- | ---------- | ----------- | ------ | -------- |
| MPART-01 | 24-01, 24-03 | Configure multipart field rules on branch | ✓ SATISFIED | Studio tier + save validation + mapper tests |
| MPART-06 | 24-02, 24-03 | Chinese summary/help consistent with engine | ✓ SATISFIED | OP_HELP + summaries + body-tab rewrite tests |
| TRY-01 | 24-01, 24-04, 24-05, 24-06 | Evaluate multipart sample = live semantics | ✓ SATISFIED | Parts BodySnapshot + BodyMatcher parity + panel + live honesty |

LOGN-* remain Phase 25 (out of scope).

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| `TryMatchPanel.tsx` | ~285 | Local function named `NearMissSection` (inline, not extracted module) | ℹ️ Info | D-12 forbids shared extract; CallLogsPage untouched. Phase 25 owns shared panel. |

No blocking gaps. No new npm/Maven deps observed for this phase.

### Human Verification Required

Optional operator UAT (UI hint: yes) via `/gsd-verify-work 24` — Studio multipart CRUD + try-match evaluate/live smoke. Automated Vitest/RTL + backend parity tests already cover the three roadmap truths; no blocking `<human-check>` in plans.

### Gaps Summary

No blocking gaps. Roadmap success criteria and MPART-01 / MPART-06 / TRY-01 are met in code with automated proof. Deferred surfaces (call-log near-miss isomorphic panel, FILENAME_CONTAINS) stay Phase 25 / Future.

---

_Verified: 2026-08-10T18:16:31Z_
_Verifier: Claude (gsd-verifier)_
