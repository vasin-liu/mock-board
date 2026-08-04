---
phase: 17
slug: matching-studio-drawer-ia
status: draft
shadcn_initialized: false
preset: none
created: 2026-07-30
---

# Phase 17 — UI Design Contract

> Visual and interaction contract for **Matching Studio EndpointDrawer IA** (STUDIO-01…03).
> **Reorganizes** the long-scroll branch editor into scannable **匹配 / 响应 / 故障 / 试匹配** tabs; keeps endpoint identity visible; **relocates/composes** existing `MatchingRuleFields` (v2.1 polish intact); ships a **Try-match panel shell** only (Phase 18 wires dry-run).
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–15 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** Try-match evaluate API / paste / log-seed / result attribution (TRY-* → Phase 18); OR assert groups (OR-* → Phase 19); multipart; live mock send; matcher/engine/API wire changes; rewriting `buildQueryRules` / `buildHeaderRules` / body assert mappers.

**Locked decisions:** `17-CONTEXT.md` D-01…D-11.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — existing branch actions only (`PlusOutlined`, `ArrowUpOutlined`, `ArrowDownOutlined`, `CopyOutlined`, `DeleteOutlined`); no new icons required for tabs/shell |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Routing / Drawer shell | Drawer **960px** (unchanged); branch rail **240px** + detail `flex: 1`; stack via existing `isStacked` below **768px** |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Phase 17 is **layout/IA only** inside `EndpointDrawer` (+ thin presentational try-match shell). Do **not** redesign MatchingRuleFields internals, response-body Segmented/Monaco, fault field semantics, branch list CRUD, or Form mappers.

### Discretion resolutions (--auto / Claude's Discretion)

| Area | Decision | Rationale |
|------|----------|-----------|
| Branch rail placement | **Left rail** beside tabs when `!isStacked`; **above** tabs when `isStacked` | Reuse existing Flex + `selectedBranchIndex` pattern; D-02 |
| 「接口」secondary fields | **Compact strip / optional Collapse** above branch+tabs — method+path **always** sticky-visible | D-03; avoid burying Matching behind a fifth tab |
| Default active tab | **`匹配`** on drawer open and on branch switch | CONTEXT specifics + recommended default |
| Try-match empty chrome | AntD **`Empty`** (plain) + locked title copy; disabled primary or「即将提供」 | D-08/D-09; no illustration required |
| Tab content remount | Tabs switch **panels only**; keep single Form `preserve`; hide inactive branch panels as today (`display`/`aria-hidden`) | D-01 — dirty state preserved |
| Fault override Alert | Show on **故障** tab (primary); optional muted reminder on **响应** when `faultMode` set | D-05 — do not drop Alerts |

---

## Spacing Scale

**Continuity:** identical to Phase 3–15 (multiples of 4). Phase 17 additions for studio chrome:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Tag gaps in branch rail; icon button gaps |
| sm | 8px | Identity strip internal gaps; tab panel top padding; Empty description margin |
| ctl | 12px | Branch header controls gap (existing) |
| md | 16px | Branch rail ↔ detail gap; Form.Item rhythm; strip ↔ branch/tabs |
| lg | 24px | Former section-title gaps — **replaced by tab boundaries** inside branch detail (no stacked「匹配条件」+「响应配置」titles in one scroll) |
| identity-strip-py | sm (8px) | Sticky identity strip vertical padding |
| tab-panel-pt | sm (8px) | First content inset under AntD Tabs nav |
| try-match-min-h | 160px | Reserved vertical space for Phase 18 mount (Empty centered) |

Exceptions: none. Do not introduce a second scroll container that traps focus away from Drawer body; sticky strip uses `position: sticky` within Drawer body scroll.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3.

| Role | Size | Weight | Line Height | Phase 17 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Tab labels, form fields, Empty description, helpers |
| Label | 14px | 600 | 1.5 | Form labels; identity strip labels optional |
| Heading | 20px | 600 | 1.4 | Drawer title only — unchanged |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Sticky identity method+path | `Typography.Text strong` or mono-friendly default — Body 14px / 600 for method; path Body 14px / 400 |
| Tab labels | AntD Tabs default — Simplified Chinese locked labels below |
| Branch rail title | `Typography.Title level={5}` — existing「响应分支」 |
| Try-match shell title | Body/Label — see Copywriting (`试匹配（不发真实请求）`) |
| Empty description | `Typography.Text type="secondary"` — 14px / 400 |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–15.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Drawer, Cards, Form, identity strip bg |
| Accent (10%) | `#1677ff` (`colorPrimary`) | Drawer `保存`; active branch border; Tabs ink bar; focused controls |
| Destructive | `#ff4d4f` (`colorError`) | Delete branch; validation |
| Warning | `#faad14` (`colorWarning`) | Extended-fault `Alert` (unchanged Phase 10) |

Accent reserved for: primary CTA `保存`; active branch left border / bg tint (`#f0f5ff`); Tabs ink; focus rings. **Not** used for Empty/placeholder chrome or try-match disabled CTA.

Branch rail Tags (status / 模板 / 脚本 / 默认 / fault / 延迟) — **unchanged** Phase 9–10 colors.

Identity strip: solid `colorBgContainer` + subtle bottom border (`colorBorderSecondary`) so sticky content separates from scrolling tab body.

---

## Copywriting Contract

Language: **Simplified Chinese**. Wire enums and HTTP tokens stay English on the wire.

### Primary CTA & drawer chrome

| Element | Copy |
|---------|------|
| Primary CTA | `保存` (Drawer footer) — unchanged |
| Cancel | `取消` — unchanged |
| Dirty close confirm | Unchanged Phase 3 |
| Conflict Alert | Unchanged |

### Studio section tabs (D-01) — locked labels

| Tab key (suggested) | Visible label | Role |
|---------------------|---------------|------|
| `matching` | `匹配` | Query/Header/Body matching via `MatchingRuleFields` |
| `responses` | `响应` | statusCode, contentType, response headers, body mode/editors |
| `faults` | `故障` | faultMode, delayMs, timeoutStyle, malformedPreset + helpers/Alerts |
| `try-match` | `试匹配` | Phase 17 shell only |

**Do not** use English tab labels in the UI. **Do not** keep Matching + Response + Fault as one continuous vertical scroll.

### Sticky identity strip (D-03)

| Element | Copy / behavior |
|---------|-----------------|
| Live method + path | Reflect Form `method` + `path` (e.g. `GET /users/{id}`) — always visible while editing |
| Path type Tag | Existing `精确` / `路径参数` / `通配` / `正则` when `pathTypeHint` set |
| Secondary「接口」fields | Priority / enabled / description / pathType may sit in compact strip or Collapse above tabs — **must not** hide method+path |

### Branch rail (D-02)

| Element | Copy |
|---------|------|
| Section title | `响应分支` |
| Add CTA | `+ 添加分支` |
| Default empty name | `分支 {n}` |
| Branch actions | Existing aria-labels (`上移分支` / `下移分支` / `复制分支` / `删除分支`) |

### Matching tab (D-04, D-06)

| Element | Spec |
|---------|------|
| Content | **Only** existing `MatchingRuleFields` (prefix `['responses', branchIndex]`, `disabled={branch.isDefault}`) |
| Section title | Optional omit outer「匹配条件」H5 — Tabs label already says `匹配`; keep inner MatchingRuleFields Query/Header/Body chrome unchanged |
| Help / summaries / quick-add | Unchanged Phase 14–15 — **relocate/compose, do not rewrite** |

### Responses tab (D-04)

| Element | Fields / copy |
|---------|---------------|
| Contents | `statusCode` (+ presets), `contentType`, response `headers` Form.List, `responseBodyMode` Segmented, body helpers/cheat sheets, `body` editor |
| **Exclude** | MatchingRuleFields; faultMode / timeoutStyle / malformedPreset / delayMs (those live on 故障) |
| Optional | When `faultMode` set — short secondary note or reuse warning that extended fault overrides status/body (D-05) |

### Faults tab (D-04, D-05)

| Element | Fields / copy |
|---------|---------------|
| Contents | `faultMode`, help paragraph (`faultHelpText`), conditional `timeoutStyle` / `malformedPreset`, **`FAULT_ALERT_MESSAGE` warning Alert**, `delayMs` + presets + 清除延迟 |
| Alert copy (locked existing) | `当前已启用扩展故障：保存后 Mock 面不会写出下方的状态码、Header 与 Body（字段仍可编辑，切回「无」后生效）。` — keep wording; “下方” may now mean「响应」tab — if copy feels wrong after split, planner may tweak to「响应」tab without changing meaning |
| Help texts | Existing `faultHelpText` strings — preserve |

### Try-match tab shell (D-08, D-09) — locked

| Element | Copy |
|---------|------|
| Shell title / label | **`试匹配（不发真实请求）`** — must appear verbatim (Phase 18 must not rebrand) |
| Empty / placeholder body | Short explanation that Phase 18 will add paste / log-seed / run — e.g. `即将提供：粘贴请求、从调用日志填充、运行试匹配（不调用 Mock 面）。` |
| Primary action | Disabled button **`运行试匹配`** **or** Empty description only with secondary text **`即将提供`** — either acceptable; **no** API calls |
| Forbidden in Phase 17 | Paste editors, log picker, result attribution panel, admin try-match API |

### Save feedback

Unchanged Phase 3–10 success/error toasts and dynamic script/template errors (still jump to offending branch index).

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Drawer | `Drawer` width 960 | Unchanged footer Cancel/Save |
| Identity strip | `Flex` + watched `method`/`path` (+ optional Tag) | Sticky under title; D-03 |
| Endpoint basics | Existing Form items; optional `Collapse` | Priority, enabled, description — above rail/tabs |
| Branch rail | Existing listbox + actions | Persistent; D-02 |
| Branch detail Card | `Card size="small"` | Branch name / enabled / reorder / copy / delete / default / description **above** Tabs |
| Studio Tabs | `Tabs` | Labels `匹配` \| `响应` \| `故障` \| `试匹配`; default `匹配` |
| Matching panel | `MatchingRuleFields` | Compose only — D-06 |
| Responses panel | Existing response fields | Split from matching/faults |
| Faults panel | Existing fault + delay fields + Alert | D-05 |
| Try-match shell | Presentational wrapper + `Empty` | `data-testid="try-match-panel"` |

### data-testid contract (RTL) — D-10

| Control | testid |
|---------|--------|
| Try-match panel root | **`try-match-panel`** |
| Studio tabs (optional) | `matching-studio-tabs` if helpful for queries |
| Matching host (optional) | Prefer asserting `MatchingRuleFields` content / existing QH testids under Matching tab |

Minimum Vitest coverage (D-10):

1. Tabs **匹配 / 响应 / 故障 / 试匹配** exist  
2. `MatchingRuleFields` still mounts under **匹配**  
3. `try-match-panel` + placeholder / `试匹配（不发真实请求）` visible on **试匹配**  
4. Method + path remain visible with form values (identity strip)

Prefer host pattern `--maxWorkers=1 --pool=threads`. No Playwright required for Phase 17.

### New / modified files

| File | Action |
|------|--------|
| `mock-board-ui/src/components/EndpointDrawer.tsx` | **Edit** — IA: sticky identity, Tabs split, compose MatchingRuleFields, try-match tab |
| `mock-board-ui/src/components/TryMatchPanel.tsx` (or inline shell) | **Add** — thin presentational empty shell; `data-testid="try-match-panel"` |
| `mock-board-ui/src/components/EndpointDrawer.test.tsx` | **Extend** — D-10 layout/shell cases; keep JSON_ASSERT edit cases |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | **Do not rewrite** — import/compose only |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | **Keep green** — no behavior rewrite |
| `mock-board-ui/src/api/endpoints.ts` | **Do not change** wire types (D-07) |

---

## Layout & Structure

### Drawer vertical order (STUDIO-01)

```
┌─────────────────────────────────────────────────────────────┐
│ Drawer title (新建接口 / 编辑接口 — …)                         │
├─────────────────────────────────────────────────────────────┤
│ [sticky] Identity strip: METHOD + path  (+ pathType Tag?)   │  ← always visible
├─────────────────────────────────────────────────────────────┤
│ 接口信息 compact: enabled · priority · description           │  ← may Collapse
│   (method/path editors may live here OR in strip — either    │
│    way live values stay visible in sticky strip)             │
├─────────────────────────────────────────────────────────────┤
│ ┌ branch rail ──┐  ┌ branch detail ───────────────────────┐ │
│ │ 响应分支       │  │ name · enabled · ↑↓ copy delete      │ │
│ │ [list…]        │  │ 设为默认 · 分支描述                   │ │
│ │ + 添加分支     │  │ Tabs: 匹配 | 响应 | 故障 | 试匹配     │ │
│ └────────────────┘  │ ┌ panel ──────────────────────────┐ │ │
│                      │ │ (active tab content)             │ │ │
│                      │ └────────────────────────────────┘ │ │
│ └────────────────────┴────────────────────────────────────┘ │
├─────────────────────────────────────────────────────────────┤
│ Footer: 取消 · 保存                                          │
└─────────────────────────────────────────────────────────────┘
```

### Tab content split (D-04)

```
匹配:     MatchingRuleFields only
响应:     statusCode · contentType · headers · responseBodyMode · body editors
故障:     faultMode · helpers · timeout/malformed · FAULT Alert · delayMs
试匹配:   TryMatchPanel shell (Empty + locked copy + testid)
```

**Do not** duplicate MatchingRuleFields into 响应. **Do not** put try-match as a footer under 匹配 (D-08).

### Sticky identity strip

| Rule | Spec |
|------|------|
| Placement | Under Drawer title, above branch/tabs (or enhanced title region) |
| Content | Live Form `method` + `path` |
| Behavior | Sticky within Drawer body scroll; do not hide behind collapsed「基本信息」only |
| Editors | Method/path Form.Items remain editable in 接口 strip; sticky region may be read-only mirror **or** contain the same controls — prefer one editable source + visible mirror if sticky is read-only |

### Branch rail vs tabs (D-02)

| Event | Behavior |
|-------|----------|
| Switch tab | Same `selectedBranchIndex`; Form dirty state preserved |
| Switch branch | Tabs show that branch’s fields; **reset active tab to `匹配`** (recommended default) |
| Form.List indexing | Unchanged `responses[branchIndex]` |

---

## Responsive (`isStacked`)

Reuse existing flag: `window.matchMedia('(max-width: 767px)')` → `isStacked`.

| Viewport | Layout |
|----------|--------|
| `!isStacked` (≥768px) | Row Flex: branch rail `width: 240`, `flexShrink: 0`; detail `flex: 1; minWidth: 0` |
| `isStacked` (<768px) | Column Flex: branch rail `width: 100%`, `maxHeight: 200`, `overflowY: auto` **above** detail; tabs full width |

| Concern | Spec |
|---------|------|
| Tabs | Remain usable full-width; AntD may scroll tab bar — do not drop 试匹配 off-screen without scroll |
| Sticky strip | Remains full width above stacked rail |
| Drawer width | Keep 960 on desktop; on narrow viewports AntD Drawer typically goes near full viewport — no new width token |
| Touch | Branch list options and tab hits ≥ existing density; no new mobile-only chrome |

---

## Interaction Rules

### Tabs (D-01)

| Rule | Spec |
|------|------|
| Chrome | Ant Design `Tabs` — not Collapse, not single long scroll for Matching/Response/Fault |
| Default | Active key = `matching` (`匹配`) on open |
| State | Switching tabs must **not** remount the whole Form; preserve dirty branch values |
| Destroy | Do **not** use `destroyOnHidden` on tab panels in a way that wipes Form.List field state |

### MatchingRuleFields (D-06, D-07)

| Rule | Spec |
|------|------|
| Compose | EndpointDrawer imports and hosts under Matching tab only |
| Mappers | No changes to `buildQueryRules` / `buildHeaderRules` / `buildBodyRule` / wire shapes |
| Tests | Existing MatchingRuleFields suites stay green; new tests target EndpointDrawer IA |

### Try-match shell (D-08, D-09)

| Rule | Spec |
|------|------|
| Location | Fourth tab `试匹配` |
| API | **Zero** admin try-match calls in Phase 17 |
| Mount | Root element `data-testid="try-match-panel"` for Phase 18 |
| Actions | Disabled or absent —「即将提供」empty state only |

### Fault / response Alert continuity (D-05)

| Rule | Spec |
|------|------|
| Warning Alert | Still shown when extended `faultMode` selected |
| Help paragraph | Always visible under fault Select (Phase 10) |
| Delay required | Timeout still requires `delayMs` validation — unchanged |

### Non-goals (D-11)

Do not implement: live send, OR groups, log snapshot storage, boolean AST, paste/log-seed/run try-match.

---

## Form Field Mapping (unchanged wire — D-07)

| Concept | API (JSON) | Form path | Tab |
|---------|------------|-----------|-----|
| Query/Header/Body match | `queryRules` / `headerRules` / `bodyRule` | `responses[n].…` via MatchingRuleFields | 匹配 |
| Status / CT / headers / body | existing | `responses[n].statusCode` etc. | 响应 |
| Fault / delay | `faultMode` / `timeoutStyle` / `malformedPreset` / `delayMs` | same paths | 故障 |
| Endpoint identity | `method` / `path` / priority / enabled / description | top-level Form | sticky + 接口 strip |

**Save / load:** existing `branchToForm` / `buildBranchPayload` / `buildConfig` — **no** semantic change.

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Studio Tabs | Keyboard arrow navigation (AntD default); selected tab `aria-selected` |
| Branch list | Keep `role="listbox"` / `option` / `aria-selected` |
| Identity strip | Method+path text available to AT (not CSS-only decorative) |
| Try-match panel | `data-testid="try-match-panel"`; title text `试匹配（不发真实请求）` in accessible name/heading |
| Disabled run CTA | If present, `disabled` + visible「即将提供」context — not silent dead control |
| Hidden branch panels | Continue `aria-hidden` when not selected |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (research: zero new deps) | N/A |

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
