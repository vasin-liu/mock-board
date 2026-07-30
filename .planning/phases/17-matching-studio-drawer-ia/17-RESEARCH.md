# Phase 17: Matching Studio Drawer IA - Research

**Researched:** 2026-07-30
**Domain:** React 19 + Ant Design 6 EndpointDrawer information architecture (Tabs + Try-match shell)
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Primary navigation chrome (STUDIO-01)
- **D-01:** Use **Ant Design `Tabs`** as the primary section chrome for the selected branch: **匹配 (Matching) | 响应 (Responses) | 故障 (Faults) | 试匹配 (Try-match)**. Do **not** keep Matching + Response + Fault as one continuous vertical scroll. Tabs must switch content without remounting the whole Form (preserve dirty branch form state).
- **D-02:** Keep the existing **branch list** (create/select/reorder/copy/delete) as a persistent rail **above or beside** the tabs (reuse `selectedBranchIndex` pattern). Switching tabs does not change the selected branch; switching branch resets tab content to that branch’s fields (same Form.List indexing as today).

#### Identity chrome (STUDIO-01 success #4)
- **D-03:** Keep **method + path** visible while editing: sticky/persistent header region under the Drawer title (or enhanced `drawerTitle`) showing live form `method` + `path`. Do not hide identity behind a collapsed “基本信息” only. Priority / enabled / pathType may remain in a compact “接口” strip above tabs — planner may Collapse secondary fields, but method/path stay visible.

#### Matching / Responses / Faults content split
- **D-04:** **Matching tab** = Query/Header/Body matching only — host existing `MatchingRuleFields` (v2.1 polish intact). **Responses tab** = statusCode, contentType, response headers, responseBodyMode, body editors (static/template/script). **Faults tab** = faultMode, delayMs, timeoutStyle, malformedPreset (+ existing fault helper copy). Do not duplicate MatchingRuleFields into Responses.
- **D-05:** Preserve current fault vs response interaction copy (e.g. extended fault overrides status/body warnings) on the Faults and/or Responses tabs as applicable — do not silently drop those Alerts.

#### MatchingRuleFields preservation (STUDIO-02)
- **D-06:** **Relocate/compose — do not rewrite** MatchingRuleFields mappers or matchSummaries/matchingHelp ownership. EndpointDrawer continues to import `MatchingRuleFields` + existing builders. Phase 17 Vitest must keep existing MatchingRuleFields suites green; add EndpointDrawer layout tests for tab presence / shell, not a full MatchingRuleFields rewrite.
- **D-07:** No matcher semantic / API / wire-shape changes in this phase.

#### Try-match panel shell (STUDIO-03)
- **D-08:** Fourth tab **「试匹配」** is the dedicated shell location (not a footer under Matching). Phase 17 ships a **non-functional shell**: title/label **试匹配（不发真实请求）**, short placeholder explaining Phase 18 will add paste / log-seed / run, disabled primary action or “即将提供” empty state. **No** admin try-match API calls in Phase 17.
- **D-09:** Do **not** implement paste editors, log picker, or result attribution panel beyond static placeholder chrome — those are Phase 18 (TRY-01..05). Shell may reserve vertical space / `data-testid="try-match-panel"` for Phase 18 wiring.

#### Testing & non-goals
- **D-10:** Vitest + RTL on EndpointDrawer: (1) tabs Matching/Responses/Faults/试匹配 exist; (2) MatchingRuleFields still mounts under Matching; (3) try-match shell testid/placeholder visible; (4) method/path remain visible with form values. Prefer `--maxWorkers=1 --pool=threads` host pattern from prior phases. No Playwright required for Phase 17 unless already trivial.
- **D-11:** Scope creep redirected: live send, OR groups, log snapshot storage, boolean AST → Future / later phases.

### Claude's Discretion
- Exact left-rail vs top branch-list Flex proportions; Drawer `width` / responsive stack (`isStacked` already exists — keep usable on narrow).
- Whether “接口” basics (priority, description) sit in a Collapse above tabs or a fifth non-branch tab — prefer compact strip above tabs to avoid burying Matching.
- Placeholder illustration vs plain Empty for try-match shell.
- Whether default active tab is Matching on open (recommended: yes).

### Deferred Ideas (OUT OF SCOPE)
- Full try-match paste/log/run + attribution → Phase 18
- OR assert group UI → Phase 19
- Optional call-log request snapshot for one-click full replay → TRY-F01 Future
- Panel live「真发」→ MATCH-F06 Future
- Near-miss ranking / boolean AST → Future
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| STUDIO-01 | User can scan Matching / Responses / Faults (and branch list) in a reorganized EndpointDrawer without hunting through a single long scroll for primary matching controls | Ant Design `Tabs` items inside selected-branch Card; branch rail unchanged; sticky method/path strip; secondary 接口 fields Collapse optional |
| STUDIO-02 | Matching tab preserves v2.1 MatchingRuleFields behaviors with existing Vitest gates still green | Compose-only: mount `<MatchingRuleFields prefix={['responses', i]} />` under 匹配; do not touch mappers/`MatchingRuleFields.tsx` internals; keep `MatchingRuleFields.test.tsx` green |
| STUDIO-03 | EndpointDrawer includes a dedicated Try-match area/panel shell integrated into Matching Studio layout | Fourth tab 试匹配 hosts thin `TryMatchPanel` with `data-testid="try-match-panel"` + phrase **试匹配（不发真实请求）**; no API |
</phase_requirements>

## Summary

Phase 17 is a **frontend-only layout refactor** of the shipped long-scroll `EndpointDrawer`: keep one Ant Design `Form`, keep the branch rail + `selectedBranchIndex` + `display:none` multi-branch mount pattern, and replace the vertical “匹配条件 → 响应配置 (faults mixed in)” stack with **four studio Tabs** (匹配 | 响应 | 故障 | 试匹配). `MatchingRuleFields` already owns nested Query/Header/Body Tabs and all wire mappers — Phase 17 must **import and host it under 匹配**, not rewrite it. Try-match is a presentational shell only (stable testid + locked Chinese copy) for Phase 18. [VERIFIED: codebase EndpointDrawer.tsx / MatchingRuleFields.tsx; CONTEXT D-01..D-11]

**Primary recommendation:** Refactor in place inside `EndpointDrawer.tsx` — extract only a thin `TryMatchPanel.tsx` shell; use `Tabs` with `destroyOnHidden={false}` (default) so inactive panes keep Form.Item trees mounted; sticky identity strip via `Form.useWatch(['method','path'])`; update `EndpointDrawer.test.tsx` to click studio tabs before asserting response/fault fields.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Studio Tabs IA (匹配/响应/故障/试匹配) | Browser / Client | — | Pure React layout; no admin API |
| Sticky method/path identity | Browser / Client | — | Live Form watches; Drawer body scroll |
| Branch list rail + Form.List indexing | Browser / Client | — | Existing `selectedBranchIndex` pattern |
| MatchingRuleFields compose | Browser / Client | — | Relocate host only; mappers stay in MatchingRuleFields |
| Try-match panel shell | Browser / Client | — | Placeholder UI; dry-run API is Phase 18 |
| Matcher / dry-run / wire shape | — (out of scope) | API / Backend (Phase 18+) | D-07 / D-11; no Java in Phase 17 |

## Project Constraints (from .cursor/rules/)

| Directive | Implication for Phase 17 |
|-----------|--------------------------|
| New UI behavior needs automated tests in same change | Add EndpointDrawer Vitest for tabs / shell / sticky identity; keep MatchingRuleFields + existing drawer interactive cases green |
| Frontend: Vitest + RTL for components; Playwright for journeys | Prefer Vitest only (D-10); no Playwright required |
| Pure visual style not required in automation | Do not assert colors/spacing of sticky strip; assert presence + form values + tab roles |
| Interactive behavior still required | Preserve save/load/fault/delay/JSON_ASSERT tests — update selectors to open 响应/故障 tabs first |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| React | ^19.2.6 (in-repo) | SPA | Locked project stack [VERIFIED: mock-board-ui/package.json] |
| Ant Design | ^6.4.5 (in-repo) | Drawer / Form / Tabs / Empty / Collapse / Alert | Zero new deps; research SUMMARY mandates reuse [VERIFIED: package.json; SUMMARY.md] |
| Vitest | ^4.1.9 (in-repo) | Unit/component tests | `vitest.config.ts` already `maxWorkers: 1`, `pool: 'threads'` [VERIFIED: vitest.config.ts] |
| @testing-library/react + user-event | ^16.3.2 / ^14.6.1 | Drawer interaction tests | Existing `EndpointDrawer.test.tsx` pattern [VERIFIED: codebase] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| @ant-design/icons | ^6.2.5 | Branch rail actions (already used) | No change |
| Form.useWatch | (antd Form) | Live method/path sticky strip; fault Mode alerts across tabs | Prefer over remounting Form |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Ant Design Tabs | Collapse / Anchor scroll | Locked out by D-01 |
| New layout library | — | Forbidden by SUMMARY (zero new npm deps) |
| Rewrite MatchingRuleFields | Relocate/compose | Locked out by D-06 / Pitfall 2 |

**Installation:** None — no new packages.

**Version verification:** In-repo `antd@^6.4.5`, `vitest@^4.1.9`, `react@^19.2.6` from `mock-board-ui/package.json` (2026-07-30). [VERIFIED: package.json]

## Package Legitimacy Audit

> Phase installs **no** external packages.

| Package | Registry | Verdict | Disposition |
|---------|----------|---------|-------------|
| — | — | N/A | No installs |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```text
┌─ Ant Design Drawer (destroyOnHidden on Drawer only) ─────────────────┐
│  title / conflict Alert / loading Alert                                │
│  ┌─ Form (key=formKey, preserve, single instance) ──────────────────┐  │
│  │  [Sticky identity] method Select + path Input (always visible)     │  │
│  │  [接口 strip] priority / enabled / pathType / description          │  │
│  │     (± Collapse for secondary fields — discretion)                 │  │
│  │  ┌─ Flex (isStacked column | row) ─────────────────────────────┐ │  │
│  │  │  Branch rail (listbox)     │  Selected branch Card            │ │  │
│  │  │  selectedBranchIndex       │  name/enabled/reorder/default    │ │  │
│  │  │                            │  ┌─ Tabs (studio) ─────────────┐ │ │  │
│  │  │                            │  │ 匹配 → MatchingRuleFields    │ │ │  │
│  │  │                            │  │ 响应 → status/CT/headers/body│ │ │  │
│  │  │                            │  │ 故障 → fault + delay + Alert │ │ │  │
│  │  │                            │  │ 试匹配 → TryMatchPanel shell │ │ │  │
│  │  │                            │  └─────────────────────────────┘ │ │  │
│  │  └───────────────────────────────────────────────────────────────┘ │  │
│  └────────────────────────────────────────────────────────────────────┘  │
│  footer: 取消 / 保存                                                     │
└──────────────────────────────────────────────────────────────────────────┘
```

Non-selected branches continue today’s pattern: render all `branchList` editors with `display: none` / `aria-hidden` so Form field trees stay registered. [VERIFIED: EndpointDrawer.tsx ~949–957]

### Recommended Project Structure

```text
mock-board-ui/src/components/
├── EndpointDrawer.tsx          # MOD — Tabs IA + sticky identity; same Form/mappers
├── EndpointDrawer.test.tsx     # MOD — tab navigation helpers + STUDIO assertions
├── MatchingRuleFields.tsx      # UNCHANGED (compose only)
├── MatchingRuleFields.test.tsx # UNCHANGED regression gate
└── TryMatchPanel.tsx           # NEW — presentational shell only
    TryMatchPanel.test.tsx      # NEW (optional thin) or cover via EndpointDrawer tests
```

### Pattern 1: Studio Tabs without Form remount
**What:** One `Form` wraps identity + branch rail + studio `Tabs`. Tab `items` children are Form.Item trees for the **current** `branchIndex` only (non-selected branches still use outer `display:none` wrappers).
**When to use:** Always for Phase 17.
**Example:**

```tsx
// Source: ant.design/components/tabs — destroyOnHidden default false
// Keep Form values when switching 匹配 ↔ 响应 ↔ 故障
const [studioTab, setStudioTab] = useState('matching')

useEffect(() => {
  setStudioTab('matching') // D-02 + discretion: reset on branch change
}, [selectedBranchIndex])

<Tabs
  activeKey={studioTab}
  onChange={setStudioTab}
  destroyOnHidden={false}
  items={[
    { key: 'matching', label: '匹配', children: <MatchingRuleFields prefix={['responses', branchIndex]} disabled={branch.isDefault} /> },
    { key: 'response', label: '响应', children: /* statusCode… body editors */ },
    { key: 'fault', label: '故障', children: /* faultMode… delayMs + Alert */ },
    { key: 'try-match', label: '试匹配', children: <TryMatchPanel /> },
  ]}
/>
```

[CITED: https://ant.design/components/tabs — `destroyOnHidden` default `false`; prefer over deprecated `destroyInactiveTabPane`]

### Pattern 2: Sticky identity strip
**What:** `Form.useWatch('method'|'path')` (or both) render in a `position: sticky; top: 0; z-index: 1; background: token.colorBgContainer` strip under Drawer title, still as real Form.Items (editable), not read-only duplicates.
**When to use:** Satisfy D-03 / success criterion #4 without a fifth “接口” tab burying Matching.
**Note:** No sticky pattern exists in-repo yet — first use; keep styles minimal (no new CSS framework). [VERIFIED: codebase grep sticky — none]

### Pattern 3: Nested Tabs (studio + MatchingRuleFields)
**What:** Outer studio Tabs; inner MatchingRuleFields Tabs (`Query` / `Header` / `Body`). RTL must disambiguate with exact names: `getByRole('tab', { name: '匹配' })` vs `getByRole('tab', { name: 'Body' })`.
**When to use:** Unavoidable — MatchingRuleFields already ships Tabs; do not flatten Q/H/B in Phase 17. [VERIFIED: MatchingRuleFields.tsx ~642–675]

### Pattern 4: Fault Alert placement (D-05)
**What:** Keep `FAULT_ALERT_MESSAGE` on **故障** tab whenever `faultMode` is set. Optionally mirror a compact warning on **响应** when fault active (status/body still editable but ignored on mock plane). Adjust Alert copy if it still says 「下方的」after the split — e.g. reference 「响应」页签 — without dropping the Alert.
**When to use:** Required to avoid silently dropping the warning.

### Anti-Patterns to Avoid
- **Remounting Form on tab change:** Do not set Drawer/`Form` `key` from studio tab; do not use `destroyOnHidden` on studio Tabs.
- **Rewriting MatchingRuleFields / builders:** Pitfall 2 / D-06 — compose only.
- **Hiding method/path in Collapse:** Violates D-03.
- **Calling try-match / mock APIs:** Violates D-08 / D-09.
- **Putting try-match as Matching footer:** Violates D-08.
- **New npm deps / client JsonPath:** Forbidden by SUMMARY.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Section chrome | Custom CSS tabs / scroll spy | `antd` `Tabs` | D-01; a11y roles already used in tests |
| Empty try-match state | Custom SVG marketing empty | `antd` `Empty` (+ disabled Button) | In-repo pattern (`ConfigMigrationPage`, `EndpointTable`) |
| Secondary field density | Fifth studio tab for 接口 | Compact strip ± `Collapse` | Discretion; keep Matching default-visible |
| Sticky header | Portal / Affix over Drawer | CSS `position: sticky` on Form strip | Drawer body is the scroll container |
| Form state across tabs | Dual form / local draft copy | Single Form + `destroyOnHidden={false}` | Dirty-state + save payload integrity |

**Key insight:** The hard part is **test selector migration**, not new libraries — existing EndpointDrawer cases assume a single scroll and will fail until they click 响应/故障.

## Runtime State Inventory

> UI layout refactor (no rename of persisted keys). Explicit answers:

| Category | Items Found | Action Required |
|----------|-------------|------------------|
| Stored data | Endpoint configs in H2/DB — wire shape unchanged (D-07) | None |
| Live service config | Running mock-board server configs | None — UI-only; no restart contract |
| OS-registered state | None related to Drawer IA | None — verified N/A |
| Secrets/env vars | None for Drawer tabs | None |
| Build artifacts | Vite/Vitest outputs | Re-run `npm test`; no rename of packages |

## Common Pitfalls

### Pitfall 1: Drawer IA regresses MatchingRuleFields (W1 / SUMMARY Pitfall 2)
**What goes wrong:** Rewrite or drop JSON_ASSERT round-trip, legacy convert, Q/H quick-add, help Collapse.
**Why it happens:** Temptation to “clean” EndpointDrawer while splitting sections.
**How to avoid:** Do not edit `MatchingRuleFields.tsx` / matchingHelp / matchSummaries / builders unless a typo blocks compile; gate on existing MatchingRuleFields + JSON_ASSERT EndpointDrawer tests.
**Warning signs:** Diff touches `buildBodyRule` / `bodyRuleToForm`.

### Pitfall 2: Studio Tabs destroy inactive panes → lost dirty values / remount Monaco
**What goes wrong:** `destroyOnHidden` true (or conditional mount) clears Form fields or resets editors when leaving 响应.
**Why it happens:** Copying Drawer’s `destroyOnHidden` onto Tabs.
**How to avoid:** Leave Tabs `destroyOnHidden` false; keep non-selected **branches** on `display:none` (already correct).
**Warning signs:** Switching tabs clears delay/fault; template body empties.

### Pitfall 3: Existing Vitest suite breaks without tab clicks
**What goes wrong:** Cases looking for `故障类型`, `响应延迟`, `模板` Segmented fail because those nodes are not in the default Matching pane’s accessible tree (or lazy-hidden depending on implementation).
**Why it happens:** Current tests assume long-scroll DOM.
**How to avoid:** Add `async function openStudioTab(drawer, '响应'|'故障'|'试匹配')` helper; update delay/fault/script suites; keep Matching-default cases for MatchingRuleFields text.
**Warning signs:** Mass failures in `describe('delayMs')` / `faultMode` after first IA PR.

### Pitfall 4: Nested tab role collisions
**What goes wrong:** `getByRole('tab', { name: /匹配/ })` ambiguous with Chinese copy elsewhere; `Body` vs studio tabs.
**How to avoid:** Exact names `匹配` / `响应` / `故障` / `试匹配`; scope with `within(drawer)` / `within(branchCard)`.
**Warning signs:** `Found multiple elements with role tab`.

### Pitfall 5: Sticky identity duplicates Form.Item names
**What goes wrong:** Read-only echo + hidden inputs cause duplicate `name="method"` registration.
**Why it happens:** Building a second display row without moving the real fields.
**How to avoid:** Move the existing method/path Form.Items into the sticky strip (single registration).
**Warning signs:** Save uses stale path; two method Selects.

### Pitfall 6: Promising live try-match in shell copy
**What goes wrong:** Placeholder implies working evaluate; users expect Phase 18 behavior early.
**How to avoid:** Locked phrase **试匹配（不发真实请求）** + “即将提供”; disabled primary; no fetch.
**Warning signs:** Network calls in TryMatchPanel; enabled Run button.

## Code Examples

### Sticky method/path (compose existing Form.Items)

```tsx
// Source: in-repo Form.useWatch pattern (EndpointDrawer watchedResponses)
const method = Form.useWatch('method', form)
const path = Form.useWatch('path', form)

<div
  data-testid="endpoint-identity-strip"
  style={{ position: 'sticky', top: 0, zIndex: 1, background: '#fff', paddingBottom: 8 }}
>
  <Typography.Text type="secondary">{method} {path}</Typography.Text>
  {/* Prefer relocating the real Form.Items here rather than duplicate names */}
  <Flex gap={16} wrap="wrap">
    <Form.Item name="method" label="方法" rules={[…]} …><Select … /></Form.Item>
    <Form.Item name="path" label="路径" rules={[…]} …><Input … /></Form.Item>
  </Flex>
</div>
```

### Try-match shell

```tsx
// New TryMatchPanel.tsx — Phase 17 only
import { Button, Empty, Typography } from 'antd'

export function TryMatchPanel() {
  return (
    <div data-testid="try-match-panel">
      <Typography.Title level={5}>试匹配（不发真实请求）</Typography.Title>
      <Empty description="即将提供：粘贴样例请求、从调用日志填充、运行试匹配（Phase 18）" />
      <Button type="primary" disabled>
        运行试匹配
      </Button>
    </div>
  )
}
```

### Vitest host command (D-10)

```bash
# From mock-board-ui — config already pins workers; explicit flags OK in CI scripts
npx vitest run --maxWorkers=1 --pool=threads src/components/EndpointDrawer.test.tsx
npx vitest run --maxWorkers=1 --pool=threads src/components/MatchingRuleFields.test.tsx
```

[VERIFIED: vitest.config.ts `maxWorkers: 1`, `pool: 'threads'`, `fileParallelism: false`]

### RTL: open studio tab then assert

```tsx
async function openStudioTab(
  user: ReturnType<typeof userEvent.setup>,
  drawer: ReturnType<typeof within>,
  name: '匹配' | '响应' | '故障' | '试匹配',
) {
  await user.click(drawer.getByRole('tab', { name }))
}

it('STUDIO: tabs and try-match shell', async () => {
  const user = userEvent.setup()
  renderDrawer()
  const drawer = drawerRoot()
  expect(drawer.getByRole('tab', { name: '匹配' })).toBeInTheDocument()
  expect(drawer.getByRole('tab', { name: '响应' })).toBeInTheDocument()
  expect(drawer.getByRole('tab', { name: '故障' })).toBeInTheDocument()
  expect(drawer.getByRole('tab', { name: '试匹配' })).toBeInTheDocument()
  await openStudioTab(user, drawer, '试匹配')
  expect(drawer.getByTestId('try-match-panel')).toBeInTheDocument()
  expect(drawer.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
})
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Long-scroll Matching + Response+Fault mixed | Studio Tabs 匹配/响应/故障/试匹配 | Phase 17 (this) | Scannable IA; try-match mount point |
| Identity only in Drawer title (edit mode uses initialData) | Sticky live Form method/path | Phase 17 | Title can lag create-mode edits; strip stays live |
| Try-match absent | Shell tab only | Phase 17 → API in 18 | Stable testid for Phase 18 |

**Deprecated/outdated:**
- Continuous vertical “匹配条件” + “响应配置” as primary navigation — replace with Tabs (D-01).
- Ant Design `destroyInactiveTabPane` — use `destroyOnHidden` if ever needed; keep **false** for studio Tabs. [CITED: ant.design/components/tabs]

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Sticky CSS inside Ant Drawer body scroll works without Affix | Sticky identity | May need Affix/small layout tweak — visual only |
| A2 | With `destroyOnHidden={false}`, inactive TabPane content remains in DOM for RTL queries after visit; unvisited panes may still be lazy until first activate | Pitfall 3 / Tests | Tests must click tab before assert (safe either way) |

## Open Questions (RESOLVED)

1. **Fault Alert copy after split** — **ADOPTED**
   - Keep primary warning Alert on **故障** whenever `faultMode` is set.
   - Reword `FAULT_ALERT_MESSAGE` to reference the **响应** tab (not 「下方」) while preserving meaning: Mock plane will not write status/Header/Body while extended fault active; fields remain editable; clear fault / set to 无 before writes take effect.
   - Also show a muted secondary reminder on **响应** when `faultMode` is set (`Typography.Text type="secondary"` or compact Alert).
   - Locked in plan 17-02 Task 2 (D-05).

2. **Whether to extract Response/Fault section components** — **ADOPTED**
   - Prefer **in-place Tabs children** inside `EndpointDrawer.tsx`.
   - Do **not** create Response/Fault section components unless file size blocks review — and never move mappers out of MatchingRuleFields.
   - Locked in plan 17-02 (D-04…D-06).

## Environment Availability

Step 2.6: **SKIPPED for external services** (no new runtimes). Local toolchain:

| Dependency | Required By | Available | Version | Fallback |
|------------|-------------|-----------|---------|----------|
| Node / npm | Vitest | ✓ (project) | Vite 8 requires Node 20.19+ / 22.12+ | — |
| Vitest config | D-10 | ✓ | pool threads, maxWorkers 1 | Pass CLI flags if config drifted |

**Missing dependencies with no fallback:** none  
**Missing dependencies with fallback:** none

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | Vitest ^4.1.9 + RTL + jsdom |
| Config file | `mock-board-ui/vitest.config.ts` |
| Quick run command | `npm test -- --maxWorkers=1 src/components/EndpointDrawer.test.tsx` |
| Full suite command | `npm test` (from `mock-board-ui`) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| STUDIO-01 | Four studio tabs; branch rail persists; Matching not long-scroll-only | unit/RTL | `npm test -- src/components/EndpointDrawer.test.tsx` | ✅ extend |
| STUDIO-01 | method/path visible with form values | unit/RTL | same | ❌ Wave 0 add |
| STUDIO-02 | MatchingRuleFields still under 匹配; existing MatchingRuleFields suite green | unit/RTL | `npm test -- src/components/MatchingRuleFields.test.tsx` + EndpointDrawer JSON_ASSERT cases | ✅ gate |
| STUDIO-03 | `try-match-panel` + 试匹配（不发真实请求） | unit/RTL | EndpointDrawer.test.tsx | ❌ Wave 0 add |
| Regression | delay/fault/script/save after tab click helpers | unit/RTL | EndpointDrawer.test.tsx | ✅ update |

### Sampling Rate
- **Per task commit:** `npm test -- --maxWorkers=1 src/components/EndpointDrawer.test.tsx src/components/MatchingRuleFields.test.tsx`
- **Per wave merge:** `npm test` in `mock-board-ui`
- **Phase gate:** Full UI Vitest green; no Playwright required

### Wave 0 Gaps
- [ ] Extend `EndpointDrawer.test.tsx` with studio tab + identity + try-match shell cases (D-10)
- [ ] Update existing delay/fault/response assertions to `openStudioTab` before query
- [ ] Optional: `TryMatchPanel.test.tsx` — only if component is non-trivial; otherwise cover via drawer
- [ ] Framework install: none

## Security Domain

`security_enforcement: true` (config). Phase is UI layout only — no new auth, crypto, or network surface.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | — |
| V3 Session Management | no | — |
| V4 Access Control | no | Admin SPA remains same origin; no new endpoints |
| V5 Input Validation | yes (existing) | Keep existing Form rules / save validators; no new user-script surfaces |
| V6 Cryptography | no | — |

### Known Threat Patterns for Drawer IA

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Accidental mock-plane send from try-match shell | Elevation / Spoofing | Disabled action; no API client; locked “不发真实请求” copy (TRY-05 deferred to Phase 18 enforcement) |
| XSS via placeholder | Tampering | Static Ant Empty strings only — no `dangerouslySetInnerHTML` |

## Sources

### Primary (HIGH confidence)
- `.planning/phases/17-matching-studio-drawer-ia/17-CONTEXT.md` — D-01..D-11
- `mock-board-ui/src/components/EndpointDrawer.tsx` — Form, branch rail, MatchingRuleFields host, fault Alert
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — nested Tabs; mappers
- `mock-board-ui/vitest.config.ts` — maxWorkers=1 / threads
- `.planning/research/SUMMARY.md` / `PITFALLS.md` — W1 Pitfall 2
- `.planning/research/ARCHITECTURE.md` — TryMatchPanel shell in Phase 17
- [ant.design/components/tabs](https://ant.design/components/tabs) — `destroyOnHidden` / `forceRender`

### Secondary (MEDIUM confidence)
- In-repo Tabs usage: `ConfigMigrationPage.tsx`, `OpenApiImportPage.tsx`
- In-repo Empty usage: `ConfigMigrationPage.tsx`, `EndpointTable.tsx`

### Tertiary (LOW confidence)
- Sticky CSS behavior inside Ant Drawer scroll — A1

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — locked zero-new-deps + verified package.json
- Architecture: HIGH — grounded in EndpointDrawer + CONTEXT locks
- Pitfalls: HIGH — SUMMARY/PITFALLS W1 + concrete Vitest migration risk

**Research date:** 2026-07-30  
**Valid until:** 2026-08-30 (stable UI IA; revisit if antd Tabs API shifts)
