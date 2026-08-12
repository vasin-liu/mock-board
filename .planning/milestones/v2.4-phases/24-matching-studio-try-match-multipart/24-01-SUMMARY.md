---
phase: 24-matching-studio-try-match-multipart
plan: 01
subsystem: api
tags: [multipart, TryMatchSample, SamplePart, MULTIPART_FIELDS, matchingHelp, MPART-01, TRY-01]

requires:
  - phase: 23-multipart-engine-model
    provides: MultipartFieldOp + BodyMatchType.MULTIPART_FIELDS + BodySnapshot.MultipartPartView
provides:
  - TS MultipartFieldOp / MultipartFieldRule / BodyMatchType.MULTIPART_FIELDS + BodyRule.multipartFields
  - TryMatchSample.parts (wire key parts) on FE
  - TryMatchRequest.Sample.parts + SamplePart on BE
  - matchingHelp invert stub forbidding 不支持 Body 匹配 (RED until plan 02)
  - TryMatchRequestSamplePartsSerdeTest green
affects:
  - 24-02 MULTIPART_FIELD_OP_HELP + getBodyTabHelp rewrite
  - 24-03 Studio multipart tier/rows/mappers
  - 24-04 TryMatchService parts-aware toBodySnapshot
  - 24-05 TryMatchPanel parts builder
  - 24-06 TryMatchLiveSender multipart honesty

tech-stack:
  added: []
  patterns:
    - Additive Sample.parts DTO mirroring MultipartPartView without valueTruncated
    - Help invert stub RED until body-tab rewrite (plan 02)

key-files:
  created:
    - src/test/java/com/mockboard/admin/TryMatchRequestSamplePartsSerdeTest.java
  modified:
    - mock-board-ui/src/api/endpoints.ts
    - mock-board-ui/src/api/tryMatch.ts
    - mock-board-ui/src/matching/matchingHelp.test.ts
    - src/main/java/com/mockboard/admin/dto/TryMatchRequest.java
    - src/test/java/com/mockboard/admin/TryMatchApiTest.java
    - src/test/java/com/mockboard/admin/TryMatchLiveSenderTest.java
    - src/test/java/com/mockboard/admin/TryMatchServiceTest.java

key-decisions:
  - "Wire key parts (not multipartParts) across FE/BE (D-06 / RESEARCH A1)"
  - "MultipartFieldOp four ops only — no FILENAME_CONTAINS (D-11)"
  - "Leave matchingHelp.ts stale copy; invert assertion RED until plan 02"
  - "Ctor fallout: pass null parts on existing Sample call sites"

patterns-established:
  - "TryMatchRequest.Sample 6-component record with optional List<SamplePart> parts"
  - "Wave-0 help invert stub documents plan-02 rewrite gate"

requirements-completed: [MPART-01, TRY-01]

duration: 15min
completed: 2026-08-10
---

# Phase 24 Plan 01: FE/BE types + Sample.parts + help invert stubs Summary

**Additive MULTIPART_FIELDS / Sample.parts wire types on FE+BE; help invert stub RED until plan 02; engine untouched**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-08-10T16:00:00Z
- **Completed:** 2026-08-10T16:10:00Z
- **Tasks:** 2
- **Files modified:** 8

## Accomplishments

- FE: `MultipartFieldOp` (4 ops), `MultipartFieldRule`, `BodyMatchType.MULTIPART_FIELDS`, `BodyRule.multipartFields`; `TryMatchSample.parts`
- BE: `TryMatchRequest.Sample.parts` + nested `SamplePart`; historical Sample JSON without `parts` still deserializes
- Help invert stub asserts body help must not contain `不支持 Body 匹配` (intentional RED)
- Green `TryMatchRequestSamplePartsSerdeTest`; zero new Maven/npm deps; BodyMatcher/MultipartFieldOp untouched

## Task Commits

Production + SUMMARY committed via gsd-tools after both tasks (Wave-0 types batch).

## Files Created/Modified

- `endpoints.ts` — MultipartField types + MULTIPART_FIELDS on BodyRule
- `tryMatch.ts` — optional `parts` on TryMatchSample
- `matchingHelp.test.ts` — invert assertion (RED)
- `TryMatchRequest.java` — Sample.parts + SamplePart
- `TryMatchRequestSamplePartsSerdeTest.java` — additive serde
- Try-match test ctor fallout — `null` 6th arg for parts

## Decisions Made

- Wire key locked to `parts` (not `multipartParts`)
- Did not rewrite `matchingHelp.ts` (plan 02 owns help copy)
- Did not change `TryMatchService.toBodySnapshot` (plan 04)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Sample ctor sites beyond plan files_modified**
- **Found during:** Task 2 compile
- **Issue:** `TryMatchApiTest`, `TryMatchServiceTest`, `TryMatchLiveSenderTest` construct 5-arg Sample
- **Fix:** Pass `null` for parts
- **Verification:** `TryMatchRequestSamplePartsSerdeTest` green
- **Committed in:** same plan commit

**Total deviations:** 1 auto-fixed (Rule 3)
**Impact on plan:** Compile fallout only; no scope creep into service/matcher.

## Issues Encountered

None

## Verification Results

| Check | Result |
|-------|--------|
| `npm test -- matchingHelp` | RED — 1 fail on `/不支持 Body 匹配/` invert (intentional until plan 02) |
| `mvn -Dtest=TryMatchRequestSamplePartsSerdeTest test` | GREEN (exit 0) |
| pom.xml / package.json | untouched |
| BodyMatcher.java / MultipartFieldOp.java | untouched |

## Next Phase Readiness

- Types ready for plan 02 help rewrite (will turn invert stub GREEN)
- Studio (03) and try-match service/UI (04–06) can consume `parts` / `MULTIPART_FIELDS` types

## Self-Check: PASSED

- FOUND: endpoints.ts MULTIPART_FIELDS + MultipartFieldOp; tryMatch.ts parts; TryMatchRequest.SamplePart; TryMatchRequestSamplePartsSerdeTest; matchingHelp invert not-toMatch; 24-01-SUMMARY.md
- Serde verify green; help invert RED as planned
- No mime4j / new deps; engine files untouched

---
*Phase: 24-matching-studio-try-match-multipart*
*Plan: 01*
*Completed: 2026-08-10*
