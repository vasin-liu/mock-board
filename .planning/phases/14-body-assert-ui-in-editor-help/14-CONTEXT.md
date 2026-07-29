# Phase 14: Body Assert UI + In-Editor Help - Context

**Gathered:** 2026-07-29
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from design + Phase 13 locked engine matrix)

<domain>
## Phase Boundary

Deliver **MatchingRuleFields Body authoring + in-editor help** so users can choose Whole body vs Path asserts, edit `path`/`op`/`value` assert rows with Chinese summaries, optionally convert legacy `JSON_PATH` → `JSON_ASSERT`+`NOT_EMPTY`, and expand「匹配规则说明」/op tooltips aligned to the frozen `BodyMatcherTest` matrix.

**In scope:** BODY-01, BODY-02, BODY-03, HELP-01, HELP-02 — UI types/mappers (`endpoints.ts`, `buildBodyRule`/`bodyRuleToForm`), assert Form.List, summaries module, `matchingHelp.ts`, Collapse help on Query/Header/Body tabs, Vitest coverage, EndpointDrawer wire-up for load/save of `asserts[]`.

**Out of scope (later phases):** Query/Header compact rows + quick-add shortcuts (QH-01…QH-03 → Phase 15); IMEX `schemaVersion` docs + full suite closeout (COMPAT → Phase 16); engine/op-matrix changes (Phase 13 locked — do not reopen).

</domain>

<decisions>
## Implementation Decisions

### Body mode switch (Whole body vs Path asserts)
- **D-01:** Body tab uses a **two-tier control**, not a flat list that merely adds `JSON_ASSERT` beside whole-body types. Top control is Segmented/Radio: **「整段 Body」** | **「路径断言」**. 「整段 Body」keeps today’s type Select (`JSON_EQUAL` / `JSON_SUBSET` / `CONTAINS` / `REGEX` / `EMPTY_BODY` + legacy `JSON_PATH` when present). 「路径断言」maps to wire type `JSON_ASSERT` and shows the assert Form.List.
- **D-02:** Clearing the top control (or leaving Body unconfigured) still means “no body filter” — same empty semantics as today. Switching from Path asserts → Whole body clears `asserts` in form state (and vice versa clears whole-body `bodyValue` when entering Path asserts), so save never sends mixed shapes.

### Assert row editor & value visibility
- **D-03:** Each assert row fields: **path** (Input, JSONPath placeholder `$.user.id`) | **op** (Select, all 7 `JsonAssertOp`) | **value** (Input) | delete. Rows AND together; empty-state copy:「未添加路径断言 — 点击添加」; add button「添加断言」. Default new row: `path=""`, `op=EXISTS`, no value.
- **D-04:** Value field **shown only** when op is `EQ` | `CONTAINS` | `REGEX`. For `EXISTS` | `NOT_EXISTS` | `EMPTY` | `NOT_EMPTY`, hide the value input and **clear** stored value on op change (mirror Query/Header `needsValueField` pattern). Client-side required rule when value is visible.
- **D-05:** `EQ` value UX: plain Input (not Monaco); placeholder/helper states it is a **JSON text fragment** (e.g. `"u1"`, `42`, `true`, `{"a":1}`). `CONTAINS`/`REGEX` placeholders stay plain-string oriented. Do not invent a visual JSON type picker in this phase.

### Chinese per-assert summaries (BODY-02)
- **D-06:** Stable summary line under/beside each assert row, format **`{path} {中文动词}[ {value预览}]`** with these locked verbs:
  - `EXISTS` → `存在`
  - `NOT_EXISTS` → `不存在`
  - `EMPTY` → `为空`
  - `NOT_EMPTY` → `非空`
  - `EQ` → `等于` + quoted/truncated value preview
  - `CONTAINS` → `包含` + quoted/truncated value preview
  - `REGEX` → `正则` + pattern preview
  - Examples: `$.items 为空`, `$.user.id 等于 "u1"`, `$.name 正则 ^A`
- **D-07:** Summaries live in `mock-board-ui/src/matching/matchSummaries.ts` (pure functions, Vitest-covered). Incomplete rows (blank path) still render a muted placeholder summary rather than crashing.

### Legacy JSON_PATH convert (BODY-03)
- **D-08:** When loaded (or currently selected) body type is `JSON_PATH`, show an Ant Design **Alert** (info/warning) with human summary **「(旧) 路径非空」** plus the expression, and a primary-ish button **「转换为路径断言」**. Do **not** auto-convert on load.
- **D-09:** Convert action: switch top mode to「路径断言」, set one assert `{ path: <previous JSONPath>, op: NOT_EMPTY }`, clear legacy `bodyValue` from the whole-body field. Closest semantic to legacy non-empty path check; help must state EXISTS ≠ NOT_EMPTY ≠ legacy JSON_PATH. User discards via drawer Cancel if unwanted. Keep `JSON_PATH` in Whole-body options labeled **「(旧) JSONPath 路径非空」** so power users can still author/edit without convert.

### In-editor help panel (HELP-01)
- **D-10:** Each of Query / Header / Body tabs includes a collapsible **「匹配规则说明」** using Ant Design `Collapse` (same ghost/small pattern as `ScriptApiCheatSheet`), **collapsed by default**. No first-visit auto-expand in v1. Body help covers Whole vs Path, AND semantics, multipart caveat, legacy convert note; Query/Header help restates AND + type meanings (even though compact-row polish is Phase 15).

### Tooltip copy ownership (HELP-02)
- **D-11:** All help/tooltip copy lives in **`mock-board-ui/src/matching/matchingHelp.ts`** (single module). Each `JsonAssertOp` and each Query/Header match type gets: short definition + **one positive** + **one negative** example. Op Select options (and QH type options) surface this via Ant Design `Tooltip` / option `title` / label suffix — planner picks the concrete Ant Design API, but copy source must be this module.
- **D-12:** **Source of truth for behavior = `BodyMatcherTest` op matrix** (Phase 13). Help text must not invent semantics. Planning/tests should include a checklist or Vitest that every `JsonAssertOp` key has a help entry (enum/name sync). Critical callouts required in copy: REGEX uses **find** (partial), not full `matches()`; EMPTY only `[]`/`{}`/`""`; EXISTS true for empty collections; legacy JSON_PATH ≠ EXISTS.

### Form ↔ API mapping
- **D-13:** Extend TS `BodyMatchType` with `JSON_ASSERT`; add `JsonAssertOp`, `BodyAssert`, and `asserts?: BodyAssert[]` on `BodyRule`. Extend `buildBodyRule` / `bodyRuleToForm` (and EndpointDrawer load/save) so `JSON_ASSERT` round-trips `asserts[]` and ignores unused `value`/`semanticMode` (align Phase 13 D-01/D-02). Field-level admin `ASSERT_VALIDATION` `errors[]` pointers may surface later; Phase 14 minimum is correct payload shape + client required-field UX.

### Claude's Discretion
- Exact Segmented vs Radio Ant Design component for D-01 top switch.
- Whether assert summary sits under the row or as Typography beside the path.
- Exact Alert `type` (`info` vs `warning`) for legacy convert.
- Whether EQ helper text is Form.Item `extra` or a Paragraph above the list.
- Mapping of server ProblemDetail assert pointers into Form field errors — nice-to-have if EndpointDrawer already has a generic path→field mapper; not a blocker if only toast/message for now.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / design (UI waves + help)
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — Whole vs Path UI, operators, legacy convert→NOT_EMPTY, Collapse「匹配规则说明」, matchingHelp ownership, Vitest expectations
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — Tasks 5–6 map to Phase 14 (types/mappers + Body assert UI + help); Task 7 is Phase 15 — do not pull QH compact/quick-add into this phase

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — BODY-01, BODY-02, BODY-03, HELP-01, HELP-02
- `.planning/ROADMAP.md` — Phase 14 goal + success criteria
- `.planning/PROJECT.md` — v2.1 milestone framing

### Prior phase (engine locked — honor, do not reopen)
- `.planning/phases/13-json-assert-engine-admin-api/13-CONTEXT.md` — D-01…D-14 wire shape, 7 ops, EQ JSON text, soft miss, ASSERT_VALIDATION pointers, attribution
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — **authoritative op matrix** for HELP-02 copy

### Existing UI integration points
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — BodyRuleFields, mappers, Tabs
- `mock-board-ui/src/components/EndpointDrawer.tsx` — load/save `bodyRuleToForm` / `buildBodyRule`
- `mock-board-ui/src/api/endpoints.ts` — TS `BodyRule` / `BodyMatchType` to extend
- `mock-board-ui/src/components/ScriptApiCheatSheet.tsx` — Collapse ghost/small pattern to mirror for「匹配规则说明」

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `MatchingRuleFields.tsx` — `BodyRuleFields`, `needsValueField`, `buildBodyRule`/`bodyRuleToForm`, Query/Header Form.List row pattern (path for asserts should mirror)
- `ScriptApiCheatSheet.tsx` — proven Collapse help chrome
- `EndpointDrawer.tsx` — already maps body mode/value per branch; extend for `asserts`
- Plan-named modules (create): `matching/matchingHelp.ts`, `matching/matchSummaries.ts`

### Established Patterns
- Ant Design Form.List + Flex rows + type-driven conditional value field
- Chinese labels on match-type Selects (`精确值` / `正则` / …)
- Vitest + RTL for MatchingRuleFields / EndpointDrawer interactive behavior (mode switch, visibility, convert, help collapse)
- Default branch: disabled MatchingRuleFields with static copy — unchanged; restate in help only

### Integration Points
- Save path: drawer → `buildBodyRule(...)` → admin API `bodyRule.asserts`
- Load path: API → `bodyRuleToForm` → form `bodyMode` / `bodyValue` / `bodyAsserts` (exact form field names = planner discretion; must round-trip)
- Phase 15 will reuse summary + help patterns for Query/Header polish — keep modules tab-agnostic where practical

</code_context>

<specifics>
## Specific Ideas

- Design/plan examples to match in Vitest: select「路径断言」, add row, see Chinese summary; Collapse「匹配规则说明」togglable; convert legacy JSON_PATH → single `NOT_EMPTY` assert.
- EQ wire encoding reminder from Phase 13: `"value": "\"u1\""` (JSON string containing a quoted JSON string fragment) — UI helper must not teach bare `u1` as EQ for string equality.
- Op Chinese verbs locked in D-06 above — do not freestyle synonyms across rows.

</specifics>

<deferred>
## Deferred Ideas

- Query/Header compact name|type|value rows + quick-add exact/present/regex → Phase 15 (QH-*)
- IMEX schemaVersion docs / older-runtime fail-clearly + full automated suite green → Phase 16 (COMPAT-*)
- Try-match / dry-run panel → explicit non-goal
- OR across assert groups / boolean trees → future MATCH-F03
- Forced Flyway rewrite of JSON_PATH → rejected (Phase 13 D-14)
- Monaco editor for EQ JSON fragments → out of scope this phase (D-05)

</deferred>

---

*Phase: 14-Body Assert UI + In-Editor Help*
*Context gathered: 2026-07-29*
*Auto-mode: all gray areas resolved with recommended defaults*
