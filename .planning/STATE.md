---
gsd_state_version: 1.0
milestone: v2.1
milestone_name: Matching UX + JSON Body Asserts
current_phase: 16
current_phase_name: Compatibility + Verification Closeout
status: complete
stopped_at: Completed 16-04-PLAN.md
last_updated: "2026-07-30T10:44:36.646Z"
last_activity: 2026-07-30
last_activity_desc: Completed 16-04-PLAN.md (COMPAT-01/02 verify closeout)
progress:
  total_phases: 4
  completed_phases: 4
  total_plans: 16
  completed_plans: 16
  percent: 100
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-07-29)

**Core value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。
**Current focus:** Milestone v2.1 complete — Phases 13–16 shipped (COMPAT closeout green)

## Current Position

Phase: 16 of 16 (Compatibility + Verification Closeout) — **complete**
Plan: 4 of 4 — **complete**
Status: Phase 16 closed; verify gate A–E green
Last activity: 2026-07-30 — Completed 16-04-PLAN.md (COMPAT-01/02 marked complete)

Progress: [██████████] 100% (v2.1: all 4 phases complete; 16/16 plans done)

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
- [Phase 15]: Shared summarizeNamedMatchRule(query|header) — one verb map, two thin exports (D-07/D-08) — Mirror Body pattern without reusing Body EQ verb 等于
- [Phase 15]: Q/H EXACT verb is 精确 (not Body 等于 / Select 精确值) — D-07 locked summary verbs differ from matchingHelp shortLabels
- [Phase 15]: 15-02: Value placeholder/aria EXACT→期望值 REGEX→正则表达式; required 请输入值 — D-04 client UX; mirror Body required message
- [Phase 15]: 15-02: Empty-state mentions 快捷添加 before quick-add UI (plan 03) — D-02 copy refresh in 15-02; buttons land in 15-03
- [Phase 15]: 15-03: Quick-add above dashed 添加条件; no ABSENT shortcut (D-05) — UI-SPEC Space wrap hierarchy; ABSENT via Select only
- [Phase 15]: 15-03: Summaries from matchSummaries only — matchingHelp untouched (D-08) — Phase 14 HELP ownership; D-08
- [Phase 15]: 15-04: Lock D-10 omit-value via Vitest only — no buildQueryRules/buildHeaderRules production changes — D-10 / Pitfall 5 — tests lock contract without mapper cleanup
- [Phase 15]: 15-04: Prefer filtered MatchingRuleFields + matchSummaries suites over full npm test — Host worker stability; plan verify scope
- [Phase 16]: D-09: Fix only update spy mock shape — reuse editEndpointWithAssert; no EndpointDrawer/API redesign — Create vs Update asymmetry; minimal hygiene for COMPAT-02 gate E
- [Phase 16]: D-04 docs are primary older-runtime COMPAT-01 deliverable; no simulator (D-05)
- [Phase 16]: Document ignoreUnknown keys on MockConfig vs fail-loud unknown BodyMatchType enums
- [Phase 16]: Keep CURRENT_SCHEMA_VERSION=1; no production IMEX edits for JSON_ASSERT (D-01)
- [Phase 16]: Unknown bodyRule.type fail-loud without requiring IMEX_VALIDATION code (D-05)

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
| Phase 15 P01 | 8min | 2 tasks | 2 files |
| Phase 15 P02 | 20min | 2 tasks | 2 files |
| Phase 15 P03 | 20min | 2 tasks | 2 files |
| Phase 15 P04 | 9min | 2 tasks | 1 files |
| Phase 16 P01 | 55min | 2 tasks | 2 files |
| Phase 16 P03 | 16min | 2 tasks | 2 files |
| Phase 16 P02 | 13min | 2 tasks | 1 files |
| Phase 16 P01 | 55min | 2 tasks | 2 files |
| Phase 16 P04 | 65min | 3 tasks | 2 files |

## Next Actions

1. Milestone v2.1 closeout (archive / ship)
2. Optional: `/gsd-verify-work` or milestone summary

## Session

**Last session:** 2026-07-30T10:44:36.508Z
**Stopped at:** Completed 16-04-PLAN.md
**Resume file:** None
