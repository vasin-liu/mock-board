---
phase: 22
slug: confirmed-live-send
status: draft
shadcn_initialized: false
preset: none
created: 2026-08-05
---

# Phase 22 — UI Design Contract

> Visual and interaction contract for **confirmed live send** only: secondary destructive CTA + Ant Design **Modal** side-effect confirm inside `TryMatchPanel` (LIVE-01…04).
> **Extends** Phase 18/21 evaluate chrome — do **not** redesign title, sample editors, log seed, primary **运行试匹配**, attribution, or near-miss List.
> Tokens continue Phase 3–21 (Ant Design 6.4.x default light, Simplified Chinese).
> **Out of scope:** evaluate near-miss / snapshot semantics; browser-direct mock-port fetch; draft/registry hot-patch; soft call-log deep-link polish (P2); admin Settings for live knobs; new npm deps.

**Locked decisions:** `22-CONTEXT.md` D-01…D-13 (D-11/D-12 Modal/CTA). Discretion defaults from `22-RESEARCH.md` (--auto). Continuity: `21-UI-SPEC.md` / Phase 18 evaluate chrome.

---

## Design System

| Property | Value |
|----------|-------|
| Tool | none (AntD locked, Phase 2 D-05) |
| Preset | not applicable |
| Component library | **Ant Design (`antd`) 6.4.x** — unchanged; **zero new npm deps** (D-12) |
| Icon library | `@ant-design/icons` — **none required** for live CTA/Modal (text-labeled controls). Do not add packages |
| Font | AntD 6 default `fontFamily` (system stack incl. `PingFang SC` / `Microsoft YaHei`) — no custom webfont |
| Theme integration | Continue `<ConfigProvider><App>…</App></ConfigProvider>` default light algorithm; **no** new `theme.token` overrides |
| Host chrome | EndpointDrawer 试匹配 tab / `TryMatchPanel` — evaluate remains primary; live is additive secondary |

**shadcn gate result:** `components.json` not found; Ant Design is the locked design system. Registry safety gate: not applicable.

**Continuity:** Phase 22 edits **only** Try Match **action row** (+ Modal + live result block) and thin `api/tryMatch.ts` / `EndpointDrawer` dirty+`endpointId` props. Do **not** change panel title, subtitle, sample editors, log seed, primary CTA label/type, Attribution Descriptions, or near-miss section.

### Discretion resolutions (--auto)

| Area | Decision | Source |
|------|----------|--------|
| Secondary CTA label | **`真发到 Mock 面`** | RESEARCH discretion + D-11 example |
| Modal title | **`确认真发到 Mock 面`** | RESEARCH discretion |
| Side-effect bullets (3) | **`将写入调用日志`** · **`可能触发延迟 / 超时 / RST / 畸形故障`** · **`将执行模板或脚本`** | D-11 + RESEARCH |
| Target line (pre-call) | **`目标：本服务 mock 面（127.0.0.1 / mock.port，默认 8081）· {METHOD} {path}`** — no SPA fetch to discover port | RESEARCH Open Q1 (RESOLVED) |
| Dirty disable copy | Tooltip / helper: **`表单有未保存更改；真发只会打到已保存配置，请先保存`** | D-05 + RESEARCH |
| Create-mode disable | No `endpointId` → live disabled; helper **`请先保存接口后再真发（仅已保存配置）`** | D-04 |
| Live result label | **`已保存配置 · mock 面`** | D-06 + RESEARCH |
| Soft log deep-link | **Defer P2** — no「打开调用日志」button in v2.3 | CONTEXT deferred + RESEARCH |
| Modal OK / Cancel | OK **`确认真发`**; Cancel **`取消`** | --auto (align ConfigMigration danger Modal pattern) |
| Button placement | Same action row as primary: `Space`/`Flex` `gap={8}`; primary first, live second | D-11 hierarchy |
| Modal width | AntD default (~520) — no custom maxWidth override | --auto |

---

## Spacing Scale

**Continuity:** multiples of 4; Phase 3–21 scale. Live CTA + Modal use:

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4px | Inline Tag gaps in live result meta |
| sm | 8px | Primary ↔ secondary Button gap; Modal body paragraph ↔ bullet list; bullet list item stack |
| md | 16px | Action row `marginBottom`; live result block `marginTop` after evaluate result (or after near-miss); Modal body block rhythm |
| lg | 24px | Reserved — unused (keep panel density) |
| xl | 32px | Reserved — unused |
| 2xl | 48px | Reserved — unused |
| 3xl | 64px | Reserved — unused |

Exceptions: none. Do **not** introduce 10/12/14px gaps. Result region left accent border remains Phase 18 `2px solid #1677ff` on evaluate `try-match-result` only — live result uses a **separate** block (see Layout), not a second primary-blue border flood.

---

## Typography

**Continuity:** 3 sizes (14 / 20 / 30), 2 weights (400 / 600) — unchanged from Phase 3 / 18 / 21.

| Role | Size | Weight | Line Height | Phase 22 usage |
|------|------|--------|-------------|----------------|
| Body | 14px | 400 | 1.5 | Modal body, side-effect list, dirty helper, live preview body |
| Label | 14px | 600 | 1.5 | Modal title (AntD Modal title); live section label **已保存配置 · mock 面**; side-effect list intro if strong |
| Heading | 20px | 600 | 1.4 | Drawer title only — **unchanged** |
| Display | 30px | 600 | 1.3 | Reserved — not rendered |

| Surface | Spec |
|---------|------|
| Panel title | Locked **`试匹配（不发真实请求）`** — `Typography.Title level={5}` — **unchanged** |
| Primary / secondary CTAs | AntD Button default text size (14px) |
| Modal title | AntD Modal `title` — **`确认真发到 Mock 面`** |
| Side-effect list | Body 14px / 400 — `ul`/`li` or stacked `Typography.Paragraph` |
| Target / method·path | Body 14px; method/path may use `fontFamily: 'monospace'` |
| Live preview | Body 14px; response body preview in monospace `pre`/`code`-like TextArea read-only or `Typography.Paragraph` |

---

## Color

**Continuity:** 60/30/10 AntD 6 default light tokens — same as Phase 3–21.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#f5f5f5` (`colorBgLayout`) | App background (outside drawer) |
| Secondary (30%) | `#ffffff` (`colorBgContainer`) | Panel / Modal surface |
| Accent (10%) | `#1677ff` (`colorPrimary`) | **运行试匹配** only (+ existing evaluate result left border / focus) — **not** live CTA |
| Destructive | `#ff4d4f` (`colorError`) | Secondary live Button `danger`; Modal `okButtonProps.danger`; live API error Alert |
| Warning | `#faad14` (`colorWarning`) | Dirty/create disable helper (optional `Alert type="warning"` or secondary Text); live `warnings[]` Alert |

**Accent reserved for (only):**
1. Primary CTA **运行试匹配** (`Button type="primary"`) — Phase 18 lock
2. Focus rings on sample editors
3. Evaluate result region left border (`2px solid #1677ff`) — Phase 18 continuity

**Not** accent: live secondary Button, Modal OK (uses **danger**), dirty helpers, live result Tags, near-miss (Phase 21).

### Live control chrome

| Element | Spec |
|---------|------|
| Secondary CTA | `Button` **not** `type="primary"`; **`danger`** (destructive-styled) — AntD `colorError` |
| Modal OK | `okButtonProps={{ danger: true }}` |
| Modal Cancel | Default |
| Live result Tag | `Tag` default or `warning` — label **已保存配置 · mock 面**; **not** `color="processing"` flood of primary blue |
| Forbidden | Promoting live to `type="primary"`; replacing evaluate title/CTA; using accent blue for「真发」 |

---

## Copywriting Contract

Language: **Simplified Chinese**. HTTP method tokens and paths stay as entered (English allowed on wire values).

### Locked evaluate chrome (must not change)

| Element | Copy |
|---------|------|
| Panel title | **`试匹配（不发真实请求）`** |
| Panel subtitle | Existing: `评估匹配规则与归因；不发送真实 Mock 请求。` — **unchanged** |
| Primary CTA | **`运行试匹配`** |
| Result heading | **`试匹配结果`** |
| Source Tags | **`未保存草稿`** / **`已保存`** |
| Near-miss title | **`接近命中的分支`** (Phase 21) |
| Studio tab | `试匹配` |

### Secondary live CTA (new)

| Element | Copy |
|---------|------|
| Button label | **`真发到 Mock 面`** |
| Button role | Secondary, destructive-styled (`danger`); opens Modal — **does not** call live API directly |
| Enabled when | `endpointId` present **and** form **not** dirty **and** sample method+path ready **and** neither evaluate nor live in-flight |
| Disabled — create (no `endpointId`) | Same label; `disabled`; Tooltip or secondary Text: **`请先保存接口后再真发（仅已保存配置）`** |
| Disabled — dirty form | Same label; `disabled`; Tooltip: **`表单有未保存更改；真发只会打到已保存配置，请先保存`** |
| Disabled — sample incomplete | Same as primary gate: method/path empty → disabled |
| Disabled / loading — in-flight | `disabled` while live in flight; Modal OK shows `loading` |

### Modal (new) — locked side-effect list

| Element | Copy |
|---------|------|
| Title | **`确认真发到 Mock 面`** |
| Intro (body) | **`将按当前样本请求命中本服务已保存配置的 mock 面，并产生以下副作用：`** |
| Bullet 1 | **`将写入调用日志`** |
| Bullet 2 | **`可能触发延迟 / 超时 / RST / 畸形故障`** |
| Bullet 3 | **`将执行模板或脚本`** |
| Target line | **`目标：本服务 mock 面（127.0.0.1 / mock.port，默认 8081）· {METHOD} {path}`** |
| Saved-scope note | **`真发仅使用已保存配置，不会使用未保存草稿。`** |
| OK button | **`确认真发`** |
| Cancel button | **`取消`** |
| Behavior | Live `POST` **only** after OK; Cancel / mask close / Esc closes without API call |

### Live result region (new)

| Element | Copy |
|---------|------|
| Section label | **`已保存配置 · mock 面`** |
| Fields | status, content-type, duration, body preview; optional `Alert type="warning"` for `warnings[]` |
| Parity helper (optional) | **`可与上方试匹配结果的分支对照（已保存配置下应一致）。`** |
| Soft log link | **None** in v2.3 (P2) |
| Empty | No live result chrome until first live attempt |

### Empty / error (phase surface)

| Situation | Copy / behavior |
|-----------|-----------------|
| Evaluate empty | Phase 18 Empty **unchanged** |
| Live API 400 | Prefer server `detail`; fallback **`真发被拒绝：需要确认，且仅支持已保存配置`** |
| Live network failure | **`真发失败，请稍后重试`** |
| Live timeout / partial | Warning Alert with server `warnings[]`; keep partial preview |
| Evaluate API error | Phase 18 path **unchanged** (independent of live) |

### Forbidden copy / chrome

| Forbidden | Reason |
|-----------|--------|
| Renaming title away from **试匹配（不发真实请求）** | D-11 / LIVE-01 |
| Making **运行试匹配** perform live | LIVE-04 / Pitfall 11 |
| Primary-styled live Button | Hierarchy lock |
| 「发送到外部」「任意 URL」 | Loopback-only |
| Claiming draft will be live-sent | D-04/D-05 |
| Near-miss row click → live | Phase 21 |

### Primary CTA (unchanged)

| Surface | Primary CTA |
|---------|-------------|
| Try Match panel | **`运行试匹配`** |
| Modal | Destructive confirm only — not primary accent |

---

## Component Inventory

| Component | AntD element | Notes |
|-----------|--------------|-------|
| Action row | `Space` or `Flex` `gap={8}` `wrap` | Contains primary + secondary; `marginBottom: 16` |
| Primary run | `Button type="primary"` | Existing `data-testid="try-match-run"` — **unchanged** |
| Live CTA | `Button danger` (**not** primary) | `data-testid="try-match-live"`; `aria-label="真发到 Mock 面"` |
| Confirm Modal | `Modal` | Controlled `open`; `okButtonProps.danger` |
| Dirty / create helper | `Tooltip` on disabled live Button and/or secondary Text | Prefer Tooltip when disabled |
| Live result root | `div` | `data-testid="try-match-live-result"`; below evaluate / near-miss |
| Live warnings | `Alert type="warning"` | From response `warnings[]` |
| Live error | `Alert type="error"` | Live-specific (independent of evaluate error) |
| EndpointDrawer | Pass `formDirty: boolean` (+ existing `endpointId`) | RESEARCH gap |

### Modal props contract

| Prop | Value |
|------|-------|
| `title` | `确认真发到 Mock 面` |
| `okText` | `确认真发` |
| `cancelText` | `取消` |
| `okButtonProps` | `{ danger: true, loading: liveLoading }` |
| `maskClosable` | `true` when idle; `false` while live in-flight |
| `keyboard` | Esc closes only when not in-flight |

### data-testid contract (RTL)

| Control | testid |
|---------|--------|
| Panel root | **`try-match-panel`** (existing) |
| Primary run | **`try-match-run`** (existing) |
| Live secondary CTA | **`try-match-live`** (required) |
| Confirm Modal | **`try-match-live-modal`** (when open) |
| Live result | **`try-match-live-result`** when visible |
| Evaluate result | **`try-match-result`** (existing) |

### Minimum Vitest coverage (D-12 / D-13)

1. Title **试匹配（不发真实请求）**; primary **运行试匹配**
2. Live label **真发到 Mock 面**; `danger` / not primary
3. Click live → Modal + three side-effect strings; **no** API until OK
4. Cancel → no live API
5. `formDirty` / missing `endpointId` → live disabled
6. In-flight double-submit guard
7. Existing evaluate tests remain green

### Files touched (UI)

| File | Action |
|------|--------|
| `mock-board-ui/src/components/TryMatchPanel.tsx` | **Edit** — secondary CTA, Modal, live result, dirty props |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | **Expand** |
| `mock-board-ui/src/api/tryMatch.ts` | **Edit** — `postTryMatchLive` |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | **Edit** — pass `formDirty` |
| Near-miss / Call Logs / sample editors | **Do not** redesign |

---

## Layout & Structure

### Action row (Phase 22 delta)

```
┌─ TryMatchPanel ───────────────────────────────────────────┐
│ 试匹配（不发真实请求）          ← LOCKED                   │
│ 样本请求 … / [从最近调用日志填充]                           │
│ [运行试匹配]  [真发到 Mock 面]   ← primary + secondary     │
│ 试匹配结果 … / 接近命中的分支 …  ← Phase 18/21 unchanged  │
│ 已保存配置 · mock 面         ← NEW when live attempted    │
└───────────────────────────────────────────────────────────┘
```

### Modal structure

```
┌─ Modal: 确认真发到 Mock 面 ───────────────────────────────┐
│ 将按当前样本请求命中本服务已保存配置的 mock 面，          │
│ 并产生以下副作用：                                        │
│  • 将写入调用日志                                         │
│  • 可能触发延迟 / 超时 / RST / 畸形故障                   │
│  • 将执行模板或脚本                                       │
│ 目标：本服务 mock 面（127.0.0.1 / mock.port，默认 8081）  │
│       · {METHOD} {path}                                   │
│ 真发仅使用已保存配置，不会使用未保存草稿。                │
│              [取消]  [确认真发] (danger)                   │
└───────────────────────────────────────────────────────────┘
```

### Visual hierarchy (focal points)

1. **First:** Primary CTA **运行试匹配** (accent) — Phase 18 lock
2. **Second:** Evaluate result + attribution (+ near-miss tertiary)
3. **Third:** Secondary **真发到 Mock 面** (destructive)
4. **Fourth:** Live result block after confirm

### Responsive

| Viewport | Spec |
|----------|------|
| Wide | Buttons on one row with `gap={8}`; wrap allowed |
| Narrow | Buttons wrap; Modal uses AntD default mobile behavior |

---

## Interaction Rules

### Enable / disable matrix

| Condition | Primary 运行试匹配 | Secondary 真发到 Mock 面 |
|-----------|-------------------|-------------------------|
| Sample method+path empty | Disabled | Disabled |
| Create-mode (no `endpointId`) | Enabled (draft-first) | **Disabled** |
| Form dirty (`formDirty`) | Enabled (draft-first) | **Disabled** |
| Evaluate in-flight | Loading/disabled | **Disabled** |
| Live in-flight | **Disabled** | Loading/disabled + Modal OK loading |
| Saved + clean + sample ready + idle | Enabled | **Enabled** |

### Modal → API

| Step | Behavior |
|------|----------|
| Open | Live CTA → Modal open; **no** network |
| Cancel / Esc / mask | Close; no API |
| OK | In-flight; `postTryMatchLive({ confirm: true, sample, timeoutMs? })` **once** |
| Success | Close Modal; render live result |
| Failure | Close Modal; panel error Alert |
| Double OK | Ignored while in-flight (Pitfall 7) |

### Safety / dual-plane

| Forbidden in UI | Spec |
|-----------------|------|
| Browser `fetch` to mock.port | Never — admin live API only |
| Client-supplied host/URL | Never |
| Draft on live body | Never; CTA disabled when dirty/create |
| Auto-live on evaluate | Never |
| Soft Call Logs deep-link | Deferred P2 |

### Loading & errors

| State | Spec |
|-------|------|
| Live loading | Modal OK `loading` + live CTA disabled; primary disabled |
| Live error | Panel `Alert type="error"` |
| Live warnings | Panel `Alert type="warning"` for `warnings[]` |
| Evaluate loading | Existing primary `loading`; live disabled |

---

## Accessibility

| Element | Requirement |
|---------|-------------|
| Live CTA | Visible text **真发到 Mock 面**; `aria-label` same; not icon-only |
| Disabled reason | Tooltip and/or visible helper text (not color-only) for dirty/create |
| Modal | AntD focus trap; title announced; OK/Cancel text labels |
| Side effects | List as text bullets — not color-only icons without text |
| Keyboard | Tab: sample → seed → **运行试匹配** → **真发到 Mock 面** → result; Esc cancels Modal when not in-flight |
| Destructive | Danger styling + explicit confirm Modal (two-step) before side effects |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| shadcn official | none | not applicable |
| Third-party | none | not applicable |
| New npm deps | **none** (D-12) | N/A — 2026-08-05 |

---

## Out of Scope

| Item | Reason |
|------|--------|
| Redesign evaluate title / primary CTA / sample / near-miss | D-11; Phase 18/21 locks |
| Browser-direct mock-port send + CORS | D-07 / Pitfall 9 |
| Draft-mutating live / RouteRegistry hot-patch | D-06 / Pitfall 2 |
| 「打开调用日志」deep-link from soft `requestLogId` | Deferred P2 |
| Admin Settings UI for timeout / enablement | Deferred |
| Multi-endpoint sibling live overlay as drawer default | Deferred |
| MATCH-F08-LOG / NEAR-F01 | Deferred |
| New Maven/npm dependencies | D-12 |
| Making **运行试匹配** live | LIVE-04 |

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

## UI-SPEC COMPLETE
