---
phase: 21
slug: panel-near-miss
status: approved
shadcn_initialized: false
preset: none
created: 2026-08-05
reviewed_at: 2026-08-05
---

# Phase 21 — UI Design Contract

> Visual and interaction contract for **TryMatchPanel near-miss section only** (NEAR-01…04 panel surface).
> **Extends** Phase 18 result region: after hit/miss attribution, list capped runner-up branches with Chinese failed-rule summaries.
> Tokens continue Phase 3–20 (Ant Design 6.4.x default light, Simplified Chinese).
> **Out of scope:** Call Logs near-miss (MATCH-F08-LOG); mock 404 near-miss (NEAR-F01); live send chrome (Phase 22); numeric distance display; Matching Studio / seed / run CTA redesign; new npm deps.

**Locked decisions:** `21-CONTEXT.md` D-01…D-11. Discretion defaults from `21-RESEARCH.md` (--auto).

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged; **zero new npm deps** (D-10) |
| Icon library | `@ant-design/icons` — **none required** for near-miss (no icon-only actions). Do not add packages |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Host chrome | EndpointDrawer 试匹配 tab / `TryMatchPanel` — evaluate-only; CallLogsPage **untouched** |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Phase 21 edits **only** the Try Match **result region** (+ `api/tryMatch.ts` types for `nearMisses`). Do **not** change panel title, sample editors, log seed, primary CTA, Attribution Descriptions, or Call Logs.

### Discretion resolutions (--auto)

| Area | Decision | Source |
|------|----------|--------|
| Section title | **`接近命中的分支`** | RESEARCH discretion |
| Empty near-miss | **Omit** entire section when `nearMisses.length === 0` — no empty-state chrome | D-09 + RESEARCH |
| Numeric `distance` | **Hide** in UI (sort-only; do not show score/Tag) | RESEARCH open Q2 |
| Layout component | Ant Design **`List` `size="small"`** under a strong section label — Collapse optional only if ≥3 items feels long; default = always-expanded List | D-09 |
| Branch label | Prefer `branchName`; fallback `branchId`; optional `#branchListIndex` in secondary text | Align Phase 18 OutcomeTags |
| Failed dimensions | Render server `failedQuery` / `failedHeader` / `failedBody` (and OR semantics strings) — **no** client assert string builder | D-07 |
| Focal point | Near-miss is **tertiary** under attribution; primary remains **运行试匹配**; never Button / primary CTA | D-09 / Pitfall 4 |

---

## Spacing Scale

**Continuity:** multiples of 4; Phase 3–20 scale. Near-miss block uses:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Dimension Tag gaps; inline wrap gaps |
| sm | 8px | Section title ↔ List; List.Item internal stack; dimension label ↔ summary |
| md | 16px | Near-miss block `marginTop` after Attribution Descriptions; List item vertical rhythm |
| lg | 24px | Reserved — unused in near-miss (keep attribution ↔ near-miss at md) |
| xl | 32px | Reserved — unused |
| 2xl | 48px | Reserved — unused |
| 3xl | 64px | Reserved — unused |

Exceptions: none. Do **not** introduce 10/12/14px gaps. Result region left accent border remains Phase 18 `2px solid #1677ff` (chrome continuity — not a spacing-scale token). Near-miss sits **inside** `try-match-result` (same left border), not a second bordered card.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3 / 18 / 20.

| Role | Size | Weight | Line Height | Phase 21 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Failure summaries, OR preface, secondary branch index |
| Label | 14px | 600 | 1.5 | Section title **接近命中的分支**; dimension labels (Query / Header / Body) |
| Heading | 20px | 600 | 1.4 | Drawer title only — **unchanged** |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Section title | `Typography.Text strong` **or** `Title level={5}` with `margin` matching result sub-blocks — text **`接近命中的分支`** |
| Branch name | Body 14px / 600 (strong span) — primary line of each List item |
| Branch meta | `Typography.Text type="secondary"` — e.g. `#3` when `branchListIndex` present |
| Failure lines | Body 14px / 400; path/op expected/actual may use `fontFamily: 'monospace'` for wire values |
| OR semantics | Body 14px; server string must include **组内且** / **组间或** vocabulary when applicable — render as-is |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–20.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App background (outside drawer) |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Panel / result surface |
| Accent (10%) | `#1677ff` (`colorPrimary`) | **运行试匹配** only (+ existing result left border / focus) — **not** near-miss |
| Destructive | `#ff4d4f` (`colorError`) | Existing API error Alerts only — not near-miss |
| Warning | `#faad14` (`colorWarning`) | Optional diagnose warning via existing `warnings[]` Alert path — not near-miss list chrome |

**Accent reserved for (only):**
1. Primary CTA **运行试匹配** (`Button type="primary"`) — Phase 18 lock
2. Focus rings on sample editors
3. Result region left border (`2px solid #1677ff`) — Phase 18 continuity

**Not** accent: near-miss section title, List items, dimension Tags, failure text, Collapse headers (if used).

### Near-miss Tag / List chrome

| Element | Spec |
|---------|------|
| Dimension labels | Plain secondary Text **or** default `Tag` (no `color="processing"` flood) — labels `Query` / `Header` / `Body` |
| List | Default AntD `List` — no custom accent border, no Card wrapper |
| Forbidden | `Button type="primary"` / 「发送」/ 「推荐」/ score badges using primary blue |

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP method tokens, JSONPath, ops, and wire `expected`/`actual` stay as server-supplied (English allowed on wire values).

### Locked chrome (must not change)

| Element | Copy |
|---------|------|
| Panel title | **`试匹配（不发真实请求）`** |
| Primary CTA | **`运行试匹配`** |
| Result heading | **`试匹配结果`** |
| Source Tags | **`未保存草稿`** / **`已保存`** |
| Studio tab | `试匹配` |
| Call Logs | **No** near-miss section or copy |

### Near-miss section (new)

| Element | Copy |
|---------|------|
| Section title | **`接近命中的分支`** |
| Visibility | Render **only when** `result.nearMisses?.length > 0` |
| Empty | **Omit** — no「暂无接近命中」heading, no Empty illustration |
| Branch line | `{branchName \|\| branchId}` + optional secondary `# {branchListIndex}` |
| Query failures | Label **`Query`** → list each `failedQuery[]` string from server |
| Header failures | Label **`Header`** → list each `failedHeader[]` string from server |
| Body failures | Label **`Body`** → render each `failedBody` entry’s server `summary` (and structured path/op/expected/actual if present) |
| OR-group | Display server preface/summary containing **`组间或`** / **`组内且`** — e.g. `组间或：最接近的一组仍失败（组内且）…` — **do not** rebuild in React |
| Distance | **Do not** show `distance` number, 「距离」, 「得分」, or rank score Tag |
| Helper (optional one-liner) | Secondary: `以下分支未命中；按失败规则接近程度排序（诊断用，不改变实际命中）。` — optional; omit if clutter |

### Forbidden copy / chrome

| Forbidden | Reason |
|-----------|--------|
| 「推荐分支」「建议发送」「真发」「发送请求」 | Confuses Phase 22 live-send; D-09 |
| 「匹配分数」+ numeric distance | Distance is diagnostic sort only |
| Near-miss on Call Logs / log expand | NEAR-03 / MATCH-F08-LOG deferred |
| Client-built assert failure sentences | D-07 — React render-only |

### Empty / error (phase surface)

| Situation | Copy / behavior |
|-----------|-----------------|
| `nearMisses` empty / absent | Omit section (not an error) |
| Evaluate API error | Phase 18 error Alert unchanged — near-miss not shown |
| Partial diagnose (`warnings[]`) | Prefer existing result/warnings Alert path; e.g. server may send `近失诊断：请求体不可解析为 JSON` — show via existing warnings display if already present; **do not** invent a second near-miss error Alert |
| Destructive | None in near-miss |

### Primary CTA (unchanged)

| Surface | Primary CTA |
|---------|-------------|
| Try Match panel | **`运行试匹配`** |
| Near-miss block | **None** — diagnostic List only |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Near-miss root | `div` | `data-testid="try-match-near-misses"`; inside `try-match-result` |
| Section title | `Typography.Text strong` or `Title level={5}` | **接近命中的分支** |
| List | `List` `size="small"` `split` | `dataSource={result.nearMisses}` |
| List item body | `Space direction="vertical" size={4\|8}` | Branch label + dimension blocks |
| Dimension label | `Typography.Text type="secondary"` or default `Tag` | Query / Header / Body |
| Failure lines | `ul`/`li` or stacked `Text` | Monospace optional for paths/values |
| Collapse | Optional `Collapse` wrapping List when product wants fold — **default: no Collapse**, always show List | D-09 allows List/Collapse |
| Call Logs | — | **Do not** import or render near-miss |

### data-testid contract (RTL)

| Control | testid |
|---------|--------|
| Near-miss section root | **`try-match-near-misses`** (required when visible) |
| Result region | **`try-match-result`** (existing) |
| Panel root / run | Unchanged Phase 18 locks |

### Minimum Vitest coverage (D-10 / D-11)

1. Evaluate fixture with `nearMisses.length > 0` → section title **接近命中的分支** + branch label visible under `try-match-near-misses`
2. Fixture with OR body summary containing **组间或** and/or **组内且** → text present (server string rendered)
3. Fixture with `nearMisses: []` or omitted → **no** `try-match-near-misses` in document
4. Assert **no** visible numeric `distance` (e.g. do not show raw `1.999` / 「距离」)
5. Existing Phase 18 title / **运行试匹配** / attribution tests remain green

### Files touched (UI)

| File | Action |
|------|--------|
| `mock-board-ui/src/components/TryMatchPanel.tsx` | **Edit** — near-miss List below Attribution Descriptions |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | **Expand** — list / omit / Chinese copy |
| `mock-board-ui/src/api/tryMatch.ts` | **Edit** — `NearMissCandidate` / `failedBody` types |
| `mock-board-ui/src/components/CallLogsPage.tsx` | **Do not** edit for near-miss |

---

## Layout & Structure

### Result region vertical order (Phase 21 delta)

```
┌─ try-match-result (border-left accent) ───────────────────┐
│ 试匹配结果  · Tag 未保存草稿|已保存                         │
│ Outcome Tags · 命中分支 / 默认兜底 / 无接口匹配             │
│ Descriptions: 配置状态码 / 计分说明 / 命中规则 / 兜底说明   │
│                                                           │
│ 接近命中的分支          ← NEW when nearMisses.length > 0  │
│  List                                                     │
│   ├─ Branch A (#2)                                        │
│   │    Query: …                                           │
│   │    Header: …                                          │
│   │    Body: 组间或：…（组内且）…                           │
│   └─ Branch B …  (≤ K=5 server-capped)                    │
└───────────────────────────────────────────────────────────┘
```

### Visual hierarchy (focal points)

1. **First:** Primary CTA **运行试匹配** (accent) — Phase 18 lock  
2. **Second:** Result outcome + attribution Descriptions  
3. **Third:** Near-miss List (**接近命中的分支**) — diagnostic, secondary density  
4. Sample editors / log seed unchanged secondary/tertiary roles  

### Responsive (`isStacked`)

| Viewport | Spec |
|----------|------|
| `!isStacked` | Full-width List inside result; wrap Tags with `xs` gap |
| `isStacked` | Same stack; no horizontal overflow; List items wrap failure text |

---

## Interaction Rules

### When near-miss appears

| Condition | Behavior |
|-----------|----------|
| After successful evaluate; `nearMisses.length > 0` | Show section (hit **or** miss — server always may attach runner-ups) |
| `nearMisses` empty / missing | Omit section |
| Evaluate in flight | Do not show stale near-miss from previous run **or** clear with previous result replacement (same as attribution: replace whole `result`) |
| Evaluate error | Clear prior result (existing) → no near-miss |

### Safety / dual-plane

| Forbidden in UI | Spec |
|-----------------|------|
| Live send / 「真发」 from near-miss | No buttons, menus, or row click → send |
| Persist claim | Do not imply near-miss is stored on 调用日志 |
| Call Logs render | Zero `nearMiss` references in CallLogsPage |
| Override winner chrome | Do not restyle OutcomeTags based on distance; winner stays Phase 18 Tags |

### Loading & errors

| State | Spec |
|-------|------|
| Run loading | Existing CTA `loading` only |
| Near-miss partial warning | Prefer server `warnings[]` already shown in panel if applicable — no dedicated near-miss Spinner |

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Section title | Visible text **接近命中的分支** (not color-only) |
| Branch items | Text labels for branch name/id — List items not icon-only |
| Dimension blocks | Text labels Query / Header / Body associated with failure lists |
| Distance | Not shown — no color-only “closeness” bars |
| Keyboard | Tab order unchanged: sample → seed → run → result (near-miss is static content after attribution) |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (D-10) | N/A — 2026-08-05 |

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** approved 2026-08-05

### Checker notes (gsd-ui-checker — inline --auto)

| Dimension | Verdict | Notes |
|-----------|---------|-------|
| 1 Copywriting | PASS | Section title specific; no generic Submit; empty = omit (declared); errors reuse Phase 18 paths; forbidden send/score copy locked |
| 2 Visuals | PASS | Focal hierarchy: run CTA → attribution → near-miss tertiary; List text-labeled |
| 3 Color | PASS | 60/30/10; accent reserved to run CTA / focus / result border — near-miss explicitly excluded |
| 4 Typography | PASS | 14/20/30 + 400/600; body LH 1.5 |
| 5 Spacing | PASS | 4/8/16/24/32/48/64 only; 2px result border is chrome continuity |
| 6 Registry Safety | PASS | No shadcn/third-party; AntD 6.4 locked; zero new deps |

---

## UI-SPEC COMPLETE
