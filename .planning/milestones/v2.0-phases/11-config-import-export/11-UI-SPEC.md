---
phase: 11
slug: config-import-export
status: approved
shadcn_initialized: false
preset: none
created: 2026-07-23
reviewed_at: 2026-07-23
---

# Phase 11 — UI Design Contract

> Visual and interaction contract for Phase 11 admin UI（配置导入导出）. **Extends** Phase 3–10 design tokens — **do not redesign** App shell, Header Menu chrome, Content max-width, EndpointDrawer, or EndpointTable toolbar.
> Scope: dedicated **「配置迁移」** page (`/migration`) with **导出** + **导入** sections; upload/paste Tabs; merge/replace strategy; slim conflict preview table; replace confirm word「替换」; in-page success summary; LIVE list refresh when returning home.
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–10 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** OpenAPI 导入（Phase 12）、WireMock/Mockoon 原生格式、调用日志导出、完整 config diff、管理面认证。

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — **`CloudSyncOutlined`** on Menu item「配置迁移」; optional `DownloadOutlined` / `UploadOutlined` on section titles |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| App shell | Unchanged — Header white, Content `padding: 32px`, `maxWidth: 1200`, `margin: 0 auto`, background `#f5f5f5` |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** New page only. Do **not** add import/export controls to EndpointTable toolbar (D-13). Endpoint list page stays create/edit/toggle only.

### Navigation (D-13 + research discretion)

| Property | Value | Source |
|----------|-------|--------|
| Route | `/migration` | RESEARCH discretion |
| Menu label | `配置迁移` | CONTEXT D-13 |
| Menu icon | `CloudSyncOutlined` | RESEARCH A8 |
| Menu order | After「接口管理」、before「调用日志」、before「全局设置」 | RESEARCH discretion |
| `selectedKeys` | `location.pathname === '/migration' ? '/migration' : …` | Match App.tsx pattern |

Menu items (final order):

1. `接口管理` → `/`
2. `配置迁移` → `/migration` (**NEW**)
3. `调用日志` → `/logs`
4. `全局设置` → `/settings`

### Page composition

| Region | Spec |
|--------|------|
| Page title | `Typography.Title` level={4} — `配置迁移` |
| Subtitle | `Typography.Paragraph type="secondary"` — one sentence (see Copywriting) |
| Layout | Two stacked `Card`s: **导出** then **导入** (vertical `gap: 24px`) — matches GlobalFallbackSettings Card density |
| Width | Full Content column (≤1200px) — no split panes |

---

## Spacing Scale

**Continuity:** identical to Phase 3–10 (multiples of 4).

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Tag gaps; Radio/Checkbox inline gaps |
| sm | 8px | Title ↔ subtitle; help text under controls; Alert margin |
| md | 16px | Default `Form.Item` vertical rhythm; Card body padding (AntD default) |
| lg | 24px | Page title block ↔ first Card; gap between Export Card and Import Card |
| xl | 32px | Content padding (App shell — unchanged) |
| 2xl | 48px | Reserved — not required on this page |
| 3xl | 64px | Reserved — not required |

| Surface | Spec |
|---------|------|
| Card section gap | lg (24px) between Export Card and Import Card |
| Export options row | sm–md between Checkbox / Radio / Button group |
| Conflict table ↔ commit CTA | md (16px) |
| Success Alert ↔ reset affordance | sm (8px) |

Exceptions: none. Do not introduce a third Card for “帮助” — use secondary Paragraph under title only.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3.

| Role | Size | Weight | Line Height | Phase 11 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Form labels (AntD), table cells, help, Alert, Tab labels, success counts |
| Label | 14px | 600 | 1.5 | Card section titles via `Card title=` or `Typography.Text strong` — `导出` / `导入` |
| Heading | 20px | 600 | 1.4 | Page title `配置迁移` (`Title` level={4} ≈ 20px in AntD 6) |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Page subtitle | Body 14px / 400 / `type="secondary"` |
| Conflict type Tag | AntD `Tag` default (presentational) |
| JSON TextArea | AntD monospace-capable default; `rows={12}` paste tab |
| Confirm Modal input | Body 14px |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–10.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Cards, Header, Modal, Table |
| Accent (10%) | `#1677ff` (`colorPrimary`) | See reserved list |
| Destructive | `#ff4d4f` (`colorError`) | **全量替换** strategy emphasis + replace confirm primary danger + validation errors |
| Warning | `#faad14` (`colorWarning`) | Optional replace-preview Alert; conflict Tags may use `orange`/`gold` |

Accent reserved for:

- Primary CTAs: `导出全部`、`导出选中`、`预览导入`、merge-path `确认导入`
- Active nav item「配置迁移」
- Focused control borders / Tabs ink
- Success Alert `type="success"` uses AntD success green (not accent) — presentational

**Not accent:** conflict type Tags, method Tags (reuse `METHOD_COLORS` from EndpointTable), secondary「取消」buttons.

### Semantic Tags (conflict table)

| Concept | Copy | AntD `color` |
|---------|------|--------------|
| ID conflict | `ID 冲突` | `orange` |
| Path+method conflict | `路径冲突` | `gold` |
| Method cell | existing METHOD Tag colors | Reuse EndpointTable `METHOD_COLORS` |

---

## Copywriting Contract

Language: **Simplified Chinese**. JSON keys (`schemaVersion`, `endpoints`, `settings`), HTTP methods, and file extension `.json` stay English where they name protocol/format facts.

### Page chrome

| Element | Copy |
|---------|------|
| Nav / page title | `配置迁移` |
| Page subtitle | `备份、迁移或合并 Mock 配置 JSON。导入成功后立即生效；完成后可自行返回接口列表查看。` |
| Export Card title | `导出` |
| Import Card title | `导入` |

### Primary CTAs

| Element | Copy | Notes |
|---------|------|-------|
| Primary export (all) | `导出全部` | Default when no rows selected |
| Primary export (selected) | `导出选中` | Enabled when ≥1 row selected; prefer showing this label when selection non-empty |
| Preview import | `预览导入` | Runs preview API; does not write |
| Commit import (merge) | `确认导入` | `type="primary"` |
| Commit import (replace) | `确认替换` | `type="primary"` `danger` — only enabled after confirm word |
| Cancel / reset flow | `重新选择文件` | Clears preview + paste/upload state; stays on page |
| Modal cancel | `取消` | Standard |

### Export options (D-01–D-03)

| Element | Copy |
|---------|------|
| Endpoint selector empty | `暂无接口可导出` + body `请先在「接口管理」创建接口。` |
| Table hint | `勾选要导出的接口；不勾选则「导出全部」。` |
| Include settings | Checkbox label `包含全局设置` — **default checked** |
| ID mode label | `端点 ID` |
| ID mode — preserve | Radio `保留 ID` — **default** (D-03) |
| ID mode — anonymize | Radio `匿名化` |
| Anonymize help | `分享配置时使用：导出时重新生成端点与分支 ID，避免泄露本机 UUID。` |
| Export success toast | `已开始下载配置文件` |
| Export failure toast | `导出失败，请稍后重试` |

**Download filename (discretion):** `mock-board-export-YYYYMMDD-HHmmss.json` (local clock in filename). Backup before replace uses same helper with prefix `mock-board-backup-YYYYMMDD-HHmmss.json`.

### Import input (D-14)

| Element | Copy |
|---------|------|
| Tab — file | `上传文件` |
| Tab — paste | `粘贴 JSON` |
| Upload hint | `点击或拖拽上传 .json 配置包` |
| Upload accept | `.json` only; reject other types with toast `仅支持 .json 文件` |
| Paste placeholder | `在此粘贴导出的配置 JSON…` |
| Paste empty on preview | `请粘贴有效的配置 JSON` |
| Strategy label | `导入策略` |
| Strategy — merge | Radio `合并` — **default** |
| Strategy — replace | Radio `全量替换` |
| Import settings | Checkbox `导入全局设置` — **default checked** (D-08 / D-11) |
| Merge help | `按 ID 优先、其次 method+path 对齐冲突；默认可逐条覆盖。` |
| Replace help | `删除本地全部端点后写入文件内容。须输入确认词「替换」。调用日志不会被删除。` |

### Conflict preview (D-15)

| Element | Copy |
|---------|------|
| Section title | `冲突预览` |
| Empty conflicts | `未发现冲突。可确认导入。` |
| Column — method | `方法` |
| Column — path | `路径` |
| Column — conflict type | `冲突类型` |
| Column — action | `动作` |
| Action — overwrite | `覆盖` → wire `OVERWRITE` — **default** (D-05/D-07) |
| Action — skip | `跳过` → `SKIP` |
| Action — create | `新建` → `CREATE` |
| Conflict type — ID | `ID 冲突` |
| Conflict type — path | `路径冲突` |
| Replace impact Alert | `全量替换将删除本地全部端点（共 {N} 个），再写入文件中的端点。` — show when strategy=REPLACE after preview |
| Bulk action (optional) | Link/button `全部设为覆盖` — if implemented; not required |

### Replace safety (D-09, D-12)

| Element | Copy |
|---------|------|
| Modal title | `确认全量替换？` |
| Modal body | `此操作不可撤销（库内端点将被替换）。请输入「替换」以继续。` |
| Confirm input placeholder | `请输入：替换` |
| Confirm input label | `确认词` |
| Backup checkbox | `替换前下载当前配置备份` — **default checked** (D-12) |
| Backup fail toast (non-blocking) | `备份下载失败，仍可继续替换` |
| Confirm button disabled hint | Button `确认替换` disabled until input === `替换` (exact match, trimmed) |
| Wrong confirm word | Keep disabled; no toast spam — optional inline `请输入确认词「替换」` under input when non-empty mismatch |

### Success summary (D-16) — **in-page**, do not navigate away

| Element | Copy |
|---------|------|
| Alert type | `success` `showIcon` |
| Alert message | `导入成功，配置已即时生效` |
| Alert description | `新增 {created} · 覆盖 {overwritten} · 跳过 {skipped} · 新建 {createdFromConflict}` — omit zero counts **or** show all four with `0` (prefer show all four for stable layout) |
| Settings line (if imported) | `全局设置已更新` / if not: omit |
| Stay on page | **No** auto-redirect to `/` |
| Secondary hint | `可前往「接口管理」查看最新列表。` as Text link to `/` **or** plain secondary text — prefer `Link` to `/` |

Exact description template (verbatim pattern):

`新增 {n} · 覆盖 {n} · 跳过 {n} · 新建 {n}`

Where `新建` = CREATE-action resolutions (may be 0).

### Validation / error (IMEX-05)

| Element | Copy |
|---------|------|
| Invalid JSON (client parse) | `JSON 无法解析，请检查格式` |
| Missing schemaVersion | Prefer API detail; fallback toast `配置包缺少 schemaVersion` |
| Unsupported schemaVersion | Prefer API message; fallback `不支持的 schema 版本` |
| Payload too large | `配置包过大（上限 10 MB），请拆分后重试` |
| Preview failure Alert | `预览失败` + description = ProblemDetail `detail` or first `errors[].message` |
| Import failure Alert | `导入失败，数据库未更改` + same detail pattern (D-10 messaging) |
| Field errors list | Render `errors[]` as `Typography.Text type="danger"` bullet list under Alert when present |
| Network / 5xx toast | `导入服务暂时不可用，请稍后重试` |
| Preview loading | Button `loading`; table skeleton optional |

### Empty / idle

| Element | Copy |
|---------|------|
| Before any file | No conflict table — hide preview section until preview succeeds |
| Paste tab empty state | Placeholder only — no Empty component required |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable — AntD project |
| third-party shadcn registries | none | not applicable |

---

## Component Inventory

| UI need | AntD / app component | Spec |
|---------|----------------------|------|
| Page shell | `Typography.Title` + secondary `Paragraph` + two `Card` | Match GlobalFallbackSettings density |
| Nav item | `Menu` item + `Link` + `CloudSyncOutlined` | Order per Navigation |
| Export endpoint picker | `Table` `rowSelection` `type="checkbox"` | Columns: method Tag, path, enabled; fetch via `listEndpoints()` — **self-contained on this page** (discretion) |
| Include settings | `Checkbox` | Default checked |
| ID mode | `Radio.Group` | 保留 ID / 匿名化; default 保留 ID |
| Export buttons | `Button type="primary"` | `导出全部` or `导出选中` |
| Import Tabs | `Tabs` | `上传文件` \| `粘贴 JSON` |
| File pick | `Upload.Dragger` | `beforeUpload` return `false` / `Upload.LIST_IGNORE`; read via `file.text()`; no multipart |
| Paste | `Input.TextArea` | `rows={12}`; monospace optional via `style={{ fontFamily: '…monospace' }}` |
| Strategy | `Radio.Group` | 合并 / 全量替换 |
| Import settings | `Checkbox` | Default checked |
| Preview CTA | `Button type="primary"` | `预览导入` |
| Conflict table | `Table` | Columns: method, path, conflict type Tag, action `Select` — **no** config diff (D-15) |
| Action select | `Select` per row | 覆盖 / 跳过 / 新建; default 覆盖 |
| Replace impact | `Alert type="warning"` | When strategy=REPLACE after preview |
| Replace Modal | `Modal` | Confirm word Input; backup Checkbox; danger OK |
| Success | `Alert type="success"` | Counts; stay on page (D-16) |
| Errors | `Alert type="error"` + optional list | ProblemDetail mapping |
| Download | Browser `Blob` + `<a download>` | Shared helper; no new npm lib |

**Do not use:** Monaco for paste (TextArea sufficient); multipart FormData; EndpointTable toolbar export; full JSON diff viewer; third Card “帮助中心”.

---

## Placement

```
Header Menu: 接口管理 | 配置迁移 | 调用日志 | 全局设置

Content (/migration)
├─ Title: 配置迁移
├─ Subtitle (secondary)
├─ Card「导出」
│  ├─ hint + Table (rowSelection)
│  ├─ Checkbox 包含全局设置
│  ├─ Radio 保留 ID / 匿名化 (+ anonymize help when selected)
│  └─ Button 导出全部 | 导出选中
└─ Card「导入」
   ├─ Tabs: 上传文件 | 粘贴 JSON
   ├─ Radio 合并 | 全量替换 (+ strategy help)
   ├─ Checkbox 导入全局设置
   ├─ Button 预览导入
   ├─ [after preview] 冲突预览 Table + actions
   ├─ [replace] warning Alert with local endpoint count
   ├─ Button 确认导入 | 确认替换  → Modal if replace
   └─ [after success] success Alert + counts (stay here)
```

---

## Interaction Rules

1. **Export all:** POST export with no `endpointIds` (or omit); respect `includeSettings` + `anonymize`; trigger Blob download; toast success.
2. **Export selected:** Require ≥1 selected row; pass those UUIDs; same options.
3. **Anonymize:** When selected, show help sentence; export still one-click.
4. **Upload tab:** Selecting file reads text into import document state; clear paste buffer or keep last source — prefer **last successful read wins**; show filename as Upload list item (max 1).
5. **Paste tab:** User edits TextArea; on「预览导入」parse JSON client-side first; on parse error show error Alert, do not call API.
6. **Preview:** Always call preview before commit (merge **and** replace). Disable commit until preview succeeds for current document+strategy.
7. **Strategy change after preview:** Invalidate preview; hide conflict table; require「预览导入」again.
8. **Document change after preview:** Same invalidation.
9. **Conflict defaults:** Every row action = `覆盖` (OVERWRITE) until user changes (D-07).
10. **Merge commit:** POST import with resolutions; on success show in-page summary; **do not** navigate away (D-16).
11. **Replace commit:** Open Modal; require exact trimmed input `替换` (D-09); if backup checked, attempt export-all download first (failure → toast, still allow confirm) (D-12); then POST import `REPLACE`.
12. **Import settings checkbox:** Passed as `importSettings`; gates settings write for both strategies (D-08/D-11).
13. **Success → list freshness:** Ensure navigating to `/` refetches endpoints (route remount or `useEffect` on pathname). No manual “刷新注册表” UI (D-17 server-side rebuild).
14. **Failure:** Show error Alert; DB unchanged messaging for import failures; keep document in form for retry.
15. **重新选择文件:** Clears document, preview, success/error Alerts; returns to idle import form.

---

## Interaction States

| State | Visual / behavior |
|-------|-------------------|
| Idle export | Table loaded; 包含全局设置 checked; 保留 ID selected; primary `导出全部` |
| Selection ≥1 | Primary label `导出选中`; can still export all via separate secondary text button **or** single button that switches label (prefer **one primary** that switches label + one secondary `导出全部` when selection active) |
| Idle import | Tabs; 合并 selected; 导入全局设置 checked; commit hidden/disabled |
| Preview loading | `预览导入` loading; inputs optionally disabled |
| Preview OK, no conflicts | Message `未发现冲突…`; enable `确认导入` |
| Preview OK, conflicts | Table visible; per-row Select; enable commit |
| Preview OK, replace | Warning Alert with N; commit opens Modal |
| Replace Modal | OK disabled until `替换`; backup checked by default |
| Import submitting | Commit button loading; Modal OK loading |
| Import success | Success Alert + counts; commit disabled until reset; stay on `/migration` |
| Import / preview error | Error Alert + errors list; commit disabled |
| Export empty list | Disable export; Empty copy pointing to 接口管理 |

**Default button choice when selection active:** Primary = `导出选中`; Secondary `Button` = `导出全部` (explicit). When selection empty: only Primary `导出全部` (hide or disable `导出选中`).

---

## Accessibility

| Control | Spec |
|---------|------|
| Page | Landmark: main content title `配置迁移` as heading |
| Export table | `aria-label="导出接口列表"`; row checkboxes AntD default |
| Include settings | `aria-label="包含全局设置"` |
| ID mode Radio | `aria-label="端点 ID"` |
| Import Tabs | AntD Tabs keyboard support |
| Upload | Accessible name `上传 JSON 配置包` |
| Paste TextArea | `aria-label="配置 JSON"` |
| Strategy Radio | `aria-label="导入策略"` |
| Conflict action Select | `aria-label={`冲突动作 ${method} ${path}`}` |
| Confirm word Input | `aria-label="确认词"` |
| Success / error Alerts | `showIcon`; not icon-only |

---

## Automated test contract (UI)

Per `.cursor/rules/automated-testing.mdc` and CONTEXT D-18 — **behavior** required (not color/spacing sign-off):

| Layer | Must cover |
|-------|------------|
| Vitest + RTL | Nav/route render `配置迁移`; Tabs 上传/粘贴; strategy radios; preview shows slim columns; default action 覆盖; replace Modal disables until「替换」; success summary counts stay on page; validation/error Alert from ProblemDetail; export selected disabled when none selected |
| Playwright | ≥1 journey: export → (clear or replace into empty/new) → import → mock-plane call verifies config LIVE |

Visual style (Card chrome, Tag hues) = human UI-SPEC sign-off only.

---

## Visual Sign-off (manual only)

- [ ] Menu shows「配置迁移」with CloudSync icon between 接口管理 and 调用日志
- [ ] Export + Import Cards readable within 1200px content width
- [ ] Conflict table is slim (4 columns) — no wide diff
- [ ] Replace Modal clearly requires「替换」; danger button styling
- [ ] Success Alert stays on migration page with counts; link/hint to 接口管理
- [ ] No import/export clutter on EndpointTable toolbar

---

## Informed Defaults (Claude's Discretion — locked for implementers)

| Topic | Default | Rationale |
|-------|---------|-----------|
| Route | `/migration` | Short; RESEARCH |
| Menu icon / order | `CloudSyncOutlined`; after 接口管理 | RESEARCH A8 |
| Endpoint multi-select | On ConfigMigrationPage only | Avoid cross-page selection state |
| Filename | `mock-board-export-YYYYMMDD-HHmmss.json` | RESEARCH |
| Backup filename | `mock-board-backup-YYYYMMDD-HHmmss.json` | Distinguish from export |
| Paste editor | `Input.TextArea` not Monaco | Simpler; D-14 |
| Export button UX | Primary switches 导出全部/导出选中; secondary 导出全部 when selecting | Clear affordance |
| Success counts | Always show four metrics (0 allowed) | Stable layout |
| Create from conflict in summary | Label `新建` | Maps CREATE action |
| EndpointTable changes | **None** this phase | D-13 |

---

## Out of Scope (explicit)

| Item | Reason |
|------|--------|
| OpenAPI upload / generate | Phase 12 |
| WireMock / Mockoon native formats | Deferred CONTEXT |
| Call-log import/export | Deferred CONTEXT |
| Full config / branch JSON diff | Rejected D-15 |
| Import controls on EndpointTable toolbar | Rejected D-13 |
| Server-side confirm word enforcement | UI-only D-09 (RESEARCH) |
| Redesign App Header / Content width | Continuity lock |
| Management auth / RBAC | Out of v2.0 IMEX |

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

*Extends: `.planning/phases/10-extended-faults/10-UI-SPEC.md` (tokens/shell continuity)*
*Decisions: `.planning/phases/11-config-import-export/11-CONTEXT.md` D-01–D-18*
*Research: `.planning/phases/11-config-import-export/11-RESEARCH.md` Patterns 2/4, menu/filename discretion*
*Requirements: IMEX-01..IMEX-05*
