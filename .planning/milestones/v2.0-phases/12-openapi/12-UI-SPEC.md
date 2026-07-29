---
phase: 12
slug: openapi
status: approved
reviewed_at: 2026-07-24
shadcn_initialized: false
preset: none
created: 2026-07-24
---

# Phase 12 — UI Design Contract

> Visual and interaction contract for Phase 12 admin UI（OpenAPI 批量导入）. **Extends** Phase 11 design tokens — **do not redesign** App shell, Header Menu chrome, Content max-width, EndpointDrawer, EndpointTable, or ConfigMigrationPage.
> Scope: dedicated **「OpenAPI 导入」** page (`/openapi`) with upload/paste Tabs → parse preview → tag-grouped operation selection → commit; unsupported-feature Alert; conflict skip/overwrite; in-page success summary; stay on page after success.
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–11 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** OpenAPI 导出、Swagger 2.0 兼容导入、配置迁移页改动、EndpointTable 工具栏入口、管理面认证。

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — **`ApiOutlined`** on Menu item「OpenAPI 导入」 |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| App shell | Unchanged — Header white, Content `padding: 32px`, `maxWidth: 1200`, `margin: 0 auto`, background `#f5f5f5` |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** New page only. Do **not** fold OpenAPI into「配置迁移」Tabs (D-01). Do **not** add OpenAPI controls to EndpointTable toolbar.

### Navigation (D-01 + RESEARCH discretion)

| Property | Value | Source |
|----------|-------|--------|
| Route | `/openapi` | RESEARCH / Claude discretion |
| Menu label | `OpenAPI 导入` | CONTEXT D-01 / Specifics |
| Menu icon | `ApiOutlined` | RESEARCH discretion |
| Menu order | Immediately **after**「配置迁移」、before「调用日志」 | RESEARCH discretion |
| `selectedKeys` | `location.pathname === '/openapi' ? '/openapi' : …` | Match App.tsx pattern |
| SpaFallback | `registry.addViewController("/openapi").setViewName("forward:/index.html")` | RESEARCH Pitfall 6 |

Menu items (final order):

1. `接口管理` → `/`
2. `配置迁移` → `/migration`
3. `OpenAPI 导入` → `/openapi` (**NEW**)
4. `调用日志` → `/logs`
5. `全局设置` → `/settings`

### Page composition

| Region | Spec |
|--------|------|
| Page title | `Typography.Title` level={4} — `OpenAPI 导入` |
| Subtitle | `Typography.Paragraph type="secondary"` — one sentence (see Copywriting) |
| Layout | **One** `Card` titled `导入` (vertical flow inside Card) — denser than migration’s two-Card stack; no Export Card |
| Width | Full Content column (≤1200px) — no split panes |

---

## Spacing Scale

**Continuity:** identical to Phase 3–11 (multiples of 4).

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Tag gaps; Checkbox inline gaps; status-code Tag gaps |
| sm | 8px | Title ↔ subtitle; help text under controls; Alert margin; group header ↔ table |
| md | 16px | Default `Form.Item` vertical rhythm; Card body padding (AntD default); preview section ↔ commit CTA |
| lg | 24px | Page title block ↔ Card; gap between major in-Card blocks (input → warnings → preview table) |
| xl | 32px | Content padding (App shell — unchanged) |
| 2xl | 48px | Reserved — not required on this page |
| 3xl | 64px | Reserved — not required |

| Surface | Spec |
|---------|------|
| Title ↔ Card | lg (24px) |
| Tabs ↔ primary CTA row | md (16px) |
| Unsupported Alert ↔ preview table | md (16px) |
| Preview table ↔ commit CTA | md (16px) |
| Success Alert ↔ reset affordance | sm (8px) |
| Group header row padding | sm vertical; Checkbox + group title `gap: 8px` |

Exceptions: none. Do not introduce a second Card for “帮助” — use secondary Paragraph under title only.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3.

| Role | Size | Weight | Line Height | Phase 12 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Form labels, table cells, help, Alert, Tab labels, success counts, expandable warning list |
| Label | 14px | 600 | 1.5 | Card title `导入`; group headers (tag names); section `Typography.Text strong` for `操作预览` |
| Heading | 20px | 600 | 1.4 | Page title `OpenAPI 导入` (`Title` level={4} ≈ 20px in AntD 6) |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Page subtitle | Body 14px / 400 / `type="secondary"` |
| Conflict Tag「已存在」 | AntD `Tag` default (presentational) |
| Method Tag | Reuse `METHOD_COLORS` from EndpointTable |
| Paste TextArea | AntD default; `rows={12}`; optional monospace via `style={{ fontFamily: '…monospace' }}` |
| operationId empty | Em dash `—` in Body secondary color (`type="secondary"`) |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–11.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Card, Header, Table, Modal (none required this phase) |
| Accent (10%) | `#1677ff` (`colorPrimary`) | See reserved list |
| Destructive | `#ff4d4f` (`colorError`) | Validation / preview / import error Alerts; field error list |
| Warning | `#faad14` (`colorWarning`) | Unsupported-features Alert (`type="warning"`);「已存在」Tag may use `orange` |

Accent reserved for:

- Primary CTAs: `解析预览`、`确认导入`
- Active nav item「OpenAPI 导入」
- Focused control borders / Tabs ink
- Success Alert `type="success"` uses AntD success green (not accent) — presentational

**Not accent:** method Tags,「已存在」Tag, conflict action Select, secondary「重新选择」button, expandable warning list text.

### Semantic Tags

| Concept | Copy | AntD `color` |
|---------|------|--------------|
| Exists conflict | `已存在` | `orange` |
| Method cell | HTTP method | Reuse EndpointTable `METHOD_COLORS` |
| Status codes | Individual codes in summary cell | `default` Tag(s) — compact, no accent |

---

## Copywriting Contract

Language: **Simplified Chinese**. OpenAPI field names (`operationId`, `openapi`, `tags`), HTTP methods, and file extensions (`.json` / `.yaml` / `.yml`) stay English where they name protocol/format facts. Product brand `OpenAPI` stays as-is in the menu title.

### Page chrome

| Element | Copy |
|---------|------|
| Nav / page title | `OpenAPI 导入` |
| Page subtitle | `从 OpenAPI 3.x 规范批量生成 Mock 端点草稿。解析后勾选要导入的接口；导入成功后立即生效，可自行返回接口列表查看。` |
| Card title | `导入` |

### Primary CTAs

| Element | Copy | Notes |
|---------|------|-------|
| Preview | `解析预览` | Runs preview API; does not write |
| Commit | `确认导入` | `type="primary"`; enabled only after successful preview with ≥1 selected op |
| Cancel / reset flow | `重新选择` | Clears document + preview + success/error; stays on page |
| Modal cancel | N/A — no confirm Modal this phase (overwrite is row-level Select, not page-level replace) |

### Input (D-03)

| Element | Copy |
|---------|------|
| Tab — file | `上传文件` |
| Tab — paste | `粘贴文档` |
| Upload hint | `点击或拖拽上传 OpenAPI 文档（.json / .yaml / .yml）` |
| Upload accept | `.json,.yaml,.yml` — reject other types with toast `仅支持 .json、.yaml 或 .yml 文件` |
| Paste placeholder | `在此粘贴 OpenAPI 3.x JSON 或 YAML…` |
| Paste empty on preview | `请粘贴有效的 OpenAPI 文档` |
| Size help (under Tabs) | `单份文档上限 10 MB（与配置迁移共用）。` |
| Filename display | Show selected filename as Upload list item (max 1) |

### Preview section (D-05–D-08, D-13–D-14)

| Element | Copy |
|---------|------|
| Section title | `操作预览` |
| Empty after preview (0 ops) | Heading `未解析到可导入的 HTTP 操作` · Body `请检查文档是否包含 paths，或是否仅含已跳过的不支持特性。` |
| Column — select | Checkbox column (no header text required; AntD default) |
| Column — method | `方法` |
| Column — path | `路径` |
| Column — operationId | `operationId` |
| Column — status summary | `状态码` |
| Column — conflict | `冲突` |
| Column — action | `动作` |
| operationId null | `—` |
| Status summary format | Space-separated Tags of planned status codes, e.g. `200` `404` — order ascending numeric; OAS `default` shown as Tag text `default→200` if backend maps that way, else list numeric codes only (prefer **numeric list** from preview DTO) |
| Conflict present | Tag `已存在` |
| Conflict absent | Empty cell (no Tag) |
| Action — skip | `跳过` → wire `SKIP` — **default for conflict rows** (D-13) |
| Action — overwrite | `覆盖` → wire `OVERWRITE` |
| Action disabled | Non-conflict rows: hide Select **or** show disabled Select with no choice — prefer **hide** action Select when not conflict |
| Group header (tagged) | OpenAPI tag string as-is |
| Group header (untagged) | `未分组` |
| Group select | Checkbox on group header — toggles all ops in group |
| Selection hint | `默认全选；可按分组或逐条取消勾选。已存在的接口默认跳过，可改为覆盖。` |
| Selection count | Secondary text under table: `已选 {selected} / {total}` |

### Unsupported features (D-17 / OAS-05)

| Element | Copy |
|---------|------|
| Alert type | `warning` `showIcon` |
| Alert message | `部分特性已跳过，不影响已列出的 HTTP 操作导入` |
| Alert description (collapsed) | `共 {N} 条提示。` + link/button `展开详情` / `收起` |
| Expandable list item | `{kind}: {location}` — e.g. `callbacks: /pets/{id}` · `webhooks: newPet` · `非 HTTP: …` — use backend `message` when present |
| No warnings | Hide Alert entirely |

### Success summary (D-04) — **in-page**, do not navigate away

| Element | Copy |
|---------|------|
| Alert type | `success` `showIcon` |
| Alert message | `导入成功，配置已即时生效` |
| Alert description | `新增 {created} · 覆盖 {overwritten} · 跳过 {skipped}` — **always show all three** (0 allowed) for stable layout |
| Stay on page | **No** auto-redirect to `/` |
| Secondary hint | `可前往「接口管理」查看最新列表。` — prefer `Link` to `/` |
| List freshness | Navigating to `/` must refetch endpoints (extend AppShell `pathname === '/'` refetch — already present; no extra OpenAPI-page cache required) |

Exact description template (verbatim pattern):

`新增 {n} · 覆盖 {n} · 跳过 {n}`

### Validation / error (D-18, D-19, D-20)

| Element | Copy |
|---------|------|
| Client empty document | Toast or inline: `请先上传或粘贴 OpenAPI 文档` |
| Rejected file type | Toast `仅支持 .json、.yaml 或 .yml 文件` |
| Payload too large | Prefer API detail; fallback `文档过大（上限 10 MB），请拆分后重试` |
| Swagger 2.0 reject | Prefer API `detail`; fallback `不支持 Swagger 2.0，请先转换为 OpenAPI 3.0 或 3.1` |
| Malformed / non-OpenAPI | Prefer API `detail`; fallback `文档无法解析或不是有效的 OpenAPI 3.x` |
| Preview failure Alert | `预览失败` + description = ProblemDetail `detail` or first `errors[].message` |
| Import failure Alert | `导入失败，数据库未更改` + same detail pattern (D-16 messaging) |
| Field errors list | Render `errors[]` as `Typography.Text type="danger"` bullet list under Alert when present |
| Network / 5xx toast | `导入服务暂时不可用，请稍后重试` |
| Commit with zero selected | Disable `确认导入`; optional toast if clicked while disabled not needed |
| Preview loading | Button `loading`; table not shown until OK |
| Import loading | Commit button `loading`; disable inputs |

### Empty / idle

| Element | Copy |
|---------|------|
| Before any document | No preview section — hide until preview succeeds |
| Paste tab empty state | Placeholder only — no `Empty` component required |
| After reset | Return to idle input form; clear Alerts |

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
| Page shell | `Typography.Title` + secondary `Paragraph` + one `Card` | Match GlobalFallbackSettings / migration density |
| Nav item | `Menu` item + `Link` + `ApiOutlined` | Order per Navigation |
| Input Tabs | `Tabs` | `上传文件` \| `粘贴文档` |
| File pick | `Upload.Dragger` | `beforeUpload` return `false` / `Upload.LIST_IGNORE`; read via `file.text()`; no multipart; `accept=".json,.yaml,.yml"` |
| Paste | `Input.TextArea` | `rows={12}`; monospace optional |
| Preview CTA | `Button type="primary"` | `解析预览` |
| Reset | `Button` (default) | `重新选择` |
| Unsupported | `Alert type="warning"` + expandable | Collapse via `Button type="link"` or AntD `Alert` + conditional list |
| Preview ops | `Table` (possibly one Table per tag group **or** single Table with group header rows) | Prefer **multiple Tables** under group headers for clear group checkboxes — or AntD Table with custom `title`/`components` group rows; keep columns slim |
| Row select | `Checkbox` / Table `rowSelection` | Default **all selected** (D-05) |
| Group select | `Checkbox` on group header | Indeterminate when partial |
| Method | `Tag` + `METHOD_COLORS` | Same as EndpointTable |
| Conflict | `Tag` `已存在` | `color="orange"` |
| Action | `Select` | Only on conflict rows: `跳过` / `覆盖`; default `跳过` |
| Commit | `Button type="primary"` | `确认导入` |
| Success | `Alert type="success"` | Counts; stay on `/openapi` |
| Errors | `Alert type="error"` + optional list | ProblemDetail mapping |
| Home link | `Link` to `/` | Inside success description |

**Do not use:** Monaco for paste (TextArea sufficient); multipart FormData; Modal confirm for overwrite (row Select only); second Card “导出” or “帮助中心”; EndpointTable toolbar entry; nest inside ConfigMigrationPage Tabs.

---

## Placement

```
Header Menu: 接口管理 | 配置迁移 | OpenAPI 导入 | 调用日志 | 全局设置

Content (/openapi)
├─ Title: OpenAPI 导入
├─ Subtitle (secondary)
└─ Card「导入」
   ├─ Tabs: 上传文件 | 粘贴文档
   ├─ size help (secondary)
   ├─ Button 解析预览 | Button 重新选择
   ├─ [error] Alert 预览失败 / 导入失败
   ├─ [after preview + warnings] Alert warning + 展开详情
   ├─ [after preview] 操作预览
   │  ├─ hint + 已选 N / M
   │  └─ for each tag group:
   │     ├─ Checkbox + group title (未分组 | tag)
   │     └─ Table: 方法 | 路径 | operationId | 状态码 | 冲突 | 动作
   ├─ Button 确认导入
   └─ [after success] success Alert + counts + Link 接口管理
```

---

## Screen / flow outline (two-stage)

```mermaid
flowchart LR
  Idle["Idle: upload or paste"] --> Preview["解析预览"]
  Preview -->|ProblemDetail| Err["Error Alert — stay idle-ish"]
  Preview -->|OK| Select["Tag-grouped table\ndefault all selected"]
  Select --> Commit["确认导入"]
  Commit -->|fail| ErrImport["导入失败 Alert\nDB unchanged"]
  Commit -->|OK| Success["Success Alert\nstay on /openapi"]
  Success -.->|"user goes /"| List["AppShell refetch endpoints"]
```

1. **Idle** — user uploads file or pastes text; no preview UI.
2. **Preview** — `POST /api/openapi/preview` with `{ content }`; on failure show error Alert, **do not** show table.
3. **Select** — show warnings (if any) + grouped ops; all checkboxes on; conflict rows show「已存在」+ Select default「跳过」.
4. **Commit** — `POST /api/openapi/import` with `{ content, selections }`; on success show counts; stay on page; invalidate/ensure list refresh on return home.
5. **Reset** —「重新选择」clears all and returns to idle.

---

## Interaction Rules

1. **Upload tab:** Selecting file reads text into document state via `file.text()`; last successful read wins; max 1 file in list; clear paste buffer **or** keep last source — prefer **last successful read wins** (parity with migration).
2. **Paste tab:** User edits TextArea; on「解析预览」send raw text (no client YAML parse required — server owns parse); empty → toast `请粘贴有效的 OpenAPI 文档`.
3. **Preview before commit:** Always require successful preview for current document before enabling「确认导入」(D-02).
4. **Document change after preview:** Invalidate preview; hide table/warnings/success; require「解析预览」again.
5. **Default selection:** All operations selected on preview success (D-05).
6. **Group checkbox:** Checked = all ops in group selected; unchecked = none; indeterminate = partial.
7. **Conflict defaults:** Conflict rows action = `跳过` (SKIP) until user changes (D-13); non-conflict = create (no action UI).
8. **Overwrite:** Selecting「覆盖」sends `OVERWRITE` for that key; keeps UUID server-side (D-15) — no extra Modal.
9. **Commit payload:** Re-send same `content` + `selections[]` with `key` / `selected` / `action` (pass-through, no preview session).
10. **Zero selected:** Disable「确认导入」.
11. **Success:** In-page success Alert; **do not** navigate away (D-04); show three counts always.
12. **List freshness:** AppShell already refetches when `pathname === '/'` — keep that; no special OpenAPI-page query cache.
13. **Failure:** Error Alert; DB unchanged messaging for import failures; keep document for retry.
14. **重新选择:** Clears document, upload filename, paste text, preview, selections, success/error Alerts → idle.
15. **SpaFallback:** Backend must forward `/openapi` to `index.html` for deep links / Playwright.

---

## Interaction States

| State | Visual / behavior |
|-------|-------------------|
| Idle | Tabs; no preview; `确认导入` hidden or disabled; `解析预览` enabled when document non-empty |
| No document | `解析预览` disabled **or** click → toast; prefer **disabled** when empty |
| Preview loading | `解析预览` `loading`; optionally disable Tabs/Upload/TextArea |
| Preview error | Error Alert; no table; commit disabled |
| Preview OK, 0 ops | Empty copy; commit disabled |
| Preview OK, ops | Warning Alert if N>0; grouped tables; all selected; commit enabled iff ≥1 selected |
| Selection changed | Update `已选 N / M`; commit disabled at 0 |
| Conflict row | Tag「已存在」+ Select default「跳过」 |
| Import submitting | `确认导入` loading; disable preview/reset/inputs |
| Import success | Success Alert + three counts; commit disabled until reset; stay on `/openapi` |
| Import error | Error Alert + errors list; commit re-enabled for retry |
| File type reject | Toast; do not set document |

---

## Accessibility

| Control | Spec |
|---------|------|
| Page | Landmark: main content title `OpenAPI 导入` as heading |
| Import Tabs | AntD Tabs keyboard support |
| Upload | Accessible name `上传 OpenAPI 文档` |
| Paste TextArea | `aria-label="OpenAPI 文档"` |
| Preview table(s) | `aria-label="OpenAPI 操作预览"` (or per-group `操作预览 {tag}`) |
| Group checkbox | `aria-label={`全选分组 ${tagName}`}` |
| Row checkbox | AntD Table rowSelection defaults |
| Conflict action Select | `aria-label={`冲突动作 ${method} ${path}`}` |
| Expand warnings | Button accessible name `展开详情` / `收起` |
| Success / error / warning Alerts | `showIcon`; not icon-only |

---

## Automated test contract (UI)

Per `.cursor/rules/automated-testing.mdc` and CONTEXT D-22 — **behavior** required (not color/spacing sign-off):

| Layer | Must cover |
|-------|------------|
| Vitest + RTL | Nav/route render `OpenAPI 导入`; Tabs 上传/粘贴; accept hint for yaml; preview shows method/path/operationId/status columns; default all selected; tag group「未分组」; group header checkbox toggles all ops in tag/未分组 with indeterminate when partial (Rule 6 / D-06); document change after preview clears table/warnings until 解析预览 again (Rule 4); conflict「已存在」+ default「跳过」; success summary three counts stay on page; ProblemDetail error Alert; unsupported Alert expandable |
| Playwright | ≥1 journey: upload **or** paste → 解析预览 → 确认导入 → call mock plane verifies LIVE |

Visual style (Card chrome, Tag hues) = human UI-SPEC sign-off only.

---

## Visual Sign-off (manual only)

- [ ] Menu shows「OpenAPI 导入」with ApiOutlined icon immediately after「配置迁移」
- [ ] Single Import Card readable within 1200px content width
- [ ] Preview table grouped by tags;「未分组」present when needed
- [ ] Conflict row shows「已存在」+ 跳过/覆盖; default 跳过
- [ ] Unsupported Alert at top of preview with expandable list
- [ ] Success Alert stays on OpenAPI page with 新增/覆盖/跳过 counts; link to 接口管理
- [ ] No OpenAPI controls on EndpointTable or inside 配置迁移 Tabs

---

## Informed Defaults (Claude's Discretion — locked for implementers)

| Topic | Default | Rationale |
|-------|---------|-----------|
| Route | `/openapi` | RESEARCH; short; SpaFallback required |
| Menu icon / order | `ApiOutlined`; after「配置迁移」 | RESEARCH discretion |
| Success counts | Always show `created` / `overwritten` / `skipped` (0 allowed) | RESEARCH; stable layout; no settings line |
| Paste editor | `Input.TextArea` not Monaco | Parity with Phase 11 |
| Preview table layout | Group header + Table(s); columns per D-08 + conflict/action | CONTEXT D-06/D-08/D-14 |
| Status summary cell | Ascending numeric status Tags from preview DTO | Slim; no body preview |
| Non-conflict action UI | Hide Select | Avoid fake choices |
| Overwrite confirm Modal | **None** | Row Select sufficient; not page-level replace |
| Page Cards | Single「导入」Card | No export in this phase |
| EndpointTable / migration page | **No changes** except App menu + route + SpaFallback | D-01 |
| Max bytes copy | `10 MB` in help text | D-20 / ImexProperties default |

---

## Out of Scope (explicit)

| Item | Reason |
|------|--------|
| OpenAPI 导出 | REQUIREMENTS Out of Scope |
| Swagger 2.0 import UI | D-19 reject only |
| Apply `servers` prefix UI | D-07 ignore |
| Nest under 配置迁移 Tabs | Rejected D-01 |
| Full schema/body diff in preview | Not in CONTEXT; keep slim columns |
| Monaco YAML editor | Continuity with Phase 11 TextArea |
| Redesign App Header / Content width | Continuity lock |
| Management auth / RBAC | Out of v2.0 |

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

*Extends: `.planning/phases/11-config-import-export/11-UI-SPEC.md` (tokens/shell/copy patterns)*
*Decisions: `.planning/phases/12-openapi/12-CONTEXT.md` D-01–D-22*
*Research: `.planning/phases/12-openapi/12-RESEARCH.md` menu/route/success discretion*
*Requirements: OAS-01..OAS-05*
