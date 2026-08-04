---
phase: 19
slug: or-assert-groups
status: approved
shadcn_initialized: false
preset: none
created: 2026-08-03
---

# Phase 19 — UI Design Contract

> Visual and interaction contract for **JSON_ASSERT OR assert groups** in Body MatchingRuleFields (OR-03).
> Adds nested **assert-group** chrome (add/remove groups and rows) with locked **组内且、组间或** copy; aligns Chinese summaries with call-log / try-match attribution (`&&` / `||` joiners on the wire, Chinese **且** / **或** in UI).
> **Does not** redesign EndpointDrawer tabs (Phase 17), TryMatchPanel layout (Phase 18), Query/Header lists, whole-body tier, or legacy JSON_PATH convert. Tokens continue Phase 3–18 (Ant Design 6.4.x default light, Simplified Chinese). **Zero new npm deps** (D-12/D-16).

**Locked decisions:** `19-CONTEXT.md` D-01…D-16; attribution D-08/D-09 flows through existing `AttributionPayload` — try-match **displays** `||` in body rule strings without panel chrome changes.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — existing only (`PlusOutlined`, `DeleteOutlined`); no new packages |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Host chrome | MatchingRuleFields under EndpointDrawer **匹配** tab — compose only; Drawer 960px / studio Tabs unchanged |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Phase 19 edits **Body path-assert tier only** inside `MatchingRuleFields` (+ `matchingHelp`, `matchSummaries`, mappers, `api/endpoints.ts` type). Query/Header tabs, body tier Segmented, whole-body modes, `MatchingRulesHelp` shell, and EndpointDrawer IA stay as shipped in Phases 14–17.

### Discretion resolutions (--auto)

| Area | Decision | Rationale |
|------|----------|-----------|
| Group card title | **`断言组 {n}（组内且）`** — 1-based `{n}` in visible chrome | D-10; satisfies 组内且 in chrome |
| Add group CTA | **`添加 OR 组`** — dashed block Button below last group | CONTEXT discretion; OR explicit in label |
| Inter-group separator | Centered secondary **`或`** between group Cards (not inside Card) | Makes 组间或 visible without cluttering card title |
| Path-assert intro line | Secondary paragraph: **`同组内多条断言为「且」；不同组之间为「或」（组内且、组间或）。`** | Locked vocabulary verbatim in visible chrome |
| Delete group | Card `extra`: text danger **`删除组`** when **≥2 groups**; hidden when only one group | Prevents zero-group dead state; no Modal confirm (parity with row delete) |
| Group-level summary | Below each group’s rows: join row summaries with **` 且 `** (Chinese); between groups optional compact line with **` 或 `** | Aligns with D-08 attribution mental model |
| Cap hints | Reuse help + inline secondary when at limits | D-04 — 8 groups / 32 total rows |

---

## Spacing Scale

**Continuity:** multiples of 4; Phase 3–18 scale. Phase 19 group chrome adds:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Icon gaps on delete row/group |
| sm | 8px | Assert row internal gaps; OR divider vertical margin; Card `size="small"` body padding rhythm |
| md | 16px | Gap between assert rows within a group; group Card `marginBottom`; intro paragraph `marginBottom` |
| lg | 24px | Gap between OR group Cards (includes OR divider band) |
| xl | 32px | Reserved — unused |
| 2xl | 48px | Reserved — unused |
| 3xl | 64px | Reserved — unused |
| or-divider-my | sm (8px) | Vertical margin around inter-group **`或`** label |
| group-card-mb | lg (24px) | Space after each group Card before next OR divider |

Exceptions: none. Do **not** introduce 10/12px layout gaps. Reuse existing assert-row `marginBottom: 16` (md) inside groups.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3 / 17 / 18.

| Role | Size | Weight | Line Height | Phase 19 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Assert fields, row summaries, intro/helper paragraphs, OR divider label |
| Label | 14px | 600 | 1.5 | Form labels (路径 / 操作符 / 值); group Card title |
| Heading | 20px | 600 | 1.4 | Drawer title only — **unchanged** |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Group Card title | Label 14px / 600 — `断言组 {n}（组内且）` |
| Path-assert intro | `Typography.Paragraph type="secondary"` — Body 14px / 400; must include **组内且、组间或** |
| Inter-group OR label | `Typography.Text type="secondary"` centered — Body 14px / 400, text **`或`** |
| Per-row summary | Unchanged secondary Text — `summarizeBodyAssert` |
| Group aggregate summary | Secondary Text — rows joined with **` 且 `** |
| Help Collapse body | Existing 13px help shell — update copy only |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–18.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Group Cards, Form fields |
| Accent (10%) | `#1677ff` (`colorPrimary`) | Legacy JSON_PATH convert (unchanged); focus rings; **not** used for add-group/add-row dashed buttons |
| Destructive | `#ff4d4f` (`colorError`) | Delete row icon button; **`删除组`** link in Card extra |
| Warning | `#faad14` (`colorWarning`) | Unchanged — not used in assert groups |

**Accent reserved for (only):**
1. Focus rings on assert field controls
2. Existing **转换为路径断言** primary on legacy Alert (unchanged whole-body path)

**Not** accent: **`添加 OR 组`**, **`添加断言`**, OR divider **`或`**, group Card borders (default AntD Card).

Group Cards: `Card size="small"` default border — no custom accent border. Optional subtle `colorBorderSecondary` only.

---

## Copywriting Contract

Language: **Simplified Chinese**. JSONPath / op enums stay English on the wire.

### Locked vocabulary (must appear in UI)

| Token | Requirement |
|-------|-------------|
| **组内且、组间或** | Must appear in **visible chrome** (path-assert intro and/or help) — not tooltip-only |
| Query/Header AND | Unchanged — must **not** imply OR on Q/H |

### Path-assert tier — intro (visible chrome)

| Element | Copy |
|---------|------|
| Intro paragraph (below tier Segmented, above groups) | **`同组内多条断言为「且」；不同组之间为「或」（组内且、组间或）。`** |
| Limits hint (secondary, same block or help) | `最多 8 个 OR 组，全部组合计最多 32 条断言（与后台校验一致）。` |
| Empty state (zero groups / zero rows) | `未添加路径断言 — 点击下方添加断言或添加 OR 组` |

### Group chrome

| Element | Copy |
|---------|------|
| Group Card title | **`断言组 {n}（组内且）`** — `{n}` = 1, 2, … |
| Delete group (≥2 groups) | **`删除组`** — Card `extra`, `type="link"` + `danger` |
| Inter-group separator | Centered **`或`** between Cards |
| Add row (within group) | **`添加断言`** — unchanged dashed block |
| Add group | **`添加 OR 组`** — dashed block below last group / OR divider |
| Delete row | `aria-label="删除条件"` — unchanged icon-only |

### Assert row fields (unchanged)

| Element | Copy |
|---------|------|
| Path label / placeholder | `路径` / `$.user.id` |
| Op label | `操作符` |
| Value label | `值` |
| EQ extra | Unchanged JSON fragment hint |
| REGEX max error | `正则表达式不能超过 512 字符` |

### Help panel (`getBodyTabHelp`) — update required (D-11)

Replace path-assert AND-only wording. New **条件关系** section under Body help:

| Element | Copy |
|---------|------|
| Section title | `条件关系` |
| Path-assert bullets | `「路径断言」按 JSONPath 逐条校验（线缆 type=JSON_ASSERT）。` · **`同一断言组内多条为「且」；不同断言组之间为「或」（组内且、组间或）。`** · `Query / Header 条件仍为「且」，不会变成「或」。` · `仅配置一个断言组且保存时，线缆与 v2.1 单组 asserts[] 兼容。` |

Other Body help sections (multipart, 32 条, REGEX 512, 旧版 JSON_PATH) — **preserve**; adjust 「多条断言为且」 line that contradicts OR.

### Chinese summaries (`matchSummaries.ts`)

| Level | Joiner | Example |
|-------|--------|---------|
| Single assert row | — | `$.user.id 存在` (unchanged `summarizeBodyAssert`) |
| Within group | **` 且 `** | `$.a 存在 且 $.b 等于 "1"` |
| Between groups (optional footer line) | **` 或 `** | `$.a 存在 或 $.b 非空` |

Attribution wire form uses ` && ` / ` || ` (backend); UI summaries use Chinese **且** / **或** — do **not** show raw `||` in form summaries.

### Query / Header (unchanged — D-07/D-12)

| Element | Copy |
|---------|------|
| Query helper | `已添加的条件之间为「且」关系；…` — **no edits** |
| Header helper | `已添加的条件之间为「且」关系；…` — **no edits** |

### Primary CTA (this phase)

| Element | Copy |
|---------|------|
| Primary CTA | **`保存`** — EndpointDrawer footer (unchanged); group edits persist on drawer save only |
| In-panel CTAs | **`添加断言`** / **`添加 OR 组`** — secondary dashed actions, not drawer primary |

### Empty states

| Situation | Copy |
|-----------|------|
| No assert rows in group | Secondary text inside group: `本组暂无断言 — 点击「添加断言」` |
| path_assert tier, no groups initialized | Treat as one implicit empty group on first **添加断言** OR seed `[{ path: '', op: 'EXISTS' }]` on first add — planner picks one; UI must not require user to understand wire shape |

### Error states (server validation surfaced in drawer)

| Situation | Copy (problem + next step) |
|-----------|----------------------------|
| >8 groups / >32 asserts | Drawer save error from ProblemDetail — fallback understanding: `路径断言组或条数超出上限（最多 8 组、32 条）` |
| Empty group on save | `每个断言组至少包含一条有效断言` |
| Invalid path/op/value | Existing indexed field errors; paths may include `assertGroups[g][i].…` — UI shows AntD Form/server message as today |

### Destructive actions

| Action | Confirmation |
|--------|--------------|
| **删除组** | **None** — immediate remove (parity with row delete); only shown when ≥2 groups |
| Delete assert row | **None** — unchanged |

### Try-match / call-log attribution (inherit only — D-09)

| Element | Spec |
|---------|------|
| TryMatchPanel | **No layout/copy changes**; **`命中规则`** Body line may show `body json_assert … && … \|\| …` from server |
| CallLogs expand | Same — display server string; do **not** add client-side OR builder |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Path-assert intro | `Typography.Paragraph type="secondary"` | Locked 组内且、组间或 copy |
| Group list | Nested `Form.List` name `[...prefix, 'bodyAssertGroups']` | Outer = groups; inner = assert rows |
| Group shell | `Card size="small"` | Title + optional **`删除组`** extra |
| OR divider | `Flex` + centered `Typography.Text` | Text **`或`** between Cards |
| Assert row editor | Existing row layout inside inner `Form.List` | Reuse path/op/value/delete pattern from current `bodyAsserts` |
| Add row | `Button type="dashed" block` + `PlusOutlined` | **`添加断言`** per group |
| Add group | `Button type="dashed" block` + `PlusOutlined` | **`添加 OR 组`** after last group |
| Help | `MatchingRulesHelp` + updated `getBodyTabHelp()` | Body tab only |
| Legacy convert Alert | Unchanged | Whole-body `JSON_PATH` only |

### Form field paths (D-11)

| Concept | Form path | Wire (save) |
|---------|-----------|-------------|
| Assert groups (editor) | `responses[n].bodyAssertGroups[][]` | `assertGroups` when ≥2 non-empty groups |
| Single group compat | same editor; one group | flat `asserts[]` only (D-03) |
| Legacy load flat asserts | wrap as `bodyAssertGroups: [asserts]` | — |
| Load assertGroups | map 1:1 to form groups | — |

**Remove** top-level `bodyAsserts` Form.List for path_assert tier — replace with nested groups (migration in mapper + tests).

### data-testid contract (RTL)

| Control | testid |
|---------|--------|
| Assert groups root | **`body-assert-groups`** |
| Single group Card | **`body-assert-group-{index}`** (0-based index) |
| Add OR group | **`body-assert-add-or-group`** |
| Add row (per group) | **`body-assert-add-row-{groupIndex}`** (recommended) |
| OR divider | **`body-assert-or-divider-{index}`** (between group `index` and `index+1`) |
| Delete group | **`body-assert-delete-group-{index}`** |
| Existing | **`body-tier-segmented`**, **`legacy-json-path-convert`** — unchanged |

Minimum Vitest coverage (OR-03):

1. Help / intro contains **组内且、组间或**
2. Add second group → **`添加 OR 组`** → two Cards + **`或`** divider
3. **`buildBodyRule`**: one group → flat `asserts` only; two groups → `assertGroups` only, `asserts` absent
4. **`bodyRuleToForm`**: flat `asserts` → one group; `assertGroups` → N groups
5. Row add/remove within group; group delete when ≥2
6. Query/Header tests unchanged green

Prefer `--maxWorkers=1 --pool=threads`. No Playwright required for OR chrome alone.

### New / modified files

| File | Action |
|------|--------|
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | **Edit** — nested groups, mappers, intro copy |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | **Extend** — OR mapper + group chrome |
| `mock-board-ui/src/matching/matchingHelp.ts` | **Edit** — Body help 组内且、组间或 |
| `mock-board-ui/src/matching/matchSummaries.ts` | **Edit** — group / multi-group summarize helpers |
| `mock-board-ui/src/matching/matchSummaries.test.ts` or colocated | **Add/extend** — 且 / 或 joiners |
| `mock-board-ui/src/api/endpoints.ts` | **Edit** — `assertGroups?: BodyAssert[][]` on `BodyRule` |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | **No IA change** — save/load uses existing branch mappers |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | **No change** unless attribution display test needs `\|\|` fixture |

---

## Layout & Structure

### Body tab — path_assert tier vertical order

```
┌─ BodyRuleFields (path_assert) ─────────────────────────────┐
│ [unchanged] tier Segmented · 清除 Body 条件                 │
│ Intro: 同组内…（组内且、组间或）+ 最多 8 组 / 32 条           │
├─────────────────────────────────────────────────────────────┤
│ ┌─ Card 断言组 1（组内且） ─────────────── [删除组?] ─┐     │
│ │  [path | op | value | delete row] × n                │     │
│ │  row summary lines                                   │     │
│ │  optional group summary: … 且 …                      │     │
│ │  [ 添加断言 ]                                          │     │
│ └──────────────────────────────────────────────────────┘     │
│                    ─── 或 ───                                │
│ ┌─ Card 断言组 2（组内且） ─────────────── [删除组] ──┐     │
│ │  …                                                   │     │
│ └──────────────────────────────────────────────────────┘     │
│ [ 添加 OR 组 ]                                               │
└─────────────────────────────────────────────────────────────┘
```

**Rules:**
- **`删除组`** only when `groupCount >= 2`
- **`或`** divider only between groups (not before first or after last)
- Single-group layout: one Card, no **`或`** divider, no **`删除组`**
- Do **not** nest Query/Header OR controls

### Visual hierarchy

1. **First:** Intro line with **组内且、组间或** (mental model)
2. **Second:** Group Cards (scannable OR branches)
3. **Third:** **`添加 OR 组`** (tertiary dashed — below groups)
4. Per-row fields remain dense inline (unchanged priority within Card)

---

## Interaction Rules

### Add / remove (D-10)

| Action | Behavior |
|--------|----------|
| **添加断言** | Append `{ path: '', op: 'EXISTS' }` to **current group** inner list |
| **添加 OR 组** | Append new group with one empty row `[{ path: '', op: 'EXISTS' }]`; disabled when `groupCount >= 8` |
| Delete row | Remove row; if last row in **only** group, group may become empty until user adds row or clears Body tier |
| **删除组** | Remove entire group when ≥2 groups; renumber Card titles |

### Caps (D-04) — client-side affordances

| Cap | UI behavior |
|-----|-------------|
| Max 8 groups | Disable **`添加 OR 组`** at 8; optional tooltip `已达 8 个 OR 组上限` |
| Max 32 total rows | Disable all **`添加断言`** when total rows = 32; optional tooltip `已达 32 条断言上限` |
| Server authoritative | Save may still reject; show ProblemDetail as today |

### Save mapping (D-03) — mandatory

| Form state | Wire output |
|------------|-------------|
| 0 groups or all groups empty after normalize | `undefined` body rule or validator rejection — match existing empty path_assert policy |
| 1 non-empty group | `{ type: 'JSON_ASSERT', asserts: [...] }` — **no** `assertGroups` |
| ≥2 non-empty groups | `{ type: 'JSON_ASSERT', assertGroups: [[...], [...]], asserts: undefined/null }` — **never** flatten to `asserts` |

### Load mapping (D-11)

| Wire | Form |
|------|------|
| `assertGroups` non-empty | `bodyAssertGroups` = copy of groups |
| flat `asserts` only | `bodyAssertGroups = [asserts]` |
| `JSON_ASSERT` empty both | path_assert tier with one empty group or empty list per init policy |

### Tier switch / clear (unchanged)

| Action | Behavior |
|--------|----------|
| Switch to whole Body | Clear `bodyAssertGroups` (and legacy `bodyAsserts` if any) |
| Switch to path_assert | Init **`bodyAssertGroups: [[{ path: '', op: 'EXISTS' }]]`** or empty — prefer one group with one row on first entry |
| **清除 Body 条件** | Clear tier + groups |
| Legacy JSON_PATH convert | Sets **single group** `[{ path, op: 'NOT_EMPTY' }]` — unchanged semantics |

### Query / Header

| Rule | Spec |
|------|------|
| No OR UI | Lists remain flat AND — **no code paths** add group chrome to Q/H |
| Help unchanged | Do not add 组间或 to Query/Header help |

### Non-goals

Do not implement: boolean AST nested editor, Query/Header OR, live try-match panel changes, multipart body, new npm deps, EndpointDrawer tab redesign.

---

## Responsive

Inherit EndpointDrawer `isStacked` (Phase 17). Group-specific:

| Viewport | Spec |
|----------|------|
| `!isStacked` | Assert row Flex horizontal (path flex, op 140px, value flex) — unchanged |
| `isStacked` | Rows may wrap; Card full width; **`或`** divider full width centered |
| Touch | Delete row/group hit targets — AntD default; no shrink below existing density |

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Intro paragraph | Plain text in DOM — **组内且、组间或** not CSS-only |
| Group Card title | `断言组 {n}（组内且）` in Card title — exposed as heading-like name |
| **删除组** | Visible text **`删除组`** — not icon-only |
| **或** divider | Text content **`或`** — not color-only separator |
| Add buttons | Visible **`添加断言`** / **`添加 OR 组`** labels |
| Delete row | Keep `aria-label="删除条件"` |
| Disabled at cap | `disabled` + optional `title` tooltip explaining cap |
| Form labels | path/op/value labels unchanged |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (D-12/D-16) | N/A — 2026-08-03 |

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

## Self-check vs gsd-ui-checker (pre-submit)

| Dimension | Verdict | Notes |
|-----------|---------|-------|
| 1 Copywriting | PASS | Locked 组内且、组间或 in intro + help; CTAs 添加断言 / 添加 OR 组; empty/error/destructive defined |
| 2 Visuals | PASS | Hierarchy: intro → group Cards → add OR; OR divider between groups |
| 3 Color | PASS | 60/30/10 inherited; accent list specific; destructive for deletes only |
| 4 Typography | PASS | 3 sizes 14/20/30; 2 weights 400/600; body line-height 1.5 |
| 5 Spacing | PASS | 4/8/16/24 scale only; group-card-mb / or-divider-my documented |
| 6 Registry Safety | PASS | No shadcn/third-party; zero new deps |

**Approval:** pending (checker upgrades to approved)
