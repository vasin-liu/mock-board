# Roadmap: mock-board

## Milestones

- ✅ **v1.0 MVP** — Phases 1–7 ([shipped 2026-07-01](milestones/v1.0-ROADMAP.md))
- ✅ **v2.0 Production Power & Extensibility** — Phases 8–12 + 12.1/12.2 ([shipped 2026-07-29](milestones/v2.0-ROADMAP.md))
- ✅ **v2.1 Matching UX + JSON Body Asserts** — Phases 13–16 ([shipped 2026-07-30](milestones/v2.1-ROADMAP.md))
- ✅ **v2.2 Matching Studio** — Phases 17–19 ([shipped 2026-08-04](milestones/v2.2-ROADMAP.md))
- ✅ **v2.3 Matching Debug Depth** — Phases 20–22 ([phases verified 2026-08-05](.planning/phases/22-confirmed-live-send/22-VERIFICATION.md); archive via `/gsd-complete-milestone v2.3`)

## Phases

<details>
<summary>✅ v1.0 MVP (Phases 1–7) — SHIPPED 2026-07-01</summary>

- [x] Phase 1: 持久化地基与工程骨架 — completed 2026-06
- [x] Phase 2: 端到端最小骨架 — completed 2026-06
- [x] Phase 3: 多维匹配引擎与优先级 — completed 2026-06-24
- [x] Phase 4: 多响应分支与接口编辑 — completed 2026-06-25
- [x] Phase 5: 模板化动态响应 — completed 2026-06-30
- [x] Phase 6: 故障注入 — completed 2026-06-30
- [x] Phase 7: 调用日志与命中归因 — completed 2026-07-01

Full details: [milestones/v1.0-ROADMAP.md](milestones/v1.0-ROADMAP.md)

</details>

<details>
<summary>✅ v2.0 Production Power & Extensibility (Phases 8–12 + 12.1/12.2) — SHIPPED 2026-07-29</summary>

- [x] Phase 8: PostgreSQL 生产数据库 (3/3) — completed 2026-07-02
- [x] Phase 9: GraalJS 脚本化响应 (7/7) — completed 2026-07-08
- [x] Phase 10: 扩展故障注入 (6/6) — completed 2026-07-21
- [x] Phase 11: 配置导入导出 (9/9) — completed 2026-07-24
- [x] Phase 12: OpenAPI 批量导入 (8/8) — completed 2026-07-24
- [x] Phase 12.1: IMEX/OAS WR polish (INSERTED, 3/3) — completed 2026-07-28
- [x] Phase 12.2: Nyquist + FAULT-08 + podman (INSERTED, 3/3) — completed 2026-07-28

Full details: [milestones/v2.0-ROADMAP.md](milestones/v2.0-ROADMAP.md) · Requirements: [milestones/v2.0-REQUIREMENTS.md](milestones/v2.0-REQUIREMENTS.md)

Phase artifacts: [milestones/v2.0-phases/](milestones/v2.0-phases/)

</details>

<details>
<summary>✅ v2.1 Matching UX + JSON Body Asserts (Phases 13–16) — SHIPPED 2026-07-30</summary>

- [x] Phase 13: JSON_ASSERT Engine + Admin API (4/4) — completed 2026-07-29
- [x] Phase 14: Body Assert UI + In-Editor Help (4/4) — completed 2026-07-30
- [x] Phase 15: Query/Header MatchingRuleFields Polish (4/4) — completed 2026-07-30
- [x] Phase 16: Compatibility + Verification Closeout (4/4) — completed 2026-07-30

Full details: [milestones/v2.1-ROADMAP.md](milestones/v2.1-ROADMAP.md) · Requirements: [milestones/v2.1-REQUIREMENTS.md](milestones/v2.1-REQUIREMENTS.md) · Audit: [milestones/v2.1-MILESTONE-AUDIT.md](milestones/v2.1-MILESTONE-AUDIT.md)

Phase artifacts: [milestones/v2.1-phases/](milestones/v2.1-phases/)

</details>

<details>
<summary>✅ v2.2 Matching Studio (Phases 17–19) — SHIPPED 2026-08-04</summary>

- [x] Phase 17: Matching Studio Drawer IA (4/4) — completed 2026-07-31
- [x] Phase 18: Try-match / dry-run (5/5) — completed 2026-08-03
- [x] Phase 19: OR assert groups (5/5) — completed 2026-08-03

Full details: [milestones/v2.2-ROADMAP.md](milestones/v2.2-ROADMAP.md) · Requirements: [milestones/v2.2-REQUIREMENTS.md](milestones/v2.2-REQUIREMENTS.md) · Audit: [milestones/v2.2-MILESTONE-AUDIT.md](milestones/v2.2-MILESTONE-AUDIT.md)

Phase artifacts: [milestones/v2.2-phases/](milestones/v2.2-phases/)

</details>

### v2.3 Matching Debug Depth (Phases 20–22)

- [x] **Phase 20: Request Snapshot** — Optional truncated request capture on call logs + one-click Try Match seed (completed 2026-08-04)
- [x] **Phase 21: Panel Near-Miss** — Evaluate-path near-miss branches + Chinese failed-assert summaries (panel only) (completed 2026-08-05)
- [x] **Phase 22: Confirmed Live Send** — Explicit confirm gate for live mock-plane send; evaluate-only remains default (completed 2026-08-05)

## Phase Details

### Phase 20: Request Snapshot

**Goal**: Operators can opt in to persist capped request snapshots on call logs and one-click seed Try Match from a complete (or honestly truncated) sample.

**Depends on**: Phase 19 (v2.2 Matching Studio shipped)

**Requirements**: SNAP-01, SNAP-02, SNAP-03, SNAP-04

**Success Criteria** (what must be TRUE):

  1. With snapshot capture enabled, a mock-plane call writes method, path, query, headers, and body to the call log, with body truncated at the configured cap (default ~64 KiB) and truncation metadata visible to the operator
  2. When snapshots are written, Authorization and Cookie headers are redacted at persist time (not stored in cleartext)
  3. From a call log that has a snapshot, the operator can one-click seed Try Match with the stored request and sees warnings when the seed is truncated or otherwise incomplete
  4. On shared deployments, snapshot capture defaults to **off**; with default off, no request bodies are persisted

**Plans:** 7/7 plans complete

Plans:

- [x] 20-00-PLAN.md — Wave 0 test stubs + CallLogEvent fixture inventory
- [x] 20-01-PLAN.md — Flyway V5 + RequestLog entity + SeedCompleteness
- [x] 20-02-PLAN.md — RequestSnapshotCapture redact + UTF-8 truncate
- [x] 20-03-PLAN.md — Wire filter/writer/config + SNAP-01/02/04 ITs
- [x] 20-04-PLAN.md — Admin list flags + GET /api/logs/{id} + seedCompleteness
- [x] 20-05-PLAN.md — logs.ts getLog + TryMatchPanel completeness-aware seed
- [x] 20-06-PLAN.md — CallLogsPage expand 请求快照 + truncation Tag

**UI hint**: yes

### Phase 21: Panel Near-Miss

**Goal**: On Try Match miss (or when multiple candidates matter), operators see near-miss branches with Chinese-readable failed assert/rule summaries — without changing live winners or polluting logs/404s.

**Depends on**: Phase 20 (snapshot-backed samples improve fixtures; evaluate path independent)

**Requirements**: NEAR-01, NEAR-02, NEAR-03, NEAR-04

**Success Criteria** (what must be TRUE):

  1. After Try Match evaluate on a miss (or when multiple candidates matter), the panel lists near-miss branches within a server-enforced candidate budget
  2. Each near-miss entry shows failed assert/rule summaries in Chinese-readable form, including OR-group (组内且 / 组间或) semantics where applicable
  3. Near-miss diagnostics appear only in the Try Match panel response — they are not persisted on call logs and not injected into mock-plane 404 bodies
  4. Near-miss ranking/diagnostics never change which branch wins live matching (`BranchSelector` / winner path unchanged)

**Plans:** 6/6 plans complete

Plans:

- [x] 21-00-PLAN.md — Wave 0 test stubs (Nyquist)
- [x] 21-01-PLAN.md — Query/Header failedRules diagnose helpers
- [x] 21-02-PLAN.md — BodyMatcher diagnoseJsonAssert + FailedAssertDetail
- [x] 21-03-PLAN.md — NearMissCandidate DTO + NearMissDiagnostics ranking
- [x] 21-04-PLAN.md — TryMatchService evaluate wire + near-miss-limit
- [x] 21-05-PLAN.md — TryMatchPanel List + tryMatch.ts types

**UI hint**: yes

### Phase 22: Confirmed Live Send

**Goal**: Operators can explicitly confirm a live send to the local mock plane from Try Match, while evaluate-only remains the default with zero mock-plane side effects.

**Depends on**: Phase 21 (panel UX stable before destructive CTA)

**Requirements**: LIVE-01, LIVE-02, LIVE-03, LIVE-04

**Success Criteria** (what must be TRUE):

  1. Try Match remains evaluate-only by default; live send requires an explicit secondary confirmation that lists side effects (logs, faults/delays, scripts)
  2. Live send is rejected unless the server receives an explicit confirm flag; unsaved/dirty draft forms disable live send (live uses saved registry only; evaluate stays draft-first)
  3. Confirmed live send hits the local mock plane (loopback), writes call logs, and can trigger configured faults — result can be correlated with the evaluate branch id for parity checks
  4. Evaluate-only path continues to produce zero mock-plane traffic and zero new call-log writes (Phase 18 contract preserved)

**Plans:** 5/5 plans complete

Plans:
**Wave 1**

- [x] 22-00-PLAN.md — Wave 0 live-send test stubs (Nyquist)
- [x] 22-01-PLAN.md — Live DTOs + yml timeout + TryMatchLiveSender confirm/draft gates

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 22-02-PLAN.md — Loopback RestClient + `/try-match/live` controller + API ITs

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 22-03-PLAN.md — postTryMatchLive + TryMatchPanel Modal/CTA

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 22-04-PLAN.md — EndpointDrawer formDirty + live result parity display

**UI hint**: yes

## Progress

| Phase | Milestone | Plans | Status | Completed |
|-------|-----------|-------|--------|-----------|
| 1–7 | v1.0 | 39/39 | Complete | 2026-07-01 |
| 8–12.2 | v2.0 | 39/39 | Complete | 2026-07-29 |
| 13–16 | v2.1 | 16/16 | Complete | 2026-07-30 |
| 17–19 | v2.2 | 14/14 | Complete | 2026-08-04 |
| 20. Request Snapshot | v2.3 | 7/7 | Complete   | 2026-08-04 |
| 21. Panel Near-Miss | v2.3 | 6/6 | Complete    | 2026-08-05 |
| 22. Confirmed Live Send | v2.3 | 5/5 | Complete    | 2026-08-05 |

### Coverage

| Requirement | Phase |
|-------------|-------|
| SNAP-01 | 20 |
| SNAP-02 | 20 |
| SNAP-03 | 20 |
| SNAP-04 | 20 |
| NEAR-01 | 21 |
| NEAR-02 | 21 |
| NEAR-03 | 21 |
| NEAR-04 | 21 |
| LIVE-01 | 22 |
| LIVE-02 | 22 |
| LIVE-03 | 22 |
| LIVE-04 | 22 |

**v2.3 coverage:** 12/12 requirements mapped ✓

---
*Last updated: 2026-08-05 — Phase 22 planned (5 plans, waves 0–4)*
