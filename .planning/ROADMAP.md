# Roadmap: mock-board

## Milestones

- ✅ **v1.0 MVP** — Phases 1–7 ([shipped 2026-07-01](milestones/v1.0-ROADMAP.md))
- ✅ **v2.0 Production Power & Extensibility** — Phases 8–12 + 12.1/12.2 ([shipped 2026-07-29](milestones/v2.0-ROADMAP.md))
- ✅ **v2.1 Matching UX + JSON Body Asserts** — Phases 13–16 ([shipped 2026-07-30](milestones/v2.1-ROADMAP.md))
- 🚧 **v2.2 Matching Studio** — Phases 17–19 (in progress)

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

### v2.2 Matching Studio (Phases 17–19)

- [x] **Phase 17: Matching Studio Drawer IA** - Reorganize EndpointDrawer into scannable Matching / Responses / Faults with Try-match panel shell (completed 2026-07-31)
- [x] **Phase 18: Try-match / dry-run** - Paste or log-seed evaluate-only try-match with hit branch + attribution (plans 5/5 done; pending UAT) (completed 2026-08-03)
- [x] **Phase 19: OR assert groups** - Engine/API/UI OR-of-AND for JSON_ASSERT plus attribution and IMEX (completed 2026-08-03)

## Phase Details

### Phase 17: Matching Studio Drawer IA

**Goal**: Users can scan Matching / Responses / Faults (and branch list) in a reorganized EndpointDrawer, with a dedicated Try-match panel shell ready for dry-run wiring
**Depends on**: v2.1 shipped (Phases 13–16)
**Requirements**: STUDIO-01, STUDIO-02, STUDIO-03
**Success Criteria** (what must be TRUE):

  1. User opens EndpointDrawer and navigates Matching / Responses / Faults (and branch list) without hunting through a single long scroll for primary matching controls
  2. Matching tab still offers compact Query/Header rows, body path asserts, help/tooltips, and legacy convert — existing Vitest MatchingRuleFields gates remain green
  3. User sees a dedicated Try-match area/panel shell integrated into the Matching Studio layout (dry-run wiring may still be pending)
  4. Endpoint identity (method/path) remains visible while editing across the reorganized sections

**Plans**: 4 plans (3 complete + 1 gap-closure pending)
Plans:
**Wave 1**

- [x] 17-01-PLAN.md — Tabs chrome + sticky method/path + branch rail (STUDIO-01)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 17-02-PLAN.md — Split Matching/Responses/Faults; MatchingRuleFields compose (STUDIO-02)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 17-03-PLAN.md — Try-match panel shell + Vitest gates (STUDIO-03 + D-10)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 17-04-PLAN.md — Stabilize openStudioTab for 故障 create-mode / D-10 gate (gap closure)

**UI hint**: yes

### Phase 18: Try-match / dry-run

**Goal**: Users can evaluate-only try-match against draft or saved endpoint config via pasted sample or call-log seed, seeing predicted hit branch and attribution without mock-plane side effects
**Depends on**: Phase 17
**Requirements**: TRY-01, TRY-02, TRY-03, TRY-04, TRY-05
**Success Criteria** (what must be TRUE):

  1. User pastes a sample request (method, path, query, headers, body as applicable) and runs try-match against the endpoint under edit
  2. Try-match prefers the unsaved drawer draft when present; otherwise uses last-saved endpoint config
  3. Try-match result shows predicted hit branch (or miss/default) plus attribution vocabulary consistent with call logs
  4. User can seed try-match from a recent call-log entry (at least method + path) and sees a warning when body/query/headers are unavailable for full replay
  5. Try-match never sends to the mock plane, never writes call logs, and does not execute fault delays/timeouts as dry-run side effects

**Plans**: 5/5 plans complete
Plans:
**Wave 1**

- [x] 18-01-PLAN.md — Extract EndpointIndexer + unit parity tests (D-03)

**Wave 2** *(blocked on Wave 1)*

- [x] 18-02-PLAN.md — TryMatch DTOs + match-only TryMatchService (TRY-01/02/03/05)

**Wave 3** *(blocked on Wave 2)*

- [x] 18-03-PLAN.md — TryMatchController + RestClient IT (parity, no log write)

**Wave 4** *(blocked on Wave 3)*

- [x] 18-04-PLAN.md — tryMatch.ts + TryMatchPanel paste/run/result (TRY-01..03)

**Wave 5** *(blocked on Wave 4)*

- [x] 18-05-PLAN.md — Log seed + EndpointDrawer props + STUDIO regress (TRY-04)

**UI hint**: yes

### Phase 19: OR assert groups

**Goal**: Users can configure OR across JSON_ASSERT groups (AND within); engine, admin API, Body UI, call-log attribution, and IMEX stay consistent and fail-loud
**Depends on**: Phase 18
**Requirements**: OR-01, OR-02, OR-03, OR-04, OR-05
**Success Criteria** (what must be TRUE):

  1. Engine evaluates `JSON_ASSERT` as OR across assert groups and AND within each group; flat `asserts[]` remains a single AND group
  2. Admin create/update accepts assert groups, validates each group’s asserts, and returns ProblemDetail pointers into the failing group/index
  3. User can add/remove assert groups and rows in Body MatchingRuleFields with Chinese summaries and help copy that states 组内且、组间或
  4. Call-log attribution summarizes OR groups without implying Query/Header lists became OR
  5. IMEX round-trips assert groups on schemaVersion 1; documentation states older/unknown shapes must fail loud; automated round-trip coverage exists

**Plans**: 5/5 plans complete
Plans:
**Wave 1**

- [x] 19-01-PLAN.md — BodyRule assertGroups + BodyMatcher OR-of-AND (OR-01 / D-01/D-02/D-06)

**Wave 2** *(blocked on Wave 1)*

- [x] 19-02-PLAN.md — BranchConfigValidator group caps + ProblemDetail pointers (OR-02 / D-04/D-05)

**Wave 3** *(blocked on Wave 2 for UI; 03 parallel with 04 after Wave 1)*

- [x] 19-03-PLAN.md — AttributionBuilder OR group summaries (OR-04 / D-08/D-09)
- [x] 19-04-PLAN.md — MatchingRuleFields assert groups UI + help/summaries (OR-03 / D-03/D-10/D-11)

**Wave 4** *(blocked on Wave 2)*

- [x] 19-05-PLAN.md — IMEX assertGroups round-trip + fail-loud docs (OR-05 / D-13)

## Progress

| Phase | Milestone | Plans | Status | Completed |
|-------|-----------|-------|--------|-----------|
| 1–7 | v1.0 | 39/39 | Complete | 2026-07-01 |
| 8. PostgreSQL | v2.0 | 3/3 | Complete | 2026-07-02 |
| 9. GraalJS | v2.0 | 7/7 | Complete | 2026-07-08 |
| 10. Extended faults | v2.0 | 6/6 | Complete | 2026-07-21 |
| 11. Import/Export | v2.0 | 9/9 | Complete | 2026-07-24 |
| 12. OpenAPI import | v2.0 | 8/8 | Complete | 2026-07-24 |
| 12.1 WR polish | v2.0 | 3/3 | Complete | 2026-07-28 |
| 12.2 Audit hygiene | v2.0 | 3/3 | Complete | 2026-07-28 |
| 13. JSON_ASSERT Engine + Admin API | v2.1 | 4/4 | Complete | 2026-07-29 |
| 14. Body Assert UI + In-Editor Help | v2.1 | 4/4 | Complete | 2026-07-30 |
| 15. Query/Header MatchingRuleFields Polish | v2.1 | 4/4 | Complete | 2026-07-30 |
| 16. Compatibility + Verification Closeout | v2.1 | 4/4 | Complete | 2026-07-30 |
| 17. Matching Studio Drawer IA | v2.2 | 4/4 | Complete    | 2026-07-31 |
| 18. Try-match / dry-run | v2.2 | 5/5 | Complete    | 2026-08-03 |
| 19. OR assert groups | v2.2 | 5/5 | Complete   | 2026-08-03 |

## Coverage

| Requirement | Phase |
|-------------|-------|
| STUDIO-01 | 17 |
| STUDIO-02 | 17 |
| STUDIO-03 | 17 |
| TRY-01 | 18 |
| TRY-02 | 18 |
| TRY-03 | 18 |
| TRY-04 | 18 |
| TRY-05 | 18 |
| OR-01 | 19 |
| OR-02 | 19 |
| OR-03 | 19 |
| OR-04 | 19 |
| OR-05 | 19 |

**Mapped:** 13/13 ✓ — Phase 20 closeout not needed (coverage complete in 17–19)

---
*Last updated: 2026-08-03 — Phase 19 planned (5 plans, waves 1–4)*
