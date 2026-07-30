---
gsd_state_version: 1.0
milestone: v2.1
milestone_name: Matching UX + JSON Body Asserts
current_phase: 15
current_phase_name: Query/Header MatchingRuleFields Polish
status: verifying
stopped_at: Phase 15 context gathered
last_updated: "2026-07-30T03:04:05.603Z"
last_activity: 2026-07-30
last_activity_desc: Phase 14 complete, transitioned to Phase 15
progress:
  total_phases: 4
  completed_phases: 2
  total_plans: 8
  completed_plans: 8
  percent: 50
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-07-29)

**Core value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。
**Current focus:** Phase 14 — Body Assert UI + In-Editor Help (plan 01 done; 02–04 remaining)

## Current Position

Phase: 15 of 16 (Query/Header MatchingRuleFields Polish)
Plan: Not started
Status: Phase complete — ready for verification
Last activity: 2026-07-30 — Phase 14 complete, transitioned to Phase 15

Progress: [██████░░░░] 63% (v2.1 plans: 5/8 complete; phases: 1/4)

## Accumulated Context

### Decisions

See PROJECT.md Key Decisions (v1.0 + v2.0 + v2.1 pending). Phase-level D-xx live in archived phase dirs / milestone ROADMAP.

v2.1 roadmap clustering (2026-07-29):

- Phase 13: ASSERT-* engine/API first (op matrix = help source of truth)
- Phase 14: BODY-* + HELP-* together (UI depends on frozen matrix)
- Phase 15: QH-* polish (UI-only; no matcher semantic change)
- Phase 16: COMPAT-* closeout (IMEX + full automated suite green)

Phase 13-01 execution (2026-07-29):

- BodyMatcher JSON_ASSERT returns false until plan 13-02 (exhaustive-switch placeholder)
- No Flyway for BodyRule.asserts — additive JSON field only (D-14)

Phase 13-02 execution (2026-07-29):

- jsonAssert soft-miss via broad catch (JacksonException|JsonPathException|IllegalArgumentException); legacy jsonPath catch unchanged (D-06)
- EQ uses valueToTree bridge for Jayway results; REGEX uses find() not matches()

Phase 13-03 execution (2026-07-29):

- JSON_ASSERT save validation reuses ImportValidationException.CODE_ASSERT_VALIDATION (no new exception type)
- Assert REGEX max length 512; asserts list capped at 32 for DoS hygiene
- BodyRule.value ignored when type is JSON_ASSERT
- [Phase 13]: D-13 attribution: body json_assert path+op && join; empty asserts fallback
- [Phase 13]: Failsafe on JDK8 host: build.ps1 + skip.installnodenpm/skip.npm + surefire.skip
- [Phase 14]: 14-01: Co-locate needsAssertValueField in matchSummaries — Avoid circular import with MatchingRuleFields
- [Phase 14]: 14-01: matchingHelp is sole HELP-02 copy owner; tooltip maps plain data, tab help via createElement
- [Phase 14]: Re-export needsAssertValueField from MatchingRuleFields; keep impl in matchSummaries (no circular import)
- [Phase 14]: Segmented bodyTier via setFieldValue + hidden Form.Item so onChange can clear opposing fields
- [Phase 14]: Extract MatchingRulesHelp Collapse before section helpers on Q/H/B tabs
- [Phase 14]: Select options from matchingHelp maps with optionRender Tooltip + title a11y fallback
- [Phase 14]: 14-04: path_assert client save guard for empty assert paths; ASSERT_VALIDATION toast-only
- [Phase 14]: 14-04: Vitest threads maxWorkers=1 isolate=false for host worker stability
- [Phase 14]: 14-04: Vitest threads maxWorkers=1 + teardownTimeout (not isolate:false) for host worker stability — isolate:false caused 4 cross-file pollution failures; longer teardown avoids handoff timeout

### Deferred Items

Items carried from v2.0 close (2026-07-29):

| Category | Item | Status |
|----------|------|--------|
| tech_debt | podman local image build — WindowsApps docker-compose stub (exit 125) + build-env missing gzip (podman build exit 1) | deferred |
| product | Multi-sibling MERGE UX (OAS fail-closed OVERWRITE stands) | deferred |

### Roadmap Evolution

- v2.0 archived to `milestones/v2.0-*`; ROADMAP collapsed to shipped summaries
- v2.1 active: Phases 13–16 mapped to 14 requirements (ASSERT/BODY/QH/HELP/COMPAT)

### Performance Metrics

| Phase | Plan | Duration | Tasks | Files |
|-------|------|----------|-------|-------|
| 13 | 01 | 51min | 2 | 11 |
| 13 | 02 | 35min | 2 | 2 |
| 13 | 03 | 40min | 2 | 4 |
| Phase 13 P04 | 70min | 2 tasks | 3 files |
| Phase 14 P01 | 19min | 3 tasks | 5 files |
| Phase 14 P02 | 25 min | 3 tasks | 4 files |
| Phase 14 P03 | 31min | 2 tasks | 3 files |
| Phase 14 P04 | 35min | 2 tasks | 3 files |
| Phase 14 P04 | 65min | 2 tasks | 3 files |

## Next Actions

1. Execute **14-02** — Body tier Segmented + assert Form.List + legacy convert
2. Continue 14-03 / 14-04, then `/gsd-verify-work` for Phase 14 gate

## Session

**Last session:** 2026-07-30T03:04:05.577Z
**Stopped at:** Phase 15 context gathered
**Resume file:** .planning/phases/15-query-header-matchingrulefields-polish/15-CONTEXT.md
