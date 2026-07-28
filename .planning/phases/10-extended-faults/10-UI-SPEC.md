---
phase: 10
slug: extended-faults
status: approved
shadcn_initialized: false
preset: none
created: 2026-07-19
reviewed_at: 2026-07-19
---

# Phase 10 — UI Design Contract

> Visual and interaction contract for Phase 10 admin UI（扩展故障注入）. **Extends** Phase 6 `06-UI-SPEC.md` and Phase 9 `09-UI-SPEC.md` — **do not redesign** the EndpointDrawer shell, branch sidebar layout, matching tabs, or body-mode Segmented/Monaco.
> Scope: per-branch **flat** fault fields (`faultMode` / `timeoutStyle` / `malformedPreset`) + existing **`delayMs`**; **故障类型 Select** above the response block; **behavior help** (1–2 Chinese sentences); **warning Alert** when extended fault selected; sidebar fault Tags alongside delay Tag; copy-branch inheritance.
> Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–9 (Ant Design 6.4.x default light theme, Simplified Chinese).
> **Out of scope:** 随机/区间延迟 UI、bulkhead 池参数 UI、嵌套 `fault{}`、额外畸形预设（如 `empty_with_200`）、调用日志深度可视化、配置导入导出（Phase 11）、OpenAPI 导入（Phase 12）。

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged |
| Icon library | `@ant-design/icons` — optional `WarningOutlined` on Alert; optional `ThunderboltOutlined` beside「故障类型」label |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Routing / Drawer shell | Unchanged — Drawer **960px**; branch sidebar **240px** + detail `flex: 1`; stack below **768px** |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Insert FAULT-08 controls into branch detail **响应配置** only. Phase 6 delay `InputNumber` / presets / clear, Phase 9 body-mode Segmented + Monaco remain as-is.

### Form field naming (critical — API ↔ form)

| Concept | API field (JSON) | Form field path | Wire values | Notes |
|---------|------------------|-----------------|-------------|-------|
| Fault type | `responses[n].faultMode` | `responses[n].faultMode` | omit/null · `timeout` · `connection_reset` · `malformed` | **Omit** when「无」— do **not** send `"none"` (D-02) |
| Timeout sub-mode | `responses[n].timeoutStyle` | `responses[n].timeoutStyle` | `close` · `gateway` | Required when `faultMode=timeout`; omit otherwise |
| Malformed preset | `responses[n].malformedPreset` | `responses[n].malformedPreset` | `truncated_body` · `wrong_content_length` · `invalid_json` | Required when `faultMode=malformed`; omit otherwise |
| Delay (existing) | `responses[n].delayMs` | `responses[n].delayMs` | integer 1–60000 or omit | **Required** when `faultMode=timeout` (D-06); optional for reset/malformed |

Map in `branchToForm` / `buildBranchPayload`: omit null children; on Select change clear irrelevant subfields (see Interaction Rules).

---

## Spacing Scale

**Continuity:** identical to Phase 3–9 (multiples of 4). Additional tokens for this phase:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Tag gaps in sidebar; preset button gaps |
| sm | 8px | Between「故障类型」Select and help paragraph; between help and sub-controls; Alert bottom margin before delay / status rows |
| md | 16px | Default `Form.Item` vertical rhythm; section title ↔ first fault control |
| lg | 24px | Unchanged —「匹配条件」↔「响应配置」section gap |
| fault-block-gap | sm (8px) | Vertical stack: Select → help → conditional Radio/Select |
| alert-to-fields | sm (8px) | Below warning Alert before editable response fields — compact gap matching Phase 6 delay-field density |

Exceptions: none. Do not introduce Collapse-only spacing for fault help (D-17 forbids collapse/tooltip-only help).

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3.

| Role | Size | Weight | Line Height | Phase 10 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Select options, Radio labels, help paragraph, Alert message |
| Label | 14px | 600 | 1.5 | `故障类型` · `超时方式` · `畸形预设` · existing `响应延迟 (ms)` |
| Heading | 20px | 600 | 1.4 | Page titles only — unchanged |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Fault help paragraph | `Typography.Paragraph` / `Typography.Text type="secondary"` — Body 14px / 400 / 1.5; **always visible** under Select (not tooltip-only) |
| Alert message | AntD `Alert` default 14px |
| Sidebar Tags | AntD `Tag` default |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–9.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App/page background |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Drawer, Cards, Form |
| Accent (10%) | `#1677ff` (`colorPrimary`) | Reserved list unchanged — **not** used for fault Tags |
| Destructive | `#ff4d4f` (`colorError`) | Field validation only; fault Tags are **not** destructive actions |
| Warning | `#faad14` (`colorWarning`) | `Alert` `type="warning"` border/icon when extended fault selected |

Accent reserved for (unchanged): primary CTA、Drawer `保存`、active nav、focused control border、Tabs ink、search affordance. Fault Tags are **presentational**.

### Sidebar Tag colors (D-16)

| Tag | Copy | AntD `color` | When |
|-----|------|--------------|------|
| Timeout | `超时` | **`magenta`** | `faultMode === 'timeout'` |
| Connection reset | `连接重置` | **`red`** | `faultMode === 'connection_reset'` |
| Malformed | `畸形` | **`purple`** | `faultMode === 'malformed'` |
| Delay (existing) | `延迟 {N}ms` | **`orange`** | `delayMs != null` — **still shown alongside** fault Tag |
| Script (existing) | `脚本` | `orange` | unchanged Phase 9 |
| Template (existing) | `模板` | `geekblue` | unchanged |
| Default (existing) | `默认` | `gold` | unchanged |

**Tag order (sidebar):** status code → mode (`模板`/`脚本`) → `默认` → **fault Tag** → `延迟 {N}ms`.

**Orange disambiguation:** `脚本` and `延迟` may both be `orange` (Phase 9 accepted). Fault Tags use magenta/red/purple so they never collide with delay/script orange.

---

## Copywriting Contract

Language: **Simplified Chinese**. Enum wire values, HTTP status codes, JSON keys (`error`), and Content-Type stay English in help text where they name protocol facts.

### Primary CTA (unchanged)

| Element | Copy |
|---------|------|
| Primary CTA | `保存` (Drawer footer — unchanged) |
| Empty state | Unchanged Phase 3 — this phase has no new empty surface |
| Destructive | Branch delete confirmation unchanged; **no new destructive dialog** for fault mode |

### 故障类型 Select (D-14, FAULT-08)

| Element | Copy |
|---------|------|
| Field label | `故障类型` |
| Placeholder | `无` (or show selected「无」as default option) |
| Option — none | `无` → form value `undefined` / omit API field |
| Option — timeout | `超时` → `timeout` |
| Option — reset | `连接重置` → `connection_reset` |
| Option — malformed | `畸形` → `malformed` |

### 超时方式 (visible only when `faultMode === 'timeout'`)

| Element | Copy |
|---------|------|
| Field label | `超时方式` |
| Radio / option — close | `断连` → `timeoutStyle=close` |
| Radio / option — gateway | `网关 504` → `timeoutStyle=gateway` |
| Default on first select of「超时」 | `断连` (`close`) |

### 畸形预设 (visible only when `faultMode === 'malformed'`)

| Element | Copy |
|---------|------|
| Field label | `畸形预设` |
| Placeholder | `请选择畸形预设` |
| Option — truncated | `截断 Body` → `truncated_body` |
| Option — wrong CL | `错误 Content-Length` → `wrong_content_length` |
| Option — invalid JSON | `无效 JSON` → `invalid_json` |

### Behavior help — fixed under Select (D-17)

Always show **exactly one** block of 1–2 Chinese sentences below the Select (and below sub-controls when they affect the sentence). Update immediately when `faultMode` / `timeoutStyle` / `malformedPreset` changes. **Do not** put this only in Tooltip or Collapse.

| Selection state | Help copy (verbatim) |
|-----------------|----------------------|
| `faultMode` empty (无) | `不注入扩展故障；响应按下方状态码与 Body 正常返回（可叠加延迟）。` |
| `timeout` + `close` | `等待「响应延迟」后关闭已建立的连接，不返回完整 HTTP 响应。须配置延迟。` |
| `timeout` + `gateway` | `等待「响应延迟」后返回 HTTP 504 与 {"error":"gateway timeout"}。须配置延迟。` |
| `timeout` but `timeoutStyle` not yet set | `请选择超时方式：断连（关闭连接）或网关 504。须配置延迟。` |
| `connection_reset` | `尽快（可叠加延迟）以 TCP RST 断开；客户端通常看到 Connection reset。与「超时 → 断连」不同：RST 为连接重置，断连为延迟后正常关闭。` |
| `malformed` + `truncated_body` | `固定 HTTP 200：按已保存 Body 原文截断写出（不渲染模板/脚本）。可叠加延迟。` |
| `malformed` + `wrong_content_length` | `固定 HTTP 200：Body 完整写出，但 Content-Length 故意偏大。可叠加延迟。` |
| `malformed` + `invalid_json` | `固定 HTTP 200：破坏已保存 Body 首字符，Content-Type 为 JSON。可叠加延迟。` |
| `malformed` but preset not yet set | `请选择畸形预设。固定返回 200，原材料为已保存 Body 原文（不渲染模板/脚本）。` |

### Warning Alert (D-15)

Visible when `faultMode` is any of `timeout` | `connection_reset` | `malformed`. Hidden when「无」。

| Element | Spec |
|---------|------|
| Component | `Alert` `type="warning"` `showIcon` |
| Placement | Immediately **below** fault help / sub-controls, **above** status / headers / body fields (and preferably above or adjacent to delay — see Placement) |
| Message (verbatim) | `当前已启用扩展故障：保存后 Mock 面不会写出下方的状态码、Header 与 Body（字段仍可编辑，切回「无」后生效）。` |
| Closable | `false` — not dismissible |

Status / body / headers / contentType / bodyMode **remain editable** (not disabled, not read-only). Alert is the only “won't write” signal.

### 响应延迟 (Phase 6 — extended rules)

| Element | Copy |
|---------|------|
| Field label | `响应延迟 (ms)` (unchanged) |
| Placeholder | `例如 500` (unchanged) |
| Presets | `500` · `1000` · `3000` (unchanged) |
| Clear | `清除延迟` (unchanged) |
| Helper — default (no timeout fault) | `保存后 Mock 面按配置等待再返回响应；留空表示无延迟` (unchanged) |
| Helper — when `faultMode === 'timeout'` | `超时故障必须配置延迟（1–60000 毫秒）；等待后再断连或返回网关 504` |
| Validation — required for timeout | `超时故障必须设置响应延迟` |
| Validation — min | `延迟至少 1 毫秒` (unchanged) |
| Validation — max | `延迟不能超过 60000 毫秒` (unchanged) |
| Validation — non-integer | `请输入整数毫秒` (unchanged) |

When `faultMode === 'timeout'`, clear control must **not** leave delay empty on save — if user clears, show field error and block save.

### Cross-field validation errors (D-04)

| Condition | Copy |
|-----------|------|
| `timeout` without `timeoutStyle` | `请选择超时方式` |
| `timeout` without `delayMs` | `超时故障必须设置响应延迟` |
| `malformed` without `malformedPreset` | `请选择畸形预设` |
| Server 400 field error (fallback) | Prefer API field message; toast `无法保存：故障配置无效` |

### Sidebar Tags (D-16)

| Condition | Tag text |
|-----------|----------|
| `faultMode=timeout` | `超时` |
| `faultMode=connection_reset` | `连接重置` |
| `faultMode=malformed` | `畸形` |
| `delayMs` set | `延迟 {N}ms` — **alongside** fault Tag |
| no faultMode | no fault Tag |

Do **not** show `timeoutStyle` or `malformedPreset` as separate sidebar Tags in this phase.

### Empty / error (phase-scoped)

| Element | Copy |
|---------|------|
| Empty state | N/A — no new list surface |
| Load edit with unknown enum | Treat as「无」+ toast `故障类型无法识别，已重置为「无」` (optional; prefer fail-soft) |
| Save success | Unchanged Phase 4 toast |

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
| Fault type | `Select` | Options: 无 / 超时 / 连接重置 / 畸形; `allowClear` optional — clearing = 无; full width in response column |
| Timeout style | `Radio.Group` `optionType="button"` **or** `Radio.Group` | Two options: 断连 / 网关 504; shown only for timeout |
| Malformed preset | `Select` | Three options; shown only for malformed |
| Behavior help | `Typography.Paragraph type="secondary"` | 1–2 sentences; marginTop sm; **not** `Tooltip` alone |
| Write-skip warning | `Alert` `type="warning"` `showIcon` | Exact message above; not closable |
| Delay (existing) | `InputNumber` + preset `Button`s + clear | Phase 6; tighten required rule when timeout |
| Sidebar fault Tag | `Tag` | magenta / red / purple per table |
| Sidebar delay Tag | `Tag` `orange` | Unchanged Phase 6 |
| Drawer shell | existing `EndpointDrawer` | **No** width/layout redesign |

**Do not use:** Collapse for help; nested `fault{}` form object; separate「故障模式」page; pool-size Inputs.

---

## Placement (D-14)

Inside branch detail, under `Typography.Title` **响应配置**, **before** status / Content-Type / headers / body editors:

```
响应配置                          ← existing Title
├─ 故障类型 Select                 ← NEW
├─ 行为说明 (secondary text)       ← NEW (D-17)
├─ [超时方式 Radio | 畸形预设 Select]  ← conditional
├─ Alert warning                   ← when faultMode set (D-15)
├─ 响应延迟 (ms) + presets         ← existing Phase 6 (may sit above or below Alert; prefer: delay after Alert, before status)
├─ 状态码 + presets                ← existing (editable)
├─ Content-Type / Headers / Body   ← existing (editable; bodyMode Segmented+Monaco unchanged)
```

Rationale: users see fault intent and “won't write” warning before editing fields that dispatch will ignore.

---

## Interaction Rules

1. **Select「无」:** clear `faultMode`, `timeoutStyle`, `malformedPreset` from form; omit all three on payload; hide Alert and sub-controls; show「无」help text.
2. **Select「超时」:** set `faultMode=timeout`; default `timeoutStyle=close` if unset; clear `malformedPreset`; show timeout Radio + timeout help; require `delayMs` on save.
3. **Select「连接重置」:** set `faultMode=connection_reset`; clear `timeoutStyle` and `malformedPreset`; `delayMs` optional.
4. **Select「畸形」:** set `faultMode=malformed`; clear `timeoutStyle`; require `malformedPreset`; `delayMs` optional.
5. **Changing timeoutStyle / malformedPreset:** update help text immediately (D-17).
6. **Fields stay editable** under Alert (D-15) — never `disabled` status/body/headers because of fault.
7. **Save:** invalid combos block save with field-level errors (D-04); no silent clamp.
8. **Copy branch (D-20):** `structuredClone` (or equivalent) **inherits** `faultMode` + `timeoutStyle` + `malformedPreset` + `delayMs`.
9. **New branch:** all fault fields unset (无).
10. **Edit load:** `getEndpoint` must echo fault fields into form (regression with Phase 5/6/9 edit path).
11. **LIVE-01:** after successful save, next mock-plane call uses new fault — no UI “reload registry” step.
12. **Payload omit:** when「无」, do not send `faultMode`/`timeoutStyle`/`malformedPreset`; when timeout, omit `malformedPreset`; when reset, omit both subfields; when malformed, omit `timeoutStyle`.

---

## Interaction States

| State | Visual / behavior |
|-------|-------------------|
| Default (无 fault) | Select shows「无」; help = 无 copy; no Alert; no sub-controls; delay optional |
| Timeout configured | Select「超时」; Radio visible; Alert visible; delay required; sidebar `超时` Tag (+ delay Tag if set) |
| Timeout missing delay | Save blocked; `delayMs` `validateStatus="error"`; message `超时故障必须设置响应延迟` |
| Connection reset | Select「连接重置」; Alert; optional delay; sidebar `连接重置` |
| Malformed configured | Select「畸形」; preset Select; Alert; sidebar `畸形` |
| Malformed missing preset | Save blocked; preset field error `请选择畸形预设` |
| Server reject | Field highlight + toast `无法保存：故障配置无效` |
| Copy branch | New branch shows same fault Select/Tags/help as source |

---

## Accessibility

| Control | Spec |
|---------|------|
| Fault type Select | `aria-label="故障类型"` |
| Timeout style | `aria-label="超时方式"` on Radio.Group |
| Malformed preset | `aria-label="畸形预设"` |
| Help paragraph | Associated via `Form.Item` `extra` **or** `aria-describedby` pointing at help element id `fault-help-{branchIndex}` |
| Alert | Default AntD Alert semantics; message not icon-only |
| Delay controls | Unchanged Phase 6 `aria-label`s |

---

## Automated test contract (UI)

Per `.cursor/rules/automated-testing.mdc` and CONTEXT D-19 — **behavior** required (not color/spacing sign-off):

| Layer | Must cover |
|-------|------------|
| Vitest + RTL | Select options (中文 labels); switching modes clears/shows sub-controls; Alert visible when fault set / hidden when 无; help text swaps by mode; sidebar Tags; timeout requires delay validation; `buildBranchPayload` omit/include; copy branch inherits fault fields |
| Playwright | ≥1 journey: UI set extended fault → save → mock-plane observable behavior (prefer gateway 504) |

Visual style (Tag hue, Alert yellow) = human UI-SPEC sign-off only.

---

## Visual Sign-off (manual only)

**Status (Phase 12.2 · 2026-07-28):** **accepted-with-rationale** for v2.0 archive.

Interactive FAULT-08 behaviors are covered by Vitest (`EndpointDrawer.test.tsx`) and Playwright (`e2e/faults.spec.ts`); pure Tag hue / Alert yellow / spacing polish is exempt from automated-testing.mdc and accepted without a separate live screenshot session.

- [x] Fault Select sits at top of **响应配置** without crowding Monaco — accepted-with-rationale
- [x] Alert readable; fields below remain clearly editable — accepted-with-rationale
- [x] Help text never truncated to icon-only tooltip — accepted-with-rationale (help always visible under Select per D-17; Vitest asserts help swap)
- [x] Sidebar Tags: fault (magenta/red/purple) + delay (orange) readable when both present — accepted-with-rationale
- [x] Drawer still 960px; no new page/route — accepted-with-rationale (continuity lock; no layout change in 12.2)

---

## Out of Scope (explicit)

| Item | Reason |
|------|--------|
| Random / range delay UI | Deferred — CONTEXT |
| Bulkhead pool size / Actuator saturation panel | Deferred — CONTEXT |
| Nested `fault{}` form model | Rejected D-01 |
| Extra malformed presets (`empty_with_200`, etc.) | Deferred |
| Call-log UI depth for extended faults | Deferred — minimal backend only |
| Import / export of fault configs | Phase 11 |
| Redesign Drawer shell / branch sidebar layout | Continuity lock |

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** approved 2026-07-19

---

*Extends: `.planning/milestones/v1.0-phases/06-fault-injection/06-UI-SPEC.md`, `.planning/phases/09-graaljs/09-UI-SPEC.md`*
*Decisions: `.planning/phases/10-extended-faults/10-CONTEXT.md` D-14–D-17, D-20 (plus D-01–D-06 field semantics)*
*Research: `.planning/phases/10-extended-faults/10-RESEARCH.md` Pattern 6*
*Requirements: FAULT-04..FAULT-08 (UI surface = FAULT-08)*
