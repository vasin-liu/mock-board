---
phase: 14-body-assert-ui-in-editor-help
plan: 01
subsystem: ui
tags: [typescript, vitest, matching, json-assert, help-copy]

requires:
  - phase: 13-json-assert-engine-admin-api
    provides: JsonAssertOp matrix + BodyRule.asserts wire shape (BodyMatcherTest SoT)
provides:
  - TS JsonAssertOp / BodyAssert / JSON_ASSERT / BodyRule.asserts (D-13)
  - summarizeBodyAssert + truncatePreview pure module (BODY-02 / D-06 / D-07)
  - matchingHelp.ts sole copy owner with enum-sync Vitest (HELP-02 / D-11 / D-12)
affects:
  - 14-02 MatchingRuleFields body tier + assert Form.List
  - 14-03 Collapse help + op tooltips
  - 14-04 EndpointDrawer load/save round-trip

tech-stack:
  added: []
  patterns:
    - Pure matching/ modules (no React in summaries; createElement for tab help)
    - Vitest enum key sync against JsonAssertOp / QueryMatchType / HeaderMatchType

key-files:
  created:
    - mock-board-ui/src/matching/matchSummaries.ts
    - mock-board-ui/src/matching/matchSummaries.test.ts
    - mock-board-ui/src/matching/matchingHelp.ts
    - mock-board-ui/src/matching/matchingHelp.test.ts
  modified:
    - mock-board-ui/src/api/endpoints.ts

key-decisions:
  - "Co-locate needsAssertValueField inside matchSummaries to avoid circular import with MatchingRuleFields"
  - "Tab help returns React.createElement trees (ScriptApiCheatSheet-style); tooltip maps stay plain data"
  - "Help copy authored from BodyMatcherTest matrix (REGEX find, EMPTY []/{}/\"\", EXISTS empty-still-exists)"

patterns-established:
  - "mock-board-ui/src/matching/ owns BODY-02 summaries + HELP-02 copy for later UI plans"
  - "formatTooltipTitle = definition + ✓ positive + ✗ negative multiline string"

requirements-completed: [BODY-02, HELP-02]

coverage:
  - id: D1
    description: "TS BodyRule wire shape includes JSON_ASSERT and asserts[] (D-13)"
    requirement: BODY-02
    verification:
      - kind: other
        ref: "npx tsc -p tsconfig.app.json --noEmit"
        status: pass
      - kind: other
        ref: "mock-board-ui/src/api/endpoints.ts#JsonAssertOp|BodyAssert|JSON_ASSERT"
        status: pass
    human_judgment: false
  - id: D2
    description: "summarizeBodyAssert emits locked Chinese verbs and blank-path placeholder (D-06/D-07)"
    requirement: BODY-02
    verification:
      - kind: unit
        ref: "mock-board-ui/src/matching/matchSummaries.test.ts#summarizeBodyAssert"
        status: pass
    human_judgment: false
  - id: D3
    description: "Every JsonAssertOp and Query/Header type has matchingHelp entry with callouts (D-11/D-12)"
    requirement: HELP-02
    verification:
      - kind: unit
        ref: "mock-board-ui/src/matching/matchingHelp.test.ts#enum sync"
        status: pass
    human_judgment: false

duration: 18min
completed: 2026-07-30
status: complete
---

# Phase 14 Plan 01: Types + matchSummaries + matchingHelp foundations Summary

**Wave 0 foundations: JSON_ASSERT TS wire types plus Vitest-covered Chinese assert summaries and engine-aligned matching help copy.**

## Performance

- **Duration:** 18 min
- **Started:** 2026-07-29T23:57:11Z
- **Completed:** 2026-07-30T00:15:00Z
- **Tasks:** 3/3
- **Files modified:** 5

## Accomplishments

- Extended `endpoints.ts` with `JsonAssertOp`, `BodyAssert`, `BodyMatchType.JSON_ASSERT`, and `BodyRule.asserts` aligned to Phase 13 serde.
- Shipped `summarizeBodyAssert` / `truncatePreview` with locked D-06 verbs and `（请填写路径）` placeholder.
- Shipped `matchingHelp.ts` as sole HELP-02 copy owner: op/type maps, `formatTooltipTitle`, Query/Header/Body tab help getters; Vitest enum sync + critical callouts (REGEX find, EMPTY three forms, EXISTS empty-still-exists, NOT_EMPTY≈JSON_PATH, EQ JSON fragments).

## Task Commits

| Task | Commit | Message |
|------|--------|---------|
| 1 | `13b5277` | feat(14-01): extend endpoints.ts with JSON_ASSERT wire types |
| 2 | `d8f0a32` | feat(14-01): add matchSummaries Chinese assert verbs |
| 3 | `eb4d508` | feat(14-01): add matchingHelp copy module with enum sync |

## Verification

- `npx tsc -p tsconfig.app.json --noEmit` — exit 0
- `npx vitest run src/matching/matchSummaries.test.ts src/matching/matchingHelp.test.ts` — 2 files, 11 tests passed
- No React import in `matchSummaries.ts`; no `dangerouslySetInnerHTML` / `innerHTML` in help module

## Deviations from Plan

None - plan executed exactly as written.

## Known Stubs

None — pure modules fully implemented for Wave 0; UI wiring is Plans 02–04.

## Threat Flags

None beyond plan threat model (static React/text nodes; no new packages).

## Next Steps

Ready for **14-02** — Body tier Segmented + assert Form.List + legacy convert (consumes these types/summaries).

## Self-Check: PASSED

- FOUND: mock-board-ui/src/api/endpoints.ts
- FOUND: mock-board-ui/src/matching/matchSummaries.ts
- FOUND: mock-board-ui/src/matching/matchSummaries.test.ts
- FOUND: mock-board-ui/src/matching/matchingHelp.ts
- FOUND: mock-board-ui/src/matching/matchingHelp.test.ts
- FOUND commits: 13b5277, d8f0a32, eb4d508
