---
phase: 18
slug: try-match-dry-run
status: draft
shadcn_initialized: false
preset: none
created: 2026-07-31
---

# Phase 18 — UI Design Contract

> Visual and interaction contract for **Try-match / dry-run** inside Matching Studio (TRY-01…05).
> **Fills** the Phase 17 `TryMatchPanel` shell: sample paste editors, call-log seed, **运行试匹配**, and result/attribution — evaluate-only against admin `POST /api/endpoints/try-match`.
> **Does not** redesign EndpointDrawer chrome (title, sticky identity, branch rail, studio Tabs, footer 取消/保存). Tokens continue Phase 3–17 (Ant Design 6.4.x default light, Simplified Chinese).
> **Out of scope:** live mock send (MATCH-F06); Flyway request snapshots (TRY-F01); response-body / script / template preview; fault delay/timeout simulation; OR assert groups (Phase 19); full multi-endpoint `live` scoring in drawer; new npm deps.

**Locked decisions:** `18-CONTEXT.md` D-01…D-12. Mount contract from `17-UI-SPEC.md` / D-10.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged; **zero new npm deps** (D-11) |
| Icon library | `@ant-design/icons` — optional existing icons only (`PlusOutlined` / `MinusCircleOutlined` for Form.List rows; `HistoryOutlined` optional on log-seed). No new icon packages |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Host chrome | Drawer **960px**; studio Tabs already include `试匹配`; panel root `data-testid="try-match-panel"` |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Phase 18 edits **only** `TryMatchPanel` content (+ thin `api/tryMatch.ts` + drawer props). Do **not** change tab labels, identity strip, branch rail, MatchingRuleFields, or footer CTAs.

### Discretion resolutions (--auto)

| Area | Decision | Source |
|------|----------|--------|
| Query / Header paste UX | Ant Design `Form.List` name/value rows — same density as MatchingRuleFields (`marginBottom: 8`, compact Controls) | RESEARCH discretion |
| Body paste UX | `Input.TextArea` (rows ≥ 4); Monaco **not** required | D-11 / RESEARCH |
| Create-mode log seed | **Hide** log-seed control when `endpointId` absent (paste-only) | RESEARCH HIGH |
| Incomplete log Alert | Fixed Chinese copy below (always when seed applied) | D-08 + RESEARCH example |
| Result vocabulary | Reuse call-log labels: 计分说明 / 命中规则 / 兜底说明 — display `AttributionPayload` fields only | D-06 |
| Draft vs saved badge | Tag next to result headline: **未保存草稿** / **已保存** | D-04 / D-05 |
| Focal point | Primary CTA **运行试匹配** (accent) → result region below | --auto |

---

## Spacing Scale

**Continuity:** multiples of 4; Phase 3–17 scale. Phase 18 panel uses:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Tag gaps; inline Form.List icon gaps |
| sm | 8px | Form.Item `marginBottom`; section stack gap; panel `paddingTop`; Alert ↔ editors |
| md | 16px | Sample block ↔ actions; result Descriptions padding rhythm; Alert `marginBottom` |
| lg | 24px | Optional section breaks inside result (match CallLogs expand) — use only between result sub-blocks |
| xl | 32px | Reserved — unused in panel |
| 2xl | 48px | Reserved — unused in panel |
| 3xl | 64px | Reserved — unused in panel |

**Shell continuity (not a new spacing token):** keep Phase 17 root `minHeight: 160` on `try-match-panel` so Empty→filled transition does not collapse; content may grow beyond 160.

Exceptions: none. Do **not** add a nested scroll trap; panel scrolls with Drawer body. Do **not** introduce 10/12/14px gaps for Phase 18 layout (MatchingRuleFields may keep its own 8px Form.Item margins).

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3 / 17.

| Role | Size | Weight | Line Height | Phase 18 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Field values, Alert body, attribution paragraphs, helpers |
| Label | 14px | 600 | 1.5 | Form labels (方法 / 路径 / Query / …); result field labels via Descriptions |
| Heading | 20px | 600 | 1.4 | Drawer title only — **unchanged**; panel uses `Typography.Title level={5}` (AntD ~16px) for locked panel title |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Panel title | Locked **`试匹配（不发真实请求）`** — `Typography.Title level={5}`, `marginTop: 0` (same as Phase 17 shell) |
| Section labels | Body/Label 14px — e.g.「样本请求」「试匹配结果」as `Title level={5}` or strong Text |
| Path / rule strings | Body 14px; monospace optional for path and matched-rule strings (match CallLogs) |
| Secondary help | `Typography.Text type="secondary"` — 14px / 400 |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–17.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background (outside drawer) |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Drawer / panel surface; result Descriptions |
| Accent (10%) | `#1677ff` (`colorPrimary`) | **运行试匹配** primary Button; focus rings; optional result left accent border (2px) mirroring CallLogs expand |
| Destructive | `#ff4d4f` (`colorError`) | API/validation error Alert (`type="error"`); not used for run CTA |
| Warning | `#faad14` (`colorWarning`) | Incomplete log-seed Alert (`type="warning"`) |

**Accent reserved for (only):**
1. Primary CTA **运行试匹配** (`Button type="primary"`)
2. Focus rings on sample editors
3. Optional result panel left border tint (parity with CallLogs `#1677ff` 2px) when a result is shown

**Not** accent: log-seed secondary button, Form.List add/remove, draft/saved Tags (use default / `processing` / `default` Tag colors), warning/error Alerts (semantic warning/error tokens).

Draft/saved Tags:
- **未保存草稿** → `Tag` color `processing` (blue-ish info) or default — not primary Button blue flood
- **已保存** → `Tag` color `success` or `default`

Hit / miss outcome Tags (reuse call-log vocabulary colors where practical):
- Branch hit → success-leaning Tag
- 默认分支兜底 → `gold` (same as CallLogs)
- 无接口匹配 / no match → default or warning

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP method tokens and paths stay as entered (English allowed on wire values).

### Locked chrome (must not change)

| Element | Copy |
|---------|------|
| Panel title | **`试匹配（不发真实请求）`** — verbatim |
| Panel testid | **`try-match-panel`** on root |
| Primary CTA | **`运行试匹配`** |
| Result source — draft | **`未保存草稿`** |
| Result source — saved | **`已保存`** |
| Studio tab label | `试匹配` (Phase 17 — do not rename) |

### Sample editors

| Element | Copy |
|---------|------|
| Section heading | `样本请求` |
| Method label | `方法` |
| Path label | `路径` |
| Query section | `Query` (section) + row labels `名称` / `值` (or MatchingRuleFields-consistent `键` / `值`) |
| Headers section | `Header` + same name/value row labels |
| Body label | `Body` |
| Method placeholder | e.g. `GET` |
| Path placeholder | Prefill from Form identity when empty on tab enter — e.g. current endpoint `path`; placeholder ` /api/example` |
| Body placeholder | `可选；JSON 或其他原文` |
| Add Query row | `添加 Query` |
| Add Header row | `添加 Header` |

### Log seed (TRY-04)

| Element | Copy |
|---------|------|
| Control label / button | `从最近调用日志填充` |
| Visibility | Show **only** when `endpointId` is present (edit saved endpoint). **Hidden** in create-mode |
| Empty logs | If list returns no rows: message.warning or inline secondary text `该接口暂无调用日志可填充` — user continues with paste |
| Loading | Button `loading` while `GET /api/logs` in flight; keep sample editors enabled |
| Incomplete seed Alert (locked intent) | **`type="warning"`** Chinese Alert — verbatim recommended: |

```text
调用日志仅保存方法与路径，未包含 Query / Header / Body。
完整分支规则请手动粘贴后运行试匹配。
```

| Element | Copy |
|---------|------|
| Alert title (optional) | `日志填充不完整` |
| Behavior | Show Alert whenever a log row was applied (Phase 18 always incomplete for Q/H/B). Do not claim full replay |

### Primary action

| State | Copy / behavior |
|-------|-----------------|
| Idle enabled | `运行试匹配` — enabled when method **and** path non-empty |
| Disabled — missing required | Same label; `disabled` when method or path empty |
| Loading | Button `loading` + disabled while `POST /api/endpoints/try-match` in flight |
| Forbidden | Any control that sends to mock plane; any「真发」/「发送请求」CTA |

### Empty / idle result (before first run)

| Element | Copy |
|---------|------|
| Empty heading | `尚未运行试匹配` |
| Empty body | `粘贴或填充样本请求后，点击「运行试匹配」。仅评估匹配，不会调用 Mock 面，也不会写入调用日志。` |
| Component | AntD `Empty` **or** secondary Text — no illustration required |

### Result region (after success)

| Element | Copy |
|---------|------|
| Section heading | `试匹配结果` |
| Source Tag | **`未保存草稿`** or **`已保存`** per `scopeUsed` / drawer draft path |
| Outcome — branch hit | `命中分支` + branch display name if available, else id; optional order/index |
| Outcome — default | Tag **`默认分支兜底`** + branch id/name |
| Outcome — no endpoint match | `无接口匹配` (align with static NO_MATCH attribution) |
| Meta status (D-07) | Label `配置状态码` + numeric code when present — **config preview only** |
| Attribution — scoring | Label **`计分说明`** → `attribution.scoringNarrative` |
| Attribution — rules | Label **`命中规则`** → list `Query:` / `Header:` / `Body:` prefixes (same as CallLogs) |
| Attribution — fallback | Label **`兜底说明`** → `attribution.explanation` when miss/default/no-match narrative applies |
| Forbidden | Response body preview; script/template output; delay/fault simulation copy |

### Error states (API / validation)

| Situation | Copy (problem + next step) |
|-----------|----------------------------|
| Missing method/path (client) | Inline Form validation: `请填写方法和路径后再运行试匹配` |
| Oversized body (400) | Alert error: use server ProblemDetail detail when present; fallback `试匹配请求体超过大小限制，请缩小 Body 后重试` |
| Invalid sample / bad draft index | Alert error: server detail preferred; fallback `试匹配失败：样本或草稿配置无效，请检查方法、路径与分支后重试` |
| Network / 5xx | Alert error: `试匹配请求失败，请稍后重试` |
| Draft has no enabled branches | Prefer server warning/ProblemDetail; UI shows error Alert with detail — do not silently empty-result |

### Destructive actions

None in Phase 18 try-match panel. (Drawer delete-branch / dirty-close remain Phase 3/17 — unchanged.)

### Helper / safety microcopy

| Element | Copy |
|---------|------|
| Under title (optional one-liner) | `评估匹配规则与归因；不发送真实 Mock 请求。` |
| Scope hint when dirty | Optional secondary: `将使用抽屉中的未保存配置进行匹配` — Tag **未保存草稿** on result is mandatory |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Panel root | `div` | `data-testid="try-match-panel"`; `minHeight: 160`; `paddingTop: 8` |
| Title | `Typography.Title level={5}` | Locked Chinese title |
| Sample Form | Local `Form` **or** controlled state — **not** nested into endpoint Form paths that collide with `responses` | Method Select/Input, path Input, Query/Header Form.List, Body TextArea |
| Log seed | `Button` (default) | Hidden without `endpointId`; may open `Select`/`Dropdown` of recent logs |
| Incomplete Alert | `Alert type="warning" showIcon` | After seed; Chinese copy above |
| Run CTA | `Button type="primary"` | **运行试匹配** |
| Idle empty | `Empty` | Before first successful/failed run display |
| Result | `Descriptions size="small" bordered` + `Tag` + `Typography` | Mirror CallLogs attribution vocabulary |
| API error | `Alert type="error" showIcon` | Above or in result region |
| Loading | Button `loading`; optional result skeleton **not** required — disable double-submit via CTA loading |

### data-testid contract (RTL) — D-12

| Control | testid |
|---------|--------|
| Panel root | **`try-match-panel`** (locked) |
| Run button | `try-match-run` (recommended) |
| Log seed control | `try-match-log-seed` (recommended) |
| Incomplete Alert | `try-match-log-seed-warning` (recommended) |
| Result region | `try-match-result` (recommended) |
| Source Tag | `try-match-source-draft` / `try-match-source-saved` **or** assert visible text 未保存草稿 / 已保存 |

Minimum Vitest coverage:

1. Locked title + `try-match-panel` present  
2. Run disabled without method/path; enabled when both set  
3. Paste → run (mocked API) → attribution fields render  
4. Log seed → method/path filled + warning Alert visible  
5. Source label 未保存草稿 vs 已保存 per props/scope  
6. EndpointDrawer studio tab gates remain green  

### Props from EndpointDrawer (D-10)

| Prop | Role |
|------|------|
| `getDraftConfig` / form values | Build draft payload for `scope: "draft"` |
| `endpointId?: string` | Saved fallback + log filter; hide seed if absent |
| `isDraftPreferred` / dirty hint | Drive **未保存草稿** labeling (drawer always prefers draft when mappable — D-04) |

### New / modified files

| File | Action |
|------|--------|
| `mock-board-ui/src/components/TryMatchPanel.tsx` | **Replace** Empty shell with editors + seed + run + result |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | **Expand** TRY behaviors; keep title/testid |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | **Edit** — pass draft/`endpointId` props into `TryMatchPanel` only |
| `mock-board-ui/src/api/tryMatch.ts` | **Add** — thin client |
| `mock-board-ui/src/api/logs.ts` | **Reuse** `AttributionPayload` + `listLogs` — no parallel types |

---

## Layout & Structure

### Panel vertical order (inside 试匹配 tab)

```
┌─ try-match-panel ─────────────────────────────────────────┐
│ 试匹配（不发真实请求）                                       │
│ [optional secondary one-liner]                            │
├───────────────────────────────────────────────────────────┤
│ 样本请求                                                    │
│  [方法] [路径……………………………………]                               │
│  Query   Form.List rows (名称 | 值 | −)  [添加 Query]       │
│  Header  Form.List rows (名称 | 值 | −)  [添加 Header]      │
│  Body    TextArea                                           │
├───────────────────────────────────────────────────────────┤
│ [从最近调用日志填充]     ← hide if no endpointId            │
│ Alert warning (after seed)                                │
├───────────────────────────────────────────────────────────┤
│              [ 运行试匹配 ]  ← primary accent CTA           │
├───────────────────────────────────────────────────────────┤
│ 试匹配结果  · Tag 未保存草稿|已保存                           │
│  outcome Tags · 命中分支 / 默认兜底 / 无接口匹配             │
│  配置状态码 (optional)                                      │
│  Descriptions: 计分说明 / 命中规则 / 兜底说明                │
│  — or Empty「尚未运行试匹配」 before first run              │
│  — or Alert error on failure                                │
└───────────────────────────────────────────────────────────┘
```

**Do not** place try-match under 匹配 tab. **Do not** add a second Drawer or Modal for the main flow (log picker may be Select/Dropdown inline).

### Default sample values

| Field | Default |
|-------|---------|
| method | Prefill from endpoint Form `method` when panel mounts / tab focused |
| path | Prefill from endpoint Form `path` |
| query / headers / body | Empty until paste or seed |

### Visual hierarchy (focal points)

1. **First:** Primary CTA **运行试匹配** (accent)  
2. **Second:** Result outcome + source Tag after run  
3. **Third:** Sample editors (method/path row most prominent)  
4. Log seed is secondary (default Button)

---

## Responsive (`isStacked`)

Inherit Phase 17 Drawer `isStacked` behavior. Panel-specific:

| Viewport | Spec |
|----------|------|
| `!isStacked` | Method + path on one row (`Flex` gap sm/md); Query/Header lists full width |
| `isStacked` | Method above path (column); CTA full-width optional; lists stack; no horizontal overflow |

Touch: run and seed buttons meet AntD default control height; Form.List remove hit targets unchanged density.

---

## Interaction Rules

### Draft vs saved (D-04, D-05)

| Condition | Request scope | Result Tag |
|-----------|---------------|------------|
| Form can map endpoint config (create or edit) | Always send `scope: "draft"` + draft payload | **未保存草稿** |
| Explicit saved-only fallback (no draft payload) | `scope: "endpoint"` + `endpointId` | **已保存** |
| Drawer must **not** send | `scope: "live"` | — |

### Run enablement (D-10)

| Condition | CTA |
|-----------|-----|
| method empty OR path empty | disabled |
| request in flight | loading + disabled |
| otherwise | enabled |

### Log seed (D-08, D-09)

| Step | Behavior |
|------|----------|
| Click seed | `GET /api/logs` filtered by `endpointId`; pick most recent or let user choose from short list |
| Apply | Set method + `normalizedPath` into sample; clear or leave Q/H/B (prefer leave user edits; if empty, leave empty) |
| Warn | Show Chinese warning Alert; surface any `warnings[]` from later try-match response if server echoes seed warnings |
| Never | Call mock port; never imply body was restored |

### Result rendering (D-06, D-07)

| Rule | Spec |
|------|------|
| Attribution | Display server `AttributionPayload` only — no client-built「原因」strings |
| Status | Optional `statusCode` from winning branch config — label `配置状态码` |
| Preview ban | No response body, no script/template render, no delay countdown |

### Safety / dual-plane

| Forbidden in UI | Spec |
|-----------------|------|
| Live send | No button, menu, or shortcut to mock plane |
| Log write claim | Empty/help copy states 不会写入调用日志 |
| Fault simulation | Do not show delay/timeout controls on this tab |

### Loading & errors

| State | Spec |
|-------|------|
| Run loading | Keep sample editors editable; only CTA shows loading (avoid full-panel spin unless cheap) |
| Error | `Alert type="error"` with problem + retry path; do not clear sample |
| Success replaces | Previous result; clear error Alert |

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Panel title | Accessible heading text `试匹配（不发真实请求）` |
| Method | `Form.Item label="方法"` (or `aria-label`) associated with control |
| Path | `Form.Item label="路径"` associated with control |
| Query rows | Each name/value pair labeled (`名称`/`值` or aria-label on inputs); list add/remove buttons have accessible names (`添加 Query` / `删除该行`) |
| Header rows | Same as Query with Header wording |
| Body | `Form.Item label="Body"` associated with TextArea |
| Run CTA | Visible text **运行试匹配**; announce loading via button `loading` (disabled during flight) |
| Log seed | Visible text; hidden entirely in create-mode (not `visibility:hidden` empty control) |
| Source Tags | Text content 未保存草稿 / 已保存 — not color-only |
| Alerts | `Alert` with `showIcon`; warning/error not color-only |
| Keyboard | Tab order: sample fields → seed → run → result; AntD Form defaults |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (D-11) | N/A — 2026-07-31 |

---

## Self-check vs gsd-ui-checker (pre-submit)

| Dimension | Verdict | Notes |
|-----------|---------|-------|
| 1 Copywriting | PASS | CTA = verb+noun **运行试匹配**; empty + error strings include next step; no generic Submit/OK; destructive N/A |
| 2 Visuals | PASS | Focal point = run CTA → result; hierarchy declared; icon actions have text labels |
| 3 Color | PASS | 60/30/10 declared; accent reserved list specific (CTA, focus, optional result border) |
| 4 Typography | PASS | 3 sizes (14/20/30) + Title level 5 for panel; 2 weights 400/600; body line-height 1.5 |
| 5 Spacing | PASS | Scale 4/8/16/24/32/48/64 only; P17 `minHeight: 160` noted as shell continuity, not a scale token |
| 6 Registry Safety | PASS | No shadcn/third-party; AntD locked; zero new deps |

**Approval:** pending (checker upgrades to approved)

---

## UI-SPEC COMPLETE
