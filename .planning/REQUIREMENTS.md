# Requirements: mock-board v2.1 Matching UX + JSON Body Asserts

**Defined:** 2026-07-29  
**Core Value:** 打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。  
**Design source:** `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md`

## v2.1 Requirements

Requirements for this milestone. Each maps to roadmap phases (starting at Phase 13).

### Engine & API (ASSERT)

- [x] **ASSERT-01**: Engine evaluates `JSON_ASSERT` body rules as AND across assert rows with ops EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX (REGEX = find/partial; EQ compares JSON-parsed expected vs path result)
- [x] **ASSERT-02**: Admin create/update accepts `JSON_ASSERT`, validates path non-blank + op enum + value when required, and returns RFC 7807 ProblemDetail with pointer/index to `asserts[i]` on failure
- [x] **ASSERT-03**: At runtime, non-JSON body or bad JSONPath yields soft no-match (branch miss) without 500
- [x] **ASSERT-04**: Legacy `JSON_PATH` keeps existing non-empty semantics and continues to dispatch without mandatory DB migration

### Body UI (BODY)

- [x] **BODY-01**: User can choose Whole body vs Path asserts and edit assert rows (path, op, value field shown only when op needs it)
- [x] **BODY-02**: User sees a stable Chinese human-readable summary per assert row
- [x] **BODY-03**: User can optionally convert a loaded legacy `JSON_PATH` rule into `JSON_ASSERT` with a single `NOT_EMPTY` row

### Query / Header UX (QH)

- [x] **QH-01**: User edits Query/Header rules in compact name | type | value rows, with value hidden for PRESENT/ABSENT
- [x] **QH-02**: User can quick-add exact / present / regex shortcuts for Query/Header rows
- [x] **QH-03**: User sees a stable Chinese per-row summary (e.g. `query.id 精确 = "42"`)

### In-editor help (HELP)

- [x] **HELP-01**: User can expand/collapse「匹配规则说明」on Query / Header / Body tabs (collapsed by default)
- [x] **HELP-02**: User sees per-operator (and Query/Header type) tooltips with definition + one positive and one negative example; help copy stays aligned with the `BodyMatcherTest` op matrix

### Compatibility & verification (COMPAT)

- [x] **COMPAT-01**: IMEX remains additive on config `schemaVersion` 1; `JSON_ASSERT` is round-tripped; documentation states older runtimes that do not understand `JSON_ASSERT` must fail import clearly (not silently strip)
- [x] **COMPAT-02**: Automated coverage includes unit op matrix (null/missing/`[]`/`{}`/`""`/scalars), ≥2 dispatch ITs (e.g. EXISTS+EQ, EMPTY), and Vitest for mode switch / value visibility / summaries / help / legacy load+convert

## Future Requirements

Deferred beyond v2.1 — tracked but not in this roadmap.

### Matching / editor

- **MATCH-F01**: Request try-match / dry-run panel against live or sample request
- **MATCH-F02**: Full EndpointDrawer information-architecture redesign
- **MATCH-F03**: OR across assert groups / richer boolean trees
- **MATCH-F04**: Multipart / non-JSON body matching expansion beyond current behavior
- **MATCH-F05**: OpenAPI import emits `JSON_ASSERT` drafts from schema

### Carried tech debt (not this milestone)

- **OPS-F01**: Podman local image build (compose stub + missing gzip) — deferred from v2.0
- **IMEX-F01**: Multi-sibling MERGE UX — deferred from v2.0

## Out of Scope

| Feature | Reason |
|---------|--------|
| Try-match / dry-run panel | Explicit v2.1 non-goal; experience polish first |
| Full EndpointDrawer IA redesign | Scope limited to MatchingRuleFields |
| Forced Flyway rewrite of historical `JSON_PATH` | Keep execute + optional UI convert |
| AUTH / PROXY / STATE / NOTIF | Separate product tracks |
| Podman local image build | Deferred ops debt |
| IMEX multi-sibling MERGE UX | Deferred product debt |
| Embedding WireMock/MockServer | Engine ownership constraint unchanged |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| ASSERT-01 | Phase 13 | Complete |
| ASSERT-02 | Phase 13 | Complete |
| ASSERT-03 | Phase 13 | Complete |
| ASSERT-04 | Phase 13 | Complete |
| BODY-01 | Phase 14 | Complete |
| BODY-02 | Phase 14 | Complete |
| BODY-03 | Phase 14 | Complete |
| QH-01 | Phase 15 | Complete |
| QH-02 | Phase 15 | Complete |
| QH-03 | Phase 15 | Complete |
| HELP-01 | Phase 14 | Complete |
| HELP-02 | Phase 14 | Complete |
| COMPAT-01 | Phase 16 | Complete |
| COMPAT-02 | Phase 16 | Complete |

**Coverage:**

- v2.1 requirements: 14 total
- Mapped to phases: 14
- Unmapped: 0

---
*Requirements defined: 2026-07-29*  
*Last updated: 2026-07-30 — Phase 16-04 closeout: cmds A–E green; COMPAT-01/02 Complete*
