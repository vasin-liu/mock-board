---
phase: 5
slug: template-dynamic-response
status: draft
shadcn_initialized: false
preset: none
created: 2026-06-29
---

# Phase 5 — UI Design Contract

> Visual and interaction contract for Phase 5 admin UI（模板化动态响应）. **Extends** Phase 4 `04-UI-SPEC.md` — no layout redesign.
> Scope: per-branch **response body mode** (`static` | `template`); **Segmented** switch above body editor; **Monaco** (Handlebars) lazy-loaded in template mode; **collapsible helper 速查** panel; branch sidebar **「模板」Tag**; save-time template compile errors mapped to branch. Tokens, spacing, typography, and base color **continue unchanged** from Phase 3/4 (Ant Design 6.4.5 default light theme, Simplified Chinese).
> **Out of scope:** GraalJS script mode, template live preview / dry-run, Faker seed/locale settings, response-header or status-code templating, fault injection (Phase 6), call logs (Phase 7).

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Component library | **Ant Design (`antd`) 6.4.5** — unchanged |
| Icon library | `@ant-design/icons` — add `CodeOutlined` (template mode affordance, optional), `QuestionCircleOutlined` (helper panel trigger, optional) |
| Code editor | **`@monaco-editor/react`** — **dynamic `import()` only** (D-31); never static import at app entry |
| Font / Theme / Routing | Identical to Phase 3/4 — default light `ConfigProvider`; Drawer 960px shell unchanged |

**Continuity:** Phase 4 → Phase 5 extends the **响应配置** block inside branch detail only. Endpoint list, shell form, branch sidebar layout, matching tabs, status/headers fields remain as Phase 4.

**Form field naming (critical — RESEARCH Pitfall 2):**

| Concept | API field | Form field path | Notes |
|---------|-----------|-----------------|-------|
| Response body static/template | `responses[n].bodyMode` | `responses[n].responseBodyMode` | Values: `static` \| `template`; default `static` (D-02, D-07) |
| Body **matching** rule type | `responses[n].bodyRule.type` | `responses[n].bodyMode` | **Unchanged** Phase 4 / `MatchingRuleFields`; do **not** reuse for response mode |

Map explicitly in `branchToForm` / `buildBranchPayload`: `responseBodyMode` ↔ API `bodyMode`.

---

## Spacing Scale

**Continuity:** identical to Phase 3/4. Additional response-editor tokens:

| Token | Value | Usage |
|-------|-------|-------|
| body-mode-gap | sm (8px) | Between `响应体` label row and Segmented control |
| segmented-helper-gap | sm (8px) | Between Segmented and collapsible helper panel |
| helper-editor-gap | md (16px) | Between helper panel and body editor (TextArea / Monaco) |
| monaco-min-h | ~240px | Monaco default height ≈ **10 lines** (D-30); user-resizable via drag handle |
| helper-panel-pad | md (16px) | Inner padding of helper `Collapse` panel content |

Drawer body layout: unchanged — sidebar `240px` + detail `flex: 1`; stack below **768px** (Phase 4).

---

## Typography

Unchanged from Phase 3/4. Additional rules:

| Surface | Spec |
|---------|------|
| Helper cheat-sheet code | `Typography.Text` + `fontFamilyCode` (AntD token); 13–14px monospace for `{{helper}}` examples |
| Helper section titles | **Label** (14px semibold) inside collapse panel |
| Segmented labels | AntD Segmented default — **Body** 14px |

Monaco editor uses Monaco's built-in font stack (falls back to `fontFamilyCode`); no custom webfont.

---

## Color

Unchanged Phase 3/4 palette. Additional tag / state colors:

| Tag / state | Values | AntD `color` |
|-------------|--------|--------------|
| Template branch (sidebar) | `模板` | **`geekblue`** (preferred); **`purple`** acceptable per D-33 — pick **one** and use consistently |
| Branch status code | unchanged | `green` / `cyan` / `orange` / `red` |
| Default branch | `默认` | `gold` |
| Template compile error (inline) | field error on body | `colorError` border on Monaco wrapper / `Form.Item` `validateStatus="error"` |
| Monaco theme | light | **`vs`** (D-30 — follows Ant Design light) |

Accent reserved-for list **unchanged** from Phase 3. Template Tag is **presentational**, not accent.

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP methods, header names, MIME, JSONPath, Handlebars helper names stay English.

### Response body mode (new — D-01, D-28)

| Element | Copy |
|---------|------|
| Body section label | `响应体` (unchanged) |
| Mode control label | `响应体类型` |
| Segmented options | `静态` · `模板` |
| Static mode helper (below Segmented, optional one line) | `原样返回文本，不解析 {{ }}` |
| Template mode helper (below Segmented, optional one line) | `使用 Handlebars 模板；保存后调用 Mock 面验证渲染结果` |
| Static body placeholder | `{"ok": true}` (unchanged Phase 4) |
| Template body placeholder | `{"id": "{{queryParam 'id'}}", "name": "{{faker 'name.fullName'}}"}` |
| Mode switch | **Preserves** existing `body` text (D-05); no confirm dialog |

### Template helper 速查 panel (D-18)

| Element | Copy |
|---------|------|
| Collapse panel title | `模板 helper 速查` |
| Panel default state | **collapsed** |
| Intro line | `使用 {{helper}} 引用请求数据；JSON 字段建议 {{{triple-stash}}} 或 {{body '$.path'}}` |
| Section — request | `请求变量` |
| Section — time | `时间与 ID` |
| Section — faker | `假数据（zh_CN）` |
| Footer note | `路径参数仅对 /users/{id} 形式生效；正则/通配 path 不支持 urlParam` |
| Copy-to-clipboard (optional enhancement) | icon `复制` · `aria-label` `复制示例` — not required v1 |

**Cheat-sheet rows (display as monospace code blocks or `Typography.Paragraph copyable`):**

| Helper | Example snippet |
|--------|-----------------|
| method | `{{method}}` |
| path | `{{path}}` |
| urlParam | `{{urlParam 'id'}}` |
| queryParam | `{{queryParam 'tag'}}` |
| header | `{{header 'Authorization'}}` |
| body (raw) | `{{body}}` |
| body (JSONPath) | `{{body '$.user.id'}}` |
| now | `{{now}}` |
| date | `{{date}}` |
| uuid | `{{uuid}}` |
| faker name | `{{faker 'name.fullName'}}` |
| faker email | `{{faker 'internet.email'}}` |
| faker phone | `{{faker 'phoneNumber.cellPhone'}}` |

Faker provider list in panel: `name` · `internet` · `phone` · `address` · `date` · `number` · `lorem` · `uuid` (D-23).

### Branch sidebar (extended — D-33)

| Element | Copy |
|---------|------|
| Template tag | `模板` |
| Tag visibility | Only when `responseBodyMode === 'template'` |
| Tag position | After status code Tag, before `默认` Tag |

### Save & validation (extended — D-35, D-48)

| Element | Copy |
|---------|------|
| Template compile error (400, branch-scoped) | `分支「{branchName}」模板语法错误：{message}` — prefer server `detail` when includes `branchId` |
| Template compile error (fallback) | `模板语法错误，请检查标红分支的响应体` |
| Inline field error (Monaco) | Same message on `responses[n].body` `Form.Item` |
| Save blocked toast | `无法保存：存在模板语法错误` |
| Static branch regression | No change to Phase 4 save copy |

**Removed / not shown:** live preview, dry-run, script mode Segmented option.

### Endpoint list

No new columns. Branch count column unchanged. Template mode is visible only inside Drawer sidebar tags.

---

## Component Inventory

| Component | AntD / other | Notes |
|-----------|--------------|-------|
| Response body mode | `Segmented` `block` or inline | Options `静态`/`模板`; bound to `responseBodyMode`; placed **directly above** body editor (D-01) |
| Helper cheat-sheet | `Collapse` `ghost` or bordered `Panel` | Single panel; below Segmented; default collapsed (D-18) |
| Static body editor | `Input.TextArea` `rows={6}` | Unchanged Phase 4 when `responseBodyMode === 'static'` (D-28) |
| Template body editor | `@monaco-editor/react` via `React.lazy` + `Suspense` | `language="handlebars"` (fallback `html` if grammar unavailable, D-29); `theme="vs"`; `height` default **240px**; **vertical resize** via `options={{ scrollBeyondLastLine: false }}` + wrapper with `resize: vertical; min-height: 240px; overflow: auto` (D-30) |
| Monaco loading | `Spin` in `Suspense` fallback | `加载编辑器…` centered in editor region |
| Template tag (sidebar) | `Tag color="geekblue"` | Text `模板` when branch template mode |
| Compile error display | `Form.Item` `help` / `validateStatus` | Map 400 ProblemDetail with `branchId` to `selectedBranchIndex` or scroll sidebar to branch |

**Monaco snippets (built-in, D-32):** register on first mount — minimal set:

| Snippet label | Insert text |
|---------------|-------------|
| queryParam | `{{queryParam 'id'}}` |
| body JSONPath | `{{body '$.user.id'}}` |
| faker name | `{{faker 'name.fullName'}}` |
| header | `{{header 'X-Request-Id'}}` |
| urlParam | `{{urlParam 'id'}}` |

No full helper autocomplete required.

**File mapping:**

| File | Change |
|------|--------|
| `EndpointDrawer.tsx` | Add `responseBodyMode` to `BranchFormValues`; Segmented + Collapse + conditional TextArea/Monaco in 响应配置; sidebar `模板` Tag; payload mapping |
| `MatchingRuleFields.tsx` | **No rename** of matching `bodyMode` path; optional comment documenting collision |
| `api/endpoints.ts` | `ResponseBranch.bodyMode?: 'static' \| 'template'` |
| `components/TemplateBodyEditor.tsx` (new, recommended) | Lazy Monaco wrapper + snippet registration + resize container — keeps `EndpointDrawer` readable |
| `components/TemplateHelperCheatSheet.tsx` (new, recommended) | Collapse + static helper table |
| `package.json` | Add `@monaco-editor/react` (peer `monaco-editor`); legitimacy check at install |

**Extract pattern (recommended layout inside branch detail 响应配置):**

```
响应体类型  [ 静态 | 模板 ]     ← Segmented (responseBodyMode)
▼ 模板 helper 速查              ← Collapse (template mode only, or always visible)
[ Monaco | TextArea ]            ← conditional on responseBodyMode
```

Show helper Collapse in **both** modes (helps discovery when switching to template); when `static`, panel may include note that helpers apply only in template mode.

---

## Interaction States

| Surface | State | Spec |
|---------|-------|------|
| New branch | create | `responseBodyMode: 'static'` (D-07) |
| Copy branch | duplicate | Inherit source `responseBodyMode` (D-07) |
| Load existing endpoint | edit | Missing API `bodyMode` → treat as `static` (D-03) |
| Segmented | switch static → template | Keep `body` value; lazy-load Monaco chunk on first template selection (D-31) |
| Segmented | switch template → static | Unmount Monaco; show TextArea with same `body` (D-05) |
| Monaco | first load | `Suspense` shows `Spin` + `加载编辑器…` until chunk ready |
| Monaco | edit | Two-way bind to `responses[n].body`; `onChange` marks form dirty |
| Monaco | resize | User drags wrapper corner; min height 240px; max height ~50vh inside Drawer |
| Helper panel | expand/collapse | Independent of mode; state local (not persisted) |
| Save | template compile 400 | Parse `branchId` from ProblemDetail; set field error on matching branch; toast blocking message; **stay in Drawer** |
| Save | template branch success | Same success toast as Phase 4 |
| Save | static branch | Unchanged Phase 4 — no template validation |
| Mock plane render error | runtime | **No admin UI** in Phase 5 (D-04, D-34) — user verifies via HTTP client |
| Sidebar branch list | template branch | Show `模板` Tag alongside status / `默认` tags (D-33) |
| Content-Type field | any mode | Independent of `responseBodyMode` (D-06) |

**Out of scope:** script Segmented option, preview panel, Faker locale picker, `{{url}}` helper UI.

---

## Accessibility

**Continuity:** Phase 4 baseline plus editor affordances.

- **Segmented:** `aria-label="响应体类型"` on control; options exposed as radio group semantics (AntD default).
- **Collapse helper:** panel header is keyboard-activatable; expanded content readable by screen readers.
- **Monaco:** wrapper `role="textbox"` `aria-label="模板响应体"` `aria-multiline="true"`; associate with visible `响应体` label via `aria-labelledby` when feasible.
- **Loading:** `Suspense` fallback `Spin` has `aria-busy="true"` on editor region.
- **Template tag:** text `模板` — not color-only (D-33).
- **Compile errors:** error message linked to field via `Form.Item` `help`; focus moves to errored branch body on save failure when branch is not selected (executor: switch `selectedBranchIndex` to errored branch).
- **Keyboard:** Tab order within branch detail — status → Content-Type → headers → **响应体类型 Segmented** → helper Collapse → body editor.
- **Resize:** Monaco resize handle must remain pointer-accessible; if native resize is insufficient, provide optional `增高编辑器` link (+40px) as fallback.

---

## Responsive Rules

**Continuity:** Phase 4 breakpoints unchanged.

| Breakpoint | Behavior |
|------------|----------|
| ≥768px | Sidebar 240px + detail pane; Monaco/TextArea `width: 100%` of detail card |
| <768px | Sidebar stacks on top (max-height 200px scroll); Monaco/TextArea full width of stacked layout |
| Drawer width | **960px** unchanged; below viewport width, AntD Drawer full-bleed |

Monaco min-height 240px preserved on mobile; horizontal scroll acceptable for long template lines (`wordWrap: 'on'` in Monaco options).

---

## Registry Safety

| Package | Usage | Safety Gate |
|---------|-------|-------------|
| `antd` 6.4.5 | `Segmented`, `Collapse`, `Spin`, `Tag` | Legitimacy audited Phase 2 |
| `@ant-design/icons` | optional helper icons | Companion of antd |
| `@monaco-editor/react` | lazy template editor | **Planner: package-legitimacy check** before install; pin version per STACK.md; dynamic import only (D-31) |
| `monaco-editor` (peer) | Handlebars grammar | Bundled by `@monaco-editor/react`; verify license MIT |

No shadcn. No additional UI libraries.

---

## Assumptions

1. **`geekblue`** chosen for `模板` Tag (D-33 allows purple; single color locked for consistency).
2. Helper cheat-sheet visible in static mode with clarifying note — reduces mode-switch surprise; collapsed by default.
3. `TemplateBodyEditor` extraction is recommended but not mandatory if `EndpointDrawer` stays under maintainability threshold.
4. Monaco `handlebars` language id works; fallback `html` + snippets if not (D-29 discretion).
5. Save-time errors use existing ProblemDetail 400 path; UI maps `branchId` when server provides it (D-35).
6. Matching `bodyMode` form key remains at `responses[n].bodyMode` — **no rename** in Phase 5 to limit blast radius; collision avoided solely via `responseBodyMode` for response type.
7. Global fallback settings page remains static-only (D-41).

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** pending — draft 2026-06-29
