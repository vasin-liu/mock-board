---
phase: 15
slug: query-header-matchingrulefields-polish
status: approved
shadcn_initialized: false
preset: none
created: 2026-07-30
reviewed_at: 2026-07-30
---

# Phase 15 — UI Design Contract

> Visual and interaction contract for **Query/Header MatchingRuleFields Polish** (QH-01…03).
> **Extends** Phase 3 `03-UI-SPEC.md`, Phase 10 `10-UI-SPEC.md`, and Phase 14 `14-UI-SPEC.md` — **do not redesign** EndpointDrawer shell, branch sidebar, Body tab (tier/asserts/legacy Alert), response-body Segmented/Monaco, fault controls, or help Collapse chrome.
> Scope: compact Query/Header `RuleListFields` rows (placeholder-only Flex), PRESENT/ABSENT value hide+clear, three quick-add presets +「添加条件」, Chinese per-row summaries via `matchSummaries.ts`.
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–14 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** Matcher/engine/API wire changes (D-10); help Collapse / `matchingHelp.ts` ownership (Phase 14 HELP-* — **do not reopen**); Body assert editor; ABSENT quick-add; column legend; IMEX/COMPAT (Phase 16); try-match panel.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — `DeleteOutlined`, `PlusOutlined` (existing); quick-add buttons are text-only (no new icons required) |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Routing / Drawer shell | Unchanged — Drawer **960px**; branch sidebar **240px** + detail `flex: 1`; stack below **768px** |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Changes are confined to `RuleListFields` / `QueryRuleList` / `HeaderRuleList` inside `MatchingRuleFields` and extending `matchSummaries.ts`. Body tab, `MatchingRulesHelp` Collapse, type Select tooltips (`helpOptionRender`), and `buildQueryRules` / `buildHeaderRules` wire semantics remain untouched.

### Discretion resolutions (--auto defaults)

| Area | Decision | Rationale |
|------|----------|-----------|
| Quick-add control | **`Button size="small"`** (default variant, not `link` / not `Segmented`) | Segmented implies exclusive mode, not multi-fire add; small Buttons match dense Form.List footers |
| Quick-add placement | **Row above** dashed「添加条件」 | Clearer hierarchy: presets first, generic add second; `Space wrap` with `marginBottom: sm` (8px) |
| REGEX summary pattern | **Bare pattern** — `正则 ^A` (no extra quotes) | Mirror Phase 14 Body D-06 REGEX style; EXACT always uses `精确 = "…"` |
| Column legend | **None** | Placeholders (参数名 / Header 名, 匹配方式, 期望值/正则表达式) are sufficient; no header row above the list |
| Empty EXACT/REGEX (no value yet) | Verb only — `query.id 精确` / `query.q 正则` | Mirror Body assert empty-value omission of quoted preview |
| Header name casing in summary | Echo form `name` as typed | No normalization; D-10 / no semantic change |

---

## Spacing Scale

**Continuity:** identical to Phase 3–14 (multiples of 4). Phase 15 adjustments for compact Q/H rows:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Icon gaps (unchanged) |
| sm | 8px | Quick-add `Space` bottom margin above「添加条件»; summary top margin under row |
| ctl | 12px | Compact row `Flex` `gap` (keep); section helper `marginBottom` on Q/H (existing) |
| md | 16px | Outer wrapper per Q/H row including summary line (`qh-row-mb`) — align with Phase 14 `assert-row-mb` |
| lg | 24px | Unchanged — section breaks in Drawer |
| help-collapse-mb | sm (8px) | Unchanged — do not restyle Collapse |

| Token (phase-specific) | Value | Usage |
|------------------------|-------|-------|
| qh-row-mb | md (16px) | Outer wrapper per Query/Header rule row (Flex + summary) |
| quick-add-mb | sm (8px) | `Space` containing 精确/存在/正则 → above dashed add button |
| delete-align | none | **Remove** `marginTop: 30` on Q/H delete — `Flex align="center"` (or `start` without label offset) so icon lines up with Inputs |

Exceptions: Phase 14 Body assert delete may still use `marginTop: 30` until a later polish — **this phase only removes it on Query/Header rows**. No other spacing exceptions.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3.

| Role | Size | Weight | Line Height |
|------|------|--------|-------------|
| Body | 14px | 400 | 1.5 | Form inputs, Select options, helpers, summaries |
| Label | 14px | 600 | 1.5 | Section helpers stay Paragraph; **no** per-row Form.Item labels on Q/H |
| Heading | 20px | 600 | 1.4 | Page titles only — unchanged |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Section helper (Query/Header) | `Typography.Paragraph type="secondary"` — Body 14px / 400 / 1.5; `marginBottom: ctl` (12px) — copy unchanged |
| Q/H row summary | `Typography.Text type="secondary"` — 14px / 400; incomplete name uses same muted style |
| Empty state | `Typography.Text type="secondary"` — 14px / 400 |
| Quick-add buttons | AntD `size="small"` default font (≤14px) |
| Type Select options | Unchanged shortLabels from `matchingHelp.ts` (`精确值` · `正则` · `存在` · `不存在`) — **summary verbs differ** (`精确` not `精确值`) |
| Help Collapse | Unchanged Phase 14 — do not modify |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–14.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Drawer, Form surfaces |
| Accent (10%) | `#1677ff` (`colorPrimary`) | See reserved-for list |
| Destructive | `#ff4d4f` (`colorError`) | Row delete icon, inline validation errors |

Accent reserved for: primary CTA `保存`; active nav; focused control border; Tabs ink bar; Body「转换为路径断言」(Phase 14). Accent is **not** used for Q/H summaries, quick-add buttons (default/`default` size small), empty-state text, or delete icons.

Quick-add buttons: AntD default (neutral) `Button` — not `type="primary"`, not `type="dashed"` (dashed reserved for「添加条件」).

---

## Copywriting Contract

Language: **Simplified Chinese**. Enum wire values (`EXACT`, `PRESENT`, …) stay English on the wire; Select shortLabels and summaries use locked Chinese below.

### Primary CTA & global states

| Element | Copy |
|---------|------|
| Primary CTA (unchanged) | `保存` (Drawer footer) |
| Empty state — page-level | This phase adds no new page-level empty states |
| Error — save validation (generic) | `请检查表单中的匹配规则` (unchanged) |
| Error — name required | `请输入参数名` (Query) / `请输入Header 名` (Header) — keep existing `请输入${nameLabel}` pattern |
| Error — value required (when visible) | `请输入值` |
| Destructive — remove condition row | No confirm — immediate remove; icon `aria-label` `删除条件` |

### Help Collapse (continuity — do not reopen)

| Element | Spec |
|---------|------|
| Collapse label | `匹配规则说明` — unchanged |
| Ownership | `matchingHelp.ts` + `MatchingRulesHelp` — **no edits for summaries or quick-add copy** |
| Tooltips on type Select | Unchanged Phase 14 HELP-02 |

### Query tab (QH-01…03)

| Element | Copy |
|---------|------|
| Section helper | `已添加的条件之间为「且」关系；未配置 Query 条件时不按 Query 过滤` — **unchanged** |
| Empty state | `未添加 Query 条件 — 使用上方快捷添加或「添加条件」` |
| Add row CTA | `添加条件` (dashed, block) — default row `type` initialValue `EXACT` |
| Quick-add | `精确` · `存在` · `正则` |
| Placeholders (no labels) | name: `参数名` · type Select: `匹配方式` · value EXACT: `期望值` · value REGEX: `正则表达式` |
| Match type options (Select) | `精确值` · `正则` · `存在` · `不存在` — from `matchingHelp` shortLabel (**unchanged**) |

### Header tab (QH-01…03)

| Element | Copy |
|---------|------|
| Section helper | `已添加的条件之间为「且」关系；Header 名匹配不区分大小写` — **unchanged** |
| Empty state | `未添加 Header 条件 — 使用上方快捷添加或「添加条件」` |
| Add row CTA | `添加条件` |
| Quick-add | Same three: `精确` · `存在` · `正则` |
| Name placeholder | `Header 名` |
| Type / value placeholders | Same as Query |

### Quick-add → form row mapping (QH-02, D-05/D-06)

| Button label | `add({ … })` payload | Value field after add |
|--------------|----------------------|------------------------|
| `精确` | `{ type: 'EXACT' }` | Shown; empty; placeholder `期望值` |
| `存在` | `{ type: 'PRESENT' }` | Hidden |
| `正则` | `{ type: 'REGEX' }` | Shown; empty; placeholder `正则表达式` |
| `添加条件` | `add()` (no args) | Relies on type `initialValue="EXACT"` — same as today |

**No** ABSENT quick-add. ABSENT remains available only via type Select (`不存在`).

### Per-row Chinese summaries (QH-03, D-07)

Rendered via `summarizeQueryRule` / `summarizeHeaderRule` from `matchSummaries.ts` — **text node only**, no HTML / no `dangerouslySetInnerHTML`.

| Condition | Summary format | Example |
|-----------|----------------|---------|
| Blank / whitespace name | `（请填写名称）` | muted secondary |
| EXACT + value | `{scope}.{name} 精确 = "{preview}"` | `query.id 精确 = "42"` |
| EXACT, value empty | `{scope}.{name} 精确` | omit `=` and quotes |
| REGEX + value | `{scope}.{name} 正则 {preview}` | `query.q 正则 ^A` — **bare** pattern, no quotes |
| REGEX, value empty | `{scope}.{name} 正则` | |
| PRESENT | `{scope}.{name} 存在` | `header.Authorization 存在` |
| ABSENT | `{scope}.{name} 不存在` | `query.debug 不存在` |

| Scope | Prefix |
|-------|--------|
| Query | `query.` |
| Header | `header.` |

**Locked verbs** — do not use Select shortLabels or Body EQ verbs in Q/H summaries:

| Wire type | Summary verb |
|-----------|--------------|
| EXACT | `精确` (not `精确值`) |
| REGEX | `正则` |
| PRESENT | `存在` |
| ABSENT | `不存在` |

Value preview truncation: reuse `truncatePreview` (24-char default, same as Body).

### Save feedback

| Case | Copy / behavior |
|------|-----------------|
| Client — name blank | Existing required rule; row not saved usefully |
| Client — EXACT/REGEX value blank when field visible | `请输入值` |
| Mapper | `buildQueryRules` / `buildHeaderRules` unchanged — omit `value` when `!needsValueField` |
| Success | Unchanged Phase 3 save success toasts |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Matching tabs | `Tabs` (unchanged) | Keys: `query` / `header` / `body` |
| Help panel | `Collapse` (unchanged) | Top of each tab — **do not modify** |
| Q/H list | `Form.List` | `queryRules` / `headerRules` |
| Compact row | `Flex` `gap={12}` `align="center"` | name Input · type Select 140px · value Input? · delete |
| Row summary | `Typography.Text type="secondary"` | Below Flex, inside outer wrapper |
| Quick-add group | `Space wrap` + 3× `Button size="small"` | Above dashed add; `data-testid` required |
| Add condition | `Button type="dashed" block` | `PlusOutlined` + `添加条件` |
| Type Select | `Select` + `optionRender={helpOptionRender}` | Unchanged tooltips |
| Delete | `Button type="text" danger` | No `marginTop: 30` on Q/H |

### data-testid contract (RTL)

| Control | Query list | Header list |
|---------|------------|-------------|
| Quick exact | `queryRules-quick-exact` | `headerRules-quick-exact` |
| Quick present | `queryRules-quick-present` | `headerRules-quick-present` |
| Quick regex | `queryRules-quick-regex` | `headerRules-quick-regex` |

Pattern: `${listKey}-quick-{exact|present|regex}` where `listKey` is `queryRules` | `headerRules`.

### New / modified files

| File | Action |
|------|--------|
| `mock-board-ui/src/matching/matchSummaries.ts` | **Extend** — `summarizeQueryRule` / `summarizeHeaderRule` (or parameterized helper) |
| `mock-board-ui/src/matching/matchSummaries.test.ts` | **Extend** — QH-03 locked examples |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | **Edit** — compact labels off, clear-on-type, quick-add, summary under row |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | **Extend** — D-09 behaviors |
| `mock-board-ui/src/matching/matchingHelp.ts` | **Do not modify** for this phase |
| `mock-board-ui/src/api/endpoints.ts` | **Do not change** wire types (D-10) |

---

## Layout & Structure

### Query / Header tab content order (unchanged shell)

```
┌─────────────────────────────────────────────┐
│ Collapse「匹配规则说明」(collapsed) — NO EDIT │
├─────────────────────────────────────────────┤
│ Section helper Paragraph (secondary)        │
├─────────────────────────────────────────────┤
│ [rows] Form.List compact Flex + summary     │
│ [empty] Typography.Text empty-state         │
├─────────────────────────────────────────────┤
│ Space: [精确] [存在] [正则]   ← size=small  │
│ Button dashed block「添加条件」             │
└─────────────────────────────────────────────┘
```

**No** column legend row above the list.

### Compact rule row layout (QH-01)

```
┌──────────────────────────────────────────────────────────────────┐
│ Flex gap=12 align=center                                         │
│  [name Input flex:1] [type Select 140px] [value Input flex:1?] [🗑]│
│  NO Form.Item labels; placeholders only; delete NO marginTop:30  │
├──────────────────────────────────────────────────────────────────┤
│ Typography.Text type="secondary" marginTop=sm                    │
│  query.id 精确 = "42"                                            │
└──────────────────────────────────────────────────────────────────┘
│ marginBottom: qh-row-mb (16px) on outer wrapper                   │
```

| Field | Width | Notes |
|-------|-------|-------|
| Name `Input` | `flex: 1` | placeholder = `参数名` or `Header 名`; `aria-label` same as placeholder |
| Type `Select` | `140px` | placeholder `匹配方式` if needed; options unchanged |
| Value `Input` | `flex: 1` | hidden when type ∈ {PRESENT, ABSENT}; placeholder EXACT→`期望值`, REGEX→`正则表达式`; `aria-label` mirrors placeholder |
| Delete | fixed | `type="text" danger`; vertically aligned with inputs |

---

## Interaction Rules

### Compact chrome (D-01)

| Rule | Spec |
|------|------|
| Labels | Remove `label` from name / type / value `Form.Item`s on Q/H rows |
| Placeholders | As copywriting table |
| Delete offset | Remove `style={{ marginTop: 30 }}` on Q/H delete only |
| Table / cards | Forbidden |

### Value visibility + clear (D-03, D-04)

| Type | Value field | On type change |
|------|-------------|----------------|
| EXACT, REGEX | **Shown**; `rules={[{ required: true, message: '请输入值' }]}` | — |
| PRESENT, ABSENT | **Hidden** | `setFieldValue([...listName, field.name, 'value'], undefined)` when `!needsValueField(nextType)` |

Mirror Body assert `Select.onChange` clear pattern. Keep exporting `needsValueField`.

### Quick-add (D-05, D-06)

| Event | Behavior |
|-------|----------|
| Click `精确` / `存在` / `正则` | `add({ type })` with matching wire type; name/value empty |
| Click `添加条件` | `add()` — type defaults to EXACT via `initialValue` |
| `disabled={true}` on list | All four controls disabled |
| Default branch (`MatchingRuleFields` disabled) | Unchanged static copy — no quick-add, no lists |

### Summaries (D-07, D-08)

| State | Spec |
|-------|------|
| Placement | Under each row, not aggregate footer |
| Update | `Form.Item noStyle shouldUpdate` reading row name/type/value |
| Module | `matchSummaries.ts` only — never `matchingHelp.ts` |

### Default branch

When `disabled={true}` on `MatchingRuleFields`: show unchanged static copy — **no** Collapse changes, **no** Q/H polish UI.

---

## Form Field Mapping (unchanged wire — D-10)

| Concept | API (JSON) | Form path (under `responses[n]`) | Notes |
|---------|------------|----------------------------------|-------|
| Query rows | `queryRules[]` | `queryRules[]` | `{ name, type, value? }` |
| Header rows | `headerRules[]` | `headerRules[]` | same |
| Types | `EXACT` \| `REGEX` \| `PRESENT` \| `ABSENT` | same | No new types |

**Save:** existing `buildQueryRules` / `buildHeaderRules` — omit `value` when `!needsValueField`; **do not** change mapper semantics.

**Load:** unchanged.

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Name / value Inputs | `aria-label` equal to placeholder (labels removed) |
| Delete buttons | `aria-label="删除条件"` |
| Quick-add | Prefer `data-testid` for tests; visible Chinese label is the accessible name |
| Type Select | Keep keyboard operable; tooltips must not trap focus (Phase 14) |
| Summaries | Plain text after row fields for screen readers |

**RTL note:** Prefer `getByPlaceholderText` / `data-testid` over `getByLabelText` after dropping Form.Item labels. Scope quick-add with testids to avoid collision with Select option text「存在」.

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |

---

## Checker Sign-Off

- [ ] Dimension 1 Copywriting: PASS
- [ ] Dimension 2 Visuals: PASS
- [ ] Dimension 3 Color: PASS
- [ ] Dimension 4 Typography: PASS
- [ ] Dimension 5 Spacing: PASS
- [ ] Dimension 6 Registry Safety: PASS

**Approval:** pending

---

## UI-SPEC COMPLETE
