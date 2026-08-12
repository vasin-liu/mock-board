---
phase: 25
slug: call-log-near-miss
status: approved
shadcn_initialized: false
preset: none
created: 2026-08-12
reviewed_at: 2026-08-12
---

# Phase 25 — UI Design Contract

> Visual and interaction contract for **Call-log Near-Miss** (LOGN-01…03): extract shared `NearMissSection` + CallLogs expand honesty Alerts + isomorphic near-miss List.
> **Extends** Phase 21 try-match near-miss presentation and Phase 20 CallLogs expand / seed-warning Alert tone.
> Tokens continue Phase 3–24 (Ant Design 6.4.x default light, Simplified Chinese).
> **Out of scope:** Persist near-miss UI / Flyway columns (LOGN-F01); mock 404 near-miss (NEAR-F01); redesign CallLogs **table chrome** or filters; redesign EndpointDrawer / Matching Studio / TryMatch sample editors; new npm deps; historical config versioning UX.

**Locked decisions:** `25-CONTEXT.md` D-01…D-13. Discretion defaults from `25-RESEARCH.md` (--auto).

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged; **zero new npm deps** (D-13) |
| Icon library | `@ant-design/icons` — **none required** for near-miss / honesty Alert (`Alert showIcon` uses AntD built-in). Do not add packages |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Host chrome | CallLogs expand panel only (+ extract shared section used by TryMatchPanel). **Do not** redesign table columns, filters, page title, or EndpointDrawer shell |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Phase 25 edits **shared near-miss presentation** and **CallLogs expand diagnostic block** only. TryMatchPanel must keep Phase 21 visual contract after extract (same List markup, title, hide distance). Snapshot section / attribution blocks from Phase 7/20 stay as-is.

### Discretion resolutions (--auto)

| Area | Decision | Source |
|------|----------|--------|
| Shared module path | **`mock-board-ui/src/components/NearMissSection.tsx`** (+ `NearMissSection.test.tsx`) | RESEARCH discretion A7 |
| Call-log testid | Wrapper/root **`log-near-misses`** via shared prop `data-testid` (Try Match default remains **`try-match-near-misses`**) | D-02 + RESEARCH |
| Honesty wire | Server-owned Chinese **`warnings: string[]`** on diagnose response — React renders Alert only (no FE string-match branching required) | D-12 Option A |
| Cache | **Refetch** diagnose on every expand mount (no per-id memo in v2.4 MVP) | RESEARCH A6 |
| Alert title | **`接近命中诊断不完整`** for all honesty levels (Phase 20 pattern: one title, body varies) | --auto continuity with `日志填充不完整` |
| Alert testid | **`log-near-miss-honesty`** | --auto |
| Expand placement | After existing attribution / 兜底说明 — tertiary diagnostic block at **end** of expand (mirrors try-match tertiary under attribution) | --auto |
| Config-drift note | One secondary line under Alert / section when diagnose succeeds: runner-ups = **current** config | RESEARCH open Q4 — thin |
| Empty near-miss | **Omit** shared List when `nearMisses.length === 0`; honesty Alert may still show alone | D-11 + Phase 21 empty rule |
| Focal point | Call Logs primary remains **刷新**; near-miss is diagnostic-only (no Button / primary CTA) | Phase 20 CTA lock |

---

## Spacing Scale

**Continuity:** multiples of 4; Phase 3–24 scale. Phase 25 surfaces use:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Dimension list gaps; Tag wrap (unchanged table cells) |
| sm | 8px | Section title ↔ List; Alert ↔ NearMissSection; title `marginBottom` |
| md | 16px | Expand panel padding (existing); shared NearMissSection `marginTop` when mounted under try-match result; Alert block top spacing inside expand |
| lg | 24px | Between expand sections (请求信息 → 快照 → 响应 → attribution → **接近命中**) — match Phase 20 `marginTop: 24` rhythm |
| xl | 32px | Reserved — unused |
| 2xl | 48px | Reserved — unused |
| 3xl | 64px | Reserved — unused |

Exceptions: none. Do **not** introduce 10/12/14px gaps. Expand left accent border remains `2px solid #1677ff` (Phase 7 chrome — not a spacing-scale token). Near-miss sits **inside** the existing expand panel; do **not** add a second bordered card or redesign the table.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3 / 18 / 20 / 21.

| Role | Size | Weight | Line Height | Phase 25 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Honesty Alert description; failure summaries; config-drift secondary note |
| Label | 14px | 600 | 1.5 | Section title **接近命中的分支**; Alert `message`; dimension labels Query / Header / Body |
| Heading | 20px | 600 | 1.4 | Page title `调用日志` only — **unchanged** |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Honesty Alert title | Label weight via AntD Alert `message` — **`接近命中诊断不完整`** |
| Honesty Alert body | Body 14px / 400; `whiteSpace: 'pre-line'` when multi-line server `warnings[]` |
| Near-miss section title | `Typography.Text strong` — **`接近命中的分支`** (identical to Phase 21) |
| Branch name | Body 14px / 600 |
| Branch meta | `Typography.Text type="secondary"` — `# {branchListIndex}` |
| Failure lines | Body 14px / 400; monospace for wire values (Phase 21 parity) |
| Config-drift note | `Typography.Text type="secondary"` — 14px / 400 |
| Loading | Secondary Text **`加载接近命中…`** beside small Spin |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–24.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | Call Logs page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Expand surface |
| Accent (10%) | `#1677ff` (`colorPrimary`) | Expand row left border; focus rings; page **刷新** primary — **not** near-miss List / honesty Alert |
| Destructive | `#ff4d4f` (`colorError`) | Existing API / clear errors only — not near-miss |
| Warning | `#faad14` (`colorWarning`) | Honesty Alert `type="warning"` (Phase 20 seed-warning tone) |

**Accent reserved for (only):**
1. Call Logs primary **刷新** (`Button type="primary"`) — Phase 7/20 lock
2. Focus rings on expand / table controls
3. Expanded row left border (`2px solid #1677ff`) — Phase 7 continuity
4. Try Match primary **运行试匹配** + result left border — Phase 18/21 (unchanged host)

**Not** accent: honesty Alert, near-miss section title, List items, dimension labels, config-drift note, loading Spin.

### Honesty / near-miss chrome

| Element | Spec |
|---------|------|
| Honesty Alert | `Alert type="warning" showIcon` — same semantic family as `try-match-log-seed-warning` |
| Near-miss List | Default AntD `List` `size="small"` — no Card, no accent border, no score Tags |
| Forbidden | `Button type="primary"` / 「推荐」/ 「发送」/ numeric distance / primary-blue score badges |

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP method tokens, JSONPath, ops, and wire `expected`/`actual` stay as server-supplied (English allowed on wire values).

### Locked chrome (must not change)

| Element | Copy |
|---------|------|
| Call Logs page title | `调用日志` |
| Primary CTA (page) | **`刷新`** |
| Expand sections | `请求信息` / `请求快照` / `响应信息` / Stage titles / `兜底说明` — unchanged |
| Snapshot truncated Tag | **`已截断`** |
| Try Match panel title | **`试匹配（不发真实请求）`** |
| Try Match primary CTA | **`运行试匹配`** |
| Near-miss section title (both surfaces) | **`接近命中的分支`** |
| Seed warning testid / title | Unchanged Phase 20 (`try-match-log-seed-warning` / `日志填充不完整`) |

### Shared NearMissSection (LOGN-01 — isomorphic with Phase 21)

| Element | Copy |
|---------|------|
| Section title | **`接近命中的分支`** |
| Visibility | Render List **only when** `nearMisses.length > 0` |
| Empty List | **Omit** — no「暂无接近命中」Empty illustration |
| Branch line | `{branchName \|\| branchId}` + secondary `# {branchListIndex}` |
| Query / Header / Body | Labels **`Query`** / **`Header`** / **`Body`** → server summary strings only |
| Distance | **Do not** show `distance`, 「距离」, 「得分」, or rank score Tag |
| Helper (optional) | Prefer omit on Call Logs to reduce clutter; Try Match may keep optional Phase 21 one-liner if already present |

### Call Logs honesty Alert (LOGN-03)

**Behavior:**
- After diagnose response: show `Alert type="warning" showIcon` when `warnings.length > 0` (server covers absent / truncated / multipart-opaque).
- When `warnings` empty: **hide** Alert.
- Alert `message`: **`接近命中诊断不完整`** for all honesty cases.
- Alert `data-testid`: **`log-near-miss-honesty`**.
- Prefer join server `warnings[]` with newlines (`whiteSpace: 'pre-line'`). Fallback Chinese below only if a client must render before/without server strings (prefer server ownership).

| Honesty case | Fallback description (Simplified Chinese) |
|--------------|-------------------------------------------|
| Snapshot **absent** / METHOD_PATH_ONLY | `该调用未保存完整请求快照（快照默认关闭或缺失）。\n接近命中仅基于方法/路径等可用维度，不能视为完整 Body 诊断。` |
| Snapshot **truncated** / BODY_PARTIAL | `请求快照 Body 已截断。\n接近命中勿视为完整 Body 诊断；可用维度仍会尽力展示。` |
| **Multipart opaque** / overflow / summary-only / file parts | `multipart 快照仅为摘要（或含文件部件/溢出）。\nBody 字段诊断可能不完整，请勿当作完整断言结果。` |

| Element | Copy |
|---------|------|
| Config-drift secondary | `接近命中按当前接口配置重新计算；日志中的历史命中分支不变。` — show when diagnose succeeds (even if warnings empty); `type="secondary"` |
| Loading | `加载接近命中…` |
| Diagnose network / 404 | `接近命中诊断加载失败，请收起后重试` |
| Empty nearMisses + warnings | Alert alone — **valid**; do not invent fake branches |
| Empty nearMisses + no warnings | Omit Alert and omit NearMissSection (silent OK only when diagnosis complete) |

### Forbidden copy / chrome

| Forbidden | Reason |
|-----------|--------|
| 「推荐分支」「建议命中」「真发」「发送请求」 | Dual-plane / Phase 22 confusion |
| 「匹配分数」+ numeric distance | Distance is sort-only (Phase 21) |
| Implying Alert + list = complete body diagnosis | D-11 / Pitfall 5 |
| Claiming near-miss is stored on 调用日志 | LOGN-F01 / D-04 |
| Redesigning table column headers / empty `暂无调用记录` | Out of scope |
| Duplicated second List markup in CallLogs | Pitfall 7 / LOGN-01 |

### Empty / error (phase surface)

| Situation | Copy / behavior |
|-----------|-----------------|
| `nearMisses` empty, no warnings | Omit section + Alert |
| `nearMisses` empty, warnings present | Honesty Alert only |
| `nearMisses` non-empty + warnings | Alert **above** List — both visible |
| Diagnose in flight | Spin + `加载接近命中…`; do not flash prior row’s near-miss |
| Diagnose error | Danger/secondary error text with retry path above; no fake List |
| Destructive | None new |

### Primary CTA (phase surface)

| Surface | Primary CTA |
|---------|-------------|
| Call Logs page | **`刷新`** (unchanged) |
| Expand near-miss block | **None** — diagnostic Alert + List only |
| Try Match panel | **`运行试匹配`** (unchanged) |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Shared `NearMissSection` | `div` + `Typography.Text strong` + `List` `size="small"` `split` | Extract from TryMatchPanel; props: `nearMisses`, optional `data-testid` (default `try-match-near-misses`) |
| Call-log near-miss wrapper | Same shared root **or** outer `div` | Must expose **`data-testid="log-near-misses"`** when List visible (testid on shared root via prop is preferred) |
| Honesty Alert | `Alert type="warning" showIcon` | `data-testid="log-near-miss-honesty"`; render when `warnings.length > 0` |
| Config-drift note | `Typography.Text type="secondary"` | One line; optional `data-testid="log-near-miss-config-drift"` |
| Diagnose loading | `Spin size="small"` + secondary Text | Inside expand only |
| Diagnose error | `Typography.Text type="danger"` | Next step: 收起后重试 |
| CallLogs table / filters | — | **Do not** redesign |
| EndpointDrawer | — | **Do not** redesign |

### data-testid contract (RTL)

| Control | testid |
|---------|--------|
| Try-match near-miss root | **`try-match-near-misses`** (locked Phase 21 — when List visible) |
| Call-log near-miss root | **`log-near-misses`** (required when List visible) |
| Honesty Alert | **`log-near-miss-honesty`** (present only when warning shown) |
| Config-drift note | `log-near-miss-config-drift` (recommended) |
| Snapshot section / seed warning | Unchanged Phase 20 locks |

### Minimum Vitest coverage (D-13)

1. Shared `NearMissSection`: fixture with candidates → title **接近命中的分支** + branch label; empty → omit; **no** visible `distance`
2. TryMatchPanel smoke: evaluate returns `nearMisses` → still mounts under `try-match-near-misses` after extract
3. CallLogs expand: fetches diagnose → mounts section under `log-near-misses` when candidates present
4. Honesty: absent / truncated / multipart-opaque → `log-near-miss-honesty` visible with Chinese body; may coexist with List
5. Empty candidates + honesty → Alert alone, no empty-state chrome
6. Do not require Playwright for this phase (Vitest covers expand interaction)

### Files touched (UI)

| File | Action |
|------|--------|
| `mock-board-ui/src/components/NearMissSection.tsx` | **NEW** — extract + `data-testid` prop |
| `mock-board-ui/src/components/NearMissSection.test.tsx` | **NEW** — isomorphic cases |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | **Edit** — import shared; behavior unchanged |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | **Edit** — keep smoke; move isomorphic cases |
| `mock-board-ui/src/components/CallLogsPage.tsx` | **Edit** — expand lazy diagnose + Alert + section |
| `mock-board-ui/src/components/CallLogsPage.test.tsx` | **Edit** — expand → section + honesty matrix |
| `mock-board-ui/src/api/logs.ts` | **Edit** — `getLogNearMiss` + types |

**Do not edit for chrome redesign:** table column defs, page layout shell, EndpointDrawer, Matching Studio forms.

---

## Layout & Structure

### Call Logs expand vertical order (Phase 25 delta)

```
┌─ expand (border-left accent — unchanged) ─────────────────┐
│ 请求信息                                                   │
│ 请求快照?  (Phase 20 — when present)                       │
│ 响应信息                                                   │
│ outcome Tags                                               │
│ 接口匹配 / 分支匹配 / 兜底说明?  (existing attribution)     │
│                                                           │
│ [Alert warning? 接近命中诊断不完整]  ← NEW when warnings   │
│ [secondary 接近命中按当前接口配置…] ← NEW when diagnose OK │
│ 接近命中的分支              ← NEW when nearMisses.length>0│
│  List (shared NearMissSection, testid=log-near-misses)     │
└───────────────────────────────────────────────────────────┘
```

### Try Match result (extract only — no layout redesign)

```
… Attribution Descriptions …
NearMissSection(data-testid="try-match-near-misses")  ← same markup, shared module
```

### Visual hierarchy (focal points)

**Call Logs expand:**
1. Request / snapshot / response / historical attribution (existing)
2. Honesty Alert when incomplete (warning semantic — Phase 20 tone)
3. Near-miss List (**接近命中的分支**) — tertiary diagnostic density
4. Page-level **刷新** remains the only accent primary CTA

**Try Match:** unchanged Phase 21 hierarchy (运行试匹配 → attribution → near-miss tertiary).

### Responsive

| Viewport | Spec |
|----------|------|
| Desktop / stacked | Full-width Alert + List inside expand; wrap failure text; no horizontal overflow |
| Table chrome | Unchanged — no column width retune for this phase |

---

## Interaction Rules

### Shared NearMissSection

| Rule | Spec |
|------|------|
| Props | `nearMisses: NearMissCandidate[]`; optional `data-testid` (default `try-match-near-misses`) |
| Render | Null when empty; List when non-empty |
| Ranking | Display order = server array order; **no** client sort |
| Copy | Server `failedQuery` / `failedHeader` / `failedBody` only |

### Call Logs expand diagnose (LOGN-02 / LOGN-03)

| Step | Behavior |
|------|----------|
| Expand row | Always start lazy `getLogNearMiss(id)` (independent of snapshot present) |
| Parallelism | May run alongside existing `getLog` when snapshot present; do not block snapshot UI on near-miss |
| Success | Set `nearMisses` + `warnings`; show Alert if warnings; show section if list non-empty |
| Collapse / remount | Refetch on next expand (no MVP cache) |
| Cancel | Abort/ignore stale responses when `record.id` changes or unmount |
| Never | Client ranking; persist UI claim; call mock plane; mutate historical winner Tags |

### Safety / dual-plane

| Forbidden in UI | Spec |
|-----------------|------|
| Live send / 「真发」 from near-miss | No buttons or row actions |
| Persist near-miss | No copy implying stored runner-ups |
| Override historical winner chrome | Do not restyle outcome / Stage 2 Tags from distance |
| EndpointDrawer redesign | Out of scope |
| Table redesign | Out of scope |

### Loading & errors

| State | Spec |
|-------|------|
| Diagnose loading | Local Spin + `加载接近命中…` in expand footer block |
| Diagnose error | `接近命中诊断加载失败，请收起后重试` — keep rest of expand usable |
| Snapshot load error | Unchanged Phase 20 — independent of near-miss |

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Honesty Alert | `Alert` + `showIcon`; title + description text — not color-only |
| Section title | Visible text **接近命中的分支** |
| Branch items | Text labels for branch name/id — not icon-only |
| Dimension blocks | Text labels Query / Header / Body |
| Distance | Not shown — no color-only closeness bars |
| Loading | Visible `加载接近命中…` / Spin (not empty silent panel while fetching) |
| Keyboard | Expand content remains static; no new focus traps; table expand keyboard behavior unchanged |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (D-13) | N/A — 2026-08-12 |

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** approved 2026-08-12 (--auto)

### Checker notes (gsd-ui-researcher — inline --auto)

| Dimension | Verdict | Notes |
|-----------|---------|-------|
| 1 Copywriting | PASS | Verb+noun CTAs locked (`刷新` / `运行试匹配`); honesty matrix covers absent/truncated/multipart-opaque; empty/error include next steps; no destructive new |
| 2 Visuals | PASS | Focal hierarchy: existing expand content → honesty Alert → tertiary near-miss; shared List text-labeled; table/drawer chrome frozen |
| 3 Color | PASS | 60/30/10; accent reserved to 刷新 / focus / expand border / try-match CTA; honesty uses warning semantic |
| 4 Typography | PASS | 14/20/30 + 400/600; body LH 1.5 |
| 5 Spacing | PASS | 4/8/16/24/32/48/64 only; 2px expand border is chrome continuity |
| 6 Registry Safety | PASS | No shadcn/third-party; AntD 6.4 locked; zero new deps |

---

## UI-SPEC COMPLETE
