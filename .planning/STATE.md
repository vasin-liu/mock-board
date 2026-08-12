---
gsd_state_version: 1.0
milestone: v2.4
milestone_name: Multipart Matching + Log Near-Miss
status: phase_complete
last_updated: "2026-08-12T01:58:42Z"
last_activity: 2026-08-12 -- Phase 25 verification passed (3/3); milestone closeout ready
progress:
  total_phases: 3
  completed_phases: 3
  total_plans: 21
  completed_plans: 21
  percent: 100
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-08-08)

**Core value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。
**Current focus:** v2.4 milestone closeout (Phases 23–25 verified)

## Current Position

Phase: 25 (Call-log Near-Miss) — **verified passed 3/3**
Plan: 25-01…25-05 complete; verification complete
Status: Phase complete — milestone closeout ready
Last activity: 2026-08-12 -- Phase 25 verification passed (3/3); milestone closeout ready

## Accumulated Context

### Decisions

See PROJECT.md Key Decisions (through v2.3 validated).

v2.4 scoping decisions:

- MATCH-F04 this milestone = multipart field-name only (not text/XML raw)
- MATCH-F08-LOG = isomorphic panel near-miss via recompute (not persist on request_log)
- Phase order: engine → Studio/try-match → call-log near-miss (23→24→25)
- [Phase 24]: Studio bodyTier `multipart` + structured TryMatch `Sample.parts`; FILENAME_CONTAINS still deferred; no NearMissSection extract
- [Phase 24]: Sample wire key `parts` (not multipartParts); over-cap evaluate → soft-miss overflow flags (A2); live multipart preferred in wave 4 with honesty fallback
- [Phase 24 plan 04]: TryMatchService injects multipart-max-parts/part-bytes; PART_COUNT keeps first N views then overflow; string-body hard throw skipped on multipart snapshot path
- [Phase 24 plan 05]: TryMatchPanel bodyMode Segmented + parts Form.List; LIVE_MULTIPART_SUPPORTED=false until plan 06; clear parts on 原文
- [Phase 24 plan 06]: TryMatchLiveSender real MultiValueMap multipart; LIVE_MULTIPART_SUPPORTED=true; never string body when parts present
- [Phase 24 verify]: 3/3 roadmap truths passed — Studio CRUD, Chinese help/summary, try-match evaluate parity (+ live honesty)
- [Phase 23]: Deferred FILENAME_CONTAINS to Phase 24 (D-09 discretion)
- [Phase 23]: BodyMatcher MULTIPART_FIELDS temporarily soft-misses until plan 04
- [Phase 23]: AttributionBuilder unchanged until plan 05 dedicated multipart summary
- [Phase 23]: Casual multipart on shared Tomcat Context (D-02/A5); Boot multipart max aligned to body ceiling
- [Phase 23]: multipart-max-parts=32 / multipart-max-part-bytes=65536 yml keys for plan 03 (D-04)
- [Phase 23]: BodySnapshot compact 3-arg ctor keeps non-multipart call sites; multipart overflow uses PART_COUNT|PART_BYTES|TOTAL_BYTES|PARSE_FAILURE keys
- [Phase 23]: Reuse ASSERT_VALIDATION for multipart field errors (same admin save aggregation as JSON_ASSERT)
- [Phase 23]: Attribution label uses body multipart (not multipart_fields) per D-15
- [Phase 23]: Stay schemaVersion 1 additive; no production IMEX copy-path change required (bodyRule already passthrough)
- [Phase 23]: Unknown multipart op fails at Jackson deserialization — same path as rejectUnknownBodyMatchType
- [Phase 23]: Summary JSON uses kind/overflow/parts in bodyText — no Flyway (A3/D-17)
- [Phase 23]: File parts omit textValue even if non-null so planted binaries never persist (D-17)
- [Phase 23]: Overflow Chinese maps PART_COUNT/PART_BYTES/PARSE_FAILURE to distinct cap wording vs field-missing (D-13)
- [Phase 23]: bodyCost counts MULTIPART_FIELDS failedBody.size() like JSON_ASSERT (A1)
- [Phase 23]: Cap under test is multipart-max-parts=1 via nested DynamicPropertySource; Boot multipart max stays default so container does not 413 first
- [Phase 23]: requestMetrics must null-check rawBytes — multipart Parts path intentionally leaves rawBytes null
- [Phase 25]: Extract NearMissSection; diagnose-from-log recompute; honesty Alerts; never persist / BranchSelector
- [Phase 25 plan 02]: SnapshotBodyReconstructor detects kind=multipart before string path; Result.multipartOpaque for overflow/file/valueTruncated/A5 parse fail; file parts force textValue=null
- [Phase 25]: NearMissSection extracted to shared module; TryMatch imports it — LOGN-01 / Pitfall 7 — CallLogs must reuse same List chrome in plan 04
- [Phase 25 plan 04]: CallLogs expand always getLogNearMiss; honesty Alert + NearMissSection(log-near-misses); refetch every expand; no client rank
- [Phase 25 verify]: 3/3 roadmap truths passed — isomorphic NearMissSection, recompute≠BranchSelector/no-persist, honesty triad

### Deferred Items

| Category | Item | Status |
|----------|------|--------|
| in_milestone | MATCH-F04 multipart field-name | v2.4 Phases 23–24 (verified) |
| in_milestone | MATCH-F08-LOG call-log near-miss | v2.4 Phase 25 (verified) |
| future | MATCH-F04-EXT text/raw/XML body | deferred |
| future | MATCH-F05 OpenAPI → JSON_ASSERT drafts | deferred |
| future | MATCH-F07 Full boolean AST / nested OR-AND | deferred |
| future | NEAR-F01 Always-on near-miss in mock 404 bodies | deferred |
| future | Persist near-miss on request_log | deferred (anti-feature v2.4) |
| product | IMEX-F01 Multi-sibling MERGE UX | deferred |
| tech_debt | OPS-F01 podman local image build | deferred |
| paperwork | Phase 18/19 VALIDATION.md Nyquist draft lag | deferred |
| p2 | Soft requestLogId / call-log deep-link from live result | deferred |

### Roadmap Evolution

- v2.3 archived to `milestones/v2.3-*` + `milestones/v2.3-phases/`
- v2.4 roadmap: Phases 23–25 (10/10 requirements mapped)
- Phase 24 verified 2026-08-10 — MPART-01/06 + TRY-01 complete
- Phase 25 verified 2026-08-12 — LOGN-01/02/03 complete; v2.4 closeout ready

## Next Actions

1. `/gsd-complete-milestone` (or milestone closeout) — v2.4 Phases 23–25 all verified
2. Optional: `/gsd-verify-work 25` — operator UAT for CallLogs expand near-miss + honesty

## Session Continuity

Last session: 2026-08-12T01:58:42Z

## Performance Metrics

| Phase | Plan | Duration | Notes |
|-------|------|----------|-------|
| Phase 23 P01 | 28min | 2 tasks | 16 files |
| Phase 23 P02 | 44min | 2 tasks | 3 files |
| Phase 23 P03 | 68min | 2 tasks | 3 files |
| Phase 23 P05 | 101min | 2 tasks | 4 files |
| Phase 23 P07 | 75min | 2 tasks | 2 files |
| Phase 23 P04 | 75min | 2 tasks | 5 files |
| Phase 23 P08 | 50min | 2 tasks | 2 files |
| Phase 24 verify | — | 3/3 | Maven + Vitest green |
| Phase 25 P02 | 18min | 2 tasks | SnapshotBodyReconstructor + tests |
| Phase 25 P01 | 25 | 2 tasks | 4 files |
| Phase 25 verify | — | 3/3 | Maven + Vitest green; milestone closeout ready |
