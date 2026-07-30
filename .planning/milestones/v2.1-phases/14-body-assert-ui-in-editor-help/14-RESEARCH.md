# Phase 14: Body Assert UI + In-Editor Help - Research

**Researched:** 2026-07-29
**Domain:** React 19 + Ant Design 6 matching-rule editor (frontend-only); JSON_ASSERT form mapping + in-editor help
**Confidence:** HIGH (codebase-verified patterns; engine matrix frozen in Phase 13)

## Summary

Phase 14 is **frontend-only**: extend the existing `MatchingRuleFields` / `EndpointDrawer` pipeline so users can author `JSON_ASSERT` body rules (path + op [+ value]), see Chinese per-row summaries, optionally convert legacy `JSON_PATH`, and read collapsible help + op tooltips aligned to the **frozen** `BodyMatcherTest` op matrix from Phase 13. No engine, API, or Flyway changes.

Today, `mock-board-ui` has a working Query/Header Form.List pattern with type-driven value visibility (`needsValueField`), a flat Body tab with a single `bodyMode` Select, and mappers (`buildBodyRule` / `bodyRuleToForm`) that know nothing about `JSON_ASSERT` or `asserts[]`. Backend types and validation already exist (`BodyMatchType.JSON_ASSERT`, `JsonAssertOp` ×7, `BodyRule.asserts`, `BranchConfigValidator.validateJsonAssert` with max 32 asserts, REGEX 512 chars). The TS layer in `endpoints.ts` is **one phase behind** — `BodyMatchType` omits `JSON_ASSERT` and `BodyRule` has no `asserts`.

The implementation splits naturally into **four seams** the planner should task separately:

1. **Types + mappers** — `endpoints.ts`, extend `buildBodyRule` / `bodyRuleToForm`, wire `EndpointDrawer.branchToForm` / `buildBranchPayload`.
2. **Pure modules** — create `mock-board-ui/src/matching/matchSummaries.ts` and `matchingHelp.ts` (no React); Vitest-first.
3. **UI** — refactor `BodyRuleFields` to two-tier Whole vs Path asserts (D-01), assert Form.List (D-03), legacy Alert+convert (D-08), per-tab Collapse help (D-10), tooltips on op/type Selects (D-11).
4. **Tests** — new `MatchingRuleFields.test.tsx` (+ optional focused tests for summaries/help); extend `EndpointDrawer.test.tsx` for JSON_ASSERT round-trip save payload.

**Primary recommendation:** Follow the existing Query/Header `Form.List` + `shouldUpdate` value-gating pattern; add a **body tier** form field (`whole` | `path_assert`) separate from whole-body `bodyMode` so `JSON_ASSERT` never appears in the inner type Select; centralize all copy in `matchingHelp.ts` with a Vitest enum-coverage guard; derive help semantics exclusively from `BodyMatcherTest` + Phase 13 D-05/D-06/D-07.

---

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Body mode switch (Whole body vs Path asserts)
- **D-01:** Body tab uses a **two-tier control**, not a flat list that merely adds `JSON_ASSERT` beside whole-body types. Top control is Segmented/Radio: **「整段 Body」** | **「路径断言」**. 「整段 Body」keeps today's type Select (`JSON_EQUAL` / `JSON_SUBSET` / `CONTAINS` / `REGEX` / `EMPTY_BODY` + legacy `JSON_PATH` when present). 「路径断言」maps to wire type `JSON_ASSERT` and shows the assert Form.List.
- **D-02:** Clearing the top control (or leaving Body unconfigured) still means "no body filter" — same empty semantics as today. Switching from Path asserts → Whole body clears `asserts` in form state (and vice versa clears whole-body `bodyValue` when entering Path asserts), so save never sends mixed shapes.

#### Assert row editor & value visibility
- **D-03:** Each assert row fields: **path** (Input, JSONPath placeholder `$.user.id`) | **op** (Select, all 7 `JsonAssertOp`) | **value** (Input) | delete. Rows AND together; empty-state copy:「未添加路径断言 — 点击添加」; add button「添加断言」. Default new row: `path=""`, `op=EXISTS`, no value.
- **D-04:** Value field **shown only** when op is `EQ` | `CONTAINS` | `REGEX`. For `EXISTS` | `NOT_EXISTS` | `EMPTY` | `NOT_EMPTY`, hide the value input and **clear** stored value on op change (mirror Query/Header `needsValueField` pattern). Client-side required rule when value is visible.
- **D-05:** `EQ` value UX: plain Input (not Monaco); placeholder/helper states it is a **JSON text fragment** (e.g. `"u1"`, `42`, `true`, `{"a":1}`). `CONTAINS`/`REGEX` placeholders stay plain-string oriented. Do not invent a visual JSON type picker in this phase.

#### Chinese per-assert summaries (BODY-02)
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

#### Legacy JSON_PATH convert (BODY-03)
- **D-08:** When loaded (or currently selected) body type is `JSON_PATH`, show an Ant Design **Alert** (info/warning) with human summary **「(旧) 路径非空」** plus the expression, and a primary-ish button **「转换为路径断言」**. Do **not** auto-convert on load.
- **D-09:** Convert action: switch top mode to「路径断言」, set one assert `{ path: <previous JSONPath>, op: NOT_EMPTY }`, clear legacy `bodyValue` from the whole-body field. Closest semantic to legacy non-empty path check; help must state EXISTS ≠ NOT_EMPTY ≠ legacy JSON_PATH. User discards via drawer Cancel if unwanted. Keep `JSON_PATH` in Whole-body options labeled **「(旧) JSONPath 路径非空」** so power users can still author/edit without convert.

#### In-editor help panel (HELP-01)
- **D-10:** Each of Query / Header / Body tabs includes a collapsible **「匹配规则说明」** using Ant Design `Collapse` (same ghost/small pattern as `ScriptApiCheatSheet`), **collapsed by default**. No first-visit auto-expand in v1. Body help covers Whole vs Path, AND semantics, multipart caveat, legacy convert note; Query/Header help restates AND + type meanings (even though compact-row polish is Phase 15).

#### Tooltip copy ownership (HELP-02)
- **D-11:** All help/tooltip copy lives in **`mock-board-ui/src/matching/matchingHelp.ts`** (single module). Each `JsonAssertOp` and each Query/Header match type gets: short definition + **one positive** + **one negative** example. Op Select options (and QH type options) surface this via Ant Design `Tooltip` / option `title` / label suffix — planner picks the concrete Ant Design API, but copy source must be this module.
- **D-12:** **Source of truth for behavior = `BodyMatcherTest` op matrix** (Phase 13). Help text must not invent semantics. Planning/tests should include a checklist or Vitest that every `JsonAssertOp` key has a help entry (enum/name sync). Critical callouts required in copy: REGEX uses **find** (partial), not full `matches()`; EMPTY only `[]`/`{}`/`""`; EXISTS true for empty collections; legacy JSON_PATH ≠ EXISTS.

#### Form ↔ API mapping
- **D-13:** Extend TS `BodyMatchType` with `JSON_ASSERT`; add `JsonAssertOp`, `BodyAssert`, and `asserts?: BodyAssert[]` on `BodyRule`. Extend `buildBodyRule` / `bodyRuleToForm` (and EndpointDrawer load/save) so `JSON_ASSERT` round-trips `asserts[]` and ignores unused `value`/`semanticMode` (align Phase 13 D-01/D-02). Field-level admin `ASSERT_VALIDATION` `errors[]` pointers may surface later; Phase 14 minimum is correct payload shape + client required-field UX.

### Claude's Discretion
- Exact Segmented vs Radio Ant Design component for D-01 top switch.
- Whether assert summary sits under the row or as Typography beside the path.
- Exact Alert `type` (`info` vs `warning`) for legacy convert.
- Whether EQ helper text is Form.Item `extra` or a Paragraph above the list.
- Mapping of server ProblemDetail assert pointers into Form field errors — nice-to-have if EndpointDrawer already has a generic path→field mapper; not a blocker if only toast/message for now.

### Deferred Ideas (OUT OF SCOPE)
- Query/Header compact name|type|value rows + quick-add exact/present/regex → Phase 15 (QH-*)
- IMEX schemaVersion docs / older-runtime fail-clearly + full automated suite green → Phase 16 (COMPAT-*)
- Try-match / dry-run panel → explicit non-goal
- OR across assert groups / boolean trees → future MATCH-F03
- Forced Flyway rewrite of JSON_PATH → rejected (Phase 13 D-14)
- Monaco editor for EQ JSON fragments → out of scope this phase (D-05)
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| BODY-01 | User can choose Whole body vs Path asserts and edit assert rows (path, op, value field shown only when op needs it) | Two-tier `BodyRuleFields` refactor; `needsAssertValueField(op)` mirroring `needsValueField`; Form.List assert rows; form tier switch clears opposing fields (D-02) |
| BODY-02 | User sees a stable Chinese human-readable summary per assert row | `matchSummaries.ts` with locked verb map (D-06); render under each row; Vitest for examples from CONTEXT |
| BODY-03 | User can optionally convert legacy `JSON_PATH` into `JSON_ASSERT` with single `NOT_EMPTY` row | Alert + button in whole-body tier when `bodyMode === 'JSON_PATH'`; convert handler; relabel option (D-08/D-09) |
| HELP-01 | User can expand/collapse「匹配规则说明」on Query / Header / Body tabs (collapsed by default) | Reuse `ScriptApiCheatSheet` Collapse pattern; per-tab help content from `matchingHelp.ts` |
| HELP-02 | Per-operator and Query/Header type tooltips with definition + pos/neg examples aligned to `BodyMatcherTest` | `matchingHelp.ts` entries; Tooltip on Select options; Vitest enum key sync test |
</phase_requirements>

---

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| JSON_ASSERT wire shape / validation | API / Backend (done Phase 13) | — | Engine + admin validator frozen; Phase 14 consumes only |
| Body assert form authoring | Browser / Client | — | All BODY-* UI lives in `mock-board-ui` |
| Chinese summaries | Browser / Client (pure fn module) | — | Display-only; no server round-trip |
| Help/tooltip copy | Browser / Client (static module) | — | Static strings; behavior SoT remains Java tests |
| Form ↔ API mapping | Browser / Client | API (read/write existing endpoints) | `buildBodyRule` / `bodyRuleToForm` + drawer save |
| Op semantics truth | API / Backend tests (`BodyMatcherTest`) | UI help module (must mirror) | HELP-02 forbids inventing semantics in UI |

---

## Project Constraints (from .cursor/rules/)

From `.cursor/rules/automated-testing.mdc`:

- All new **features** and **UI behavior** must include automated tests in the same change.
- **Frontend:** Vitest + RTL for components; Playwright for user journeys (Phase 14 core behaviors → Vitest; E2E optional/deferred to Phase 16 COMPAT-02).
- **Not required:** pure visual style/layout verification.
- **Still required:** interactive behavior (mode switch, value visibility, convert, help collapse, summaries).
- Do not mark work complete without passing tests.

---

## Standard Stack

### Core (existing — no new installs)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| React | ^19.2.6 [VERIFIED: package.json] | UI | Project baseline |
| Ant Design | ^6.4.5 [VERIFIED: package.json] | Form, Tabs, Collapse, Segmented, Alert, Tooltip, Select | Already used in `MatchingRuleFields`, `EndpointDrawer`, cheat sheets |
| Vitest | ^4.1.9 [VERIFIED: package.json] | Unit/component tests | Project frontend test runner |
| @testing-library/react | ^16.3.2 [VERIFIED: package.json] | RTL interactions | Established in `EndpointDrawer.test.tsx` |
| TypeScript | ~6.0.2 [VERIFIED: package.json] | Types for wire shape | Shared with API types in `endpoints.ts` |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| @testing-library/user-event | ^14.6.1 | Realistic Select/Collapse clicks | Ant Design dropdown tests (see `selectFaultOption` pattern) |
| jsdom | ^29.1.1 | Vitest environment | Already in `vitest.config.ts` |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Ant Design Segmented (D-01 discretion) | Radio.Group | Both exist in codebase; Segmented matches `EndpointDrawer` response-body mode control |
| Inline help strings | `matchingHelp.ts` module | Locked D-11 — scattered strings forbidden |
| Monaco for EQ JSON | plain Input | Locked D-05 — out of scope |

**Installation:** None required for Phase 14.

**Version verification:** All versions read from `mock-board-ui/package.json` on 2026-07-29.

---

## Package Legitimacy Audit

> Phase 14 installs **no new external packages**.

| Package | Verdict | Disposition |
|---------|---------|-------------|
| (none) | — | N/A |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

---

## Architecture Patterns

### System Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────┐
│ EndpointDrawer                                                          │
│  branchToForm(bodyRule) ──► form: bodyTier, bodyMode, bodyValue,        │
│                              bodyAsserts[]                              │
│  buildBranchPayload() ──► buildBodyRule(...) ──► API BodyRule JSON      │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │
                                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ MatchingRuleFields (Tabs: Query | Header | Body)                        │
│  Each tab: Collapse「匹配规则说明」◄── matchingHelp.ts (static copy)     │
│  Body tab:                                                              │
│    [整段 Body | 路径断言] ──tier switch──► clear opposing fields (D-02)   │
│    whole ► Select(bodyMode) + conditional bodyValue fields              │
│    path_assert ► Form.List(bodyAsserts) path|op|value*                  │
│                  ► summarizeBodyAssert() ◄── matchSummaries.ts            │
│    legacy JSON_PATH ► Alert + convert ──► tier=path_assert, NOT_EMPTY     │
│  Query/Header: existing RuleList + tooltips from matchingHelp.ts        │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ save payload
                                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ Admin API (Phase 13 — unchanged)                                        │
│  BranchConfigValidator.validateJsonAssert (≥1 assert, value rules,      │
│  max 32 asserts, REGEX ≤512)                                            │
└───────────────────────────────┬─────────────────────────────────────────┘
                                │ runtime
                                ▼
┌─────────────────────────────────────────────────────────────────────────┐
│ BodyMatcher.jsonAssert (BodyMatcherTest = help SoT)                     │
└─────────────────────────────────────────────────────────────────────────┘
```

### Recommended Project Structure

```
mock-board-ui/src/
├── api/
│   └── endpoints.ts              # ADD JsonAssertOp, BodyAssert, JSON_ASSERT, asserts[]
├── matching/                     # CREATE directory
│   ├── matchingHelp.ts           # All help + tooltip copy (D-11)
│   ├── matchingHelp.test.ts      # Enum coverage vs JsonAssertOp + QH types
│   ├── matchSummaries.ts         # summarizeBodyAssert, truncate preview (D-06/7)
│   └── matchSummaries.test.ts    # Locked verb examples
├── components/
│   ├── MatchingRuleFields.tsx    # MAJOR: Body tier, assert list, help, tooltips
│   ├── MatchingRuleFields.test.tsx  # CREATE: primary Vitest suite
│   ├── MatchingRulesHelp.tsx     # OPTIONAL extract: Collapse panel (or inline)
│   ├── EndpointDrawer.tsx        # EXTEND: bodyAsserts in BranchFormValues, mappers
│   └── EndpointDrawer.test.tsx   # EXTEND: JSON_ASSERT payload round-trip
```

### Pattern 1: Type-driven value visibility (existing — extend for asserts)

**What:** Hide and clear value fields when op/type does not need them.  
**When:** Assert row op changes; same as Query/Header `needsValueField`.  
**Where today:** `MatchingRuleFields.tsx` lines 31–33, 78–111.

```typescript
// [VERIFIED: codebase] MatchingRuleFields.tsx
export function needsValueField(type?: QueryMatchType | HeaderMatchType) {
  return type !== 'PRESENT' && type !== 'ABSENT'
}

// Phase 14 addition (recommended):
export function needsAssertValueField(op?: JsonAssertOp) {
  return op === 'EQ' || op === 'CONTAINS' || op === 'REGEX'
}
```

Use `Form.Item` + `shouldUpdate` or `dependencies` to re-render value field; on op change call `form.setFieldValue(..., undefined)` for value when hiding (D-04).

### Pattern 2: Collapse help chrome (existing — mirror)

**What:** Ghost small Collapse, collapsed by default, `data-testid` for tests.  
**Where:** `ScriptApiCheatSheet.tsx`, `TemplateHelperCheatSheet.tsx`.

```tsx
// [VERIFIED: codebase] ScriptApiCheatSheet.tsx
<Collapse ghost size="small" items={[{ key: '...', label: '...', children: ... }]} />
```

Phase 14: label **「匹配规则说明」** on each tab; Body children include Whole vs Path, AND, multipart caveat, legacy JSON_PATH note (design spec).

### Pattern 3: Two-tier body form state (new)

**What:** Separate **tier** from **whole-body type** so `JSON_ASSERT` never appears in the inner Select (D-01).

**Recommended form fields** (planner may rename; must round-trip):

| Field | Type | Purpose |
|-------|------|---------|
| `bodyTier` | `'' \| 'whole' \| 'path_assert'` | Top Segmented/Radio; `''` = no body filter |
| `bodyMode` | `BodyWholeMode \| ''` | Whole-body type only (no `JSON_ASSERT`) |
| `bodyValue` | `string?` | Whole-body value / JSONPath / regex / JSON text |
| `bodyAsserts` | `Array<{ path?, op?, value? }>` | Path assert rows |

**Save mapping (`buildBodyRule`):**

| bodyTier | Output |
|----------|--------|
| `''` / undefined | `undefined` (no bodyRule) |
| `whole` + `EMPTY_BODY` | `{ type: JSON_EQUAL, value: null, semanticMode: null }` (existing) |
| `whole` + other | existing logic |
| `path_assert` | `{ type: JSON_ASSERT, asserts: [...], value: undefined, semanticMode: undefined }` — filter blank paths client-side or rely on server validation |

**Load mapping (`bodyRuleToForm`):**

| API `bodyRule.type` | Form |
|---------------------|------|
| `JSON_ASSERT` | `bodyTier='path_assert'`, `bodyAsserts=asserts`, clear whole fields |
| `JSON_PATH` etc. | `bodyTier='whole'`, existing mapping |
| absent | all empty |

**Tier switch handlers (D-02):** On `whole` → `path_assert`: clear `bodyMode`, `bodyValue`; init `bodyAsserts` to `[]` or one `{ op: EXISTS }` row only after user clicks add. On reverse: clear `bodyAsserts`.

### Pattern 4: Tooltip on Select options (HELP-02)

**What:** Surface `matchingHelp.ts` on op/type Selects.  
**Approach:** Ant Design 6 `Select` `options` with `label` as ReactNode wrapped in `Tooltip`, or `optionRender`. Keep option **value** as enum string.

```tsx
// [ASSUMED: Ant Design 6 Select API — verify during implementation]
import { Tooltip } from 'antd'
import { getAssertOpHelp } from '../matching/matchingHelp'

const ASSERT_OP_OPTIONS = (['EXISTS', 'NOT_EXISTS', ...] as JsonAssertOp[]).map((op) => {
  const h = getAssertOpHelp(op)
  return {
    value: op,
    label: (
      <Tooltip title={`${h.definition}\n✓ ${h.positive}\n✗ ${h.negative}`}>
        <span>{h.shortLabel ?? op}</span>
      </Tooltip>
    ),
  }
})
```

Use Chinese short labels for ops in Select (planner discretion); help module holds full definitions.

### Pattern 5: Vitest wrapper for form components

**What:** Test `MatchingRuleFields` in isolation inside `Form` + `ConfigProvider` + `AntApp`, matching `EndpointDrawer.test.tsx`.

```tsx
// [VERIFIED: codebase pattern] EndpointDrawer.test.tsx
<ConfigProvider theme={{ token: { motion: false } }}>
  <AntApp>
    <Form initialValues={{ responses: [{ bodyTier: 'path_assert', bodyAsserts: [] }] }}>
      <MatchingRuleFields prefix={['responses', 0]} />
    </Form>
  </AntApp>
</ConfigProvider>
```

Use `userEvent` + `waitFor` for Ant Select dropdown (see `selectFaultOption` in `EndpointDrawer.test.tsx` ~640–649).

### Anti-Patterns to Avoid

- **Flat `bodyMode` Select including `JSON_ASSERT`:** Violates D-01; confuses whole-body vs path asserts.
- **Auto-convert JSON_PATH on load:** Violates D-08; silent data shape change.
- **Help copy inline in JSX:** Violates D-11; will drift from engine.
- **Inventing EXISTS = legacy JSON_PATH:** Engine explicitly splits these (`jsonPathLegacyEmptyNullMissingStillMiss` vs `jsonAssertExistsMatchesEmptyObjectArrayStringButNotNull` in `BodyMatcherTest`).
- **Sending both `bodyValue` and `asserts` on save:** Violates D-02; tier switch must clear opposing fields.
- **Using `dangerouslySetInnerHTML` for help:** Unnecessary XSS surface; use React text nodes.

---

## File-Level Touch Points

| File | Action | Requirements |
|------|--------|--------------|
| `mock-board-ui/src/api/endpoints.ts` | Extend types | D-13, BODY-01 |
| `mock-board-ui/src/matching/matchSummaries.ts` | **Create** | BODY-02, D-06/7 |
| `mock-board-ui/src/matching/matchingHelp.ts` | **Create** | HELP-01/02, D-11/12 |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | **Major refactor** | BODY-01/03, HELP-01/02 |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | Extend `BranchFormValues`, `branchToForm`, `buildBranchPayload` | D-13 |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | **Create** | All BODY/HELP |
| `mock-board-ui/src/matching/matchSummaries.test.ts` | **Create** | BODY-02 |
| `mock-board-ui/src/matching/matchingHelp.test.ts` | **Create** | HELP-02, D-12 |
| `mock-board-ui/src/components/EndpointDrawer.test.tsx` | Extend | JSON_ASSERT save/load integration |
| `src/test/.../BodyMatcherTest.java` | **Read-only SoT** | HELP-02 (do not modify) |

**No backend files** in Phase 14 scope.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JSONPath assert evaluation | Client-side path matching | Server `BodyMatcher` (done) | Phase 14 is authoring only |
| Help copy code-gen from Java | Build-time enum sync pipeline | `matchingHelp.ts` + Vitest key set equality | D-11; simpler; Phase 15 reuse |
| Custom collapse/accordion | DIY component | Ant Design `Collapse` ghost | Proven in cheat sheets |
| JSON editor for EQ values | Monaco/type picker | Plain `Input` + helper text | D-05 locked |
| Regex validation engine | Client Pattern compile | Optional max-length only; server validates on save | Align Phase 13 caps (512) |

**Key insight:** The hard semantics work is done in Java; UI only needs faithful representation and copy alignment.

---

## Engine Op Matrix → Help Copy Cheatsheet

Source: `BodyMatcherTest.java` + Phase 13 D-05/D-06/D-07 [VERIFIED: codebase read 2026-07-29]. UI help **must** reflect these exactly.

| Op | Match (positive intuition) | Miss (negative intuition) | Value required | Critical help note |
|----|---------------------------|---------------------------|----------------|-------------------|
| `EXISTS` | `{"a":{}}`, `{"a":[]}`, `{"a":""}` | missing path, `{"a":null}` | no | Empty collections/strings **still exist** |
| `NOT_EXISTS` | missing, `null` | `{"a":1}` | no | |
| `EMPTY` | `[]`, `{}`, `""` at path | numbers, booleans, non-empty | no | **Only** those three empty forms |
| `NOT_EMPTY` | non-empty string/coll/map; numbers/booleans | `[]`, `{}`, `""` | no | Closest to legacy JSON_PATH non-empty |
| `EQ` | `"u1"` with value `"\"u1\""`; `42` with `42` | `"42"` vs `42` | yes (JSON text) | String vs number distinct |
| `CONTAINS` | substring; array contains element | no substring / element | yes (plain string) | Object target → soft miss |
| `REGEX` | `abc` found in longer string | no find | yes (plain string) | **find**, not full match |

**Legacy `JSON_PATH`:** non-empty string/collection/map at path; **misses** `[]`, `{}`, `""`, `null`, missing — differs from `EXISTS` on `{}`/`[]`/`""`.

**Wire example (EQ):** `{ "path": "$.user.id", "op": "EQ", "value": "\"u1\"" }` [VERIFIED: BodyRuleJsonAssertSerdeTest]

**Admin limits to mirror in client UX (optional hints):** max **32** asserts, REGEX value max **512** chars [VERIFIED: BranchConfigValidator.java grep].

---

## Common Pitfalls

### Pitfall 1: `bodyMode` naming collision in EndpointDrawer

**What goes wrong:** Confusing matching `bodyMode` (form) with response `responseBodyMode` / API `ResponseBranch.bodyMode`.  
**Why:** Historical naming — form already uses `responseBodyMode` for static/template/script [VERIFIED: EndpointDrawer.tsx L78–80, L310–314].  
**How to avoid:** New tier field `bodyTier`; keep `bodyMode` for whole-body match type only; never store `JSON_ASSERT` in `bodyMode`.  
**Warning signs:** Save payload puts `JSON_ASSERT` in wrong field or sets response `bodyMode`.

### Pitfall 2: EQ value encoding mismatch

**What goes wrong:** User enters bare `u1` for string equality; engine expects JSON text `"\"u1\""`.  
**Why:** D-07 JSON fragment semantics.  
**How to avoid:** Helper text on EQ value field; summary shows quoted preview; help example in `matchingHelp.ts`.  
**Warning signs:** Tests pass UI but dispatch misses on string EQ.

### Pitfall 3: Help drift from engine

**What goes wrong:** Tooltip says REGEX uses full match or EMPTY includes `null`.  
**Why:** Copy written from intuition not tests.  
**How to avoid:** Author `matchingHelp.ts` from `BodyMatcherTest` cases; Vitest asserts all ops have entries (D-12).  
**Warning signs:** Phase 16 COMPAT-02 audit finds mismatches.

### Pitfall 4: Ant Design Select testing flakiness

**What goes wrong:** Tests fail to open dropdown or click option.  
**Why:** Portals, motion, hidden dropdown class.  
**How to avoid:** `ConfigProvider theme={{ token: { motion: false } }}`; wait for `.ant-select-dropdown:not(.ant-select-dropdown-hidden)` [VERIFIED: EndpointDrawer.test.tsx].  
**Warning signs:** Intermittent CI failures on op/type selection tests.

### Pitfall 5: Incomplete tier switch clearing

**What goes wrong:** Save sends `{ type: JSON_ASSERT, asserts: [...], value: "$.old" }` or mixed legacy.  
**Why:** Missing `setFieldValue` on tier change.  
**How to avoid:** Centralize tier change handler (D-02); add Vitest asserting payload shape.  
**Warning signs:** Server ignores extra fields but UI state confusing; validator errors on stray values.

---

## Code Examples

### Extend TS types (endpoints.ts)

```typescript
// Target shape — align with MockConfig.BodyRule [VERIFIED: MockConfig.java + BodyRuleJsonAssertSerdeTest]
export type JsonAssertOp =
  | 'EXISTS' | 'NOT_EXISTS' | 'EMPTY' | 'NOT_EMPTY' | 'EQ' | 'CONTAINS' | 'REGEX'

export type BodyAssert = {
  path: string
  op: JsonAssertOp
  value?: string
}

export type BodyMatchType =
  | 'JSON_EQUAL' | 'JSON_SUBSET' | 'JSON_PATH' | 'JSON_ASSERT' | 'CONTAINS' | 'REGEX'

export type BodyRule = {
  type: BodyMatchType
  value?: string | null
  semanticMode?: 'EQUAL' | 'SUBSET' | null
  asserts?: BodyAssert[]
}
```

### buildBodyRule with asserts (MatchingRuleFields.tsx)

```typescript
export function buildBodyRule(
  tier?: BodyTier | '',
  wholeMode?: BodyWholeMode | '',
  wholeValue?: string,
  asserts?: Array<{ path?: string; op?: JsonAssertOp; value?: string }>,
): BodyRule | undefined {
  if (!tier) return undefined
  if (tier === 'path_assert') {
    const rows = (asserts ?? [])
      .filter((r) => r.path?.trim())
      .map((r) => ({
        path: r.path!.trim(),
        op: r.op ?? 'EXISTS',
        value: needsAssertValueField(r.op) ? r.value : undefined,
      }))
    if (rows.length === 0) return undefined // or let server reject — prefer client guard
    return { type: 'JSON_ASSERT', asserts: rows }
  }
  // existing whole-body branches...
}
```

### summarizeBodyAssert (matchSummaries.ts)

```typescript
const OP_VERB: Record<JsonAssertOp, string> = {
  EXISTS: '存在',
  NOT_EXISTS: '不存在',
  EMPTY: '为空',
  NOT_EMPTY: '非空',
  EQ: '等于',
  CONTAINS: '包含',
  REGEX: '正则',
}

export function summarizeBodyAssert(row: {
  path?: string
  op?: JsonAssertOp
  value?: string
}): string {
  if (!row.path?.trim()) return '（请填写路径）'
  const verb = OP_VERB[row.op ?? 'EXISTS']
  if (row.op && needsAssertValueField(row.op) && row.value) {
    const preview =
      row.op === 'REGEX' ? row.value : `"${truncate(row.value, 24)}"`
    return `${row.path.trim()} ${verb} ${preview}`
  }
  return `${row.path.trim()} ${verb}`
}
```

### Enum sync test (matchingHelp.test.ts)

```typescript
import { JSON_ASSERT_OP_HELP } from './matchingHelp'

const ALL_OPS = [
  'EXISTS', 'NOT_EXISTS', 'EMPTY', 'NOT_EMPTY', 'EQ', 'CONTAINS', 'REGEX',
] as const

it('every JsonAssertOp has help entry (D-12)', () => {
  for (const op of ALL_OPS) {
    expect(JSON_ASSERT_OP_HELP[op]).toBeDefined()
    expect(JSON_ASSERT_OP_HELP[op].positive).toBeTruthy()
    expect(JSON_ASSERT_OP_HELP[op].negative).toBeTruthy()
  }
  expect(Object.keys(JSON_ASSERT_OP_HELP).sort()).toEqual([...ALL_OPS].sort())
})
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Single JSONPath field for structured checks | `JSON_ASSERT` multi-row path+op | Phase 13 engine | Phase 14 exposes in UI |
| Flat body type Select | Two-tier Whole vs Path | Phase 14 D-01 | New form fields |
| Inline helper paragraphs only | Collapse「匹配规则说明」+ tooltips | Phase 14 | HELP-* |

**Deprecated/outdated in UI labels:**
- `JSONPath` bare label → **「(旧) JSONPath 路径非空」** (D-09)

---

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Ant Design 6 Select supports Tooltip-wrapped option labels without breaking keyboard selection | Pattern 4 | May need `optionRender` or title-only fallback |
| A2 | Recommended form field name `bodyTier` is acceptable vs alternatives | Pattern 3 | Renaming cost only |
| A3 | Client may omit empty assert list as `undefined` bodyRule vs sending invalid empty asserts | buildBodyRule | Server returns ASSERT_VALIDATION; align with product expectation |

**Note:** A1–A3 are implementation discretion, not user-facing requirements.

---

## Open Questions (RESOLVED)

1. **Exact form field names (`bodyTier` vs `bodyScope`)?**
   - What we know: EndpointDrawer uses `bodyMode`/`bodyValue` today; `responseBodyMode` is separate.
   - Recommendation: Introduce `bodyTier` + keep `bodyMode` for whole-body only; document in PLAN task 1.
   - **RESOLVED:** Use `bodyTier` (`'' | 'whole' | 'path_assert'`) + `bodyAsserts`; keep `bodyMode` for whole-body types only (plans 14-02 / 14-04).

2. **Client validation when path_assert tier has zero rows on save?**
   - What we know: Server rejects empty asserts (`BranchConfigValidator`).
   - Recommendation: Form-level rule on Body tab when tier is path_assert and list empty; message before submit.
   - **RESOLVED:** Optional client guard (UI-SPEC message when path_assert has no valid asserts) if drawer already has similar hooks; otherwise rely on server `ASSERT_VALIDATION` toast (plan 14-04 Task 1).

3. **ProblemDetail `errors[]` → assert field errors?**
   - What we know: `endpoints.ts` `parseProblemDetail` only extracts `detail` + `branchId` [VERIFIED: endpoints.ts L100–115]; script errors use branch-level message only.
   - Recommendation: Defer to discretion (toast OK for Phase 14); optional follow-up maps `responses[i].bodyRule.asserts[j].path`.
   - **RESOLVED:** Toast-only for Phase 14 — show server `detail` via existing `message.error`; no new ProblemDetail→field mapper (plans 14-01 / 14-04; UI-SPEC).

---

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Node.js | Vitest/Vite | ✓ (project dev) | 20.19+ / 22.12+ per STACK | — |
| npm | frontend tests | ✓ | — | — |
| JDK/Maven | Phase 14 implementation | Not required | — | Phase 13 engine already shipped |

**Missing dependencies with no fallback:** none for Phase 14 frontend work.

**Test command (Windows):** `cd mock-board-ui && npm test` or `npx vitest run src/components/MatchingRuleFields.test.tsx`

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | Vitest ^4.1.9 + @testing-library/react ^16.3.2 |
| Config file | `mock-board-ui/vitest.config.ts` |
| Setup | `mock-board-ui/src/test-setup.ts` (matchMedia, ResizeObserver stubs) |
| Quick run command | `cd mock-board-ui && npx vitest run src/matching/matchSummaries.test.ts src/matching/matchingHelp.test.ts -x` |
| Full suite command | `cd mock-board-ui && npm test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| BODY-01 | Whole vs Path tier switch; assert row add; value visible only for EQ/CONTAINS/REGEX; cleared on op change | unit/component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "body assert"` | ❌ Wave 0 |
| BODY-02 | Chinese summary strings for each op + incomplete path placeholder | unit | `npx vitest run src/matching/matchSummaries.test.ts` | ❌ Wave 0 |
| BODY-03 | Legacy JSON_PATH Alert; convert → single NOT_EMPTY assert; no auto-convert on load | component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "JSON_PATH convert"` | ❌ Wave 0 |
| HELP-01 | Collapse「匹配规则说明」on Q/H/B tabs; collapsed by default; expands on click | component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "匹配规则说明"` | ❌ Wave 0 |
| HELP-02 | Every JsonAssertOp + Q/H type has help; tooltip/short-label smoke | unit + component | `npx vitest run src/matching/matchingHelp.test.ts` (unfiltered); `npx vitest run src/components/MatchingRuleFields.test.tsx -t "操作符|tooltip"` | ❌ Wave 0 (unit) / Wave 2 (smoke) |
| D-13 | buildBodyRule/bodyRuleToForm JSON_ASSERT round-trip | unit | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "mapper"` | ❌ Wave 0 |
| Integration | EndpointDrawer save payload includes asserts | component | `npx vitest run src/components/EndpointDrawer.test.tsx -t "JSON_ASSERT"` | ❌ Wave 0 (extend) |

### Sampling Rate

- **Per task commit:** `npx vitest run <affected-test-files> -x`
- **Per wave merge:** `cd mock-board-ui && npm test`
- **Phase gate:** Full Vitest green before `/gsd-verify-work`; backend tests unchanged (no backend edits)

### Wave 0 Gaps

> Wave 0 = plan **14-01** only. `MatchingRuleFields.test.tsx` / `EndpointDrawer.test.tsx` extensions are Wave 1–3 (plans 02–04).

- [ ] `mock-board-ui/src/api/endpoints.ts` type extensions — JsonAssertOp / JSON_ASSERT / asserts[]
- [ ] `mock-board-ui/src/matching/` directory — summaries + help modules
- [ ] `mock-board-ui/src/matching/matchSummaries.test.ts` — BODY-02 locked examples
- [ ] `mock-board-ui/src/matching/matchingHelp.test.ts` — HELP-02 enum sync

---

## Security Domain

### Applicable ASVS Categories (ASVS L1, `security_enforcement: true`)

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V2 Authentication | no | N/A — admin UI assumed existing auth context |
| V3 Session Management | no | N/A |
| V4 Access Control | no | N/A |
| V5 Input Validation | yes | Client required-field rules; server ASSERT_VALIDATION (Phase 13); no eval of user JSON in UI |
| V6 Cryptography | no | N/A |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| XSS via help/tooltip HTML | Tampering / Spoofing | Static React text in `matchingHelp.ts`; **no** `dangerouslySetInnerHTML` |
| XSS via summary preview of user `value`/path | Tampering | Render summaries as text nodes (`Typography.Text`); truncate; React escapes by default |
| Regex DoS in UI | Denial of Service | Max length 512 on REGEX value (match server); no client Pattern compilation required |
| Misleading help → wrong security test configs | Information | HELP-02 alignment with `BodyMatcherTest`; not a CVE but a correctness risk |

---

## Sources

### Primary (HIGH confidence)
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — current Body/Query/Header UI, mappers
- `mock-board-ui/src/components/EndpointDrawer.tsx` — form wiring, Segmented/Collapse precedents
- `mock-board-ui/src/components/ScriptApiCheatSheet.tsx` — Collapse help pattern
- `mock-board-ui/src/components/EndpointDrawer.test.tsx` — Vitest + RTL patterns
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — op matrix SoT
- `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` — wire shape
- `.planning/phases/14-body-assert-ui-in-editor-help/14-CONTEXT.md` — locked D-01..D-13
- `.planning/phases/13-json-assert-engine-admin-api/13-VERIFICATION.md` — Phase 13 complete evidence

### Secondary (MEDIUM confidence)
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — UX spec
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — Tasks 5–6 scope

### Tertiary (LOW confidence)
- Ant Design 6 Select `optionRender`/Tooltip combo — verify at implementation time [ASSUMED: A1]

---

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — existing dependencies only; versions from package.json
- Architecture: **HIGH** — direct extension of verified components and Phase 13 API shape
- Pitfalls: **HIGH** — naming collision and EQ encoding verified in codebase
- Help semantics: **HIGH** — traced to `BodyMatcherTest` line-level cases

**Research date:** 2026-07-29  
**Valid until:** 2026-08-28 (stable React/Ant Design; engine frozen)

**Codegraph:** Not available (no `.codegraph/` index at project root). Research used Read/Grep/Glob instead.
