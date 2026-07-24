---
phase: 7
slug: call-logs-attribution
status: approved
shadcn_initialized: false
preset: none
created: 2026-06-30
---

# Phase 7 — UI Design Contract

> Visual and interaction contract for Phase 7 admin UI（调用日志与命中归因）. **Extends** Phase 3–6 UI-SPEC — no layout redesign.
> Scope: new **`/logs`** page with **paginated call log table**, **server-side filters**, **row expand** for attribution detail, **「查看日志」** deep link from endpoint list, **「清空全部」** with double confirm. Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–6 (Ant Design 6.4.5 default light theme, Simplified Chinese).
> **Out of scope:** request/response body display, WebSocket live feed, auto-polling, log retention UI, export/download, branch-level filter, GraalJS script attribution, Actuator metrics dashboard.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Component library | **Ant Design (`antd`) 6.4.5** — unchanged |
| Icon library | `@ant-design/icons` — add `FileTextOutlined` (nav), `ReloadOutlined` (refresh), `DeleteOutlined` (clear all), `FilterOutlined` (optional filter toolbar) |
| Font / Theme / Routing | Identical to Phase 3–6; React Router v7 shell extended to **three routes** |

**Continuity:** Extends existing `Layout` + horizontal `Menu` + `Content` max-width 1200px pattern from `App.tsx`. Reuses `EndpointTable` method `Tag` colors, `Table` pagination, `message` error toasts, `Modal.confirm` destructive flows.

**shadcn gate result:** `components.json` not found; Ant Design deliberately chosen. `Tool: none`; registry gate not applicable.

---

## Spacing Scale

**Continuity:** identical to Phase 3 (`03-UI-SPEC.md`). Additional page tokens:

| Token | Value | Usage |
|-------|-------|-------|
| filter-toolbar-gap | ctl (12px) | Between filter controls in toolbar row |
| filter-toolbar-mb | md (16px) | Filter toolbar → table gap |
| expand-panel-pad | md (16px) | Expanded row inner padding |
| expand-section-gap | lg (24px) | Between attribution sections inside expand panel |
| toolbar-actions-gap | sm (8px) | Between **刷新** and **清空全部** buttons |

Exceptions: none.

---

## Typography

**Continuity:** identical to Phase 3 — 3 sizes (14 / 20 / 30), 2 weights (400 / 600).

| Role | Size | Weight | Line Height |
|------|------|--------|-------------|
| Body | 14px | 400 | 1.5 — table cells, filter labels, expand panel prose, `Descriptions` values |
| Label | 14px | 600 | 1.5 — column headers, expand section titles, filter field labels |
| Heading | 20px | 600 | 1.4 — page title `调用日志` (`Typography.Title level={4}`) |
| Display | 30px | 600 | 1.3 — reserved; not rendered |

Monospace: `normalizedPath`, `clientIp`, rule values, JSONPath in expand panel use `fontFamily: 'monospace'` (same as endpoint path column).

---

## Color

**Continuity:** Phase 3 60/30/10 AntD default light tokens unchanged.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` | App background |
| Secondary (30%) | `#ffffff` | Table, filter card/toolbar, expand panel background |
| Accent (10%) | `#1677ff` | Primary **刷新** focus, active nav, filter **查询** button (if separate), expand row chevron focus |
| Destructive | `#ff4d4f` | **清空全部** button, second confirm OK |

Accent reserved for: **(1)** nav active item; **(2)** primary **刷新**; **(3)** filter apply/submit if distinct from refresh; **(4)** focused form controls in filter bar; **(5)** table sort indicator; **(6)** expanded row left accent border optional `2px solid colorPrimary` on expand content. Accent **not** applied to outcome/status tags or table body rows.

### Outcome Tag colors (`outcome` enum — D-13)

| API value | Display label | AntD `color` | Notes |
|-----------|---------------|--------------|-------|
| `matched` | `正常命中` | `green` | Endpoint + branch matched |
| `catchall` | `Catchall 兜底` | `gold` | ANY /** style catchall endpoint |
| `global_fallback` | `全局兜底` | `orange` | Global settings fallback |
| `no_match` | `未匹配` | `default` | No endpoint matched (typically 404) |
| `delay_saturated` | `延迟池饱和` | `red` | Phase 6 delay pool saturated → 503 |

### HTTP status Tag colors (column + inline summary)

Derive from numeric range (same as Phase 4 branch status tags):

| Range | AntD `color` |
|-------|--------------|
| 2xx | `green` |
| 3xx | `cyan` |
| 4xx | `orange` |
| 5xx | `red` |

Display as `` `{statusCode}` `` inside `Tag` (e.g. `200`, `404`, `503`).

### Phase 6 path marker Tags (inline summary + expand — D-06)

| Condition | Display label | AntD `color` |
|-----------|---------------|--------------|
| `delayMs` present | `延迟 {N}ms` | `orange` (same as Phase 6 sidebar delay tag) |
| `delaySaturated === true` | `延迟饱和` | `red` |
| `templateRenderFailed === true` | `模板失败` | `red` |

Show marker tags only when condition is true; omit otherwise.

### HTTP method Tags

Reuse `EndpointTable` `METHOD_COLORS` map unchanged.

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP methods, header names, JSONPath, MIME, enum API keys stay English where canonical.

### Shell & navigation (extended — D-20)

| Element | Copy |
|---------|------|
| Nav — endpoints | `接口管理` (unchanged) |
| Nav — logs | `调用日志` (`FileTextOutlined` optional) |
| Nav — settings | `全局设置` (unchanged) |
| Page title | `调用日志` |
| Page subtitle (secondary paragraph) | `查看 Mock 平面的调用记录与命中归因。仅保留最近 {retentionLimit} 条（由服务端配置）。` — `{retentionLimit}` from API meta if exposed, else static `10000` in copy |

### Primary actions

| Element | Copy |
|---------|------|
| Primary CTA (page) | `刷新` (`ReloadOutlined`) — manual refetch only (D-24) |
| Destructive CTA | `清空全部` (`DeleteOutlined`, `danger` type) |

### Endpoint list extension (D-21)

| Element | Copy |
|---------|------|
| Action — view logs | Link text `查看日志` · `aria-label` `查看此接口的调用日志` |
| Link target | `/logs?endpointId={id}` |

### Filter toolbar (D-23)

| Element | Copy |
|---------|------|
| Filter — endpoint label | `接口` |
| Filter — endpoint placeholder | `全部接口` |
| Filter — method label | `方法` |
| Filter — method placeholder | `全部方法` |
| Filter — status label | `状态码` |
| Filter — status placeholder | `全部状态码` |
| Filter — time range label | `时间范围` |
| Filter — time range placeholder | `选择起止时间` |
| Filter — reset | `重置筛选` |
| Filter — apply (if explicit) | `查询` — optional; **acceptable** to refetch on control change + single **刷新**; spec requires at least **刷新** re-applies current filters |

### Table columns

| Column header | Copy |
|---------------|------|
| Time | `时间` |
| Method | `方法` |
| Path | `路径` |
| Status | `状态码` |
| Outcome | `结果` |
| Duration | `耗时` |
| Summary | `归因摘要` |
| (expand) | No column header — AntD `expandable` chevron only |

### Inline row summary (collapsed — D-10)

Render in **归因摘要** column as `Space wrap` of `Tag`s:

1. **Outcome** tag (always)
2. **Status** tag (always)
3. Phase 6 markers when applicable (`延迟 Nms`, `延迟饱和`, `模板失败`)
4. One-line text truncation (max **80** chars, `Typography.Text ellipsis`) of `attributionSummary` from API — e.g. `分支「VIP」命中：query tier=gold`

If `endpointId` null (no_match / global_fallback): summary text only, no endpoint link.

### Empty & error states

| Element | Copy |
|---------|------|
| Empty state heading | `暂无调用记录` |
| Empty state body | `向 Mock 平面发送请求后，记录会出现在此列表。点击「刷新」获取最新数据。` |
| Empty — filtered | `当前筛选条件下暂无记录` |
| List load error | `调用日志加载失败，请稍后重试` |
| Clear success | `已清空全部调用日志` |
| Clear error | `清空失败，请稍后重试` |
| Refresh success (optional toast) | Omit on success — silent update; show toast only on error |

### Destructive confirmation — clear all (D-19, double confirm)

**First confirm:**

| Field | Copy |
|-------|------|
| Title | `清空全部调用日志？` |
| Body | `将永久删除所有调用记录（当前共 {total} 条），此操作无法恢复。` |
| OK | `继续` |
| Cancel | `取消` |

**Second confirm (after OK on first):**

| Field | Copy |
|-------|------|
| Title | `再次确认清空` |
| Body | `确定要删除全部调用日志吗？` |
| OK | `清空全部` (`okType: 'danger'`) |
| Cancel | `取消` |

### Expand panel section titles

| Section | Copy |
|---------|------|
| Request metadata | `请求信息` |
| Response metadata | `响应信息` |
| Stage 1 — endpoint | `接口匹配（Stage 1）` |
| Stage 2 — branch | `分支匹配（Stage 2）` |
| Fallback explanation | `兜底说明` |
| Config version | `配置版本` |

### Expand panel field labels

| Label | Copy |
|-------|------|
| Timestamp | `请求时间` |
| Client IP | `客户端 IP` |
| Normalized path | `归一化路径` |
| Endpoint | `命中接口` |
| Branch | `命中分支` |
| Endpoint version | `接口版本` |
| Total duration | `总耗时` |
| Request body size | `请求体大小` |
| Request body truncated | `请求体超限` |
| Response content type | `Content-Type` |
| Response body size | `响应体大小` |
| Configured delay | `配置延迟` |
| Priority | `优先级` |
| Path match type | `路径匹配类型` |
| Method specificity | `方法特异性` |
| Scoring explanation | `计分说明` |
| Matched rules | `命中规则` |
| Default branch note | `默认分支兜底` |

**Boolean display:**

| Field | True | False |
|-------|------|-------|
| `requestBodyTruncated` | `是` | `否` |
| `delaySaturated` | `是` | `否` |
| `templateRenderFailed` | `是` | `否` |

**Units:** duration `{N} ms`; sizes `{N} B` (bytes).

### Attribution prose templates (API may return; UI displays verbatim)

| Outcome | Example explanation text |
|---------|--------------------------|
| `matched` | `在 {n} 个候选接口中，按优先级与特异性选中当前接口；分支「{branchName}」的条件全部满足。` |
| `catchall` | `无常规接口匹配，命中 Catchall 接口（ANY /**）。` |
| `global_fallback` | `无接口匹配 method+path，返回全局兜底响应。` |
| `no_match` | `无接口匹配 method+path，返回 404。` |
| `delay_saturated` | `延迟调度池已满，请求被拒绝（503）。` |

When `isDefaultBranch === true` and outcome is `matched`: show banner `默认分支兜底` (`Tag color="gold"`) above Stage 2 section.

### Endpoint table action column width

Increase **操作** column `width` from `96` to **`160`** to fit `查看日志` link + icon buttons without wrap.

---

## Page Layout

```
┌─────────────────────────────────────────────────────────────────┐
│ Header: Menu [接口管理] [调用日志*] [全局设置]                    │
├─────────────────────────────────────────────────────────────────┤
│ Content (max-width 1200, padding 32)                            │
│                                                                 │
│  Typography.Title level={4}: 调用日志                            │
│  Typography.Paragraph secondary: subtitle                       │
│                                                                 │
│  Flex justify="space-between" align="center" marginBottom=24    │
│    └─ (left empty or filter summary)                            │
│    └─ Space: [刷新] [清空全部 danger]                            │
│                                                                 │
│  Card or bordered region (optional) — Filter toolbar            │
│    Row gutter={16}:                                             │
│      Col: 接口 Select (searchable)                               │
│      Col: 方法 Select                                           │
│      Col: 状态码 InputNumber or Select                          │
│      Col: 时间范围 RangePicker showTime                           │
│      Col: [重置筛选]                                             │
│                                                                 │
│  Table (expandable rows, server pagination pageSize=20)           │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

**Route:** `/logs` → `CallLogsPage` component (new).

**Deep link:** On mount, read `URLSearchParams`:
- `endpointId` → pre-select endpoint filter; trigger initial fetch with param.
- Do **not** require other params for v1.

**Nav selection:** `selectedKey` = `/logs` when `location.pathname === '/logs'`.

---

## Table Columns

| # | key | dataIndex / render | width | sortable | notes |
|---|-----|-------------------|-------|----------|-------|
| 1 | `timestamp` | `timestamp` → `toLocaleString('zh-CN')` | 168 | default **desc** (newest first) | ISO from API |
| 2 | `method` | `Tag` with METHOD_COLORS | 88 | no | |
| 3 | `normalizedPath` | monospace path | flex | no | `ellipsis` + `Tooltip` full path |
| 4 | `statusCode` | status `Tag` by range | 88 | no | |
| 5 | `outcome` | outcome `Tag` per color table | 112 | no | |
| 6 | `durationMs` | `{n} ms` | 88 | no | right-align optional |
| 7 | `summary` | inline Tags + ellipsis text | min 200 | no | collapsed attribution |

**Row key:** `id` (log entry UUID).

**Pagination:** AntD `Table` `pagination`:
- `pageSize: 20` default (D-17)
- `showSizeChanger: true`
- `pageSizeOptions: ['20', '50', '100']`
- `showTotal: (total) => \`共 ${total} 条\``
- Server-driven: `current`, `pageSize`, `total` from API

**Expandable:** `expandable={{ expandedRowRender, rowExpandable: () => true }}` — **not** a separate Drawer or `/logs/:id` route (D-22).

**Loading:** `loading` on table during fetch; filter controls remain enabled.

---

## Expand Panel Structure

Rendered inside `expandedRowRender(record)` — white background, `padding: 16px`, optional left border accent.

```
┌─ 请求信息 (Descriptions bordered size="small" column={2}) ─────────┐
│ 请求时间 · 客户端 IP · 方法 · 归一化路径 · 总耗时                  │
│ 请求体大小 · 请求体超限                                            │
└──────────────────────────────────────────────────────────────────┘
        ↓ marginTop 24
┌─ 响应信息 (Descriptions) ──────────────────────────────────────┐
│ 状态码 · Content-Type · 响应体大小                                 │
│ 配置延迟 (if delayMs) · 延迟饱和 · 模板失败                         │
└──────────────────────────────────────────────────────────────────┘
        ↓ marginTop 24
┌─ 结果 (Outcome tag + status tag repeated) ───────────────────────┐
└──────────────────────────────────────────────────────────────────┘
        ↓
┌─ 接口匹配（Stage 1） — only if outcome in [matched, catchall] ────┐
│ 命中接口: Link → / (open edit optional v2) or plain `{method} {path}` │
│ 配置版本: v{endpointVersion}                                      │
│ 优先级: {priority}                                                  │
│ 路径匹配类型: Tag 精确|参数|正则|通配                                │
│ 计分说明: Typography.Paragraph (API scoring narrative)              │
└──────────────────────────────────────────────────────────────────┘
        ↓
┌─ 分支匹配（Stage 2） — only if branchId present ─────────────────┐
│ 命中分支: {branchName or `分支 {id}`}                               │
│ [默认分支兜底 Tag] if isDefaultBranch                               │
│ 命中规则: List of rule summaries                                   │
│   · Query: `{name} {type} {value}`                                 │
│   · Header: `{name} {type} {value}`                                │
│   · Body: `{type} {value}`                                         │
└──────────────────────────────────────────────────────────────────┘
        ↓
┌─ 兜底说明 — if outcome in [catchall, global_fallback, no_match,   │
│              delay_saturated] ─────────────────────────────────────│
│ Typography.Paragraph: attribution.explanation (full text)         │
└──────────────────────────────────────────────────────────────────┘
```

**No body content:** Do **not** render request/response body text areas (D-02, D-03). Size + truncated flag only.

**Matched rules empty + default branch:** Show `默认分支兜底 — 所有非默认分支均未命中。` (D-09, D-14).

---

## Component Mapping

| UI need | AntD component | Spec |
|---------|----------------|------|
| Page shell | Reuse `Layout` / `Content` from `App.tsx` | Add route + menu item |
| Page header | `Typography.Title` + `Typography.Paragraph` | level 4 + `type="secondary"` |
| Toolbar actions | `Space` + `Button` | `刷新` `icon={<ReloadOutlined />}`; `清空全部` `danger` |
| Filter — endpoint | `Select` `showSearch` `allowClear` | Options from `listEndpoints()` cached on page mount; label `{method} {path}`; value `endpointId` |
| Filter — method | `Select` `allowClear` | Options: GET, POST, PUT, PATCH, DELETE, ANY |
| Filter — status | `InputNumber` `min={100}` `max={599}` or `Select` | Single exact status filter v1 |
| Filter — time | `DatePicker.RangePicker` `showTime` | Maps to `from` / `to` ISO query params |
| Filter reset | `Button` | Clears all filters + URL `endpointId` + refetch page 1 |
| Log table | `Table` + `expandable` | Server pagination; columns per spec |
| Expand metadata | `Descriptions` `bordered` `size="small"` `column={2}` | Sections as above |
| Expand rules list | `List` `size="small"` or `ul` | One line per matched rule |
| Outcome/status tags | `Tag` | Colors per tables above |
| Clear confirm | `Modal.confirm` × 2 | Sequential; second `okType: 'danger'` |
| Endpoint link | `Link` from `react-router-dom` | `查看日志` in `EndpointTable` |
| API client | New `api/logs.ts` | `listLogs`, `clearLogs` |

### File mapping

| File | Change |
|------|--------|
| `src/App.tsx` | Menu item `调用日志`; route `/logs`; `selectedKey` logic |
| `src/components/CallLogsPage.tsx` | **New** — filters, table, expand, refresh, clear |
| `src/components/EndpointTable.tsx` | Add `查看日志` `Link` in actions column |
| `src/api/logs.ts` | **New** — types + fetch helpers |
| `src/components/CallLogsPage.test.tsx` | **New** — RTL tests per automated-testing rule |
| `e2e/` | Playwright: call mock → open logs → expand row |

---

## Interaction Rules

1. **Initial load:** Fetch page 1 with default filters; merge `?endpointId=` from URL into endpoint filter (D-21).
2. **Manual refresh only (D-24):** No `setInterval`, no WebSocket. **刷新** re-runs current query with same `page` (or reset to page 1 — **prefer keep current page**).
3. **Filter change:** Reset to `page=1` and refetch. Debounce **not** required for Select; RangePicker refetch on `onChange` when both dates set, or on calendar close.
4. **Pagination change:** Update `page` / `pageSize` query params; refetch.
5. **Row expand:** Only one row expanded at a time (`expandedRowKeys` controlled, accordion mode). Expanding does **not** fetch extra data — full attribution in list payload (or same GET by id if planner splits; prefer single payload).
6. **清空全部:** Enabled when `total > 0`; disabled when table empty. Double `Modal.confirm` sequence; on success refetch → empty state.
7. **查看日志 link:** Navigates to `/logs?endpointId={id}`; logs page applies filter without requiring user action.
8. **No body display:** Never show raw request/response body even if API leaks — UI ignores body fields.
9. **Outcome + status:** Both always visible in collapsed row; expanded panel repeats for context.
10. **Error handling:** Failed GET → `message.error`; keep stale data visible if refetch fails (optional) or clear table — **prefer keep stale + error toast**.
11. **Sort:** Default server sort `timestamp desc`; client does not re-sort.
12. **Retention hint:** Subtitle mentions server-side cap; no UI to change limit (D-17).

---

## API Query Parameters

**List:** `GET /admin/logs`

| Param | Type | Required | UI source | Notes |
|-------|------|----------|-----------|-------|
| `page` | integer (0-based or 1-based per backend convention) | no | Table pagination | Default first page; document in api client |
| `size` | integer | no | `pageSize` | Default **20** |
| `endpointId` | UUID string | no | Endpoint Select + URL param | Omit when cleared |
| `method` | string enum | no | Method Select | e.g. `GET` |
| `status` | integer | no | Status filter | Exact HTTP status |
| `from` | ISO-8601 datetime | no | RangePicker start | Inclusive |
| `to` | ISO-8601 datetime | no | RangePicker end | Inclusive |
| `sort` | string | no | Fixed `timestamp,desc` | v1 not exposed in UI |

**Response shape (minimum for UI):**

```ts
type LogOutcome =
  | 'matched'
  | 'catchall'
  | 'global_fallback'
  | 'no_match'
  | 'delay_saturated'

type RequestLogEntry = {
  id: string
  timestamp: string // ISO
  method: string
  normalizedPath: string
  statusCode: number
  outcome: LogOutcome
  durationMs: number
  clientIp?: string
  endpointId?: string | null
  branchId?: string | null
  endpointVersion?: number | null
  requestBodySizeBytes?: number
  requestBodyTruncated?: boolean
  responseContentType?: string
  responseBodySizeBytes?: number
  delayMs?: number | null
  delaySaturated?: boolean
  templateRenderFailed?: boolean
  attributionSummary?: string
  attribution?: {
    explanation?: string
    endpointMethod?: string
    endpointPath?: string
    branchName?: string
    isDefaultBranch?: boolean
    priority?: number
    pathMatchType?: string
    methodSpecificity?: string
    scoringNarrative?: string
    matchedQueryRules?: Array<{ name: string; type: string; value?: string }>
    matchedHeaderRules?: Array<{ name: string; type: string; value?: string }>
    matchedBodyRule?: { type: string; value?: string }
  }
}

type RequestLogPage = {
  content: RequestLogEntry[]
  totalElements: number
  page: number
  size: number
  retentionLimit?: number // optional for subtitle
}
```

**Clear:** `DELETE /admin/logs` — no body; returns `204` or `{ deleted: number }`.

**URL sync (optional enhancement):** Mirror `endpointId`, `method`, `status`, `from`, `to` in browser query string for shareable links — **recommended** for `endpointId` at minimum (required for D-21).

---

## Interaction States

| Surface | State | Spec |
|---------|-------|------|
| Page mount | loading | Table `loading`; filters enabled |
| Page mount + `?endpointId=` | prefilled | Endpoint Select shows label after endpoints cache loads |
| Refresh click | loading | Table spinner; button `loading` prop |
| Clear all | double confirm | Two modals; block if empty |
| Expand row | accordion | Toggle chevron; render panel |
| Filter reset | idle | All clears + fetch page 1 |
| Empty total | display | Empty component with copy |
| Endpoint action | navigate | Router push to logs with query |

---

## Accessibility

| Control | Spec |
|---------|------|
| Nav `调用日志` | Standard `Menu` keyboard nav |
| 刷新 | `aria-label="刷新调用日志"` |
| 清空全部 | `aria-label="清空全部调用日志"` |
| Expand row | AntD expandable built-in `aria-expanded` |
| Filter Selects | `aria-label` matching Chinese labels |
| RangePicker | `aria-label="时间范围"` |
| Outcome/status Tags | `title` attribute with full label text |
| Double confirm | Focus trap; destructive OK on second modal only |

---

## Registry Safety

No new UI packages required. Ant Design components only.

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| — | — | not applicable |

---

## Assumptions

1. Admin API path prefix follows existing admin routes (`/admin/logs` or `/api/admin/logs` — executor aligns with backend OpenAPI).
2. Pagination is **server-side**; client does not slice full log set.
3. `listEndpoints()` already available for endpoint filter labels.
4. Attribution payload is included in list response to avoid per-row GET (planner may split if payload too large — UI contract unchanged).
5. Retention limit (10,000) is server-enforced; UI only displays hint (D-16, D-17).
6. Phase 6 delay tag color `orange` reused for `延迟 Nms` marker in log rows.

---

## Out of Scope

- Request/response body viewers, header dumps, sensitive-field masking UI
- Real-time auto-refresh, WebSocket push
- Log export CSV/JSON
- Per-branch filter, free-text search
- Log retention / queue depth configuration UI
- GraalJS script failure detail beyond `模板失败` tag
- Edit endpoint from log row (plain text reference only in v1)

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** approved 2026-06-30

---

*Extends: `.planning/phases/03-multidimensional-matching/03-UI-SPEC.md`, `04-UI-SPEC.md`, `06-UI-SPEC.md`*
*Decisions: `.planning/phases/07-call-logs-attribution/07-CONTEXT.md` D-01–D-24*
*Requirements: LOG-01, LOG-02, LOG-03*
