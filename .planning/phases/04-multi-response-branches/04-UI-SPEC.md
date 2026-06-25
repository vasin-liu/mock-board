---
phase: 4
slug: multi-response-branches
status: approved
shadcn_initialized: false
preset: none
created: 2026-06-25
---

# Phase 4 — UI Design Contract

> Visual and interaction contract for Phase 4 admin UI（多响应分支与接口编辑）. Extends Phase 3 `03-UI-SPEC.md`.
> Scope: **960px `Drawer`** with **endpoint shell + branch sidebar**; **edit/delete endpoints**; **multi-branch** matching + response per branch; **status code + response headers**; list **branch count**, **enabled Switch**, **row actions**. Tokens, spacing, typography, and color **continue unchanged** from Phase 3 (Ant Design 6.4.5 default light theme, Simplified Chinese). **No Monaco**, **no template/Faker** (Phase 5), **no dry-run / 为何命中** (Phase 7).

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Component library | **Ant Design (`antd`) 6.4.5** — unchanged |
| Icon library | `@ant-design/icons` — add `EditOutlined`, `CopyOutlined`, `DragOutlined`, `HolderOutlined` (drag handle), `ExclamationCircleOutlined` (unsaved close confirm) |
| Font / Theme / Routing | Identical to Phase 3 — default light `ConfigProvider`, React Router v7 two-route shell |

**Continuity:** Phase 3 → Phase 4 is an **extension**, not a redesign. All Phase 3 list, settings, and matching-tab patterns remain valid inside branch detail.

---

## Spacing Scale

**Continuity:** identical to Phase 3. Additional branch-sidebar tokens:

| Token | Value | Usage |
|-------|-------|-------|
| sidebar-w | 240px | Left branch list fixed width inside Drawer |
| sidebar-gap | md (16px) | Gap between sidebar and branch detail pane |
| branch-item-py | sm (8px) | Vertical padding per branch list item |
| branch-detail-pad | md (16px) | Inner padding of branch detail card |

Drawer body layout: `Flex` row — sidebar `240px` + detail `flex: 1`; stack vertically below **768px** (sidebar full-width on top, max-height 200px scroll).

---

## Typography

Unchanged from Phase 3. Branch list item title uses **Label** (14px semibold); branch subtitle / status tag uses **Body** (14px regular).

---

## Color

Unchanged Phase 3 palette. Additional tag colors:

| Tag kind | Values | AntD `color` |
|----------|--------|--------------|
| Branch status code | 2xx / 3xx / 4xx / 5xx | `green` / `cyan` / `orange` / `red` (derived from numeric range) |
| Default branch | `默认` | `gold` |
| Branch disabled | — | list item `opacity: 0.45`; no extra tag |

Accent reserved-for list **adds:** **(8)** branch sidebar `+ 添加分支` dashed button border on hover; **(9)** active branch list item left border `2px solid colorPrimary`.

Destructive: row **删除接口** icon, branch **删除** (when confirm shown), `Modal.confirm` OK for delete endpoint.

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP methods, header names, MIME, JSONPath stay English.

### Endpoint list (extended)

| Element | Copy |
|---------|------|
| Search placeholder | `搜索方法、路径、描述或分支名` |
| Column headers | `方法` · `路径` · `优先级` · `分支数` · `状态` · `更新时间` · `操作` |
| Branch count column | `{n} 个分支` or `1 个分支` |
| Status column | `Switch` with `aria-label` `启用接口` |
| Actions — edit | icon `编辑` · `aria-label` `编辑接口` |
| Actions — delete | icon `删除` · `aria-label` `删除接口` |
| Delete endpoint confirm — title | `确认删除接口？` |
| Delete endpoint confirm — body | `删除「{method} {path}」后无法恢复，Mock 面将不再命中该接口。` |
| Delete endpoint confirm — OK / Cancel | `删除` / `取消` |
| Delete success | `接口已删除` |
| Toggle enabled success | `接口已{启用\|禁用}` |
| Toggle enabled error | `状态更新失败，请稍后重试` |
| Conflict 409 (edit) | `配置已被他人修改，请重新加载后再保存` + **重新加载** button in error toast or inline alert |

### Drawer shell (create + edit)

| Element | Copy |
|---------|------|
| Drawer title (create) | `新建接口` |
| Drawer title (edit) | `编辑接口 — {method} {path}` |
| Drawer width | **960px** (D-37) |
| Footer | `取消` / `保存` |
| Unsaved close confirm — title | `放弃未保存的更改？` |
| Unsaved close confirm — body | `关闭后将丢失未保存的修改。` |
| Unsaved close confirm — OK / Cancel | `放弃更改` / `继续编辑` |
| Section — endpoint shell | `接口信息` |
| Shell labels | `方法` · `路径` · `优先级` · `描述` · `启用` |
| Description placeholder | `可选，便于团队识别此接口用途` |

### Branch sidebar

| Element | Copy |
|---------|------|
| Section title | `响应分支` |
| Add branch CTA | `+ 添加分支` |
| Copy branch action | `复制分支` (context menu or icon on hover) |
| Default branch tag | `默认` |
| Unnamed branch | `分支 {n}` (1-based index in list) |
| Set default | `Radio` or radio-style list item — label `设为默认分支` on detail header |
| Branch enabled switch | `aria-label` `启用分支` |
| Delete branch (named) confirm — title | `删除分支「{name}」？` |
| Delete branch (named) confirm — body | `删除后无法恢复。` |
| Delete branch (unnamed) | No confirm — immediate delete if not last branch |
| Last branch block | `至少保留一个响应分支` (toast or inline when delete blocked) |
| Drag reorder hint (optional tooltip) | `拖拽调整分支优先级顺序` |

### Branch detail — matching tabs

Reuse Phase 3 Query / Header / Body tab copy **inside branch detail**. Tab labels: `Query` · `Header` · `Body`.

**Default branch:** matching tabs **disabled** with helper: `默认分支不参与条件匹配，仅在其他分支均未命中时返回。`

### Branch detail — response section

| Element | Copy |
|---------|------|
| Section title | `响应配置` |
| Status label | `状态码` |
| Status presets | quick buttons: `200` · `201` · `400` · `401` · `404` · `500` |
| Status placeholder | `200` |
| Content-Type label | `Content-Type` |
| Content-Type placeholder | `application/json` |
| Response headers label | `响应 Header` |
| Response headers helper | `可添加多个同名 Header（如 Set-Cookie）；Content-Type 请使用上方字段` |
| Header row fields | `Header 名` · `值` |
| Add header row | `添加 Header` |
| Body label | `响应体` |
| Body placeholder | `{"ok": true}` |
| Soft warning — 204 with body | `状态码 204 通常不包含响应体` (warning only, D-22) |
| Validation — status | `状态码需在 100–599 之间` |
| Validation — empty header key | `Header 名不能为空` |
| Validation — duplicate header row | `存在完全相同的 Header 行` |

### Save & feedback (extended)

| Element | Copy |
|---------|------|
| Success (create) | `接口已创建，已即时生效` |
| Success (update) | `接口已保存，已即时生效` |
| Error — validation 400 | Map ProblemDetail `detail` / field errors to form; fallback `请检查表单中的接口与分支配置` |
| Duplicate method+path (edit) | Same D-16 confirm as Phase 3 but **exclude self id** |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Endpoint table | `Table` extended | + `分支数`, `状态` Switch, `操作` column (edit/delete icons) |
| Create/Edit flow | `Drawer` **`width={960}`** | Rename/refactor `CreateEndpointDrawer.tsx`; shared create + edit |
| Endpoint shell form | `Form` top section | method, path, priority, description, enabled |
| Branch sidebar | `Flex` column + scrollable list | Each item: name, status Tag, default Tag, enabled indicator |
| Branch list item | `List.Item` or custom `div` | Click selects; active state left border accent |
| Branch reorder | `@dnd-kit` **or** AntD `Sortable` pattern if already in deps — **prefer native HTML drag if no dep** | D-19: order = `responses[]` array order; executor picks lightest approach |
| Branch detail | `Card` or bordered region | Header: name input, default radio, enabled Switch, copy/delete actions |
| Matching tabs | `Tabs` inside branch detail | Reuse Phase 3 Query/Header/Body form components |
| Response block | `Form` fields below tabs | `InputNumber` status + preset `Button.Group`; Content-Type `Input`; `Form.List` headers; body `TextArea` |
| Edit trigger | `EditOutlined` on table row | Opens Drawer with `GET` data or list row payload |
| Delete endpoint | `DeleteOutlined` + `Modal.confirm` | `DELETE /api/endpoints/{id}` |
| Enabled toggle | `Switch` in table | `PATCH` on change; optimistic UI with rollback on error |
| Unsaved guard | `Modal.confirm` on Drawer close | When form dirty |
| Conflict reload | `Button` in `Alert` or toast action | Refetch endpoint on 409 |

**File mapping:**

| File | Change |
|------|--------|
| `CreateEndpointDrawer.tsx` | → `EndpointDrawer.tsx` (create + edit, shell + sidebar + branch detail) |
| `EndpointTable.tsx` | branch count, Switch, actions |
| `api/endpoints.ts` | PUT, DELETE, PATCH, `ResponseBranch` type |
| Phase 3 matching subcomponents | Extract/reuse in branch detail tabs |

---

## Interaction States

| Surface | State | Spec |
|---------|-------|------|
| Table row | click edit | Open Drawer prefilled; title `编辑接口 — …` |
| Table row | delete | Confirm modal → DELETE → remove row / refetch |
| Table Switch | toggle | PATCH enabled; loading on switch during request |
| Drawer | create | 1 default branch pre-created (`isDefault: true`, status 200, empty body ok) |
| Drawer | branch select | Highlight sidebar item; show detail pane |
| Drawer | add branch | Append to list; select new; non-default unless first |
| Drawer | copy branch | Duplicate conditions + response; new UUID; name suffix `副本` |
| Drawer | set default | Exactly one `isDefault`; previous default cleared |
| Drawer | delete branch | Block if only one; confirm if named |
| Drawer | save create | POST with full `responses[]` |
| Drawer | save edit | PUT with version; handle 409 |
| Drawer | close dirty | Unsaved confirm |
| Default branch | matching tabs disabled | Helper text visible |
| Search | filter | method, path, description, branch display names (client-side) |

**Out of scope:** Monaco, templates, fault injection UI, call logs, import/export, dry-run.

---

## Accessibility

- Drawer width 960px: below 768px sidebar stacks; maintain keyboard nav order shell → sidebar → detail.
- Branch list: `role="listbox"` or roving tabindex; selected branch `aria-selected="true"`.
- Switch controls: visible labels via `aria-label` (启用接口 / 启用分支).
- Delete confirms: focus trap; destructive OK button for endpoint delete.
- Drag reorder: provide non-drag alternative (move up/down buttons) if dnd not implemented — **required fallback for a11y**.

---

## Registry Safety

No new UI packages required unless planner adds `@dnd-kit/*` for drag — must pass package-legitimacy check. Prefer **Move up / Move down** icon buttons to avoid new deps (acceptable per D-19).

---

## Assumptions

1. Phase 3 Drawer form components for Query/Header/Body extracted for reuse inside branch detail.
2. Branch drag reorder: **Move up/down buttons** as default implementation (no new npm dep); drag handle optional enhancement.
3. `EndpointDrawer` replaces create-only drawer; edit mode loads via list data + optional refetch by id.
4. List `分支数` = `responses.length` from API.
5. Phase 3 global settings page unchanged.

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** approved 2026-06-25
