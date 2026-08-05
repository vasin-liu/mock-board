---
gsd_state_version: 1.0
milestone: v2.3
milestone_name: Matching Debug Depth
current_phase: 21
current_phase_name: Panel Near-Miss
status: executing
stopped_at: Completed 21-04-PLAN.md
last_updated: "2026-08-05T08:24:00.000Z"
last_activity: 2026-08-05
last_activity_desc: Wave 3 TryMatchService nearMisses wire complete (21-04)
progress:
  total_phases: 3
  completed_phases: 1
  total_plans: 13
  completed_plans: 12
  percent: 92
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-08-04)

**Core value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。
**Current focus:** v2.3 Matching Debug Depth — Phase 21 Panel Near-Miss in progress (Wave 3 done)

## Current Position

Phase: 21 (Panel Near-Miss) — executing
Plan: 6 of 6
Status: Ready to execute 21-05
Last activity: 2026-08-05 — Wave 3 TryMatchService nearMisses wire complete (21-04)

## Accumulated Context

### Decisions

See PROJECT.md Key Decisions (v1.0 + v2.0 + v2.1 + v2.2 validated).

v2.3 research locks (SUMMARY 2026-08-04):

- Dependency-safe order: snapshot → near-miss → live send (Phases 20→21→22)
- Snapshot default **off** on shared deployments; ~64 KiB body cap; redact Authorization/Cookie at write
- Near-miss panel-only; never changes `BranchSelector` winners; not on logs/404 bodies
- Live send: separate endpoint + server `confirm`; evaluate-only remains primary CTA; dirty form disables live

- [Phase 20]: Wave 0 stubs stay @Disabled/describe.skip; no production RequestSnapshotCapture yet (20-00)
- [Phase 20]: SnapshotCapture IT has no class-level snapshot-enabled=true (T-20-00)
- [Phase 20]: Optional extra redact names accepted as List (yml comma-split deferred to 20-03)
- [Phase 20]: RequestSnapshotPayload uses Map.copyOf + List.copyOf null-safe empties like AttributionPayload
- [Phase 20]: present=true whenever capture() is called; disabled path stays outside helper
- [Phase 20]: V5 body column CLOB; RequestLog maps MatchRequest-shaped query/headers maps (20-01)
- [Phase 20]: Schema defaults false/null — capture enablement deferred to 20-03 (T-20-01)
- [Phase 20]: request_body_text CLOB + SqlTypes.CLOB mapping for Hibernate validate (20-01)
- [Phase 20]: SNAP-01/04 req checkboxes stay open until capture/wiring waves (20-01)
- [Phase 20]: V5 body CLOB + RequestLog SqlTypes.CLOB mapping; SNAP reqs stay open until capture waves
- [Phase 20]: Optional snapshot-redact-headers CSV unioned with fixed denylist at filter bean construction
- [Phase 20]: SnapshotCapture ITs assert via repository entity; detail API deferred to 20-04
- [Phase 20]: Server emits UI-SPEC Chinese warnings[] per seedCompleteness; BODY_FULL empty
- [Phase 20]: SNAP-03 UI seed deferred to 20-05; 20-04 ships list/detail API contract only
- [Phase 20]: Client compares snake_case body_full (server toApiValue), not BODY_FULL
- [Phase 20]: SNAP-03 complete via TryMatchPanel list→getLog seed; Call Logs expand stays 20-06
- [Phase 20]: Call Logs expand getLog when present; 已截断 Tag separate from 请求体超限 (20-06)
- [Phase 20]: No module snapshot detail cache — refetch on expand for Vitest isolation (20-06)
- [Phase 21]: Wave 0 stubs stay @Disabled/describe.skip; no production NearMissDiagnostics yet (21-00)
- [Phase 21]: NEAR-01..04 remain open — Wave 0 scaffolds only; mark-complete deferred to 21-01..21-05
- [Phase 21]: failedRules reuses private matchesRule — no package-private widen needed (21-01)
- [Phase 21]: NEAR-02 remains open until BodyMatcher.diagnoseJsonAssert (21-02); 21-01 ships query/header slice only
- [Phase 21]: BodyMatcher.diagnoseJsonAssert + diagnose shipped (21-02); NEAR-02 matcher diagnose slice closed
- [Phase 21]: NearMissDiagnostics.analyze + NearMissCandidate shipped (21-03); NEAR-01 ranking slice closed
- [Phase 21]: Sole NearMissDiagnostics call site is TryMatchService.evaluate (D-01)

### Deferred Items

| Category | Item | Status |
|----------|------|--------|
| future | MATCH-F04 multipart / non-JSON body | deferred |
| future | MATCH-F05 OpenAPI → JSON_ASSERT drafts | deferred |
| future | MATCH-F07 Full boolean AST / nested OR-AND | deferred |
| future | MATCH-F08-LOG Near-miss in call-log detail | deferred (panel-only in v2.3) |
| future | NEAR-F01 Always-on near-miss in mock 404 bodies | deferred |
| product | IMEX-F01 Multi-sibling MERGE UX | deferred |
| tech_debt | OPS-F01 podman local image build | deferred |
| paperwork | Phase 18/19 VALIDATION.md Nyquist draft lag | deferred |

### Roadmap Evolution

- v2.2 archived to `milestones/v2.2-*` + `milestones/v2.2-phases/`
- v2.3 roadmap: Phases 20–22 (Request Snapshot → Panel Near-Miss → Confirmed Live Send)

## Next Actions

1. Continue Phase 21 — execute `21-05-PLAN.md` (TryMatchPanel near-miss List)
2. Phase verify → Phase 22 (LIVE-*) if auto-chain

## Session

**Last session:** 2026-08-05T08:20:00.000Z
**Stopped at:** Completed 21-04-PLAN.md
**Resume file:** None

## Performance Metrics

| Phase | Plan | Duration | Notes |
|-------|------|----------|-------|
| Phase 17 P01–P04 | — | 4 plans | Drawer IA + D-10 gap closure |
| Phase 18 P01–P05 | — | 5 plans | Try-match end-to-end |
| Phase 19 P01–P05 | — | 5 plans | OR assert groups |
| Phase 20 P00 | 23min | 2 tasks | 5 files |
| Phase 20 P02 | 18min | 2 tasks | 3 files |
| Phase 20 P02 | 24min | 2 tasks | 3 files |
| Phase 20 P01 | 50min | 2 tasks | 3 files |
| Phase 20 P01 | 50min | 2 tasks | 3 files |
| Phase 20 P03 | 42min | 2 tasks | 8 files |
| Phase 20 P04 | 23min | 2 tasks | 4 files |
| Phase 20 P05 | 20min | 2 tasks | 3 files |
| Phase 20 P06 | 18min | 2 tasks | 2 files |
| Phase 21 P00 | 12min | 2 tasks | 6 files |
| Phase 21 P01 | 55min | 2 tasks | 4 files |
| Phase 21 P04 | 52min | 2 tasks | 4 files |
