---
phase: 9
slug: graaljs
status: draft
shadcn_initialized: false
preset: none
created: 2026-07-07
---

# Phase 9 — UI Design Contract

> Visual and interaction contract for Phase 9 admin UI（GraalJS 脚本化响应）. **Extends** Phase 5 `05-UI-SPEC.md` — no layout redesign.
> Scope: per-branch **response body mode** extended to `static` | `template` | **`script`**; **three-option Segmented**; **single Monaco** with language switch (`handlebars` / `javascript`); **「脚本 API 速查」** collapsible panel; branch sidebar **orange「脚本」Tag**; save-time script compile/scan errors; **call logs** generalized to `dynamicRenderFailed` + `renderFailureKind` with script failure message and optional stack fold.
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3/4/5 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** endpoint「试跑脚本」button, save-time dry-run, `async`/Promise scripts, per-branch script timeout UI, response-header/status templating (template/static only), fault injection changes (Phase 10), config import/export (Phase 11).

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — optional `CodeOutlined` for script mode affordance |
| Code editor | **`@monaco-editor/react`** — **dynamic `import()` only**; **single lazy chunk** shared by template + script modes (D-27) |
| Font / Theme / Routing | Identical to Phase 3/4/5 — default light `ConfigProvider`; Drawer 960px shell unchanged |

**Continuity:** Phase 5 → Phase 9 extends the **响应配置** block inside branch detail only. Endpoint list, shell form, branch sidebar layout, matching tabs, status/headers/delay fields remain as Phase 4/5/6.

**Form field naming (critical — unchanged from Phase 5):**

| Concept | API field | Form field path | Notes |
|---------|-----------|-----------------|-------|
| Response body static/template/script | `responses[n].bodyMode` | `responses[n].responseBodyMode` | Values: `static` \| `template` \| **`script`**; default `static` |
| Body **matching** rule type | `responses[n].bodyRule.type` | `responses[n].bodyMode` | **Unchanged** — do **not** reuse for response mode |

Map explicitly in `branchToForm` / `buildBranchPayload`: `responseBodyMode` ↔ API `bodyMode`.

**Call log API fields (new — D-17/18):**

| Concept | API field | UI usage |
|---------|-----------|----------|
| Dynamic render failed | `dynamicRenderFailed` | Replaces `templateRenderFailed` |
| Failure kind | `renderFailureKind` | `template` \| `script` \| null |
| Failure message | `renderFailureMessage` | Expand panel primary diagnostic |
| Failure stack | `renderFailureStack` | Optional collapsed `<pre>` block |

---

## Spacing Scale

**Continuity:** identical to Phase 3/4/5. Additional tokens unchanged except usage notes:

| Token | Value | Usage |
|-------|-------|-------|
| body-mode-gap | sm (8px) | Between `响应体类型` label and Segmented (now 3 options) |
| segmented-helper-gap | sm (8px) | Between Segmented and cheat-sheet Collapse |
| helper-editor-gap | md (16px) | Between cheat-sheet and body editor |
| monaco-min-h | ~240px | Monaco default height ≈ **10 lines**; user-resizable |
| helper-panel-pad | md (16px) | Inner padding of Collapse panel content |
| log-failure-gap | sm (8px) | Between failure message and stack fold trigger in expand panel |
| log-stack-pad | md (16px) | Inner padding of collapsed stack `<pre>` region |

Drawer body layout: unchanged — sidebar `240px` + detail `flex: 1`; stack below **768px** (Phase 4).

**Segmented width:** three options (`静态` / `模板` / `脚本`) fit inline at ≥768px; on narrow detail pane, AntD Segmented may wrap — acceptable; do not shrink Drawer width.

---

## Typography

Unchanged from Phase 3/4/5. Additional rules:

| Surface | Spec |
|---------|------|
| Cheat-sheet code (template + script) | `Typography.Text` + `fontFamilyCode`; 13–14px monospace |
| Cheat-sheet section titles | **Label** (14px semibold) inside collapse panel |
| Segmented labels | AntD Segmented default — **Body** 14px |
| Script failure message (logs) | `Typography.Text` 14px; `type="danger"` when `renderFailureKind === 'script'` |
| Script failure stack | `Typography.Text` + `fontFamilyCode`; 12px inside `<pre>`; `white-space: pre-wrap` |
| Monaco editor | Monaco built-in font stack; `fontSize: 13` (unchanged) |

---

## Color

Unchanged Phase 3/4/5 palette. Additional tag / state colors:

| Tag / state | Values | AntD `color` |
|-------------|--------|--------------|
| Template branch (sidebar) | `模板` | **`geekblue`** (Phase 5 locked) |
| **Script branch (sidebar)** | `脚本` | **`orange`** (D-28) — distinct from delay Tag also `orange`; script Tag text `脚本` disambiguates |
| Branch status code | unchanged | `green` / `cyan` / `orange` / `red` |
| Default branch | `默认` | `gold` |
| Dynamic render failed (logs summary) | `动态渲染失败` | **`red`** |
| Render failure kind — template | `模板` sub-tag or suffix | `geekblue` (inline with failure tag) |
| Render failure kind — script | `脚本` sub-tag or suffix | **`orange`** |
| Script compile error (inline) | field error on body | `colorError` border on Monaco wrapper |
| Monaco theme | light | **`vs`** |

**Orange disambiguation:** sidebar may show both `延迟 {n}ms` Tag and `脚本` Tag on same branch — both use `orange`. Acceptable: Tag **text** differs (`延迟` vs `脚本`). Do not change delay Tag color in this phase.

Accent reserved-for list **unchanged** from Phase 3. Mode Tags (`模板` / `脚本`) are **presentational**, not accent.

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP methods, header names, MIME, JSONPath, Handlebars helper names, JavaScript API identifiers (`request`, `faker`, `uuid`, `now`) stay English in code examples.

### Response body mode (extended — D-26, D-22)

| Element | Copy |
|---------|------|
| Body section label | `响应体` (unchanged) |
| Mode control label | `响应体类型` |
| Segmented options | `静态` · `模板` · **`脚本`** |
| Static mode helper (optional one line below Segmented) | `原样返回文本，不解析 {{ }}` |
| Template mode helper | `使用 Handlebars 模板；保存后调用 Mock 面验证渲染结果` |
| **Script mode helper** | `使用 JavaScript 编写返回逻辑；须同步 return，保存后调用 Mock 面验证` |
| Static body placeholder | `{"ok": true}` |
| Template body placeholder | `{"id": "{{queryParam 'id'}}", "name": "{{faker 'name.fullName'}}"}` |
| **Script body placeholder** | `return { status: 200, body: { ok: true, id: request.query.id } };` |
| Mode switch | **Preserves** existing `body` text across all mode transitions (D-22); no confirm dialog |

### Script API 速查 panel (D-29)

| Element | Copy |
|---------|------|
| Collapse panel title | **`脚本 API 速查`** |
| Panel default state | **collapsed** |
| Intro line | `脚本须同步 return；可用 return { status, headers, body } 或 return 原始值（仅作 body）` |
| Section — request | `request 对象` |
| Section — return | `return 示例` |
| Section — faker | `假数据（zh_CN）` |
| Section — shortcuts | `快捷函数` |
| Footer note — async | **`不支持 async / Promise（v2.0）`** — `Typography.Text type="warning"` |
| Footer note — console | `console.log 已禁用` |
| Footer note — timeout | `脚本执行超时 1 秒（服务端全局配置，本界面不可调）` |
| Footer note — urlParam | `路径参数仅对 /users/{id} 形式生效；正则/通配 path 不支持 urlParams` |

**Cheat-sheet rows (monospace `Typography.Text code` or `Paragraph copyable`):**

| Topic | Example snippet |
|-------|-----------------|
| method | `request.method` |
| path | `request.path` |
| query | `request.query.userId` |
| header | `request.header('Authorization')` |
| body JSON | `request.body.user.id` |
| body raw | `request.bodyRaw` |
| body truncated | `request.bodyTruncated` |
| urlParam | `request.urlParams.id` |
| match | `request.match.branchId` |
| full return | `return { status: 201, headers: { 'X-Id': '1' }, body: { ok: true } };` |
| primitive return | `return 'hello';` |
| faker name | `faker.name.fullName()` |
| faker path | `faker('name.fullName')` |
| uuid | `uuid()` |
| now | `now()` |

Faker provider list in panel: `name` · `internet` · `phone` · `address` · `date` · `number` · `lorem` · `uuid` (D-23, same whitelist as template).

### Template helper 速查 (unchanged — Phase 5)

Shown when `responseBodyMode === 'template'` only. Title `模板 helper 速查`. Not shown in script mode (replaced by script cheat sheet).

### Branch sidebar (extended — D-28)

| Element | Copy |
|---------|------|
| Template tag | `模板` · `geekblue` |
| **Script tag** | **`脚本`** · **`orange`** |
| Tag visibility | `模板` when `template`; `脚本` when `script`; never both |
| Tag position | After status code Tag, before `默认` Tag; order: status → **mode tag** → `默认` → `延迟` |

### Save & validation (extended — D-19)

| Element | Copy |
|---------|------|
| Script syntax/scan error (400, branch-scoped) | `分支「{branchName}」脚本错误：{message}` — prefer server `detail` when includes `branchId` |
| Script error (fallback) | `脚本语法或安全校验失败，请检查标红分支的响应体` |
| Inline field error (Monaco) | Same message on `responses[n].body` `Form.Item` |
| Save blocked toast (script) | `无法保存：存在脚本错误` |
| Save blocked toast (template) | `无法保存：存在模板语法错误` (unchanged) |
| Unified handler | Extend `applyTemplateSaveError` → `applyDynamicSaveError` — same branch scroll + field highlight behavior |

**Removed / not shown:**「试跑脚本」button, dry-run preview, async documentation beyond footer warning, per-branch timeout field.

### Call logs (extended — D-17, D-18)

| Element | Copy |
|---------|------|
| Descriptions label (replaces `模板失败`) | **`动态渲染失败`** |
| Descriptions value | `是` / `否` |
| Failure kind label (when failed) | **`失败类型`** |
| Failure kind values | `模板` · **`脚本`** |
| Failure message label | **`失败原因`** |
| Failure stack collapse trigger | **`查看堆栈`** / collapsed: **`收起堆栈`** |
| Summary row tag (replaces `模板失败`) | **`动态渲染失败`** · `red` |
| Kind suffix in summary (optional) | `(模板)` or `(脚本)` as secondary `Tag` — geekblue / orange |
| Empty stack | Do not show stack fold when `renderFailureStack` absent or blank |

### Endpoint list

No new columns. Script mode visible only inside Drawer sidebar tags.

---

## Component Inventory

| Component | AntD / other | Notes |
|-----------|--------------|-------|
| Response body mode | `Segmented` | Options **`静态` / `模板` / `脚本`**; `value` bound to `responseBodyMode` (D-26) |
| Template cheat-sheet | `Collapse` `ghost` `size="small"` | `TemplateHelperCheatSheet` — template mode only |
| **Script cheat-sheet** | `Collapse` `ghost` `size="small"` | **`ScriptApiCheatSheet`** — script mode only (D-29) |
| Static body editor | `Input.TextArea` `rows={6}` | `responseBodyMode === 'static'` |
| Dynamic body editor | `@monaco-editor/react` via lazy + `Suspense` | **Single component** — `ResponseBodyEditor` (rename from `TemplateBodyEditor`) with `language` prop (D-27) |
| Monaco languages | `handlebars` / **`javascript`** | `template` → handlebars; `script` → javascript; fallback `html` for handlebars if grammar missing |
| Monaco loading | `Spin` `tip="加载编辑器…"` | Shared Suspense boundary |
| Template tag (sidebar) | `Tag color="geekblue"` | unchanged |
| **Script tag (sidebar)** | **`Tag color="orange"`** | Text `脚本` (D-28) |
| Script compile error | `Form.Item` `validateStatus="error"` | Same as template |
| **Log failure block** | `Alert` `type="error"` or `Descriptions` + `Collapse` | In `LogExpandPanel` when `dynamicRenderFailed` |
| **Log stack fold** | `Collapse` `ghost` or `Button type="link"` + conditional `<pre>` | Only when `renderFailureStack` present |

### ResponseBodyEditor spec (evolves TemplateBodyEditor — D-27)

```tsx
type ResponseBodyEditorProps = {
  language: 'handlebars' | 'javascript'
  value?: string
  onChange?: (value: string) => void
  'aria-label'?: string
  'data-testid'?: string
}
```

| Prop | Template mode | Script mode |
|------|---------------|-------------|
| `language` | `handlebars` | `javascript` |
| `aria-label` | `模板响应体` | **`脚本响应体`** |
| `data-testid` | `template-body-editor` | **`script-body-editor`** |
| `theme` | `vs` | `vs` |
| `height` | 240px default | 240px default |
| `options` | minimap off, wordWrap on, fontSize 13 | same |

**Language switch behavior:** when Segmented changes between `template` ↔ `script`, **keep Monaco mounted** if possible (both use Monaco); only change `language` prop + cheat sheet. When switching to/from `static`, unmount Monaco as today.

**Optional Monaco snippets (script mode):**

| Snippet label | Insert text |
|---------------|-------------|
| return object | `return { status: 200, body: { ok: true } };` |
| request query | `request.query.id` |
| request header | `request.header('X-Request-Id')` |
| faker name | `faker.name.fullName()` |
| uuid | `uuid()` |

### ScriptApiCheatSheet spec (new — D-29)

Mirror `TemplateHelperCheatSheet` structure:

- `Collapse` `ghost` `size="small"` `style={{ marginBottom: 8 }}`
- Single panel key `script-api`
- Label: `脚本 API 速查`
- Sections: `request 对象` → `return 示例` → `假数据（zh_CN）` → `快捷函数`
- Footer warnings: async, console, timeout
- `data-testid="script-api-cheat-sheet"`

### EndpointDrawer layout (branch detail 响应配置)

```
响应体类型  [ 静态 | 模板 | 脚本 ]     ← Segmented (responseBodyMode)
▼ 模板 helper 速查 | 脚本 API 速查    ← mode-conditional Collapse
[ TextArea | Monaco ]                  ← static vs template/script
```

### CallLogsPage extensions (D-18)

**SummaryCell** (`SummaryCell`):

- Replace `record.templateRenderFailed` check with `record.dynamicRenderFailed`
- Tag: `动态渲染失败` `color="red"`
- When `renderFailureKind`: append small Tag `模板` (geekblue) or `脚本` (orange)

**LogExpandPanel** — 响应信息 `Descriptions`:

- Replace `模板失败` item with `动态渲染失败` → `是`/`否`
- When `dynamicRenderFailed`:
  - `失败类型` → `模板` or `脚本`
  - `失败原因` → `renderFailureMessage` (monospace if contains code-like text)
  - If `renderFailureStack`: `Collapse` panel **`查看堆栈`** with `<pre>` scrollable `maxHeight: 240px`

**File mapping:**

| File | Change |
|------|--------|
| `EndpointDrawer.tsx` | Segmented 3rd option; conditional `ScriptApiCheatSheet`; `ResponseBodyEditor` with language; orange `脚本` Tag; extend save error handler for script |
| `TemplateBodyEditor.tsx` | Rename or wrap → **`ResponseBodyEditor.tsx`** with `language` prop |
| `ScriptApiCheatSheet.tsx` | **New** — script cheat sheet |
| `TemplateHelperCheatSheet.tsx` | Unchanged |
| `api/endpoints.ts` | `ResponseBodyMode` → `'static' \| 'template' \| 'script'` |
| `api/logs.ts` | Replace `templateRenderFailed` with `dynamicRenderFailed`, add `renderFailureKind`, `renderFailureMessage`, `renderFailureStack` |
| `CallLogsPage.tsx` | Generalized failure display |
| `e2e/helpers/endpoint.ts` | Extend `setResponseBodyMode` for `'script'`; add `fillScriptBody` |

---

## Interaction States

| Surface | State | Spec |
|---------|-------|------|
| New branch | create | `responseBodyMode: 'static'` |
| Copy branch | duplicate | Inherit source `responseBodyMode` including `script` |
| Load existing endpoint | edit | Missing API `bodyMode` → `static`; `script` round-trips |
| Segmented | switch to **script** | Keep `body` value; show `ScriptApiCheatSheet`; Monaco `language="javascript"`; lazy-load chunk on first Monaco use (D-22, D-27) |
| Segmented | switch script → template | Keep `body`; swap cheat sheet; Monaco `language="handlebars"` |
| Segmented | switch script → static | Unmount Monaco; TextArea with same `body` |
| Segmented | switch static → script | Mount Monaco javascript on first entry |
| Monaco | edit (script) | Two-way bind `responses[n].body`; `onChange` marks dirty |
| Cheat sheet | expand/collapse | Local state; default collapsed; independent per mode |
| Save | script compile/scan 400 | Parse `branchId`; `applyDynamicSaveError`; toast `无法保存：存在脚本错误`; **stay in Drawer** |
| Save | script branch success | Same success toast as Phase 4/5 |
| Save | template/static | Unchanged |
| Mock plane runtime script error | HTTP 500 JSON | **No admin UI** beyond call logs (D-20) |
| Sidebar | script branch | Show orange `脚本` Tag (D-28) |
| Call log row | `dynamicRenderFailed` + kind=script | Summary Tag + expand panel message (D-18) |
| Call log expand | stack present | User toggles `查看堆栈`; `<pre>` shows `renderFailureStack` |
| Content-Type / status / headers | script mode | Static fields remain editable as **defaults**; script may override at runtime (document in cheat sheet, not separate UI) |

**Out of scope:** test script button, async/Promise UI, per-branch timeout, live preview.

---

## Interaction Flows

### Flow 1 — Create script response branch

1. User opens Endpoint Drawer → selects branch → **响应配置**.
2. User sets **响应体类型** → `脚本`.
3. `ScriptApiCheatSheet` appears (collapsed); Monaco loads with `javascript` + placeholder.
4. User writes script; optional: expand cheat sheet, copy snippets.
5. User clicks **保存**.
6. **Success:** toast `接口已保存，已即时生效`; drawer closes.
7. **Failure (syntax/scan):** branch auto-selected; Monaco field error; toast `无法保存：存在脚本错误`.

### Flow 2 — Mode switch preserves body (D-22)

1. User has template body `{{queryParam 'id'}}`.
2. User switches Segmented to `脚本`.
3. Same text visible in Monaco (javascript mode); user edits to valid JS.
4. User switches back to `模板` — original text restored if not edited; if edited, current text kept.

### Flow 3 — Diagnose script failure via call logs (D-18)

1. Mock request hits script branch with runtime error.
2. Caller receives HTTP 500 `{"error":"script execution failed","message":"..."}`.
3. User opens **调用日志** → row shows `动态渲染失败` + `(脚本)` Tag.
4. User expands row → **响应信息** shows `失败类型: 脚本`, `失败原因: {message}`.
5. If stack stored: user clicks **查看堆栈** → reads `renderFailureStack` in monospace pre.

### Flow 4 — Copy script branch

1. User copies branch with `responseBodyMode: 'script'`.
2. New branch inherits mode + body text.
3. Sidebar shows orange `脚本` Tag on copy.

---

## Accessibility

**Continuity:** Phase 4/5 baseline plus editor and log affordances.

- **Segmented:** `aria-label="响应体类型"`; three options exposed as radio group (AntD default).
- **Script cheat sheet:** panel header keyboard-activatable; warning footer readable by screen readers.
- **Monaco (script):** wrapper `role="textbox"` `aria-label="脚本响应体"` `aria-multiline="true"`.
- **Monaco (template):** unchanged `aria-label="模板响应体"`.
- **Loading:** `Suspense` fallback `Spin` `aria-busy="true"` on editor region.
- **Script tag:** text `脚本` — not color-only (D-28).
- **Template tag:** unchanged.
- **Compile errors:** `Form.Item` `help` links message to field; focus errored branch on save failure.
- **Call logs failure:** `失败原因` text associated with `动态渲染失败` label via `Descriptions`; stack fold button `aria-expanded` / `aria-controls`.
- **Keyboard:** Tab order — status → delay → Content-Type → headers → **响应体类型 Segmented** → cheat Collapse → body editor.

---

## Responsive Rules

**Continuity:** Phase 4/5 breakpoints unchanged.

| Breakpoint | Behavior |
|------------|----------|
| ≥768px | Sidebar 240px + detail; Segmented inline; Monaco `width: 100%` |
| <768px | Sidebar stacks (max-height 200px scroll); Segmented full width of detail card |
| Drawer width | **960px** unchanged |
| Log stack `<pre>` | `maxHeight: 240px` `overflow: auto` on all breakpoints |

Monaco `wordWrap: 'on'` for long script lines.

---

## Test Selectors

Stable `data-testid` and `aria-label` values for Vitest + Playwright. **Add only listed attributes** — do not refactor unrelated selectors.

### EndpointDrawer — response body mode

| Selector | Element | Usage |
|----------|---------|-------|
| `data-testid="response-body-mode-segmented"` | Segmented wrapper | E2E mode switch |
| `aria-label="响应体类型"` | Segmented | a11y + Playwright `getByRole` |
| Segmented option | `getByText('脚本')` | Click script mode |
| `data-testid="script-api-cheat-sheet"` | ScriptApiCheatSheet root | Assert visible in script mode |
| `data-testid="template-helper-cheat-sheet"` | TemplateHelperCheatSheet (if added) | Assert visible in template mode only |
| `data-testid="script-body-editor"` | Monaco wrapper (script) | `fillScriptBody` target |
| `data-testid="template-body-editor"` | Monaco wrapper (template) | existing `fillTemplateBody` |
| `aria-label="脚本响应体"` | Monaco mount (script) | RTL query |
| `aria-label="模板响应体"` | Monaco mount (template) | RTL query |

### EndpointDrawer — sidebar tags

| Selector | Element | Usage |
|----------|---------|-------|
| `getByText('脚本')` within branch list | orange Tag | Assert script branch indicator |
| `getByText('模板')` within branch list | geekblue Tag | Regression — template unchanged |

### Save validation

| Selector | Element | Usage |
|----------|---------|-------|
| `.ant-form-item-explain-error` | Field error | Contains `脚本错误` or `脚本语法` |
| Toast | `message.error` | Text `无法保存：存在脚本错误` |

### CallLogsPage

| Selector | Element | Usage |
|----------|---------|-------|
| `data-testid="log-dynamic-render-failed-tag"` | Summary Tag | Row-level failure indicator |
| `data-testid="log-render-failure-kind-script"` | Kind Tag in summary | Script-specific |
| `data-testid="log-render-failure-message"` | Expand panel message | Assert diagnostic text |
| `data-testid="log-render-failure-stack-toggle"` | Stack fold trigger | Click to expand |
| `data-testid="log-render-failure-stack"` | `<pre>` content | Assert stack substring |

### E2E helper contracts (`e2e/helpers/endpoint.ts`)

```ts
setResponseBodyMode(drawer, 'script')  // clicks 脚本 in Segmented
fillScriptBody(drawer, code)           // targets [data-testid="script-body-editor"] .monaco-editor textarea or fillMonaco helper
```

### Vitest scenarios (`EndpointDrawer.test.tsx`)

1. Segmented renders three options; selecting `脚本` shows `ScriptApiCheatSheet`.
2. `script-body-editor` mounts with `language` javascript (mock Monaco).
3. Sidebar shows orange `脚本` Tag when branch mode is script.
4. Mode switch static → script → static preserves body text.
5. Save 400 with `branchId` sets field error on script body.

### Vitest scenarios (`CallLogsPage.test.tsx`)

1. Row with `dynamicRenderFailed` + `renderFailureKind: 'script'` shows `动态渲染失败` and `脚本`.
2. Expand panel renders `renderFailureMessage`.
3. Stack toggle reveals `renderFailureStack` when present.
4. Legacy `templateRenderFailed` mapping (if API compat layer) shows `模板` kind.

---

## Registry Safety

| Package | Usage | Safety Gate |
|---------|-------|-------------|
| `antd` 6.4.x | `Segmented`, `Collapse`, `Spin`, `Tag`, `Alert`, `Descriptions` | Legitimacy audited Phase 2 |
| `@ant-design/icons` | optional | Companion of antd |
| `@monaco-editor/react` | lazy template + **script** editor | Already installed Phase 5; **no new dependency** |
| `monaco-editor` (peer) | handlebars + javascript grammars | MIT; javascript built-in |

No shadcn. No additional UI libraries.

---

## Assumptions

1. **`orange`** locked for `脚本` sidebar Tag (D-28); coexists with orange delay Tag — disambiguated by label text.
2. `ResponseBodyEditor` rename recommended; wrapping `TemplateBodyEditor` with `language` prop is acceptable if rename deferred.
3. `TemplateHelperCheatSheet` hidden in script mode; `ScriptApiCheatSheet` hidden in template/static — no dual panels.
4. Monaco stays mounted when switching template ↔ script to preserve editor state and avoid re-chunk load.
5. Save-time errors reuse ProblemDetail 400 + `branchId` path; toast copy differs for script vs template.
6. Call log API migration removes `templateRenderFailed` from frontend types; backend may ship compat read briefly — UI uses new fields only.
7. `renderFailureStack` may be null for timeout-only failures — stack UI conditional.
8. Global script timeout (1s) documented in cheat sheet footer only — no settings UI (D-32).

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** pending — draft 2026-07-07
