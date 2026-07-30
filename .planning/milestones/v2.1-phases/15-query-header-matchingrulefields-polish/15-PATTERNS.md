# Phase 15: Query/Header MatchingRuleFields Polish - Pattern Map

**Mapped:** 2026-07-30
**Files analyzed:** 4 (modify/extend) + 2 do-not-touch
**Analogs found:** 4 / 4

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `mock-board-ui/src/matching/matchSummaries.ts` | utility | transform | same file — `summarizeBodyAssert` / `truncatePreview` | exact (extend in place) |
| `mock-board-ui/src/matching/matchSummaries.test.ts` | test | — | same file — Body `summarizeBodyAssert` describe | exact (extend in place) |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | component | transform | same file — Body assert `Form.List` rows (clear / summary / add) + existing `RuleListFields` | exact (extend in place) |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | test | — | same file — `describe('body assert UI')` + `renderMatching` harness | exact (extend in place) |

### Do not modify (D-08 / D-10)

| File | Reason |
|------|--------|
| `mock-board-ui/src/matching/matchingHelp.ts` | Help/tooltip ownership only; summary verbs live in `matchSummaries.ts` |
| `mock-board-ui/src/api/endpoints.ts` | No wire-type / API changes |

---

## Pattern Assignments

### `mock-board-ui/src/matching/matchSummaries.ts` (utility, transform)

**Analog:** `mock-board-ui/src/matching/matchSummaries.ts` — Body summarizer module (extend; do not fork)

**Imports / module shape** (lines 1–26):

```typescript
import type { JsonAssertOp } from '../api/endpoints'

const OP_VERB: Record<JsonAssertOp, string> = {
  EXISTS: '存在',
  NOT_EXISTS: '不存在',
  // …
}

const PREVIEW_MAX = 24

export function truncatePreview(value: string, max = PREVIEW_MAX): string {
  if (value.length <= max) {
    return value
  }
  return `${value.slice(0, max)}…`
}
```

**Core transform pattern** (lines 33–50 — `summarizeBodyAssert`): blank-path placeholder → trim identifier → locked verb map → value-needing ops quote preview except REGEX bare → empty value omits preview:

```typescript
export function summarizeBodyAssert(row: {
  path?: string
  op?: JsonAssertOp
  value?: string
}): string {
  if (!row.path?.trim()) {
    return '（请填写路径）'
  }
  const path = row.path.trim()
  const op = row.op ?? 'EXISTS'
  const verb = OP_VERB[op]
  if (needsAssertValueField(op) && row.value) {
    const preview =
      op === 'REGEX' ? truncatePreview(row.value) : `"${truncatePreview(row.value)}"`
    return `${path} ${verb} ${preview}`
  }
  return `${path} ${verb}`
}
```

**Phase 15 target** (mirror Body structure; Q/H verbs are **not** Select shortLabels):

```typescript
// Locked D-07 verbs — separate from matchingHelp shortLabel (精确 ≠ 精确值)
type NamedMatchRow = {
  name?: string
  type?: 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
  value?: string
}

function summarizeNamedMatchRule(scope: 'query' | 'header', row: NamedMatchRow): string {
  if (!row.name?.trim()) return '（请填写名称）'
  const prefix = `${scope}.${row.name.trim()}`
  const type = row.type ?? 'EXACT'
  switch (type) {
    case 'PRESENT':
      return `${prefix} 存在`
    case 'ABSENT':
      return `${prefix} 不存在`
    case 'REGEX':
      return row.value
        ? `${prefix} 正则 ${truncatePreview(row.value)}`
        : `${prefix} 正则`
    case 'EXACT':
    default:
      return row.value
        ? `${prefix} 精确 = "${truncatePreview(row.value)}"`
        : `${prefix} 精确`
  }
}

export const summarizeQueryRule = (row: NamedMatchRow) =>
  summarizeNamedMatchRule('query', row)
export const summarizeHeaderRule = (row: NamedMatchRow) =>
  summarizeNamedMatchRule('header', row)
```

**Reuse:** Keep exporting `truncatePreview` / `needsAssertValueField` / `summarizeBodyAssert` unchanged. Do **not** reuse Body `OP_VERB` (`等于`) for Q/H EXACT.

**Validation:** Pure functions only; no Form / DOM.

---

### `mock-board-ui/src/matching/matchSummaries.test.ts` (test)

**Analog:** same file — Body locked-string Vitest cases

**Imports / harness** (lines 1–2):

```typescript
import { describe, expect, it } from 'vitest'
import { summarizeBodyAssert, truncatePreview } from './matchSummaries'
```

**Core test pattern** (lines 4–53) — locked Chinese exemplars, blank placeholder, REGEX bare, empty-value omit, truncate 24:

```typescript
describe('summarizeBodyAssert (BODY-02 / D-06 / D-07)', () => {
  it('returns blank-path placeholder', () => {
    expect(summarizeBodyAssert({ path: '', op: 'EXISTS' })).toBe('（请填写路径）')
  })
  it('appends REGEX pattern without extra quotes', () => {
    expect(summarizeBodyAssert({ path: '$.name', op: 'REGEX', value: '^A' })).toBe(
      '$.name 正则 ^A',
    )
  })
  it('truncates long value previews at 24 chars', () => {
    const long = 'abcdefghijklmnopqrstuvwxyz'
    expect(truncatePreview(long)).toBe('abcdefghijklmnopqrstuvwx…')
  })
})
```

**Phase 15 add** (new describe; keep Body describe green):

```typescript
import { summarizeHeaderRule, summarizeQueryRule, truncatePreview } from './matchSummaries'

describe('summarizeQueryRule / summarizeHeaderRule (QH-03)', () => {
  it('EXACT exemplar', () => {
    expect(summarizeQueryRule({ name: 'id', type: 'EXACT', value: '42' })).toBe(
      'query.id 精确 = "42"',
    )
  })
  it('PRESENT header', () => {
    expect(summarizeHeaderRule({ name: 'Authorization', type: 'PRESENT' })).toBe(
      'header.Authorization 存在',
    )
  })
  it('REGEX bare pattern', () => {
    expect(summarizeQueryRule({ name: 'q', type: 'REGEX', value: '^A' })).toBe(
      'query.q 正则 ^A',
    )
  })
  it('blank name placeholder', () => {
    expect(summarizeQueryRule({ name: '', type: 'EXACT' })).toBe('（请填写名称）')
  })
})
```

---

### `mock-board-ui/src/components/MatchingRuleFields.tsx` (component, transform)

**Analog (primary):** same file — Body assert `Form.List` rows (~L400–538) for clear-on-op-change, under-row summary, preset `add({…})`  
**Analog (base):** same file — existing `RuleListFields` (~L120–224) for Form.List / Flex / `needsValueField` / Query+Header wrappers

#### Imports pattern (lines 1–34) — extend; add `Space` for quick-add

```typescript
import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import {
  Alert,
  Button,
  Flex,
  Form,
  Input,
  Segmented,
  Select,
  Tabs,
  Tooltip,
  Typography,
} from 'antd'
// …
import { needsAssertValueField, summarizeBodyAssert } from '../matching/matchSummaries'
```

**Phase 15 import delta:**

```typescript
import { Space /* …existing */ } from 'antd'
import {
  needsAssertValueField,
  summarizeBodyAssert,
  summarizeHeaderRule,
  summarizeQueryRule,
} from '../matching/matchSummaries'
```

#### Pattern A — Clear value when type no longer needs value (Body L449–456)

```typescript
onChange={(nextOp: JsonAssertOp) => {
  if (!needsAssertValueField(nextOp)) {
    setFieldValue(
      [...bodyAssertsPath, field.name, 'value'],
      undefined,
    )
  }
}}
```

**Apply to Q/H type `Select`:** pull `setFieldValue` from `shouldUpdate` render props (today Q/H only uses `getFieldValue` at L160):

```typescript
onChange={(nextType: QueryMatchType | HeaderMatchType) => {
  if (!needsValueField(nextType)) {
    setFieldValue([...listName, field.name, 'value'], undefined)
  }
}}
```

Keep exporting `needsValueField` (L107–109) unchanged.

#### Pattern B — Under-row Chinese summary via `shouldUpdate` (Body L408 + L503–527)

```typescript
<div key={field.key} style={{ marginBottom: 16 }}>
  <Flex gap={12} align="start">
    {/* fields… */}
  </Flex>
  <Form.Item
    noStyle
    shouldUpdate={(prev, cur) => {
      const prevRow =
        prev.responses?.[prefix[1] as number]?.bodyAsserts?.[field.name]
      const curRow =
        cur.responses?.[prefix[1] as number]?.bodyAsserts?.[field.name]
      return (
        prevRow?.path !== curRow?.path ||
        prevRow?.op !== curRow?.op ||
        prevRow?.value !== curRow?.value
      )
    }}
  >
    {({ getFieldValue }) => {
      const row = getFieldValue([...bodyAssertsPath, field.name]) as
        | { path?: string; op?: JsonAssertOp; value?: string }
        | undefined
      return (
        <Typography.Text type="secondary" style={{ display: 'block', marginTop: 8 }}>
          {summarizeBodyAssert(row ?? {})}
        </Typography.Text>
      )
    }}
  </Form.Item>
</div>
```

**Apply to Q/H:** wrap each `RuleListFields` row in outer `div` (`marginBottom: 16` / `qh-row-mb`); summarize with `listKey === 'headerRules' ? summarizeHeaderRule : summarizeQueryRule`; `shouldUpdate` must also watch `name` / `type` / `value` (today type-only watch at L154–158 is insufficient for summaries).

#### Pattern C — Value `required` when visible (Body L459–466)

```typescript
{showValue ? (
  <Form.Item
    {...field}
    name={[field.name, 'value']}
    label="值"
    rules={[
      { required: true, message: '请输入值' },
      // Body-only REGEX max:512 — do NOT copy to Q/H unless already present
    ]}
    style={{ flex: 1, marginBottom: 0 }}
  >
```

**Apply to Q/H:** add `rules={[{ required: true, message: '请输入值' }]}` on value Item when `needsValueField(type)`; drop `label="值"` (D-01); keep placeholders `期望值` / `正则表达式`; add matching `aria-label`.

#### Pattern D — Compact placeholders (mutate current `RuleListFields` L143–208)

**Current (replace):**

```typescript
<Flex key={field.key} gap={12} align="start" style={{ marginBottom: 12 }}>
  <Form.Item
    {...field}
    name={[field.name, 'name']}
    label={nameLabel}
    rules={[{ required: true, message: `请输入${nameLabel}` }]}
    style={{ flex: 1, marginBottom: 0 }}
  >
    <Input placeholder={nameLabel} disabled={disabled} />
  </Form.Item>
  // …
  <Button /* delete */ style={{ marginTop: 30 }} />
</Flex>
```

**Target:** no `label` on name/type/value; `Flex align="center"`; delete **without** `marginTop: 30`; type Select `placeholder="匹配方式"` optional; name Input `aria-label={nameLabel}`.

#### Pattern E — Quick-add via `Form.List` `add(partial)` (Body L530–538 + RESEARCH)

```typescript
onClick={() => add({ path: '', op: 'EXISTS' })}
```

**Apply above dashed「添加条件」** (UI-SPEC: `Space wrap`, `marginBottom: 8`, three small Buttons; keep `add()` for dashed):

```tsx
<Space wrap style={{ marginBottom: 8 }}>
  <Button
    size="small"
    disabled={disabled}
    data-testid={`${listKey}-quick-exact`}
    onClick={() => add({ type: 'EXACT' })}
  >
    精确
  </Button>
  <Button
    size="small"
    disabled={disabled}
    data-testid={`${listKey}-quick-present`}
    onClick={() => add({ type: 'PRESENT' })}
  >
    存在
  </Button>
  <Button
    size="small"
    disabled={disabled}
    data-testid={`${listKey}-quick-regex`}
    onClick={() => add({ type: 'REGEX' })}
  >
    正则
  </Button>
</Space>
<Button type="dashed" block icon={<PlusOutlined />} disabled={disabled} onClick={() => add()}>
  添加条件
</Button>
```

**testids:** `queryRules-quick-exact|present|regex`, `headerRules-quick-exact|present|regex`.

#### Pattern F — Empty-state / wrappers (L227–248) — copy only

```typescript
emptyText="未添加 Query 条件 — 点击「添加条件」"
// →
emptyText="未添加 Query 条件 — 使用上方快捷添加或「添加条件」"
// Header analogous
```

Helper `Typography.Paragraph` copy **unchanged**. Do not touch `MatchingRulesHelp` / tab shell.

#### Pattern G — Mappers stay put (L598–628) — do not change behavior

```typescript
value: needsValueField(row.type) ? row.value : undefined,
```

Client `required` is Form-level only (D-10).

---

### `mock-board-ui/src/components/MatchingRuleFields.test.tsx` (test)

**Analog:** same file — `renderMatching` + `describe('body assert UI')`

**Harness** (lines 14–34):

```typescript
afterEach(() => {
  cleanup()
})

function renderMatching(disabled = false, initial?: Record<string, unknown>) {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <Form initialValues={{ responses: [{ id: 'b1', ...initial }] }}>
          <MatchingRuleFields prefix={['responses', 0]} disabled={disabled} />
        </Form>
      </AntApp>
    </ConfigProvider>,
  )
}
```

**Body interactive patterns to mirror** (lines 231–257):

```typescript
it('body assert: select 路径断言, add row, see Chinese summary', async () => {
  // …
  await user.type(pathInput, '$.items')
  expect(await screen.findByText('$.items 存在')).toBeInTheDocument()
})

it('body assert: value hidden for EXISTS and shown for EQ', async () => {
  renderMatching(false, {
    bodyTier: 'path_assert',
    bodyAsserts: [{ path: '$.a', op: 'EXISTS' }],
  })
  // …
  expect(screen.queryByLabelText('值')).not.toBeInTheDocument()
})
```

**Phase 15 RTL deltas (pitfall: labels removed):**

- Prefer `getByPlaceholderText('参数名'|'期望值'|'正则表达式')` / `getByTestId('queryRules-quick-…')` over `getByLabelText` for Q/H compact rows.
- Seed via `renderMatching(false, { queryRules: [{ name: 'id', type: 'EXACT', value: '42' }] })` then `findByText('query.id 精确 = "42"')`.
- Quick-add: click `getByTestId('queryRules-quick-present')` — avoid `getByRole('button', { name: '存在' })` colliding with Select shortLabel.
- Clear-on-type: seed EXACT with value → change type to 存在 → assert value input gone / previous display value cleared.
- Keep existing help / Body / tooltip describes green.

---

## Shared Patterns

### Form.List row chrome (Ant Design 6)

**Source:** `MatchingRuleFields.tsx` Body assert + `RuleListFields`  
**Apply to:** Query/Header `RuleListFields` only

- `Form.List` + `Flex gap={12}` + conditional value field
- Outer wrapper `div` + under-row `Typography.Text type="secondary"`
- `Form.Item noStyle shouldUpdate` for type-driven UI and live summary
- Delete: `Button type="text" danger` + `aria-label="删除条件"`

### Clear stale value on type/op change

**Source:** Body assert `Select.onChange` L449–456  
**Apply to:** Q/H type Select when `!needsValueField(next)`

### Summary ownership split

**Source:** Phase 14 D-08 / `matchSummaries.ts` vs `matchingHelp.ts`  
**Apply to:** All Q/H summary strings

- Summaries → `matchSummaries.ts` only
- Select shortLabels / Collapse → `matchingHelp.ts` (no edits this phase)
- Verb mismatch is intentional: Select `精确值`, summary `精确`

### Vitest + RTL harness

**Source:** `MatchingRuleFields.test.tsx`  
**Apply to:** QH-01..03 component tests

- `ConfigProvider` `motion: false`, `AntApp`, Form `responses[0]` prefix
- `userEvent.setup()`, `cleanup` in `afterEach`
- Focused run: `npx vitest run src/matching/matchSummaries.test.ts src/components/MatchingRuleFields.test.tsx -x`
- Keep `vitest.config.ts` `pool: 'threads'`, `maxWorkers: 1`

### XSS-safe summary render

**Source:** Body summary L522–524  
**Apply to:** Q/H summary line

- React text children only — no `dangerouslySetInnerHTML`
- Truncate via `truncatePreview`

---

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| — | — | — | All four phase files have exact in-repo analogs (Body row polish + existing RuleListFields). No greenfield modules. |

---

## Metadata

**Analog search scope:** `mock-board-ui/src/components/MatchingRuleFields.tsx`, `mock-board-ui/src/matching/matchSummaries.ts(.test.ts)`, `MatchingRuleFields.test.tsx`, Phase 14 PATTERNS/CONTEXT  
**Files scanned:** 6 primary (+ 14-PATTERNS.md format reference)  
**Pattern extraction date:** 2026-07-30

## PATTERN MAPPING COMPLETE
