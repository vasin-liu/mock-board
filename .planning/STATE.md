---
gsd_state_version: 1.0
milestone: v2.3
milestone_name: Matching Debug Depth
status: milestone_complete
stopped_at: Phase 22 verified — v2.3 phases 20–22 complete
last_updated: "2026-08-05T14:25:00.000Z"
last_activity: 2026-08-05 -- Phase 22 PASSED verification (4/4 LIVE-01..04)
progress:
  total_phases: 3
  completed_phases: 3
  total_plans: 18
  completed_plans: 18
  percent: 100
current_phase: 22
current_phase_name: Confirmed Live Send
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-08-04)

**Core value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。
**Current focus:** v2.3 Matching Debug Depth — all phases verified; ready for `/gsd-complete-milestone v2.3`

## Current Position

Phase: 22 (Confirmed Live Send) — VERIFIED
Plan: 5 of 5
Status: Milestone phases complete — run `/gsd-complete-milestone v2.3` to archive
Last activity: 2026-08-05 — Phase 22 verification PASSED (4/4)

## Accumulated Context

### Decisions

See PROJECT.md Key Decisions (v1.0 + v2.0 + v2.1 + v2.2 validated).

v2.3 research locks (SUMMARY 2026-08-04):

- Dependency-safe order: snapshot → near-miss → live send (Phases 20→21→22)
- Snapshot default **off** on shared deployments; ~64 KiB body cap; redact Authorization/Cookie at write
- Near-miss panel-only; never changes `BranchSelector` winners; not on logs/404 bodies
- Live send: separate endpoint + server `confirm`; evaluate-only remains primary CTA; dirty form disables live

- [Phase 21]: Wave 0 stubs stay @Disabled/describe.skip; no production NearMissDiagnostics yet (21-00)
- [Phase 21]: failedRules reuses private matchesRule — no package-private widen needed (21-01)
- [Phase 21]: BodyMatcher.diagnoseJsonAssert + diagnose shipped (21-02); NEAR-02 matcher diagnose slice closed
- [Phase 21]: NearMissDiagnostics.analyze + NearMissCandidate shipped (21-03); NEAR-01 ranking slice closed
- [Phase 21]: TryMatchService sole NearMissDiagnostics call site; near-miss-limit=5 (21-04); NEAR-03 isolation closed
- [Phase 21]: TryMatchPanel「接近命中的分支」List; hide distance; CallLogsPage untouched (21-05)
- [Phase 21]: Near-miss List: 接近命中的分支 + server summaries only; hide distance; CallLogsPage untouched (21-05)
- [Phase 22]: Wave 0 stubs stay @Disabled/describe.skip; no production TryMatchLiveSender yet (22-00) — Nyquist Wave 0 — named verify targets before sender/API/panel land; suites stay green
- [Phase 22]: validateSavedOnly(JsonNode) + ignoreUnknown=false for D-04; LIVE-02 stays Pending until dirty CTA + HTTP ITs — Unit AC needs Chinese IAE at confirm rigor; typed DTO alone cannot carry draft fields; full LIVE-02 spans 22-01..22-04
- [Phase 22]: Controller JsonNode + validateSavedOnly for Chinese draft/scope 400; requestLogId soft null — ignoreUnknown alone yields English Jackson detail; soft log id avoids async writer race
- [Phase 22]: Modal body hosts try-match-live-modal; onOk returns live Promise; LIVE-02 prop gate before drawer wire — AntD closes Modal if onOk discards Promise; formDirty prop tested in 22-03, EndpointDrawer wiring is 22-04
- [Phase 22]: Mirror formDirtyRef into useState for live CTA re-render — Close-guard needs sync ref; panel needs React state so dirty flips disable 真发 without remount
- [Phase 22]: Live result Tag + parity helper; no P2 call-log deep-link — UI-SPEC D-06/D-10; soft requestLogId deep-link deferred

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

1. `/gsd-complete-milestone v2.3` — archive roadmap/requirements and tag
2. Or start `/gsd-new-milestone` when ready for the next version

## Session

**Last session:** 2026-08-05T14:25:00.000Z
**Stopped at:** Phase 22 verified — v2.3 phases 20–22 complete
**Resume file:** None

## Performance Metrics

| Phase | Plan | Duration | Notes |
|-------|------|----------|-------|
| Phase 20 P00–P06 | — | 7 plans | Request snapshot |
| Phase 21 P00 | 12min | 2 tasks | Wave 0 stubs |
| Phase 21 P01 | 55min | 2 tasks | Query/Header failedRules |
| Phase 21 P02 | ~70min | 2 tasks | Body diagnose |
| Phase 21 P03 | ~45min | 2 tasks | NearMissDiagnostics |
| Phase 21 P04 | ~52min | 2 tasks | TryMatchService wire |
| Phase 21 P05 | ~25min | 2 tasks | TryMatchPanel List |
| Phase 21 P05 | 20min | 2 tasks | 3 files |
| Phase 22 P00 | 16min | 2 tasks | 3 files |
| Phase 22 P01 | 12min | 2 tasks | 5 files |
| Phase 22-confirmed-live-send P02 | 14min | 2 tasks | 4 files |
| Phase 22-confirmed-live-send P03 | 25min | 2 tasks | 3 files |
| Phase 22-confirmed-live-send P04 | 32min | 2 tasks | 4 files |
