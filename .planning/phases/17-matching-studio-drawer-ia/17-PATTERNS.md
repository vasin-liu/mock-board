# Phase 17: Matching Studio Drawer IA - Pattern Map

**Mapped:** 2026-07-30  
**Phase:** 17 — Matching Studio Drawer IA  
**Scope:** Frontend Drawer/Tabs/Form compose only (no Java)

## File Classification

| File | Action | Role | Data Flow | Notes |
|------|--------|------|-----------|-------|
| `mock-board-ui/src/components/EndpointDrawer.tsx` | MODIFY | component | request-response (admin CRUD form) | Host studio Tabs; sticky identity; split Matching/Response/Fault JSX |
| `mock-board-ui/src/components/EndpointDrawer.test.tsx` | MODIFY | test | — | Tab helpers + STUDIO-01..03; update delay/fault suites |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | CREATE | component | presentational | Shell only; Phase 18 wires API |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | KEEP | component | transform (form ↔ wire) | Compose under 匹配 — do not rewrite |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | KEEP | test | — | Regression gate STUDIO-02 |

## Pattern Assignments

### 1. `EndpointDrawer.tsx` — studio Tabs + Form

**Closest analog:** `mock-board-ui/src/components/ConfigMigrationPage.tsx` (Tabs `items` + `activeKey` / `onChange`)  
**Secondary analog:** Self — existing Form + branch `display:none` mount (~780–1340)

**Copy these patterns:**

```tsx
// From ConfigMigrationPage.tsx ~539–568 — controlled Tabs items API
<Tabs
  activeKey={importTab}
  onChange={(key) => setImportTab(key as ImportSource)}
  items={[
    { key: 'upload', label: '上传文件', children: (/* … */) },
    { key: 'paste', label: '粘贴 JSON', children: (/* … */) },
  ]}
/>
```

```tsx
// From EndpointDrawer.tsx ~780–788 + ~949–957 — single Form; hide inactive branches without unmount
<Form key={formKey} form={form} layout="vertical" preserve …>
  {/* … */}
  <div key={branch.id} style={{ display: isVisible ? 'block' : 'none' }} aria-hidden={!isVisible}>
```

```tsx
// From MatchingRuleFields.tsx ~642–675 — nested Tabs already used for Q/H/B (do not flatten)
return <Tabs items={tabItems} />
```

**Do not copy:** Drawer-level `destroyOnHidden` onto studio Tabs (Drawer.tsx ~751) — that would remount tab panes and risk Form/Monaco state loss.

**Implementation sketch:**
1. Move method/path Form.Items into sticky strip (single `name` registration).
2. Keep branch rail Flex as today (`isStacked`).
3. Replace Title「匹配条件」+「响应配置」long stack with `Tabs` labels `匹配|响应|故障|试匹配`.
4. Matching children = existing `<MatchingRuleFields prefix={['responses', branchIndex]} disabled={branch.isDefault} />`.
5. Responses children = statusCode → body editors (cut from current block after MatchingRuleFields).
6. Faults children = faultMode → delayMs + `FAULT_ALERT_MESSAGE` Alert.
7. Try-match children = `<TryMatchPanel />`.
8. `useState('matching')` + reset when `selectedBranchIndex` changes.

---

### 2. `TryMatchPanel.tsx` — Empty shell

**Closest analog:** `ConfigMigrationPage.tsx` Empty (~459–460) and `EndpointTable.tsx` Empty (~214)

**Copy:**

```tsx
// ConfigMigrationPage — plain Empty for zero-data state
<Empty description={/* Chinese copy */} />
```

**Phase 17 specifics (CONTEXT):**
- Wrapper `data-testid="try-match-panel"`
- Visible title text **试匹配（不发真实请求）**
- Disabled primary or “即将提供” — no `fetch` / no `api/tryMatch`

---

### 3. `EndpointDrawer.test.tsx` — RTL + Vitest host

**Closest analog:** Self (`EndpointDrawer.test.tsx`) + `OpenApiImportPage.test.tsx` (Tabs assertions)

**Copy:**

```tsx
// EndpointDrawer.test.tsx ~64–91 — ConfigProvider motion:false + AntApp + drawerRoot()
function renderDrawer(…) { … ConfigProvider theme={{ token: { motion: false } }} … }
function drawerRoot() { return within(screen.getByRole('dialog')) }
```

```tsx
// OpenApiImportPage.test.tsx ~101 — assert Tabs by Chinese labels
it('renders Tabs 上传 / 粘贴 …', async () => { … })
```

```tsx
// EndpointDrawer.test.tsx JSON_ASSERT ~974–975 — already clicks MatchingRuleFields Body tab
await user.click(drawer.getByText('带断言'))
await user.click(drawer.getByRole('tab', { name: 'Body' }))
```

**Add helper:** `openStudioTab(user, drawer, '响应'|'故障'|'试匹配')` before delay/fault/script assertions.

**Host:** `vitest.config.ts` already `maxWorkers: 1`, `pool: 'threads'` — prefer `npm test -- src/components/EndpointDrawer.test.tsx`.

---

### 4. `MatchingRuleFields.tsx` — preserve compose contract

**Analog:** Phase 15 CONTEXT — polish without mapper rewrite.

**Contract for EndpointDrawer host:**
- Import `{ MatchingRuleFields, buildQueryRules, buildHeaderRules, buildBodyRule, bodyRuleToForm }` unchanged
- Pass `prefix={['responses', branchIndex]}` and `disabled={branch.isDefault}`
- Do not duplicate MatchingRuleFields under 响应

## Shared Patterns

| Concern | Pattern | Source |
|---------|---------|--------|
| Form dirty / close confirm | `formDirtyRef` + `modal.confirm` | EndpointDrawer ~481–505 |
| Chinese UI copy | Labels/alerts in Chinese | Entire drawer |
| Interactive testids | `data-testid` on panels/editors | response-body-mode-segmented; add try-match-panel |
| Fault override warning | `Alert` + `FAULT_ALERT_MESSAGE` | EndpointDrawer ~123–124, ~1124–1131 |
| Responsive stack | `isStacked` matchMedia &lt;768 | EndpointDrawer ~379–408, ~873–878 |
| Monaco in tests | Mock `@monaco-editor/react` | EndpointDrawer.test.tsx ~9–27 |

## Anti-Patterns (do not invent)

| Anti-pattern | Why | Do instead |
|--------------|-----|------------|
| New form library / TanStack Query | SUMMARY zero new deps | Keep Ant Form |
| Client-side match evaluate in shell | Pitfall 1 / Phase 18 | Static Empty |
| Rewrite `buildBodyRule` during IA | Pitfall 2 / D-06 | Compose only |
| Fifth studio tab for 接口 basics | Buries Matching | Compact strip ± Collapse above tabs |

## Planner Notes

- Prefer **one plan wave**: (1) Tabs split + sticky identity + TryMatchPanel, (2) Vitest update + STUDIO cases — MatchingRuleFields file untouched.
- Verification: MatchingRuleFields suite green **before** declaring STUDIO-02 done; EndpointDrawer suite green after tab-helper migration.
- Phase 18 will replace `TryMatchPanel` body only — keep testid and title phrase stable.
