---
phase: 20
slug: request-snapshot
status: approved
shadcn_initialized: false
preset: none
created: 2026-08-04
reviewed_at: 2026-08-04
---

# Phase 20 — UI Design Contract

> Visual and interaction contract for **Request Snapshot** admin UI (SNAP-01 metadata visibility, SNAP-03 one-click seed honesty).
> **Extends** Phase 7 Call Logs expand + Phase 18 `TryMatchPanel` seed — no layout redesign, no new routes, no Settings page.
> Tokens continue Phase 3–19 (Ant Design 6.4.x default light, Simplified Chinese).
> **Out of scope:** admin Settings / per-endpoint snapshot toggle (D-03 — yml/env only); live-send UI (Phase 22); near-miss diagnostics (Phase 21); body field-level redaction UX; response-body journaling; new npm deps.

**Locked decisions:** `20-CONTEXT.md` D-01…D-17. Seed Alert branching from D-11/D-12; Call Logs expand from D-14/D-15.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged; **zero new npm deps** (D-16) |
| Icon library | `@ant-design/icons` — reuse existing only (`HistoryOutlined` on log-seed). No new icon packages |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Host chrome | EndpointDrawer 试匹配 tab + `/logs` CallLogsPage — unchanged shell |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Phase 20 edits **only** `TryMatchPanel` seed/Alert behavior, `CallLogsPage` expand snapshot section, and `api/logs.ts` types/clients. Do **not** change Matching Studio chrome, Settings page, nav, or add snapshot enablement controls in UI.

### Discretion resolutions (--auto)

| Area | Decision | Source |
|------|----------|--------|
| Chinese Alert strings per `seedCompleteness` | Use RESEARCH recommended matrix (honest, level-specific) | CONTEXT Claude's Discretion + RESEARCH |
| Call Logs secondary 「用此日志填充试匹配」 | **Skip** — primary CTA remains Try Match panel only | RESEARCH discretion |
| Snapshot enablement UI | **None** — yml/env only; no Settings form | D-03 |
| Truncation Tag label | **`已截断`** for `requestSnapshotTruncated`; separate from match-buffer 「请求体超限」 | CONTEXT specifics + D-07 |
| Redacted header display | Show stored value `[REDACTED]` as plain text in expand (monospace); no special “secret” chrome | D-09 |
| Focal point (Try Match seed path) | After seed: filled sample editors → completeness Alert (if any) → primary **运行试匹配** unchanged | --auto |

---

## Spacing Scale

**Continuity:** multiples of 4; Phase 3–19 scale. Phase 20 surfaces use:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Tag gaps in expand summary / inline Tag wrap |
| sm | 8px | Alert ↔ seed button; Tag `marginBottom`; Form.Item rhythm (unchanged) |
| md | 16px | Expand panel padding; seed block `marginBottom`; Descriptions rhythm |
| lg | 24px | Between expand sections (请求信息 → 请求快照 → 响应信息 → attribution) |
| xl | 32px | Reserved — unused |
| 2xl | 48px | Reserved — unused |
| 3xl | 64px | Reserved — unused |

Exceptions: none. Do **not** introduce 10/12/14px gaps. Expand left accent border remains `2px solid #1677ff` (Phase 7 continuity — border width is chrome, not a spacing-scale token).

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3 / 18.

| Role | Size | Weight | Line Height | Phase 20 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Alert descriptions, expand Descriptions values, snapshot body preview |
| Label | 14px | 600 | 1.5 | Descriptions labels; expand section titles via `Title level={5}` |
| Heading | 20px | 600 | 1.4 | Page title `调用日志` only — unchanged |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Seed Alert title | Label weight via AntD Alert `message` — **`日志填充不完整`** (unchanged title for all non-`BODY_FULL` levels) |
| Seed Alert body | Body 14px / 400; `whiteSpace: 'pre-line'` for multi-line descriptions |
| Snapshot body / headers / query | Body 14px; `fontFamily: 'monospace'` for path-like / header values / body preview |
| Secondary help | `Typography.Text type="secondary"` — 14px / 400 |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–19.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Drawer / panel / expand surface |
| Accent (10%) | `#1677ff` (`colorPrimary`) | **运行试匹配** primary Button; expand row left border; focus rings |
| Destructive | `#ff4d4f` (`colorError`) | API/validation error Alerts; **清空全部** (unchanged) |
| Warning | `#faad14` (`colorWarning`) | Incomplete / partial seed Alert (`type="warning"`); snapshot truncation Tag |

**Accent reserved for (only):**
1. Primary CTA **运行试匹配** (`Button type="primary"`)
2. Focus rings on sample editors / expand controls
3. Expanded row left border tint (`2px solid #1677ff`) — Phase 7 parity

**Not** accent: log-seed secondary button, truncation Tags, warning Alerts, outcome/status Tags, snapshot metadata Tags.

### Snapshot / truncation Tag colors (new — SNAP-01)

| Condition | Display label | AntD `color` | Notes |
|-----------|---------------|--------------|-------|
| `requestSnapshotPresent === true` (optional collapsed summary) | `有快照` | `blue` or `processing` | Optional in 归因摘要; omit when false |
| `requestSnapshotTruncated === true` | **`已截断`** | `gold` or `warning` | Visible in expand (required) and optional collapsed summary |
| Match-time `requestBodyTruncated === true` | Keep existing expand field **请求体超限** = 是/否 | — | **Do not** reuse 「已截断」 for match-buffer (D-07) |

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP methods, header names, and wire values stay as stored (English allowed). Redacted sentinel shown as stored (`[REDACTED]`).

### Locked chrome (must not change)

| Element | Copy |
|---------|------|
| Panel title | **`试匹配（不发真实请求）`** |
| Log seed button | **`从最近调用日志填充`** |
| Primary CTA | **`运行试匹配`** |
| Studio tab | `试匹配` |
| Call Logs page title | `调用日志` |
| Seed / warning testids | **`try-match-log-seed`**, **`try-match-log-seed-warning`** — keep |

### Forbidden UI (Phase 20)

| Element | Spec |
|---------|------|
| Snapshot enable toggle | **Do not** add to 全局设置 or EndpointDrawer |
| Per-endpoint `storeRequestSnapshot` | **Do not** add |
| Live send / 「真发」 | Deferred Phase 22 |
| Near-miss panel / log near-miss | Deferred Phase 21 |
| Secondary seed CTA on Call Logs | **Skip** (--auto) |

### Log seed — completeness Alert matrix (SNAP-03 / D-12)

**Behavior:**
- After successful seed apply: show `Alert type="warning" showIcon` **only when** `seedCompleteness !== 'BODY_FULL'`.
- When `BODY_FULL`: **hide** Alert entirely (clear `seedWarningVisible`). **Never** leave Phase 18 always-on incomplete copy after a full/partial snapshot seed that is not `METHOD_PATH_ONLY`.
- Alert `message` (title): **`日志填充不完整`** for all warning levels.
- Alert `data-testid`: **`try-match-log-seed-warning`** (unchanged).
- Prefer server `warnings[]` joined with newlines when non-empty; else fall back to level defaults below.

| `seedCompleteness` | Alert visible? | Description (default Chinese) |
|--------------------|----------------|-------------------------------|
| `METHOD_PATH_ONLY` | Yes | `调用日志仅保存方法与路径，未包含 Query / Header / Body。\n完整分支规则请手动粘贴后运行试匹配。` (Phase 18 verbatim) |
| `QUERY_HEADERS` | Yes | `已填充 Query / Header，但无完整 Body（可能因快照关闭、匹配缓冲超限或请求无体）。\n回放结果可能与线上不一致。` |
| `BODY_PARTIAL` | Yes | `已填充请求快照，但 Body 已截断（「已截断」）。\n完整分支规则可能无法复现。` |
| `BODY_FULL` | **No** | — (no Alert) |

| Element | Copy |
|---------|------|
| Empty logs | `该接口暂无调用日志可填充` (unchanged) |
| Seed loading | Button `loading` while list + detail in flight |
| Seed network / detail 404 | Error path: `message.error` or inline error — `无法加载调用日志详情，请稍后重试` |

### Call Logs expand — snapshot section (SNAP-01 / D-15)

When list row has `requestSnapshotPresent === true`, expand fetches `GET /api/logs/{id}` and shows section **请求快照** after **请求信息** (before **响应信息**).

| Element | Copy |
|---------|------|
| Section title | `请求快照` |
| Present flag (Descriptions) | Label `快照` → `有` / omit section when absent |
| Truncation | Label `快照截断` → `是` / `否`; when true also show Tag **`已截断`** (`data-testid="log-snapshot-truncated-tag"`) |
| Query | Label `Query` — render KV list or JSON-ish monospace; empty → `—` |
| Headers | Label `Header` — show redacted values as stored; empty → `—` |
| Body | Label `Body` — monospace `pre-wrap`; empty/absent → `—` |
| Loading detail | Expand shows AntD `Spin` or secondary `加载快照…` until detail returns |
| Detail error | `快照详情加载失败，请收起后重试` |
| When `requestSnapshotPresent === false` | **Omit** entire 请求快照 section (Phase 7 layout unchanged aside from optional absent metadata) |

### Call Logs — match vs snapshot truncation honesty

| Field (请求信息 — existing) | Copy |
|-----------------------------|------|
| `请求体超限` | Remains match-time `requestBodyTruncated` (是/否) — **not** snapshot persist cap |
| Snapshot truncate | Only under **请求快照** as `快照截断` / Tag **`已截断`** |

### Empty / error (unchanged unless noted)

| Element | Copy |
|---------|------|
| Call Logs empty | Phase 7: `暂无调用记录` + body with 「刷新」 next step |
| List load error | `调用日志加载失败，请稍后重试` |
| Try Match empty result | Phase 18 unchanged |
| Destructive | None new — **清空全部** remains Phase 7 double-confirm |

### Primary CTA (phase surface)

| Surface | Primary CTA |
|---------|-------------|
| Try Match panel | **`运行试匹配`** (unchanged — seed is secondary) |
| Call Logs page | **`刷新`** (unchanged) |
| Seed control | Secondary: **`从最近调用日志填充`** (verb + noun — not generic) |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Log seed button | `Button` (default) + `HistoryOutlined` | Keep `data-testid="try-match-log-seed"`; list→`getLog(id)` then fill |
| Completeness Alert | `Alert type="warning" showIcon` | Conditional; `data-testid="try-match-log-seed-warning"` |
| Sample Form fields | Existing Form / Form.List / TextArea | Prefill query/headers/body from detail when present |
| Expand 请求快照 | `Typography.Title level={5}` + `Descriptions` + optional `Tag` | New section; fetch on expand when present |
| Truncation Tag | `Tag` | **`已截断`**; testid `log-snapshot-truncated-tag` |
| Detail loading | `Spin` or secondary Text | Inside expand only |
| Settings / toggle | — | **Not shipped** |

### data-testid contract (RTL)

| Control | testid |
|---------|--------|
| Log seed | **`try-match-log-seed`** (locked) |
| Seed warning Alert | **`try-match-log-seed-warning`** (locked — present only when warning shown) |
| Snapshot truncated Tag | `log-snapshot-truncated-tag` (recommended) |
| Snapshot section root | `log-request-snapshot` (recommended) |
| Snapshot body value | `log-request-snapshot-body` (recommended) |

### Minimum Vitest coverage (D-16)

1. Seed with `BODY_FULL` → method/path/query/headers/body filled; **no** `try-match-log-seed-warning`
2. Seed with `BODY_PARTIAL` → body filled + warning Alert with truncated copy
3. Seed with `METHOD_PATH_ONLY` (flag-off / absent) → incomplete Phase 18 Alert still shown
4. Seed with `QUERY_HEADERS` → Q/H filled, body empty/partial path + matching Alert
5. CallLogsPage expand with `requestSnapshotPresent` → fetches detail; shows **已截断** when truncated; shows Body/Header fields
6. Expand without snapshot → no 请求快照 section / no false 「已截断」

### Files touched (UI)

| File | Action |
|------|--------|
| `mock-board-ui/src/components/TryMatchPanel.tsx` | **Edit** — list→detail seed; Alert branches; remove always-on incomplete |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | **Expand** — completeness matrix |
| `mock-board-ui/src/components/CallLogsPage.tsx` | **Edit** — expand snapshot section + Tags |
| `mock-board-ui/src/components/CallLogsPage.test.tsx` | **Expand** — truncation + detail fetch |
| `mock-board-ui/src/api/logs.ts` | **Edit** — flags, `seedCompleteness`, `getLog(id)` |

---

## Layout & Structure

### Try Match seed block (unchanged order)

```
… sample editors …
[从最近调用日志填充]     ← hide if no endpointId
[Alert warning?]         ← only if seedCompleteness !== BODY_FULL
[ 运行试匹配 ]
…
```

### Call Logs expand vertical order (Phase 20 delta)

```
┌─ expand (border-left accent) ─────────────────────────────┐
│ 请求信息 (existing Descriptions)                           │
│ 请求快照  ← NEW when requestSnapshotPresent                 │
│   Tag 已截断? · Query · Header · Body                      │
│ 响应信息 (existing)                                        │
│ outcome Tags … Stage 1 / Stage 2 attribution (existing)    │
└───────────────────────────────────────────────────────────┘
```

### Visual hierarchy

**Try Match (seed path):**
1. Primary: **运行试匹配** (accent)
2. Completeness Alert when incomplete/partial (warning semantic)
3. Sample editors after fill
4. Log seed button (secondary)

**Call Logs expand:**
1. Request / snapshot / response sections (Title level 5)
2. Truncation Tag **已截断** when applicable (warning/gold — not accent flood)
3. Attribution blocks unchanged

---

## Interaction Rules

### Log seed flow (D-13)

| Step | Behavior |
|------|----------|
| Click | `listLogs({ endpointId, page: 1, size: 20 })` → take newest row |
| Empty list | Secondary text `该接口暂无调用日志可填充`; no Alert |
| Detail | `getLog(newest.id)` before `form.setFieldsValue` |
| Apply | Set method, path (`normalizedPath`), query→KV rows, headers→KV rows, body string |
| Warn | `seedWarningVisible = seedCompleteness !== 'BODY_FULL'`; set description from matrix / `warnings[]` |
| Never | Call mock plane; never claim full body when truncated/absent |

### Call Logs expand (D-14 / D-15)

| Step | Behavior |
|------|----------|
| Expand row | If `requestSnapshotPresent`, call `getLog(id)` once (cache per expanded id OK) |
| List payload | Do **not** expect query/headers/body on list rows |
| Collapse | May keep cache; no Settings interaction |

### Safety / dual-plane

| Forbidden in UI | Spec |
|-----------------|------|
| Enable snapshot in Settings | Config is yml/env only |
| Imply bodies always stored | Default-off; METHOD_PATH_ONLY copy when absent |
| Near-miss / live send | Phase 21 / 22 |

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Log seed | Visible text **从最近调用日志填充**; `aria-label` same; hidden in create-mode (not invisible stub) |
| Seed Alert | `Alert` + `showIcon`; title + description text — not color-only |
| Truncation Tag | Text **已截断** — not color-only |
| Snapshot fields | Descriptions labels associated; body in readable monospace block |
| Expand loading | Announce via visible `加载快照…` / Spin (not empty panel) |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (D-16) | N/A — 2026-08-04 |

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** approved 2026-08-04

### Checker notes (gsd-ui-checker)

| Dimension | Verdict | Notes |
|-----------|---------|-------|
| 1 Copywriting | PASS | Seed CTA / run CTA / refresh are verb+noun; Alert matrix + empty/error include next steps; no Settings snapshot toggle; destructive N/A new |
| 2 Visuals | PASS | Focal points for Try Match seed path and Call Logs expand; Tag text labels |
| 3 Color | PASS | 60/30/10; accent reserved to run CTA / focus / expand border only |
| 4 Typography | PASS | 14/20/30 + 400/600; body LH 1.5 |
| 5 Spacing | PASS | 4–64 scale only; 2px expand border is chrome continuity |
| 6 Registry Safety | PASS | No shadcn/third-party; AntD locked; zero new deps |

---

## UI-SPEC VERIFIED
