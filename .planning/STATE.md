---
gsd_state_version: 1.0
milestone: v2.1
milestone_name: Matching UX + JSON Body Asserts
current_phase: 14
current_phase_name: Body Assert UI + In-Editor Help
status: ready_to_execute
stopped_at: Phase 14 planned — ready to execute
last_updated: "2026-07-30T00:17:08.682Z"
last_activity: 2026-07-29
last_activity_desc: Phase 14 planned (research + UI-SPEC + checker PASS)
progress:
  total_phases: 4
  completed_phases: 1
  total_plans: 8
  completed_plans: 5
  percent: 25
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-07-29)

**Core value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。
**Current focus:** Phase 14 — Body Assert UI + In-Editor Help (4 plans ready)

## Current Position

Phase: 14 of 16 (Body Assert UI + In-Editor Help)
Plan: 4 plans ready (14-01…14-04)
Status: Ready to execute
Last activity: 2026-07-29 — Phase 14 planned (research + UI-SPEC + checker PASS)

Progress: [███████░░░] 25% (v2.1 phases: 1/4 complete)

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

## Next Actions

1. `/gsd-execute-phase 14` — Body Assert UI + In-Editor Help (waves 0–3)
2. Then `/gsd-verify-work` for Phase 14 gate

## Session

**Last session:** 2026-07-30T00:17:08.628Z
**Stopped at:** Phase 14 planned — ready to execute
**Resume file:** .planning/phases/14-body-assert-ui-in-editor-help/14-01-PLAN.md
