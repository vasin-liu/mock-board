---
phase: 14
slug: body-assert-ui-in-editor-help
status: approved
shadcn_initialized: false
preset: none
created: 2026-07-30
reviewed_at: 2026-07-30
---

# Phase 14 — UI Design Contract

> Visual and interaction contract for **Body Assert UI + In-Editor Help** (BODY-01…03, HELP-01…02).
> **Extends** Phase 3 `03-UI-SPEC.md` and Phase 10 `10-UI-SPEC.md` — **do not redesign** EndpointDrawer shell, branch sidebar, response-body Segmented/Monaco, or fault controls.
> Scope: two-tier Body tab (Whole vs Path asserts), assert `Form.List`, Chinese per-row summaries, legacy `JSON_PATH` convert Alert, per-tab Collapse「匹配规则说明」, op/type tooltips from `matchingHelp.ts`.
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–10 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** Query/Header compact rows + quick-add (Phase 15); IMEX/COMPAT closeout (Phase 16); engine/op-matrix changes (Phase 13 locked); Monaco for EQ JSON; try-match panel.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — `DeleteOutlined`, `PlusOutlined`, `InfoCircleOutlined` (legacy Alert optional) |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Routing / Drawer shell | Unchanged — Drawer **960px**; branch sidebar **240px** + detail `flex: 1`; stack below **768px** |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Changes are confined to `MatchingRuleFields` (Query / Header / Body tabs inside branch **匹配条件**) and supporting modules. Response configuration, fault injection, and body-mode Segmented for **响应体类型** remain untouched.

### Discretion resolutions (--auto defaults)

| Area | Decision | Rationale |
|------|----------|-----------|
| D-01 top switch component | **`Segmented`** (two options) | Matches `EndpointDrawer` `responseBodyMode` Segmented precedent |
| Assert summary placement | **Below each row** (`Typography.Text type="secondary"`) | Scannable in dense Form.List; does not widen path column |
| Legacy convert Alert type | **`Alert type="info"` `showIcon`** | Informational migration hint, not a destructive warning |
| EQ JSON helper placement | **`Form.Item` `extra`** on value field when op is `EQ` | Standard AntD pattern; only visible when field is shown |
| Server `ASSERT_VALIDATION` field errors | **Toast/message only** for Phase 14 | No new ProblemDetail→field mapper required; optional follow-up |

---

## Spacing Scale

**Continuity:** identical to Phase 3–10 (multiples of 4). Additional tokens for this phase:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Collapse inner padding (`padding: '0 4px'` — mirror cheat sheets) |
| sm | 8px | Segmented ↔ clear link gap; Alert bottom margin; summary top margin under assert row |
| ctl | 12px | Assert row `Flex` `gap`; Query/Header row gutter (unchanged) |
| md | 16px | Tab panel: Collapse ↔ tier Segmented; Segmented ↔ whole-body fields; section helper `marginBottom` |
| lg | 24px | Unchanged — section breaks in Drawer |
| help-collapse-mb | sm (8px) | `Collapse` `style={{ marginBottom: 8 }}` — mirror `ScriptApiCheatSheet` |
| assert-row-mb | md (16px) | Wrapper per assert row including summary line |
| legacy-alert-mb | md (16px) | Below legacy Alert, above whole-body value fields |

Exceptions: delete icon `marginTop: 30` on Query/Header/assert rows (align with label baseline) — unchanged from Phase 3.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3.

| Role | Size | Weight | Line Height |
|------|------|--------|-------------|
| Body | 14px | 400 | 1.5 | Form labels, inputs, Select options, help Collapse body |
| Label | 14px | 600 | 1.5 | `Form.Item` labels, Collapse section headings inside help |
| Heading | 20px | 600 | 1.4 | Page titles only — unchanged |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Section helper (Query/Header/Body) | `Typography.Paragraph type="secondary"` — Body 14px / 400 / 1.5; `marginBottom: md` (16px) on Body tab |
| Assert row summary | `Typography.Text type="secondary"` — 14px / 400; incomplete path uses same style (muted placeholder) |
| Help Collapse inner content | `fontSize: 13` wrapper div — mirror `ScriptApiCheatSheet`; subsection titles `Paragraph strong` |
| Tooltip body | AntD default 14px; multiline via `\n` in `title` string |
| Path / JSONPath / regex values | `fontFamilyCode` where inline `code` snippets appear in help |
| Legacy Alert description | AntD Alert default 14px |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–10.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Drawer, Form surfaces |
| Accent (10%) | `#1677ff` (`colorPrimary`) | See reserved-for list |
| Destructive | `#ff4d4f` (`colorError`) | Row delete icon, inline validation errors |
| Info | `#1677ff` (`colorInfo`) | Legacy convert `Alert type="info"` icon/border |

Accent reserved for: primary CTA `保存`; active nav; focused control border; Tabs ink bar; **「转换为路径断言」** button (`type="primary"`); Segmented active segment indicator. Accent is **not** used for assert summaries, help Collapse labels, or delete icons.

---

## Copywriting Contract

Language: **Simplified Chinese**. Enum wire values (`JSON_ASSERT`, `EXISTS`), JSONPath examples, and HTTP facts stay English/canonical where they name protocol or API facts.

### Primary CTA & global states

| Element | Copy |
|---------|------|
| Primary CTA (unchanged) | `保存` (Drawer footer) |
| Empty state — new surfaces | This phase adds no new page-level empty states |
| Error — save validation (generic) | `请检查表单中的匹配规则` |
| Error — path_assert tier, zero rows on save | `路径断言模式下至少添加一条有效断言（路径不能为空）` |
| Destructive — remove assert/condition row | No confirm — immediate remove; icon `aria-label` `删除条件` (assert rows reuse same label) |

### Per-tab Collapse help (HELP-01, D-10)

| Element | Copy |
|---------|------|
| Collapse label (Query / Header / Body) | `匹配规则说明` |
| Default state | **Collapsed** — no first-visit auto-expand |
| `data-testid` | `matching-rules-help-query` · `matching-rules-help-header` · `matching-rules-help-body` |

Help **body copy** lives in `matchingHelp.ts` (`getQueryTabHelp()`, `getHeaderTabHelp()`, `getBodyTabHelp()` or equivalent). UI-SPEC requires these **topics** be present (exact prose in module, not JSX):

**Query tab help must cover:** AND semantics across rows; dimension ignored when no rows; match type meanings (exact / regex / present / absent); pointer to type Select tooltips.

**Header tab help must cover:** AND semantics; case-insensitive header name matching; dimension ignored when no rows; type meanings; pointer to tooltips.

**Body tab help must cover:** Whole body vs Path asserts; AND across assert rows; multipart not supported; legacy `JSON_PATH` vs `EXISTS` vs `NOT_EMPTY` distinction; max **32** asserts and REGEX **512** char limit (informational); pointer to op tooltips.

### Query tab (existing + HELP-02 tooltips)

Unchanged section copy from Phase 3 unless noted:

| Element | Copy |
|---------|------|
| Section helper | `已添加的条件之间为「且」关系；未配置 Query 条件时不按 Query 过滤` |
| Empty state | `未添加 Query 条件 — 点击「添加条件」` |
| Add row CTA | `添加条件` |
| Row fields | `参数名` · `匹配方式` · `值` |
| Match type options | `精确值` · `正则` · `存在` · `不存在` |
| Value placeholder (exact) | `期望值` |
| Value placeholder (regex) | `正则表达式` |

Each match type option shows Tooltip from `matchingHelp.ts`: **definition + ✓ positive + ✗ negative** (one line each).

### Header tab (existing + HELP-02 tooltips)

| Element | Copy |
|---------|------|
| Section helper | `已添加的条件之间为「且」关系；Header 名匹配不区分大小写` |
| Empty state | `未添加 Header 条件 — 点击「添加条件」` |
| Add row CTA | `添加条件` |
| Row field label (name) | `Header 名` |

Same Tooltip pattern as Query types.

### Body tab — tier switch (BODY-01, D-01/D-02)

| Element | Copy |
|---------|------|
| Section helper | `未配置 Body 条件时不按 Body 过滤；multipart 请求不支持 Body 匹配` |
| Tier label | `Body 匹配方式` |
| Segmented — whole | `整段 Body` → form `bodyTier='whole'` |
| Segmented — path | `路径断言` → form `bodyTier='path_assert'` |
| Clear link (visible when `bodyTier` is set) | `清除 Body 条件` → sets `bodyTier=''`, clears `bodyMode`, `bodyValue`, `bodyAsserts` |
| Segmented `aria-label` | `Body 匹配方式` |
| `data-testid` | `body-tier-segmented` |

When `bodyTier === ''`: Segmented has **no selection** (`value={undefined}`); only section helper + clear link hidden.

### Body tab — whole tier (D-01, D-09)

| Element | Copy |
|---------|------|
| Type field label | `匹配方式` |
| Placeholder | `请选择匹配方式` |
| Option — JSON equal | `JSON 完全相等` |
| Option — JSON subset | `JSON 子集/包含结构` |
| Option — legacy JSONPath | **`(旧) JSONPath 路径非空`** → wire `JSON_PATH` |
| Option — contains | `包含子串` |
| Option — regex | `正则` |
| Option — empty body | `匹配空 Body` |
| JSON subset helper | `请求 JSON 包含以下结构即命中（忽略 key 顺序）` |
| JSON value label | `期望 JSON` |
| JSON placeholder | `{"status":"ok"}` |
| JSONPath label | `JSONPath 表达式` |
| JSONPath placeholder | `$.data.id` |
| Contains label | `包含子串` |
| Contains placeholder | `要匹配的文本` |
| Regex label | `正则表达式` |
| Regex placeholder | `^error.*` |
| Validation — JSON | `JSON 格式无效` |
| Validation — regex length | `正则表达式不能超过 512 字符` |

### Body tab — legacy convert (BODY-03, D-08/D-09)

Visible when `bodyTier === 'whole'` AND `bodyMode === 'JSON_PATH'`.

| Element | Copy |
|---------|------|
| Alert message | `(旧) 路径非空` |
| Alert description | `当前规则使用旧版 JSONPath 语义：路径解析结果为非 null 且非空字符串/集合/对象时命中。与「存在」「非空」断言含义不同。` |
| Convert button | `转换为路径断言` |
| Convert button type | `primary` |
| Post-convert (implicit) | Tier → `路径断言`; one assert `{ path: <previous JSONPath>, op: NOT_EMPTY }`; whole-body fields cleared |

**Do not** auto-convert on load. User reverses via Drawer **取消**.

### Body tab — path assert list (BODY-01, D-03/D-04/D-05)

| Element | Copy |
|---------|------|
| Empty state | `未添加路径断言 — 点击添加` |
| Add row CTA | `添加断言` |
| Row fields | `路径` · `操作符` · `值` (conditional) · delete icon |
| Path label | `路径` |
| Path placeholder | `$.user.id` |
| Path validation | `请输入 JSONPath 路径` |
| Op label | `操作符` |
| Op options (Select label → wire op) | `存在`→EXISTS · `不存在`→NOT_EXISTS · `为空`→EMPTY · `非空`→NOT_EMPTY · `等于`→EQ · `包含`→CONTAINS · `正则`→REGEX |
| Value label | `值` |
| Value validation (when visible) | `请输入值` |
| EQ placeholder | `"u1"`、`42`、`true`、`{"a":1}` |
| EQ `extra` helper | `JSON 文本片段：字符串需带引号，如 "u1" 表示字符串 u1（非裸 u1）` |
| CONTAINS placeholder | `要匹配的子串` |
| REGEX placeholder | `正则表达式（部分匹配）` |
| REGEX max validation | `正则表达式不能超过 512 字符` |
| Default new row | `path=""`, `op=EXISTS`, no value |
| AND semantics note | Covered in Collapse help — **not** repeated as always-visible paragraph beyond existing patterns |

### Assert row Chinese summaries (BODY-02, D-06/D-07)

Rendered via `summarizeBodyAssert()` from `matchSummaries.ts` — **text node only**, no HTML.

| Condition | Summary format | Example |
|-----------|------------------|---------|
| Blank path | `（请填写路径）` | muted secondary |
| EXISTS | `{path} 存在` | `$.items 存在` |
| NOT_EXISTS | `{path} 不存在` | `$.missing 不存在` |
| EMPTY | `{path} 为空` | `$.items 为空` |
| NOT_EMPTY | `{path} 非空` | `$.user.id 非空` |
| EQ + value | `{path} 等于 "{preview}"` | `$.user.id 等于 "u1"` — preview truncated 24 chars |
| CONTAINS + value | `{path} 包含 "{preview}"` | `$.name 包含 "foo"` |
| REGEX + value | `{path} 正则 {preview}` | `$.name 正则 ^A` — no extra quotes on pattern |
| EQ/CONTAINS/REGEX, value empty | `{path} {verb}` only | omits value preview until filled |

**Locked verbs** — do not use synonyms elsewhere.

### Tooltip contract (HELP-02, D-11/D-12)

Source: **`mock-board-ui/src/matching/matchingHelp.ts`** only.

Each entry shape:

```typescript
{
  shortLabel?: string      // Select display
  definition: string       // one sentence
  positive: string         // ✓ example
  negative: string         // ✗ example
}
```

Tooltip `title` format (multiline string):

```
{definition}
✓ {positive}
✗ {negative}
```

**Critical callouts** (must appear in relevant op help, sourced from `BodyMatcherTest`):

| Op / topic | Required callout |
|------------|------------------|
| REGEX | Uses **find** (partial match), not full `matches()` |
| EMPTY | Only `[]`, `{}`, `""` count as empty |
| EXISTS | Empty collections/strings **still exist**; `null` does not |
| NOT_EMPTY | Closest to legacy JSON_PATH non-empty semantics |
| Legacy JSON_PATH | Differs from EXISTS on `{}`/`[]`/`""` |
| EQ | String equality requires JSON text with quotes, e.g. `"\"u1\""` on wire |

Vitest must assert every `JsonAssertOp` and every Query/Header match type has an entry (enum key sync).

### Save feedback (assert-specific)

| Case | Copy / behavior |
|------|-----------------|
| Client — path blank in saved row | Row excluded from payload if path trim empty; if all rows blank → treat as no bodyRule or block save with path_assert message above |
| Server — ASSERT_VALIDATION | Show server `detail` via `message.error` when present; field-level mapping optional |
| Success | Unchanged Phase 3 save success toasts |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Matching tabs | `Tabs` (unchanged) | Keys: `query` / `header` / `body` inside branch matching section |
| Help panel | `Collapse` `ghost` `size="small"` | Top of **each** tab content, before rule fields; mirror `ScriptApiCheatSheet` |
| Body tier switch | `Segmented` | Two options; `block` optional; `data-testid="body-tier-segmented"` |
| Clear body | `Button type="link"` | Below Segmented when tier active |
| Whole-body type | `Select` | No `JSON_ASSERT` option — whole modes only |
| Legacy banner | `Alert type="info" showIcon` + `Button type="primary"` | Only whole + `JSON_PATH` |
| Assert list | `Form.List` + `Flex` row | path `Input` · op `Select` · value `Input`? · delete `Button type="text" danger` |
| Assert summary | `Typography.Text type="secondary"` | Below row wrapper |
| Op/type tooltips | `Tooltip` wrapping Select option label or `optionRender` | Copy from `matchingHelp.ts` |
| Query/Header lists | unchanged structure | Add tooltips to type Select options only |
| Disabled default branch | `Typography.Text type="secondary"` | Unchanged copy |

### New / modified files

| File | Action |
|------|--------|
| `mock-board-ui/src/matching/matchingHelp.ts` | **Create** — all help + tooltip copy |
| `mock-board-ui/src/matching/matchSummaries.ts` | **Create** — `summarizeBodyAssert`, truncate helper |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | **Major refactor** — tier, asserts, help, tooltips |
| `mock-board-ui/src/components/MatchingRulesHelp.tsx` | **Optional extract** — shared Collapse wrapper |
| `mock-board-ui/src/api/endpoints.ts` | Extend types (`JSON_ASSERT`, `JsonAssertOp`, `BodyAssert`, `asserts[]`) |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | Extend load/save for `bodyTier`, `bodyAsserts` |

---

## Layout & Structure

### Tab content order (each of Query / Header / Body)

```
┌─────────────────────────────────────────────┐
│ Collapse「匹配规则说明」(collapsed)          │
├─────────────────────────────────────────────┤
│ Section helper Paragraph (secondary)        │
├─────────────────────────────────────────────┤
│ [Body only] Segmented 整段 Body | 路径断言   │
│ [Body only] Link「清除 Body 条件」           │
├─────────────────────────────────────────────┤
│ [Body whole] Select 匹配方式 + conditional   │
│ [Body whole] Alert (legacy JSON_PATH only)  │
│ [Body path]  Form.List assert rows          │
│               each: Flex row + summary below │
│ [Body path]  Button dashed「添加断言」       │
├─────────────────────────────────────────────┤
│ [Query/Header] Form.List (unchanged layout) │
└─────────────────────────────────────────────┘
```

### Assert row layout

```
┌──────────────────────────────────────────────────────────────────┐
│ Flex gap=12 align=start marginBottom=0 (fields row)              │
│  [路径 Input flex:1] [操作符 Select 140px] [值 Input flex:1?] [🗑] │
│  delete icon marginTop: 30                                       │
├──────────────────────────────────────────────────────────────────┤
│ Typography.Text type="secondary" marginTop=sm                    │
│  $.user.id 等于 "u1"                                             │
└──────────────────────────────────────────────────────────────────┘
│ marginBottom: assert-row-mb (16px) on outer wrapper               │
```

| Field | Width | Notes |
|-------|-------|-------|
| Path `Input` | `flex: 1` | min-width 120px |
| Op `Select` | `140px` | same as Query/Header type Select |
| Value `Input` | `flex: 1` | hidden when op ∈ {EXISTS, NOT_EXISTS, EMPTY, NOT_EMPTY} |
| Delete | fixed | `type="text" danger` |

---

## Interaction Rules

### Body tier switch (D-01, D-02)

| Event | Behavior |
|-------|----------|
| Select **整段 Body** | Set `bodyTier='whole'`; **clear** `bodyAsserts` array |
| Select **路径断言** | Set `bodyTier='path_assert'`; **clear** `bodyMode`, `bodyValue` |
| Click **清除 Body 条件** | Set `bodyTier=''`; clear all body fields |
| Save with `bodyTier=''` | Omit `bodyRule` from payload (unchanged semantics) |
| Save with `path_assert` | Payload `{ type: 'JSON_ASSERT', asserts: [...] }` only — no `value`/`semanticMode` |

### Assert row value visibility (D-04)

| Op | Value field |
|----|-------------|
| EXISTS, NOT_EXISTS, EMPTY, NOT_EMPTY | **Hidden**; clear stored value on op change |
| EQ, CONTAINS, REGEX | **Shown**; `required` client rule |

Mirror Query/Header `needsValueField` / `shouldUpdate` pattern. Export `needsAssertValueField(op)` from `MatchingRuleFields.tsx`.

### Legacy convert (D-08, D-09)

| Event | Behavior |
|-------|----------|
| Load endpoint with `JSON_PATH` | Show whole tier + legacy Alert; **no** auto-convert |
| Click **转换为路径断言** | `bodyTier='path_assert'`; `bodyAsserts=[{ path: <saved JSONPath>, op: 'NOT_EMPTY' }]`; clear whole fields |
| User cancel Drawer | Revert all form state |

### Help Collapse (HELP-01)

| State | Spec |
|-------|------|
| Initial | Collapsed |
| Expand | Click header; content scrolls within tab panel |
| Persistence | No localStorage — resets on remount |

### Tooltips (HELP-02)

| State | Spec |
|-------|------|
| Hover/focus on Select option | Show Tooltip with definition + examples |
| Keyboard | Option must remain selectable; if Tooltip breaks a11y, fallback to `title` on option |

### Default branch

When `disabled={true}` on `MatchingRuleFields`: show unchanged static copy — **no** Collapse, **no** assert UI.

---

## Form Field Mapping (D-13)

| Concept | API (JSON) | Form path (under `responses[n]`) | Notes |
|---------|------------|----------------------------------|-------|
| Body tier | derived | `bodyTier` | `''` \| `'whole'` \| `'path_assert'` — not on wire |
| Whole match type | `bodyRule.type` | `bodyMode` | Excludes `JSON_ASSERT` |
| Whole value | `bodyRule.value` | `bodyValue` | |
| Assert rows | `bodyRule.asserts[]` | `bodyAsserts[]` | `{ path, op, value? }` |
| Path assert type | `bodyRule.type = JSON_ASSERT` | implied by `bodyTier='path_assert'` | |

**Load mapping:**

| API | Form |
|-----|------|
| no `bodyRule` | all body fields empty |
| `JSON_ASSERT` | `bodyTier='path_assert'`, `bodyAsserts=asserts` |
| other types | `bodyTier='whole'`, existing `bodyRuleToForm` logic |

**Save mapping:** `buildBodyRule(bodyTier, bodyMode, bodyValue, bodyAsserts)` → `BodyRule | undefined`.

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Segmented | `aria-label="Body 匹配方式"` |
| Delete buttons | `aria-label="删除条件"` |
| Collapse | AntD built-in keyboard expand/collapse |
| Tooltips | Do not trap focus; Select remains operable via keyboard |
| Summaries | Rendered as text; screen readers read after row fields |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** approved (2026-07-30)

---

## UI-SPEC COMPLETE
