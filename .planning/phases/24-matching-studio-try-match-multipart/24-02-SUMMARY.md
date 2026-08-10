---
phase: 24-matching-studio-try-match-multipart
plan: 02
subsystem: ui
tags: [multipart, matchingHelp, MULTIPART_FIELD_OP_HELP, MPART-06, BodyTabHelp]

requires:
  - phase: 24-matching-studio-try-match-multipart
    provides: MultipartFieldOp TS type + matchingHelp invert stub (plan 01)
provides:
  - MULTIPART_FIELD_OP_HELP for PRESENT|EQUALS|CONTAINS|FILENAME_EQUALS
  - Rewritten getBodyTabHelp multipart section (no 不支持 Body 匹配)
  - Green matchingHelp Vitest (enum sync + invert + caps)
affects:
  - 24-03 Studio multipart tier Select tooltips via MULTIPART_FIELD_OP_HELP
  - Matching Studio Collapse「匹配规则说明」Body tab

tech-stack:
  added: []
  patterns:
    - Clone JSON_ASSERT_OP_HELP shape for multipart ops
    - Body-tab three-tier + Multipart caps documented in matchingHelp only

key-files:
  created: []
  modified:
    - mock-board-ui/src/matching/matchingHelp.ts
    - mock-board-ui/src/matching/matchingHelp.test.ts

key-decisions:
  - "shortLabels locked: 存在/等于/包含/文件名等于 (D-03)"
  - "No FILENAME_CONTAINS in help source or tests (D-11)"
  - "OR-group / REGEX 512 limits moved under 条件关系; Multipart 字段 owns caps 32/64KiB"

patterns-established:
  - "MULTIPART_FIELD_OP_HELP Record<MultipartFieldOp, HelpEntry> enum-synced in Vitest"
  - "Body help documents soft-miss overflow + honesty limits (no binary / no raw MIME CONTAINS)"

requirements-completed: [MPART-06]

duration: 12min
completed: 2026-08-11
---

# Phase 24 Plan 02: MULTIPART_FIELD_OP_HELP + body-tab rewrite Summary

**Chinese multipart op help + honest Body-tab docs; plan-01 invert stub GREEN**

## Performance

- **Duration:** ~12 min
- **Started:** 2026-08-10T16:20:00Z
- **Completed:** 2026-08-10T16:30:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Exported `MULTIPART_FIELD_OP_HELP` with four ops, locked shortLabels, UI-SPEC callouts, examples from `BodyMatcherTest`
- Rewrote `getBodyTabHelp()`: three tiers, AND + first-part-wins, caps 32/64KiB/body max, soft-miss overflow, honesty limits; removed all `不支持 Body 匹配`
- Vitest enum-sync + FILENAME_CONTAINS absence + invert stub all green (8/8)

## Task Commits

Production + SUMMARY committed via gsd-tools after both tasks (help rewrite batch).

## Files Created/Modified

- `matchingHelp.ts` — `MULTIPART_FIELD_OP_HELP` + rewritten Multipart 字段 / three-tier body help
- `matchingHelp.test.ts` — multipart enum sync, no FILENAME_CONTAINS, body caps/soft-miss asserts

## Decisions Made

- Kept path-assert OR/REGEX limits under「条件关系」so Multipart section stays honesty-focused
- Did not touch MatchingRuleFields / Studio UI (plan 03)
- Did not touch TryMatchService (plan 04)

## Deviations from Plan

None

## Issues Encountered

None

## Verification Results

| Check | Result |
|-------|--------|
| `npm test -- matchingHelp` | GREEN — 8 passed |
| `不支持 Body 匹配` in matchingHelp.ts | zero hits |
| FILENAME_CONTAINS in help module | zero hits |
| package.json | untouched |

## Next Phase Readiness

- Studio plan 03 can wire Select tooltips via `optionsFromHelp(..., MULTIPART_FIELD_OP_HELP)`
- Body Collapse copy no longer blocks MPART-06 acceptance

## Self-Check: PASSED

- FOUND: MULTIPART_FIELD_OP_HELP four keys; getBodyTabHelp Multipart 字段 + 32/64; invert not-toMatch green; 24-02-SUMMARY.md
- No Studio/TryMatchService edits; zero new deps

---
*Phase: 24-matching-studio-try-match-multipart*
*Plan: 02*
*Completed: 2026-08-11*
