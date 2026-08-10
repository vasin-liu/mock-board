---
phase: 24
slug: matching-studio-try-match-multipart
status: approved
shadcn_initialized: false
preset: none
created: 2026-08-10
reviewed_at: 2026-08-10
---

# Phase 24 — UI Design Contract

> Visual and interaction contract for **Matching Studio multipart field rules** + **try-match multipart sample builder** (MPART-01, MPART-06, TRY-01).
> **Extends** Phase 14 Body tier/help, Phase 15 compact Q/H rows, Phase 18/21/22 try-match chrome — **do not redesign** EndpointDrawer shell (title, sticky identity, branch rail, studio Tabs, footer 取消/保存), response-body Segmented/Monaco, or fault controls.
> Scope: third Body tier `multipart` → wire `MULTIPART_FIELDS`; compact name/op/value rows; Chinese summaries + `MULTIPART_FIELD_OP_HELP`; rewrite stale multipart “不支持” help; try-match structured `Sample.parts` builder + auto `Content-Type: multipart/form-data`; live-send honesty (real multipart or Chinese disable/error — never fake string body).
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–22 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** CallLogs isomorphic near-miss / honesty Alerts (Phase 25); extract shared `NearMissSection`; `FILENAME_CONTAINS` / REGEX multipart ops; raw MIME paste / mime4j; binary file content equality; redesign drawer chrome; new npm deps.

**Locked decisions:** `24-CONTEXT.md` D-01…D-13. Research: `24-RESEARCH.md`. Continuity: `14-UI-SPEC.md`, `15-UI-SPEC.md`, `18-UI-SPEC.md`, `22-UI-SPEC.md`.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged; **zero new npm deps** (D-13) |
| Icon library | `@ant-design/icons` — existing only (`DeleteOutlined`, `PlusOutlined`; try-match may keep `HistoryOutlined`). No new icon packages |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Routing / Drawer shell | Unchanged — Drawer **960px**; branch sidebar **240px** + detail `flex: 1`; stack below **768px**; studio Tabs unchanged |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Changes are confined to:

1. `MatchingRuleFields` Body tab (third Segmented option + multipart `Form.List` + intro/help)
2. `matchingHelp.ts` / `matchSummaries.ts` (multipart op help + summaries; rewrite body-tab multipart section)
3. `TryMatchPanel` Body sample area (multipart parts builder + payload `parts`; live honesty gate)
4. Thin API types (`endpoints.ts`, `tryMatch.ts`) — no visual chrome

Do **not** change Query/Header polish (Phase 15), path-assert OR groups (Phase 19), near-miss List layout (Phase 21), or live Modal copy/structure (Phase 22) except multipart honesty disable/error paths.

### Discretion resolutions (--auto defaults)

| Area | Decision | Rationale |
|------|----------|-----------|
| Segmented third label | **`Multipart 字段`** → form `bodyTier='multipart'` | CONTEXT/RESEARCH recommended; distinct from「路径断言」 |
| Multipart row chrome | **Compact Phase-15 style** — placeholders only, no per-field Form.Item labels; `Flex gap={12}` `align="center"`; delete **no** `marginTop: 30` | Match Q/H density; assert rows may keep legacy offset |
| Multipart value gating | Value **hidden + cleared** for `PRESENT`; shown for `EQUALS` \| `CONTAINS` \| `FILENAME_EQUALS` | Mirror `needsValueField` / assert pattern (D-02) |
| Op Select width | **`140px`** | Same as Query/Header type Select and assert op |
| Summary placement | **Below each row** (`Typography.Text type="secondary"`) | Phase 14/15 pattern |
| Summary verbs | **`存在` / `等于` / `包含` / `文件名等于`** | RESEARCH HIGH; align Chinese Studio (not English Attribution ops) |
| Sample wire key | **`parts`** (FE + BE Sample DTO) | RESEARCH A1 / Open Q1 RESOLVED |
| Try-match Body mode switch | **`Segmented`** under Body: **`原文`** \| **`Multipart 部件`** — `data-testid="try-match-body-mode"` | AntD continuity with Body tier; clearer than checkbox alone |
| Auto Content-Type | When body mode is Multipart **or** `parts` non-empty: upsert Header `Content-Type` = `multipart/form-data` (no boundary required in sample) | D-08; evaluate ignores framing |
| Parts row fields | name + `Switch`/`Checkbox`「文件」+ conditional text value **or** filename Input | Compact; mirrors `MultipartPartView` (`file`, `textValue`, `submittedFilename`) |
| Live multipart wave | Prefer **real multipart** live send; if deferred within phase, **disable** live CTA with Chinese Tooltip — **never** post string/`application/json` as fake multipart | D-10 honesty |
| Empty multipart rules on save | Client block: ≥1 row with non-blank name; message below | D-05 + RESEARCH |
| Quick-add for multipart | **None** in Phase 24 — only dashed「添加字段」 | Keep scope small; Q/H quick-add pattern optional later |
| Help Collapse label | Unchanged **`匹配规则说明`** | Phase 14 lock |
| FILENAME_CONTAINS in UI | **Do not expose** | D-11 |

---

## Spacing Scale

**Continuity:** identical to Phase 3–22 (multiples of 4).

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Collapse inner padding; Tag gaps |
| sm | 8px | Segmented ↔ clear link; summary top margin; Form.Item `marginBottom` in try-match; multipart ↔ add button |
| ctl | 12px | Multipart / Q/H / assert row `Flex` `gap` |
| md | 16px | Section helper `marginBottom`; outer wrapper per multipart row (`multipart-row-mb`); Segmented ↔ field list; try-match sample ↔ actions |
| lg | 24px | Unchanged — Drawer section breaks |
| help-collapse-mb | sm (8px) | Unchanged Collapse `marginBottom` |
| multipart-row-mb | md (16px) | Outer wrapper per multipart field row (Flex + summary) — align assert-row-mb / qh-row-mb |

Exceptions: none for new surfaces. Do **not** introduce 10/12/14px gaps. Path-assert delete may still use `marginTop: 30` — multipart rows follow Phase 15 (no offset).

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3.

| Role | Size | Weight | Line Height |
|------|------|--------|-------------|
| Body | 14px | 400 | 1.5 | Inputs, Select options, helpers, summaries, try-match parts |
| Label | 14px | 600 | 1.5 | `Body 匹配方式`; try-match Form labels (方法/路径/Body); Collapse headings inside help |
| Heading | 20px | 600 | 1.4 | Page / Drawer titles only — unchanged |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Body section helper | `Typography.Paragraph type="secondary"` — 14px / 400; `marginBottom: md` |
| Multipart row summary | `Typography.Text type="secondary"` — 14px / 400 |
| Help Collapse inner | `fontSize: 13` wrapper — mirror Phase 14 / cheat sheets |
| Op Select shortLabels | From `MULTIPART_FIELD_OP_HELP.shortLabel` — Chinese |
| Try-match panel title | Locked Phase 18/22 — **unchanged** |
| Code / path snippets in help | `fontFamilyCode` where inline `code` |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–22.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Drawer, Form, try-match panel |
| Accent (10%) | `#1677ff` (`colorPrimary`) | See reserved-for list |
| Destructive | `#ff4d4f` (`colorError`) | Row delete; live CTA danger (Phase 22); live honesty error Alert |
| Warning | `#faad14` (`colorWarning`) | Log-seed incomplete; optional live-multipart-unavailable helper |
| Info | `#1677ff` (`colorInfo`) | Legacy JSON_PATH Alert only (unchanged) |

**Accent reserved for (only):**

1. Primary CTA `保存` (Drawer footer)
2. Primary CTA **运行试匹配**
3. Focus rings; Tabs ink bar; Segmented active indicator
4. Evaluate result left border (Phase 18) — unchanged
5. Body「转换为路径断言」(Phase 14) — unchanged

**Not** accent: multipart summaries,「添加字段」, try-match body-mode Segmented (uses default Segmented chrome), live secondary Button (danger), delete icons.

---

## Copywriting Contract

Language: **Simplified Chinese**. Wire enum values (`MULTIPART_FIELDS`, `PRESENT`, `EQUALS`, …) stay English on the wire; UI labels/summaries/help use locked Chinese below.

### Primary CTA & global states

| Element | Copy |
|---------|------|
| Primary CTA (unchanged) | `保存` (Drawer footer) |
| Error — save validation (generic) | `请检查表单中的匹配规则` |
| Error — multipart tier, zero valid rows | `Multipart 字段模式下至少添加一条有效字段规则（字段名不能为空）` |
| Error — name required (row) | `请输入字段名` |
| Error — value required (when visible) | `请输入值` |
| Destructive — remove field row | No confirm — immediate remove; icon `aria-label` `删除条件` |

### Body tab — section helper (MPART-06, D-04)

| Element | Copy |
|---------|------|
| Section helper (**replace** stale line) | `未配置 Body 条件时不按 Body 过滤；Multipart 字段规则按部件名匹配（非整段原文）` |
| **Forbidden** | Any remaining `multipart 请求不支持 Body 匹配` (helper, Collapse, empty states, comments in UI strings) |

### Body tab — tier switch (MPART-01, D-01)

| Element | Copy |
|---------|------|
| Tier label | `Body 匹配方式` |
| Segmented — whole | `整段 Body` → `bodyTier='whole'` |
| Segmented — path | `路径断言` → `bodyTier='path_assert'` |
| Segmented — multipart | **`Multipart 字段`** → `bodyTier='multipart'` |
| Clear link | `清除 Body 条件` → clears tier + whole fields + assert groups + `multipartFields` |
| Segmented `aria-label` | `Body 匹配方式` |
| `data-testid` | `body-tier-segmented` (unchanged id; now three options) |

When `bodyTier === ''`: no Segmented selection; clear link hidden.

### Body tab — multipart field list (MPART-01, D-02)

| Element | Copy |
|---------|------|
| Empty state | `未添加 Multipart 字段规则 — 点击「添加字段」` |
| Add row CTA | `添加字段` (`Button type="dashed" block` + `PlusOutlined`) |
| Placeholders (no labels) | name: `字段名` · op: `操作符` · value EQUALS/CONTAINS: `期望值` · value FILENAME_EQUALS: `期望文件名` |
| Op options (shortLabel → wire) | `存在`→PRESENT · `等于`→EQUALS · `包含`→CONTAINS · `文件名等于`→FILENAME_EQUALS |
| Default new row | `{ name: '', op: 'PRESENT' }` — no value |
| AND / first-part-wins | Documented in Collapse help — **not** a second always-visible paragraph beyond optional one-liner if needed |

Optional secondary one-liner under Segmented when multipart active (discretion — include for honesty):

| Element | Copy |
|---------|------|
| Multipart AND note | `多条字段规则为「且」；同名多部件时取第一个部件` |

### Multipart row Chinese summaries (MPART-06, D-03)

Rendered via `summarizeMultipartField()` from `matchSummaries.ts` — **text node only**, no HTML.

| Condition | Summary format | Example |
|-----------|----------------|---------|
| Blank / whitespace name | `（请填写字段名）` | muted secondary |
| PRESENT | `multipart.{name} 存在` | `multipart.token 存在` |
| EQUALS + value | `multipart.{name} 等于 "{preview}"` | `multipart.token 等于 "abc"` |
| EQUALS, value empty | `multipart.{name} 等于` | omit quotes until filled |
| CONTAINS + value | `multipart.{name} 包含 "{preview}"` | `multipart.note 包含 "mid"` |
| CONTAINS, value empty | `multipart.{name} 包含` | |
| FILENAME_EQUALS + value | `multipart.{name} 文件名等于 "{preview}"` | `multipart.file 文件名等于 "a.pdf"` |
| FILENAME_EQUALS, value empty | `multipart.{name} 文件名等于` | |

**Locked verbs** — do not use synonyms (`存在于`, `文件名匹配`, etc.):

| Wire op | Summary verb |
|---------|--------------|
| PRESENT | `存在` |
| EQUALS | `等于` |
| CONTAINS | `包含` |
| FILENAME_EQUALS | `文件名等于` |

Value preview truncation: reuse `truncatePreview` (24-char default).

### Per-tab Collapse help (MPART-06, D-03/D-04)

| Element | Spec |
|---------|------|
| Collapse label | `匹配规则说明` — unchanged |
| Default state | **Collapsed** |
| `data-testid` | `matching-rules-help-body` (unchanged) |
| Ownership | `matchingHelp.ts` only — `getBodyTabHelp()` + new `MULTIPART_FIELD_OP_HELP` |

**Body tab help must cover (topics — exact prose in module):**

1. **Three tiers:** 整段 Body vs 路径断言 vs **Multipart 字段** (`MULTIPART_FIELDS`)
2. **Multipart semantics:** AND across field rows; first-part-wins for duplicate part names; field-name matching only
3. **Ops:** PRESENT / EQUALS / CONTAINS / FILENAME_EQUALS — definitions + ✓/✗ examples sourced from `BodyMatcherTest` / `MultipartFieldOp` (via tooltips)
4. **Caps:** max **32** parts; per-part text/value **64KiB**; total ≤ request body max; overflow → soft miss (Chinese diagnose), not binary equality
5. **Honesty limits:** no binary file content equality; no CONTAINS on raw multipart boundary text; no raw MIME paste in Studio
6. **Remove** any claim that multipart Body matching is unsupported
7. Retain existing OR-assert / JSON_PATH / REGEX limits topics for path_assert / whole (do not drop Phase 14/19 content)

### Tooltip contract — `MULTIPART_FIELD_OP_HELP` (D-03)

Source: **`mock-board-ui/src/matching/matchingHelp.ts`** only. Same `HelpEntry` shape as `JSON_ASSERT_OP_HELP`.

Tooltip `title` format:

```
{definition}
✓ {positive}
✗ {negative}
```

| Op | Required callouts (intent) |
|----|----------------------------|
| PRESENT | 部件名存在即可（文本或文件部件均算） |
| EQUALS | 仅文本部件；与 `textValue` 完全相等；文件部件不命中 |
| CONTAINS | 仅文本部件子串；**禁止**理解为对整段 multipart MIME 做 CONTAINS |
| FILENAME_EQUALS | 仅文件部件；`submittedFilename` 精确相等；文本部件不命中 |

**Do not** document `FILENAME_CONTAINS` or REGEX multipart ops.

Vitest must assert every `MultipartFieldOp` key has an entry (enum sync) and body help / intro **do not** contain `不支持 Body 匹配`.

### Try-match — sample body (TRY-01, D-06/D-08)

| Element | Copy |
|---------|------|
| Body section label | `Body` (unchanged) |
| Body mode Segmented | `原文` · `Multipart 部件` |
| Body mode `aria-label` | `试匹配 Body 模式` |
| `data-testid` | `try-match-body-mode` |
| Raw TextArea placeholder | `可选；JSON 或其他原文` (unchanged when 原文) |
| Multipart empty | `未添加部件 — 点击「添加部件」` |
| Add part CTA | `添加部件` |
| Part placeholders | name: `部件名` · text: `文本值` · filename: `提交文件名` |
| Part file control | Label / aria: `文件` (Switch or Checkbox) |
| Default new part | `{ name: '', file: false, textValue: '' }` |

### Try-match — Content-Type auto (D-08)

| Element | Copy / behavior |
|---------|-----------------|
| Auto header | Upsert Header row `Content-Type` = `multipart/form-data` when mode is Multipart 部件 or parts length > 0 |
| User edit | User may change CT; if parts non-empty and CT missing/`multipart` prefix absent, evaluate still uses parts path — optional secondary: `已使用 Multipart 部件样本；建议 Content-Type 为 multipart/form-data` |
| Leaving multipart mode | Clear `parts` **or** keep but ignore in payload when mode=原文 — **discretion: clear parts on switch to 原文** to avoid silent dual payload; confirm with secondary Text if needed |

### Try-match — live honesty (D-10)

| Situation | Copy / behavior |
|-----------|-----------------|
| Parts present + live multipart **implemented** | Live sends real multipart; confirm Modal (Phase 22) unchanged side-effect bullets |
| Parts present + live multipart **not yet wired** | Disable **真发到 Mock 面**; Tooltip: **`Multipart 样本暂不支持真发；请先运行试匹配，或改用原文 Body`** |
| Server rejects fake/unsupported live multipart | `Alert type="error"` — prefer ProblemDetail `detail`; fallback **`真发失败：Multipart 样本无法作为字符串发送，请使用试匹配评估或等待 Multipart 真发支持`** |
| **Forbidden** | Posting `sample.body` string while claiming multipart; silent CT/`application/json` lie |

Evaluate CTA **运行试匹配** remains enabled when method+path set and (原文 body optional **or** multipart parts valid for evaluate). Parts with blank names are omitted from payload; if mode is Multipart and all parts omitted → treat as empty parts (server soft-miss path) — client may warn: `请至少添加一个有效部件名后再运行试匹配`.

### Locked chrome (must not change)

| Element | Copy |
|---------|------|
| Panel title | `试匹配（不发真实请求）` |
| Panel testid | `try-match-panel` |
| Primary CTA | `运行试匹配` |
| Live CTA | `真发到 Mock 面` (Phase 22) |
| Live Modal title / OK / Cancel | Unchanged Phase 22 |
| Studio tab | `试匹配` |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Body tier switch | `Segmented` | **Three** options; `data-testid="body-tier-segmented"` |
| Clear body | `Button type="link"` | Clears multipartFields too |
| Multipart list | `Form.List` name `multipartFields` | Under `responses[n]` |
| Multipart row | `Flex` `gap={12}` `align="center"` | name · op Select 140px · value? · delete |
| Multipart summary | `Typography.Text type="secondary"` | Below row |
| Op tooltips | `Tooltip` + `optionRender` / `helpOptionRender` | From `MULTIPART_FIELD_OP_HELP` |
| Add field | `Button type="dashed" block` | `添加字段` |
| Help Collapse | Unchanged chrome | Content from rewritten `getBodyTabHelp()` |
| Try-match body mode | `Segmented` | `原文` / `Multipart 部件` |
| Try-match parts list | `Form.List` name `parts` | Local try-match Form |
| Part file flag | `Switch` **or** `Checkbox` | Label `文件` — Switch preferred for density |
| Live CTA | Phase 22 `Button danger` | Extra disable reason when multipart honesty blocks |

### data-testid contract (RTL)

| Control | testid |
|---------|--------|
| Body tier Segmented | `body-tier-segmented` |
| Multipart list region | `body-multipart-fields` |
| Add multipart field | `body-multipart-add` (recommended) |
| Try-match body mode | `try-match-body-mode` |
| Try-match parts list | `try-match-parts` |
| Try-match add part | `try-match-parts-add` |
| Run / live | `try-match-run` / `try-match-live` (unchanged) |

### New / modified files (UI-facing)

| File | Action |
|------|--------|
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | MOD — third tier, rows, mappers, intro |
| `mock-board-ui/src/matching/matchingHelp.ts` | MOD — `MULTIPART_FIELD_OP_HELP` + rewrite body help |
| `mock-board-ui/src/matching/matchSummaries.ts` | MOD — `summarizeMultipartField` |
| `mock-board-ui/src/api/endpoints.ts` | MOD — `MULTIPART_FIELDS` + field types |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | MOD — parts builder + sample payload + live honesty |
| `mock-board-ui/src/api/tryMatch.ts` | MOD — `Sample.parts` |
| `* .test.ts(x)` | MOD — D-13 coverage |
| `EndpointDrawer.tsx` | MOD only if form paths need wiring — **no chrome redesign** |

---

## Layout & Structure

### Body tab content order (extended)

```
┌─────────────────────────────────────────────┐
│ Collapse「匹配规则说明」(collapsed)          │
├─────────────────────────────────────────────┤
│ Section helper (no “不支持”)                 │
├─────────────────────────────────────────────┤
│ Segmented: 整段 Body | 路径断言 | Multipart 字段 │
│ Link「清除 Body 条件」                       │
├─────────────────────────────────────────────┤
│ [whole] … unchanged …                       │
│ [path_assert] … unchanged OR groups …       │
│ [multipart] optional AND note               │
│             Form.List compact rows + summary│
│             Button dashed「添加字段」         │
└─────────────────────────────────────────────┘
```

### Multipart field row layout

```
┌──────────────────────────────────────────────────────────────────┐
│ Flex gap=12 align=center                                         │
│  [字段名 flex:1] [操作符 140px] [值 flex:1?] [🗑]                 │
│  placeholders only; delete NO marginTop:30                       │
├──────────────────────────────────────────────────────────────────┤
│ Typography.Text type="secondary" marginTop=sm                    │
│  multipart.token 等于 "abc"                                      │
└──────────────────────────────────────────────────────────────────┘
│ marginBottom: multipart-row-mb (16px)                            │
```

| Field | Width | Notes |
|-------|-------|-------|
| Name `Input` | `flex: 1` | `aria-label="字段名"` |
| Op `Select` | `140px` | tooltips on options |
| Value `Input` | `flex: 1` | hidden for PRESENT |
| Delete | fixed | `type="text" danger` |

### Try-match Body area (replace single TextArea-only)

```
│ Body                                              │
│ Segmented: 原文 | Multipart 部件                   │
│ [原文] TextArea rows≥4                             │
│ [Multipart] Form.List parts:                      │
│   [部件名] [文件 Switch] [文本值|提交文件名] [🗑]   │
│   Button dashed「添加部件」                        │
```

**Do not** add a second Drawer/Modal for parts editing. Keep evaluate / live action row Phase 22 order: primary **运行试匹配** then **真发到 Mock 面**.

### Visual hierarchy

1. Body tier Segmented (Studio) / Run CTA (try-match) — accent
2. Multipart / parts field lists — primary editing surface
3. Summaries + Collapse help — secondary
4. Live CTA — destructive secondary (Phase 22); honesty disable does not elevate it

---

## Interaction Rules

### Body tier exclusivity (D-01, D-02, D-05)

| Event | Behavior |
|-------|----------|
| Select **整段 Body** | `bodyTier='whole'`; clear `bodyAssertGroups`; clear `multipartFields` |
| Select **路径断言** | `bodyTier='path_assert'`; clear `bodyMode`/`bodyValue`; clear `multipartFields` |
| Select **Multipart 字段** | `bodyTier='multipart'`; clear `bodyMode`/`bodyValue`; clear `bodyAssertGroups` |
| Click **清除 Body 条件** | `bodyTier=''`; clear all body + multipart fields |
| Save `bodyTier=''` | Omit `bodyRule` |
| Save `multipart` | Payload `{ type: 'MULTIPART_FIELDS', multipartFields: [...] }` only — never mix `asserts` / whole `value` |
| Save empty/invalid multipart list | Client block with Chinese error above; backend remains SoT |

### Multipart value visibility

| Op | Value field | On op change |
|----|-------------|--------------|
| PRESENT | **Hidden**; clear value | `setFieldValue(…, 'value', undefined)` |
| EQUALS, CONTAINS, FILENAME_EQUALS | **Shown**; required | — |

Export `needsMultipartValueField(op)` (or shared helper) from `MatchingRuleFields.tsx`.

### Try-match body mode (D-06, D-08)

| Event | Behavior |
|-------|----------|
| Select **原文** | Show TextArea; omit `parts` from POST (or send empty); string `body` as today |
| Select **Multipart 部件** | Hide TextArea (or disable); show parts list; auto-ensure CT multipart; POST `parts` |
| Evaluate with parts | Backend builds parts-aware `BodySnapshot`; UI does not invent match logic |
| Parts + evaluate | Hit/miss/diagnose flow through existing near-miss UI (Phase 21) — **no extract** |

### Live send honesty (D-10)

| Condition | Live CTA |
|-----------|----------|
| Existing create/dirty gates (Phase 22) | Disabled + existing Chinese Tooltip |
| `parts` non-empty and live multipart unsupported | Disabled + multipart honesty Tooltip |
| `parts` non-empty and live multipart supported | Enabled when other gates pass; send real multipart entity |
| Always | Never use string body path to fake multipart |

### Default branch

When `MatchingRuleFields` `disabled={true}`: unchanged static copy — **no** multipart editor, **no** Collapse edits beyond shared disabled behavior.

---

## Form Field Mapping

### Studio (D-01, D-05)

| Concept | API (JSON) | Form path (under `responses[n]`) | Notes |
|---------|------------|----------------------------------|-------|
| Body tier | derived | `bodyTier` | `''` \| `'whole'` \| `'path_assert'` \| `'multipart'` |
| Multipart fields | `bodyRule.multipartFields[]` | `multipartFields[]` | `{ name, op, value? }` |
| Type | `bodyRule.type = MULTIPART_FIELDS` | implied by `bodyTier='multipart'` | |

**Load:**

| API | Form |
|-----|------|
| no `bodyRule` | all body fields empty |
| `JSON_ASSERT` | `path_assert` + assert groups (unchanged) |
| `MULTIPART_FIELDS` | `bodyTier='multipart'`, `multipartFields=…` |
| other types | `whole` (unchanged) |

**Save:** extend `buildBodyRule` / `bodyRuleToForm` — when multipart, emit only `MULTIPART_FIELDS` + fields; omit value when `!needsMultipartValueField`.

### Try-match Sample (D-06)

| Concept | Wire | Form |
|---------|------|------|
| Raw body | `sample.body` | `body` (原文 mode) |
| Parts | `sample.parts[]` | `parts[]` |
| Part shape | `{ name, file, submittedFilename?, textValue? }` | same |
| Headers | `sample.headers` | include auto `Content-Type` when multipart |

Wire key **`parts`** (not `multipartParts`) on Sample; map server-side to `BodySnapshot.multipartParts`.

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Body Segmented | `aria-label="Body 匹配方式"` |
| Multipart name/value | `aria-label` = placeholder (`字段名` / `期望值` / `期望文件名`) |
| Multipart delete | `aria-label="删除条件"` |
| Op tooltips | Must not trap focus; Select keyboard operable |
| Summaries | Plain text after row fields |
| Try-match body mode | `aria-label="试匹配 Body 模式"` |
| Part file Switch | Accessible name `文件` |
| Part delete | `aria-label="删除该行"` (align try-match KvList) |
| Live disable | Tooltip text is the accessible reason (wrap disabled button in `span` as Phase 22) |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (D-13) | N/A — 2026-08-10 |

---

## Acceptance criteria

UI is accepted when all of the following hold (map to D-13 automated tests where noted):

1. **MPART-01:** Body Segmented shows three options including **Multipart 字段**; selecting it shows compact name/op/value rows; ops limited to PRESENT \| EQUALS \| CONTAINS \| FILENAME_EQUALS; PRESENT hides value; save/load round-trips `MULTIPART_FIELDS` (Vitest/RTL).
2. **MPART-06:** Per-row Chinese summaries use locked verbs; `MULTIPART_FIELD_OP_HELP` covers all four ops; `getBodyTabHelp()` + section helper document caps/AND/first-part-wins and **never** claim multipart Body unsupported (Vitest).
3. **TRY-01:** Try-match Multipart 部件 mode builds `sample.parts` and posts evaluate; auto CT multipart; raw TextArea remains for 原文 (Vitest).
4. **D-10:** With parts present, live either sends real multipart or is disabled/errors in Chinese — no string-body fake (unit/UI assert).
5. **Continuity:** EndpointDrawer width, tabs, footer, branch rail, try-match title, primary/live CTA labels unchanged.
6. **Deps:** No new npm packages; AntD 6.4.x light theme only; Simplified Chinese UI copy.
7. **Out of scope absent:** No CallLogs near-miss work; no `FILENAME_CONTAINS` in Select; no NearMissSection extract; no drawer chrome redesign.

---

## Out of scope

- Call-log isomorphic near-miss / honesty Alerts (LOGN-* → Phase 25)
- Extract shared `NearMissSection` (Phase 25)
- `FILENAME_CONTAINS` / REGEX / per-part Content-Type matchers
- Raw MIME paste reconstruction / mime4j
- Binary file byte equality / size-class matchers
- Redesign EndpointDrawer / Matching Studio chrome
- New npm or Maven UI dependencies
- Changing Phase 22 Modal side-effect bullet copy (except honesty disable/error paths above)

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS — CTAs verb+noun; empty/error include next step; locked Chinese verbs; stale “不支持” removed from contract
- [x] Dimension 2 Visuals: PASS — focal Segmented / Run CTA; compact Form.List continuity; no new chrome
- [x] Dimension 3 Color: PASS — 60/30/10 declared; accent reserved; live remains danger
- [x] Dimension 4 Typography: PASS — 3 sizes (14/20/30), 2 weights (400/600)
- [x] Dimension 5 Spacing: PASS — 4/8/12/16/24 scale; multipart-row-mb = md
- [x] Dimension 6 Registry Safety: PASS — AntD only; zero new deps

**Approval:** approved (2026-08-10, `--auto` discretionary defaults)

---

## UI-SPEC COMPLETE
