---
phase: 6
slug: fault-injection
status: draft
shadcn_initialized: false
preset: none
created: 2026-06-30
---

# Phase 6 — UI Design Contract

> Visual and interaction contract for Phase 6 admin UI（故障注入 / 响应延迟）. **Extends** Phase 5 `05-UI-SPEC.md` — no layout redesign.
> Scope: per-branch **`responses[].delayMs`** in the **响应配置** block; sidebar **「延迟 Nms」** Tag; status/body/headers unchanged for error responses (FAULT-02). Tokens, spacing, typography, and base color **continue unchanged** from Phase 3–5 (Ant Design 6.4.5 default light theme, Simplified Chinese).
> **Out of scope:** 独立「故障模式」开关、随机延迟 UI、池参数配置、连接重置/断连（FAULT-04）、调用日志（Phase 7）。

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked) |
| Component library | **Ant Design (`antd`) 6.4.5** — unchanged |
| Icon library | `@ant-design/icons` — optional `ClockCircleOutlined` beside delay field label |
| Font / Theme / Routing | Identical to Phase 3–5; Drawer 960px shell unchanged |

**Continuity:** Extends Phase 5 branch **响应配置** only. Matching tabs, body mode Segmented/Monaco, status/headers/contentType fields remain as Phase 4/5.

**Form field naming:**

| Concept | API field | Form field path | Notes |
|---------|-----------|-----------------|-------|
| Response delay | `responses[n].delayMs` | `responses[n].delayMs` | `Integer` ms; omit/null = no delay (D-04) |
| Error response | `responses[n].statusCode` / `body` | unchanged Phase 4 | No new fault fields (D-07) |

---

## Spacing Scale

**Continuity:** identical to Phase 3–5. Additional tokens:

| Token | Value | Usage |
|-------|-------|-------|
| delay-field-gap | sm (8px) | Between status row and delay row (or delay above status per implementation) |
| delay-preset-gap | xs (4px) | Between `InputNumber` and preset `Button`/`Space` |

---

## Typography

Unchanged from Phase 3–5.

| Surface | Spec |
|---------|------|
| Delay field label | `响应延迟 (ms)` — 14px Form label (D-25) |
| Preset buttons | AntD `Button` size `small` — 500 / 1000 / 3000 |
| Clear control | `Button` type `link` or `text` — `清除延迟` (D-24) |

---

## Color

Unchanged Phase 3–5 palette. Additional:

| Tag / state | Values | AntD `color` |
|-------------|--------|--------------|
| Delay branch (sidebar) | `延迟 {N}ms` | **`orange`** (distinct from geekblue 模板 / gold 默认) |
| Invalid delay | field error | `validateStatus="error"` on `Form.Item` (D-21) |

---

## Copywriting Contract

Language: **Simplified Chinese**.

### Response delay (new — D-23–D-26)

| Element | Copy |
|---------|------|
| Field label | `响应延迟 (ms)` |
| Placeholder | `例如 500` |
| Preset buttons | `500` · `1000` · `3000` |
| Clear control | `清除延迟` |
| Optional helper (one line, below field) | `保存后 Mock 面按配置等待再返回响应；留空表示无延迟` |
| Validation — min | `延迟至少 1 毫秒` |
| Validation — max | `延迟不能超过 60000 毫秒` |
| Validation — non-integer | `请输入整数毫秒` |

### Error responses (no new copy — D-07/D-08)

Status/body/headers use **existing** Phase 4 labels (`HTTP 状态码`, `响应体`, etc.). No「故障注入」section title.

### Sidebar branch list

| Condition | Tag |
|-----------|-----|
| `delayMs` set | `延迟 {N}ms` (orange) — alongside status / 默认 / 模板 tags |
| `delayMs` null/omit | no delay tag |

---

## Component Mapping

| UI need | AntD component | Spec |
|---------|----------------|------|
| Delay input | `InputNumber` | `min={1}` `max={60000}` `precision={0}` `addonAfter="ms"` optional; full width in response column |
| Presets | `Space` + `Button` size `small` | Values 500, 1000, 3000 |
| Clear | `Button` type `link` | Sets field `undefined`/null; omitted on save payload |
| Sidebar tag | `Tag` color `orange` | Only when `delayMs` truthy |

**Placement (D-23):** Inside branch detail **响应** section — same visual group as `statusCode` (above or directly below status row).

---

## Interaction Rules

1. **Save:** Invalid `delayMs` blocks save with field-level error (D-21); no silent clamp.
2. **Copy branch:** Inherits `delayMs` from source (D-18).
3. **New branch:** `delayMs` unset (null).
4. **Edit load:** `getEndpoint` full fetch must echo `delayMs` (regression with Phase 5 edit path).
5. **No warning** when delay + non-2xx status combined (D-15).
6. **Presets** set absolute ms values; clear removes delay entirely.

---

## Accessibility

| Control | Spec |
|---------|------|
| Delay `InputNumber` | `aria-label="响应延迟毫秒"` |
| Preset buttons | `aria-label="设置延迟 {N} 毫秒"` |
| Clear | `aria-label="清除响应延迟"` |

---

## Visual Sign-off (manual only)

No new layout surfaces — **automated tests cover behavior** (D-35–D-42). Human sign-off limited to: delay Tag orange hue acceptable next to existing tags (optional).

---

*Extends: `.planning/phases/05-template-dynamic-response/05-UI-SPEC.md`*
*Decisions: `.planning/phases/06-fault-injection/06-CONTEXT.md` D-23–D-26*
