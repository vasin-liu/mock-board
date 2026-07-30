# Roadmap: mock-board

## Milestones

- ✅ **v1.0 MVP** — Phases 1–7 ([shipped 2026-07-01](milestones/v1.0-ROADMAP.md))
- ✅ **v2.0 Production Power & Extensibility** — Phases 8–12 + 12.1/12.2 ([shipped 2026-07-29](milestones/v2.0-ROADMAP.md))
- ✅ **v2.1 Matching UX + JSON Body Asserts** — Phases 13–16 (complete 2026-07-30)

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

### ✅ v2.1 Matching UX + JSON Body Asserts (Complete 2026-07-30)

**Milestone Goal:** Make branch matching conditions faster to edit and easier to understand—especially JSON body via path + operator asserts—with in-editor help aligned to engine semantics.

- [x] **Phase 13: JSON_ASSERT Engine + Admin API** - Domain, matcher AND fold, validation/ProblemDetail, legacy JSON_PATH keep (completed 2026-07-29)
- [x] **Phase 14: Body Assert UI + In-Editor Help** - Path-assert form, summaries, legacy convert, collapsible help + op tooltips (completed 2026-07-30)
- [x] **Phase 15: Query/Header MatchingRuleFields Polish** - Compact rows, quick-add shortcuts, Chinese per-row summaries (completed 2026-07-30)
- [x] **Phase 16: Compatibility + Verification Closeout** - IMEX round-trip + docs; unit/IT/Vitest suite green (completed 2026-07-30)

## Phase Details

### Phase 13: JSON_ASSERT Engine + Admin API

**Goal:** Admin can save and the mock plane can evaluate `JSON_ASSERT` body rules with correct op semantics, soft no-match on bad input, and unbroken legacy `JSON_PATH`.
**Depends on:** v2.0 complete (BodyMatcher, BranchConfigValidator, RoutingTable)
**Requirements:** ASSERT-01, ASSERT-02, ASSERT-03, ASSERT-04
**Success Criteria** (what must be TRUE):

  1. Engine evaluates multi-row `JSON_ASSERT` as AND across EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX (REGEX = find/partial; EQ uses JSON-parsed expected vs path result)
  2. Admin create/update accepts `JSON_ASSERT`, rejects blank path / invalid op / missing required value, and returns RFC 7807 ProblemDetail with pointer/index to `asserts[i]`
  3. At runtime, non-JSON body or bad JSONPath yields soft branch miss (no 500)
  4. Legacy `JSON_PATH` keeps existing non-empty semantics and continues to dispatch without mandatory DB migration

**Plans:** 4/4 plans complete

Plans:
**Wave 1**

- [x] 13-01-PLAN.md — Domain types + serde round-trip (ASSERT-04)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 13-02-PLAN.md — BodyMatcher op matrix + soft miss (ASSERT-01, ASSERT-03)
- [x] 13-03-PLAN.md — Admin validation + ASSERT_VALIDATION ProblemDetail (ASSERT-02)

**Wave 4** *(blocked on Wave 2 completion)*

- [x] 13-04-PLAN.md — Attribution summary + BranchDispatchIT (≥2)

### Phase 14: Body Assert UI + In-Editor Help

**Goal:** Users can author path+op body asserts in MatchingRuleFields with readable Chinese summaries, optional legacy convert, and help/tooltips that match engine semantics.
**Depends on:** Phase 13 (frozen op matrix = help source of truth)
**Requirements:** BODY-01, BODY-02, BODY-03, HELP-01, HELP-02
**Success Criteria** (what must be TRUE):

  1. User can choose Whole body vs Path asserts and edit assert rows (path, op, value shown only when op needs it)
  2. User sees a stable Chinese human-readable summary per assert row
  3. User can optionally convert a loaded legacy `JSON_PATH` rule into `JSON_ASSERT` with a single `NOT_EMPTY` row
  4. User can expand/collapse「匹配规则说明」on Query / Header / Body tabs (collapsed by default)
  5. User sees per-operator (and Query/Header type) tooltips with definition + one positive and one negative example; help copy stays aligned with the `BodyMatcherTest` op matrix

**Plans:** 4/4 plans complete
**UI hint**: yes

Plans:
**Wave 0**

- [x] 14-01-PLAN.md — Types + matchSummaries + matchingHelp foundations (BODY-02, HELP-02)

**Wave 1** *(blocked on Wave 0)*

- [x] 14-02-PLAN.md — Body tier + assert Form.List + legacy convert + mappers (BODY-01, BODY-02, BODY-03)

**Wave 2** *(blocked on Wave 1)*

- [x] 14-03-PLAN.md — Per-tab Collapse help + op/type tooltips (HELP-01, HELP-02)

**Wave 3** *(blocked on Wave 2)*

- [x] 14-04-PLAN.md — EndpointDrawer JSON_ASSERT load/save wiring (BODY-01, D-13)

### Phase 15: Query/Header MatchingRuleFields Polish

**Goal:** Query and Header matching rows are compact, quick to add, and self-explanatory in Chinese—without changing matcher semantics.
**Depends on:** Phase 14 (shared MatchingRuleFields / summary/help patterns)
**Requirements:** QH-01, QH-02, QH-03
**Success Criteria** (what must be TRUE):

  1. User edits Query/Header rules in compact name | type | value rows, with value hidden for PRESENT/ABSENT
  2. User can quick-add exact / present / regex shortcuts for Query/Header rows
  3. User sees a stable Chinese per-row summary (e.g. `query.id 精确 = "42"`)

**Plans:** 4/4 plans complete
**UI hint**: yes

Plans:
**Wave 1**

- [x] 15-01-PLAN.md — matchSummaries Query/Header helpers + Vitest (QH-03)

**Wave 2** *(blocked on Wave 1)*

- [x] 15-02-PLAN.md — RuleListFields compact + hide/clear + value required (QH-01)

**Wave 3** *(blocked on Waves 1–2)*

- [x] 15-03-PLAN.md — Quick-add presets + under-row Chinese summaries (QH-02, QH-03 UI)

**Wave 4** *(blocked on Wave 3)*

- [x] 15-04-PLAN.md — D-10 wire-smoke + MatchingRuleFields regression suite

### Phase 16: Compatibility + Verification Closeout

**Goal:** Team IMEX stays additive and safe across runtimes; automated coverage proves op matrix, live dispatch, and UI behaviors end-to-end green.
**Depends on:** Phases 13–15
**Requirements:** COMPAT-01, COMPAT-02
**Success Criteria** (what must be TRUE):

  1. IMEX remains additive on config `schemaVersion` 1; `JSON_ASSERT` round-trips without forced rewrite of historical `JSON_PATH`
  2. Documentation states older runtimes that do not understand `JSON_ASSERT` must fail import clearly (not silently strip)
  3. Automated coverage includes unit op matrix (null/missing/`[]`/`{}`/`""`/scalars), ≥2 dispatch ITs (e.g. EXISTS+EQ, EMPTY), and Vitest for mode switch / value visibility / summaries / help / legacy load+convert — suite green

**Plans:** 4/4 plans complete

Plans:
**Wave 1** (parallel)

- [x] 16-01-PLAN.md — IMEX JSON_ASSERT + JSON_PATH sibling round-trip + unknown-type fail-loud (COMPAT-01)
- [x] 16-02-PLAN.md — Fix EndpointDrawer UpdateEndpointResult mock TS2345 (COMPAT-02 / D-09)
- [x] 16-03-PLAN.md — docs/imex-compatibility.md + README link (COMPAT-01)

**Wave 2** *(blocked on Wave 1)*

- [x] 16-04-PLAN.md — Re-run verify cmds A–E; mark COMPAT-01/02 complete (COMPAT-01, COMPAT-02)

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
| 13. JSON_ASSERT Engine + Admin API | v2.1 | 4/4 | Complete    | 2026-07-29 |
| 14. Body Assert UI + In-Editor Help | v2.1 | 4/4 | Complete    | 2026-07-30 |
| 15. Query/Header MatchingRuleFields Polish | v2.1 | 4/4 | Complete    | 2026-07-30 |
| 16. Compatibility + Verification Closeout | v2.1 | 4/4 | Complete   | 2026-07-30 |

---
*Last updated: 2026-07-30 — Phase 16 complete (4/4 plans); v2.1 milestone done*
