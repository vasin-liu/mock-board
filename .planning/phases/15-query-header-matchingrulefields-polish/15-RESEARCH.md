# Phase 15: Query/Header MatchingRuleFields Polish - Research

**Researched:** 2026-07-30
**Domain:** React 19 + Ant Design 6 Form.List UX polish (frontend-only); Chinese match summaries
**Confidence:** HIGH (codebase-verified; Phase 14 patterns locked and shipped)

## Summary

Phase 15 is **UI-only** inside `mock-board-ui`: polish `RuleListFields` / `QueryRuleList` / `HeaderRuleList` so Query and Header match rows are compact (placeholder-only Flex), support three quick-add presets (精确 / 存在 / 正则), hide+clear value for PRESENT/ABSENT, and show a stable Chinese per-row summary—**without** changing `QueryMatchType` / `HeaderMatchType`, `buildQueryRules` / `buildHeaderRules` wire behavior, matcher engine, or `matchingHelp.ts` ownership.

Most of QH-01’s structural pieces already exist: single Flex row, `needsValueField` gating, Form.List `add()` / `remove()`, type Select with help tooltips, and mappers that omit `value` for PRESENT/ABSENT on save. Gaps vs locked D-01..D-10 are presentation and UX: drop row `label`s + `marginTop: 30`, clear stale value on type change (Body already does this), add client `required` on visible value, add quick-add buttons, extend `matchSummaries.ts`, render summaries under each row, and extend Vitest coverage.

**Primary recommendation:** Mirror Phase 14 Body assert row patterns inside the existing shared `RuleListFields`—`Select.onChange` + `setFieldValue` clear, under-row `Typography.Text` + `summarize*`, pure helpers in `matchSummaries.ts` with locked verbs, Vitest in `matchSummaries.test.ts` + `MatchingRuleFields.test.tsx`. Prefer small `Button` quick-adds above「添加条件」; do not introduce Table, Segmented-as-add, new packages, or API edits.

---

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Compact row layout (QH-01)
- **D-01:** Keep the existing **single Flex row** of name | type | value | delete (same Form.List field model). Make it **compact** by dropping per-field `label` text on the row (use Input/Select **placeholders** instead: 参数名 / Header 名, 匹配方式, 期望值/正则表达式) so the row is one visual line; tighten Flex `gap` and delete-button vertical align to inputs (no `marginTop: 30` for label offset). Do **not** switch to a Table or multi-line card per rule.
- **D-02:** Section-level helper + empty-state copy stay (AND semantics, Query/Header empty meaning). Empty-state strings may be updated only to mention quick-add (e.g. still「未添加 … 条件」plus guidance to use shortcuts or「添加条件」)—do not remove empty-state.

#### Value visibility PRESENT / ABSENT (QH-01)
- **D-03:** Keep `needsValueField` — value Input **shown only** for `EXACT` | `REGEX`; **hidden** for `PRESENT` | `ABSENT`. On type change to PRESENT/ABSENT, **clear** the row’s stored `value` in form state (mirror Phase 14 Body D-04). `buildQueryRules` / `buildHeaderRules` already omit value for those types on save — preserve that; do not change engine meaning of PRESENT/ABSENT.
- **D-04:** Client required rule on value when the field is visible (EXACT/REGEX); name remains required. No new match types.

#### Quick-add shortcuts (QH-02)
- **D-05:** Provide **three** quick-add controls for both Query and Header lists: **「精确」** → `{ type: 'EXACT' }`, **「存在」** → `{ type: 'PRESENT' }`, **「正则」** → `{ type: 'REGEX' }`. **No** dedicated ABSENT quick-add (ABSENT remains available via type Select only)—matches design “exact / present / regex”.
- **D-06:** Keep the existing dashed **「添加条件」** button as a fourth path; it continues to add a default row (`type` initialValue `EXACT`, same as today). Place quick-add as a compact button group **above or immediately beside**「添加条件」(planner picks Ant Design `Space`/`Flex` layout); all disabled when the list/`MatchingRuleFields` is disabled.

#### Chinese per-row summaries (QH-03)
- **D-07:** Stable summary line **under each row** (muted `Typography.Text` / secondary), not an aggregate footer. Format locked:
  - Query: `query.{name} {verb}[…]`
  - Header: `header.{name} {verb}[…]`
  - Verbs: `EXACT` → `精确 = "{preview}"`; `REGEX` → `正则 {pattern}` (pattern truncated, no extra `=` unless empty); `PRESENT` → `存在`; `ABSENT` → `不存在`
  - Design exemplar: `query.id 精确 = "42"`
  - Blank / incomplete name → muted placeholder `（请填写名称）` (do not crash)
  - Value preview truncation: reuse `truncatePreview` from `matchSummaries.ts` (same 24-char default as Body)
- **D-08:** Implement `summarizeQueryRule` / `summarizeHeaderRule` (or one parameterized helper) in **`mock-board-ui/src/matching/matchSummaries.ts`** — pure functions, Vitest-covered. Do **not** put summary strings in `matchingHelp.ts`. Do **not** reopen help Collapse / tooltip ownership (Phase 14 D-10/D-11).

#### Testing & non-goals
- **D-09:** Vitest + RTL in `MatchingRuleFields.test.tsx` (extend existing): (1) quick-add exact/present inserts typed rows; (2) PRESENT hides value (and clears when switching type); (3) summary text appears for a filled EXACT row in the locked Chinese format. No Playwright required for this phase unless already wired elsewhere.
- **D-10:** **No matcher semantic / API / mapper wire-shape changes.** `QueryMatchType` / `HeaderMatchType`, `buildQueryRules` / `buildHeaderRules` behavior stay; polish is presentation + form UX only.

### Claude's Discretion
- Exact Ant Design control for quick-add (small `Button` vs `Segmented` vs link buttons).
- Whether quick-add sits on the same row as「添加条件」or a row above it.
- Whether REGEX summary uses bare pattern (`正则 ^A`) or lightly quoted — prefer bare pattern to mirror Body D-06 REGEX style; EXACT always uses `精确 = "…"`.
- Whether placeholder-only compact rows need a one-time column legend above the list — optional; prefer placeholders only if space is clear.

### Deferred Ideas (OUT OF SCOPE)
- IMEX schemaVersion docs / older-runtime fail-clearly + full automated suite green → Phase 16 (COMPAT-*)
- ABSENT quick-add shortcut — not in design; users use type Select
- Try-match / dry-run panel → explicit non-goal
- First-visit auto-expand of「匹配规则说明」→ nice-to-have, not this phase
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| QH-01 | User edits Query/Header rules in compact name \| type \| value rows, with value hidden for PRESENT/ABSENT | Compact Flex in `RuleListFields` (drop labels, fix delete align); keep `needsValueField`; add clear-on-type-change + visible-value `required` (D-01..D-04) |
| QH-02 | User can quick-add exact / present / regex shortcuts for Query/Header rows | Three small Buttons calling `add({ type })`; keep「添加条件」; disable with list (D-05/D-06) |
| QH-03 | User sees a stable Chinese per-row summary (e.g. `query.id 精确 = "42"`) | `summarizeQueryRule` / `summarizeHeaderRule` in `matchSummaries.ts`; under-row secondary text; Vitest locked examples (D-07/D-08) |
</phase_requirements>

---

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Compact Q/H row chrome | Browser / Client | — | Presentation-only Form.List layout |
| PRESENT/ABSENT value hide + clear | Browser / Client | — | Form state hygiene; mappers already strip on save |
| Quick-add presets | Browser / Client | — | `Form.List` `add({ type })` only |
| Chinese per-row summary | Browser / Client | — | Pure string helpers + Typography render |
| Query/Header match semantics | API / Backend (unchanged) | — | D-10 forbids engine/API/wire changes |
| Help / tooltip copy | Browser / Client (done Phase 14) | — | `matchingHelp.ts` — do not reopen |
| Persistence / IMEX | Database / Storage | — | Out of scope → Phase 16 |

---

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| React | 19.2.6 (`package.json`) | SPA UI | Existing admin UI [VERIFIED: codebase] |
| Ant Design | ^6.4.5 | Form.List, Flex, Space, Button, Select, Input, Typography | Existing MatchingRuleFields stack [VERIFIED: codebase] |
| TypeScript | ~6.0.2 | Typing | Project baseline [VERIFIED: codebase] |
| Vitest | ^4.1.9 | Unit/component tests | Existing; `vitest.config.ts` already sets `pool: 'threads'`, `maxWorkers: 1` [VERIFIED: codebase] |
| @testing-library/react | ^16.3.2 | Component assertions | Existing MatchingRuleFields.test.tsx [VERIFIED: codebase] |
| @testing-library/user-event | ^14.6.1 | Click/type interactions | Existing pattern [VERIFIED: codebase] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| @ant-design/icons | ^6.2.5 | PlusOutlined / DeleteOutlined | Keep existing; optional on quick-add |
| jsdom | ^29.1.1 | Vitest environment | Already configured |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Small `Button` quick-adds | `Segmented` | Segmented implies exclusive mode, not multi-fire add — reject for QH-02 [ASSUMED: Ant Design interaction model] |
| Flex rows | `Table` | Heavier; forbidden by D-01 |
| New summary module | Put strings in `matchingHelp.ts` | Forbidden by D-08; help is tooltip/tab copy only |

**Installation:** None — no new packages for this phase.

**Version verification:** Versions read from `mock-board-ui/package.json` and `vitest.config.ts` on 2026-07-30. [VERIFIED: codebase]

## Package Legitimacy Audit

> No external packages to install for Phase 15.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | N/A | No installs |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

---

## Architecture Patterns

### System Architecture Diagram

```mermaid
flowchart TD
  User[User edits Query/Header tab] --> MRF[MatchingRuleFields Tabs]
  MRF --> Help[MatchingRulesHelp - untouched]
  MRF --> QList[QueryRuleList / HeaderRuleList]
  QList --> RLF[RuleListFields Form.List]
  RLF --> Compact[Compact Flex row placeholders]
  RLF --> QuickAdd["Quick-add: 精确/存在/正则"]
  RLF --> AddBtn[添加条件 EXACT default]
  Compact --> TypeSel[type Select]
  TypeSel -->|EXACT/REGEX| ValueIn[value Input + required]
  TypeSel -->|PRESENT/ABSENT| HideClear[hide value + clear form value]
  Compact --> Summary[Typography under row]
  Summary --> SumFn["matchSummaries.summarizeQueryRule / summarizeHeaderRule"]
  RLF --> Build["buildQueryRules / buildHeaderRules - unchanged omit value"]
  Build --> API[Admin API wire - no change]
```

### Recommended Project Structure

```
mock-board-ui/src/
├── matching/
│   ├── matchSummaries.ts          # EXTEND: summarizeQueryRule / summarizeHeaderRule
│   ├── matchSummaries.test.ts     # EXTEND: QH-03 locked examples
│   └── matchingHelp.ts            # DO NOT MODIFY for summaries (D-08)
├── components/
│   ├── MatchingRuleFields.tsx     # EDIT: RuleListFields compact + quick-add + summary + clear
│   └── MatchingRuleFields.test.tsx # EXTEND: D-09 behaviors
└── api/endpoints.ts               # DO NOT CHANGE wire types (D-10)
```

### Pattern 1: Clear value on type change (mirror Body)

**What:** When Select type becomes PRESENT/ABSENT, call `setFieldValue([...listName, field.name, 'value'], undefined)` so stale EXACT/REGEX values do not linger in form state. [VERIFIED: codebase — Body assert `Select.onChange` in `MatchingRuleFields.tsx` ~L449–456]

**When to use:** Always on Q/H type Select `onChange` when `!needsValueField(nextType)`.

**Example:**

```typescript
// Pattern from Body assert rows — apply to Query/Header type Select
onChange={(nextType: QueryMatchType) => {
  if (!needsValueField(nextType)) {
    setFieldValue([...listName, field.name, 'value'], undefined)
  }
}}
```

### Pattern 2: Under-row Chinese summary via shouldUpdate

**What:** Wrap each Flex row in a container; below the Flex, a `Form.Item noStyle shouldUpdate` reads the row and renders `Typography.Text type="secondary"` with `summarizeQueryRule` / `summarizeHeaderRule`. [VERIFIED: codebase — Body assert summary block ~L503–527]

**When to use:** Every Q/H list row (D-07).

### Pattern 3: Quick-add via Form.List `add(partial)`

**What:** `add({ type: 'EXACT' })` / `PRESENT` / `REGEX` inserts a row with preset type; name/value left empty for the user. Keep `add()` (or `add()` with no args) for「添加条件」relying on Form.Item `initialValue="EXACT"` for type. [VERIFIED: codebase — Form.List `add` API usage; Body uses `add({ path: '', op: 'EXISTS' })`]

**When to use:** Three quick-add buttons (D-05).

### Pattern 4: Compact placeholders, not labels

**What:** Remove `label` from name/type/value `Form.Item`s; set Input/Select `placeholder` to 参数名|Header 名 / 匹配方式 / 期望值|正则表达式. Remove delete `style={{ marginTop: 30 }}`; use `align="center"` or `align="start"` without label offset. [VERIFIED: codebase — current labels + marginTop:30 at L143–208]

**When to use:** All Q/H rows (D-01). Prefer **no** column legend (discretion).

### Anti-Patterns to Avoid

- **Touching `matchingHelp.ts` for summary verbs:** D-08 ownership split; Select shortLabel is `精确值` while summary verb is `精确` — do not “unify” by editing help. [VERIFIED: CONTEXT + matchingHelp.ts]
- **Changing `buildQueryRules` / `buildHeaderRules` semantics:** Already omit value when `!needsValueField`; keep as-is (D-10). [VERIFIED: codebase]
- **ABSENT quick-add button:** Explicitly deferred. [VERIFIED: CONTEXT]
- **Table / card-per-rule redesign:** Forbidden by D-01.
- **Relying on `getByLabelText` after dropping labels:** Body tests use labels; QH compact rows need `getByPlaceholderText`, `aria-label`, or `data-testid`. [VERIFIED: codebase test patterns]

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Dynamic list rows | Custom array state | Ant Design `Form.List` | Already wired; EndpointDrawer paths depend on it |
| Value visibility | Ad-hoc CSS hide | Conditional render + `needsValueField` | Same as today + Body |
| Summary truncation | New truncate util | `truncatePreview` in `matchSummaries.ts` | Shared 24-char Body behavior |
| Help / type tooltips | Duplicate copy | Existing `QUERY_TYPE_OPTIONS` / `helpOptionRender` | Phase 14 shipped; D-08 |
| Matcher semantics docs | Invent verbs | Locked D-07 verb map | Design exemplar must match tests |

**Key insight:** Phase 15 is mostly applying Phase 14’s Body row polish patterns to the already-shared Q/H `RuleListFields` — not a new subsystem.

---

## Common Pitfalls

### Pitfall 1: Stale value survives PRESENT/ABSENT switch
**What goes wrong:** Value Input hides but form still holds old string; user switches back to EXACT and sees ghost value (or confuses debugging). Save currently strips it via `build*Rules`, but form UX lies.
**Why it happens:** Today `RuleListFields` only conditionally renders — no `setFieldValue` clear. [VERIFIED: codebase]
**How to avoid:** Copy Body `onChange` clear when `!needsValueField(next)`.
**Warning signs:** Test “switch to 存在 then back to 精确值” still shows previous value.

### Pitfall 2: Summary verb ≠ Select shortLabel
**What goes wrong:** Summary says `精确值 = "42"` or `等于` because someone reused help shortLabels / Body EQ verbs.
**Why it happens:** `QUERY_MATCH_TYPE_HELP.EXACT.shortLabel` is `精确值`; D-07 locks summary verb `精确`. [VERIFIED: codebase + CONTEXT]
**How to avoid:** Hard-code Q/H verb map in `matchSummaries.ts` separately from help.
**Warning signs:** Vitest exemplar `query.id 精确 = "42"` fails.

### Pitfall 3: RTL queries break after removing labels
**What goes wrong:** Tests using `getByLabelText('参数名')` / `'值'` fail; or cannot assert value hidden.
**Why it happens:** Compact mode drops Form.Item labels (D-01).
**How to avoid:** Prefer `getByPlaceholderText('期望值'|'正则表达式'|'参数名')`, optional `aria-label` on Inputs, or `data-testid` on quick-add buttons (`query-quick-add-exact`, etc.).
**Warning signs:** Existing Query tooltip test still uses `getByText('精确值')` (Select display) — that remains valid.

### Pitfall 4: Quick-add button text collides with Select options
**What goes wrong:** `getByRole('button', { name: '存在' })` matches ambiguously with Select option text after dropdown opens.
**Why it happens:** shortLabel `存在` equals quick-add label「存在」.
**How to avoid:** Use `data-testid` on quick-add buttons; scope queries with `within` list container; keep dropdown closed during quick-add tests.
**Warning signs:** Flaky `getByText('存在')` failures.

### Pitfall 5: Accidental mapper / API “cleanup”
**What goes wrong:** Implementer “improves” `buildQueryRules` to drop empty values differently or renames wire fields.
**Why it happens:** Temptation while adding client required rules.
**How to avoid:** D-10 gate — only UI + `matchSummaries`; leave `endpoints.ts` and build* functions behaviorally identical (required rules are Form-level only).
**Warning signs:** Diff in `endpoints.ts` or backend Java.

### Pitfall 6: Vitest worker instability on Windows
**What goes wrong:** Suite hangs or cross-file pollution.
**Why it happens:** Host worker handoff (Phase 14 lesson).
**How to avoid:** Keep existing `vitest.config.ts` (`pool: 'threads'`, `maxWorkers: 1`, `teardownTimeout: 120_000`). Prefer focused file runs during tasks. [VERIFIED: codebase + STATE.md]

---

## Code Examples

### summarizeQueryRule / summarizeHeaderRule (planned pure API)

```typescript
// Target shape in matchSummaries.ts — verbs locked by D-07
// Exemplars for Vitest:
// summarizeQueryRule({ name: 'id', type: 'EXACT', value: '42' })
//   → 'query.id 精确 = "42"'
// summarizeHeaderRule({ name: 'Authorization', type: 'PRESENT' })
//   → 'header.Authorization 存在'
// summarizeQueryRule({ name: '', type: 'EXACT' })
//   → '（请填写名称）'
// summarizeQueryRule({ name: 'q', type: 'REGEX', value: '^A' })
//   → 'query.q 正则 ^A'

type NamedMatchRow = {
  name?: string
  type?: 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
  value?: string
}

function summarizeNamedMatchRule(scope: 'query' | 'header', row: NamedMatchRow): string {
  if (!row.name?.trim()) return '（请填写名称）'
  const prefix = `${scope}.${row.name.trim()}`
  const type = row.type ?? 'EXACT'
  switch (type) {
    case 'PRESENT':
      return `${prefix} 存在`
    case 'ABSENT':
      return `${prefix} 不存在`
    case 'REGEX':
      return row.value
        ? `${prefix} 正则 ${truncatePreview(row.value)}`
        : `${prefix} 正则`
    case 'EXACT':
    default:
      return row.value
        ? `${prefix} 精确 = "${truncatePreview(row.value)}"`
        : `${prefix} 精确`
  }
}

export const summarizeQueryRule = (row: NamedMatchRow) =>
  summarizeNamedMatchRule('query', row)
export const summarizeHeaderRule = (row: NamedMatchRow) =>
  summarizeNamedMatchRule('header', row)
```

[ASSUMED: empty EXACT/REGEX without value omit preview — mirrors Body `summarizeBodyAssert` empty-value behavior; CONTEXT exemplar always has value for EXACT.]

### Quick-add + compact RuleListFields footer (planned)

```tsx
// Inside Form.List render props — recommendation (discretion)
<Space wrap style={{ marginBottom: 8 }}>
  <Button size="small" disabled={disabled} data-testid={`${listKey}-quick-exact`}
    onClick={() => add({ type: 'EXACT' })}>精确</Button>
  <Button size="small" disabled={disabled} data-testid={`${listKey}-quick-present`}
    onClick={() => add({ type: 'PRESENT' })}>存在</Button>
  <Button size="small" disabled={disabled} data-testid={`${listKey}-quick-regex`}
    onClick={() => add({ type: 'REGEX' })}>正则</Button>
</Space>
<Button type="dashed" block icon={<PlusOutlined />} disabled={disabled} onClick={() => add()}>
  添加条件
</Button>
```

**Discretion recommendation:** Place quick-add **above** dashed「添加条件」(not same row) for clearer hierarchy; use `size="small"` default Buttons, not Segmented. [ASSUMED: UX judgment per CONTEXT discretion]

### Empty-state copy refresh (D-02)

```typescript
// QueryRuleList — keep meaning, mention shortcuts
emptyText="未添加 Query 条件 — 使用上方快捷添加或「添加条件」"
// HeaderRuleList analogous
```

### Value Form.Item required when visible (D-04)

```tsx
{needsValueField(type) ? (
  <Form.Item
    {...field}
    name={[field.name, 'value']}
    rules={[{ required: true, message: '请输入值' }]}
    style={{ flex: 1, marginBottom: 0 }}
  >
    <Input
      disabled={disabled}
      placeholder={type === 'REGEX' ? '正则表达式' : '期望值'}
      aria-label={type === 'REGEX' ? '正则表达式' : '期望值'}
    />
  </Form.Item>
) : null}
```

[VERIFIED: codebase — value Item currently has **no** `rules`; Body assert already requires value when visible.]

---

## State of the Art

| Old Approach (pre-Phase 15) | Current Approach (this phase) | When Changed | Impact |
|-----------------------------|-------------------------------|--------------|--------|
| Labeled Form.Items + delete `marginTop: 30` | Placeholder-only compact Flex | Phase 15 | One visual line per rule |
| Hide value only | Hide + clear on PRESENT/ABSENT | Phase 15 | Form state matches UI |
| Single「添加条件」 | + 精确/存在/正则 quick-adds | Phase 15 | Faster common cases |
| No Q/H row summary | `query.`/`header.` Chinese line | Phase 15 | Self-explanatory rows |
| Body-only `matchSummaries` | Extend same module for Q/H | Phase 15 | Shared truncate + test home |

**Deprecated/outdated:**
- Per-row Form.Item labels on Q/H lists (replaced by placeholders per D-01)
- Assuming save-path stripping is enough UX for PRESENT/ABSENT (must clear form state)

---

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Empty EXACT/REGEX summary should be `query.x 精确` / `query.x 正则` without trailing `=` or quotes | Code Examples | Slight format tweak if user wants always `精确 = ""` |
| A2 | Small `Button` above「添加条件」is better than Segmented / same-row layout | Discretion | Layout rework only; behavior unchanged |
| A3 | No column legend needed when placeholders are clear | Discretion | May add a one-line legend later if UAT confuses |
| A4 | `aria-label` / `data-testid` preferred over restoring labels for a11y/tests | Pitfalls | If product insists on visible labels, conflicts with D-01 |

**If this table is empty:** N/A — assumptions listed above for planner confirmation only where discretion applies; locked D-xx need no confirmation.

---

## Open Questions

1. **Empty-value EXACT summary exact string**
   - What we know: Exemplar is `query.id 精确 = "42"` with a value; Body omits quoted preview when value empty.
   - What's unclear: Whether incomplete EXACT should show `精确` or `精确 = ""`.
   - Recommendation: Mirror Body — verb only when value missing (`query.id 精确`).

2. **Header name case in summary**
   - What we know: Helper text says Header name match is case-insensitive; form stores user-typed casing.
   - What's unclear: Whether summary should normalize case.
   - Recommendation: Echo form `name` as typed (no normalization) — D-10 / no semantic change.

---

## Environment Availability

Step 2.6: lightweight — code/config-only phase; runtimes already present.

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Node.js | Vitest / Vite | ✓ | v24.5.0 | — |
| npm | Scripts | ✓ | 12.0.1 | — |
| vitest (local) | Tests | ✓ | installed under mock-board-ui | — |

**Missing dependencies with no fallback:** none  
**Missing dependencies with fallback:** none

---

## Validation Architecture

> `workflow.nyquist_validation: true` in `.planning/config.json` — section required.

### Test Framework

| Property | Value |
|----------|-------|
| Framework | Vitest ^4.1.9 + @testing-library/react ^16.3.2 + user-event ^14.6.1 |
| Config file | `mock-board-ui/vitest.config.ts` (`environment: jsdom`, `pool: 'threads'`, `maxWorkers: 1`, `fileParallelism: false`, `teardownTimeout: 120_000`) |
| Setup | `mock-board-ui/src/test-setup.ts` |
| Quick run command | `cd mock-board-ui; npx vitest run src/matching/matchSummaries.test.ts src/components/MatchingRuleFields.test.tsx -x` |
| Full suite command | `cd mock-board-ui; npm test` |
| Windows notes | Use PowerShell `;` not `&&` if needed; config already pins `--pool=threads` equivalent via `pool: 'threads'` + `maxWorkers: 1` — do **not** add `isolate: false` (Phase 14 found cross-file pollution) [VERIFIED: STATE.md / vitest.config.ts] |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| QH-03 | Locked Chinese strings: EXACT exemplar, REGEX bare, PRESENT/ABSENT, blank name placeholder, truncate 24 | unit | `npx vitest run src/matching/matchSummaries.test.ts -t "summarizeQuery\|summarizeHeader\|QH"` | ✅ file exists — **extend** for Q/H (Body cases already present) |
| QH-02 | Quick-add 精确 → EXACT row; 存在 → PRESENT row (Header and/or Query) | component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "quick-add\|QH"` | ✅ file exists — **add** describe |
| QH-01 | PRESENT hides value input; switching EXACT→PRESENT clears stored value; compact placeholders present | component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "Query\|Header\|PRESENT\|compact"` | ✅ file exists — **add** cases |
| QH-03 UI | Filled EXACT row shows `query.id 精确 = "42"` (or header equivalent) under row | component | same MatchingRuleFields file `-t "summary"` | ✅ extend |
| D-10 | No accidental wire change: existing `buildQueryRules` omit-value for PRESENT still holds (optional smoke) | unit | optional assert in MatchingRuleFields.test or leave untouched | ✅ mappers exist — **do not change**; optional regression only |
| Regression | Phase 14 Body / help tests still pass | component | `npx vitest run src/components/MatchingRuleFields.test.tsx` | ✅ keep green |

### Suggested test cases (planner → VALIDATION.md)

1. **`matchSummaries.test.ts`**
   - `summarizeQueryRule({ name: 'id', type: 'EXACT', value: '42' }) === 'query.id 精确 = "42"'`
   - `summarizeHeaderRule({ name: 'Authorization', type: 'PRESENT' }) === 'header.Authorization 存在'`
   - `summarizeQueryRule({ name: 'q', type: 'REGEX', value: '^A' }) === 'query.q 正则 ^A'`
   - `summarizeQueryRule({ name: '', type: 'EXACT' }) === '（请填写名称）'`
   - Long value truncated via `truncatePreview`

2. **`MatchingRuleFields.test.tsx`**
   - Click `data-testid="queryRules-quick-exact"` → row type displays 精确值; value placeholder 期望值 visible
   - Click quick-present → value input absent; summary contains `存在`
   - Seed EXACT with value, switch type to 存在 → value cleared (not in document / not in form display)
   - Seed `{ name: 'id', type: 'EXACT', value: '42' }` → `findByText('query.id 精确 = "42"')`
   - Existing help / Body / tooltip describes remain green

### Sampling Rate

- **Per task commit:** `npx vitest run src/matching/matchSummaries.test.ts src/components/MatchingRuleFields.test.tsx -x`
- **Per wave merge:** `cd mock-board-ui; npm test`
- **Phase gate:** Full Vitest green before `/gsd-verify-work`; **no** backend Surefire/Failsafe required (no Java edits)

### Wave 0 Gaps

> Wave 0 = pure summary helpers + failing tests first (TDD-friendly), then UI.

- [ ] Extend `mock-board-ui/src/matching/matchSummaries.ts` with `summarizeQueryRule` / `summarizeHeaderRule` (or parameterized helper)
- [ ] Extend `mock-board-ui/src/matching/matchSummaries.test.ts` with QH-03 locked examples (FAIL until implemented)
- [ ] Add QH describe blocks in `MatchingRuleFields.test.tsx` for quick-add / hide-clear / summary (FAIL until UI)
- [ ] No new test framework or Playwright wiring required

*(Infrastructure already covers the phase — gaps are test cases + implementation, not tooling.)*

---

## Security Domain

### Applicable ASVS Categories (ASVS L1, `security_enforcement: true`)

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V2 Authentication | no | N/A — existing admin UI context |
| V3 Session Management | no | N/A |
| V4 Access Control | no | N/A |
| V5 Input Validation | yes | Client `required` on name + visible value; server validation unchanged (D-10) |
| V6 Cryptography | no | N/A |

### Known Threat Patterns for React form polish

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| XSS via summary preview of user name/value | Tampering | Render as React text (`Typography.Text`); no `dangerouslySetInnerHTML`; truncate previews |
| Misleading UI still sending PRESENT with leftover value | Tampering / Information | Clear form value on type change; mapper already omits on save |
| Regex ReDoS in UI | Denial of Service | No client `RegExp` compile required for summaries; optional max length not mandated for Q/H in CONTEXT (Body assert has 512 — do not invent unless already on Q/H) |

`security_enforcement: true` — no high-risk controls introduced; presentation-only phase.

---

## Project Constraints (from .cursor/rules/)

From `.cursor/rules/automated-testing.mdc` [VERIFIED: codebase]:

- All new **features** and **UI behavior** must include automated tests in the same change.
- **Frontend**: Vitest + RTL for components; Playwright for user journeys.
- **Not required**: pure visual style/layout verification (colors, spacing, typography)—use human UI-SPEC sign-off instead.
- **Still required**: interactive behavior (quick-add, value hide/clear, summary text, validation).
- Do not mark work complete without passing tests; bugfixes need regression tests.

**Planner implication:** D-09 Vitest cases are mandatory acceptance, not optional. Visual “compactness” (gap pixels) can be human-checked; interactive behaviors must be automated.

Also from project CLAUDE.md / stack: frontend work stays in `mock-board-ui`; no WireMock embedding; no matcher engine changes in this phase (aligns with D-10).

---

## Sources

### Primary (HIGH confidence)
- `.planning/phases/15-query-header-matchingrulefields-polish/15-CONTEXT.md` — D-01..D-10 locked
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — RuleListFields current state, Body clear/summary patterns
- `mock-board-ui/src/matching/matchSummaries.ts` + `.test.ts` — extend here
- `mock-board-ui/src/matching/matchingHelp.ts` — shortLabels; do not own summaries
- `mock-board-ui/vitest.config.ts` — threads / maxWorkers=1
- `.planning/phases/14-body-assert-ui-in-editor-help/14-CONTEXT.md` + `14-RESEARCH.md` — pattern reuse
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — Q/H UX section
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — Task 7
- `.planning/REQUIREMENTS.md` — QH-01..03
- `.cursor/rules/automated-testing.mdc` — mandatory Vitest/RTL

### Secondary (MEDIUM confidence)
- Phase 14 VERIFICATION / STATE.md notes on Vitest pool stability

### Tertiary (LOW confidence)
- Ant Design Segmented-vs-Button interaction judgment for quick-add [ASSUMED]

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — versions and patterns from repo
- Architecture: HIGH — clear file seams; Phase 14 mirror
- Pitfalls: HIGH — verified gaps (no clear-on-change, labels, no summaries) in current source

**Research date:** 2026-07-30  
**Valid until:** 2026-08-30 (stable UI polish; invalidate if MatchingRuleFields heavily refactored)

## RESEARCH COMPLETE
