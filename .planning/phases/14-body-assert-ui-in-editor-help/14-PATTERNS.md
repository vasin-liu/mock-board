# Phase 14: Body Assert UI + In-Editor Help - Pattern Map

**Mapped:** 2026-07-30
**Files analyzed:** 11 (10 create/modify + 1 read-only SoT)
**Analogs found:** 9 / 11

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `mock-board-ui/src/api/endpoints.ts` | model | transform | `mock-board-ui/src/api/endpoints.ts` | exact (extend in place) |
| `mock-board-ui/src/matching/matchSummaries.ts` | utility | transform | `mock-board-ui/src/components/MatchingRuleFields.tsx` (`buildBodyRule`, `needsValueField`) | role-match |
| `mock-board-ui/src/matching/matchingHelp.ts` | utility | transform | `mock-board-ui/src/components/EndpointDrawer.tsx` (fault help constants) + `ScriptApiCheatSheet.tsx` (content structure) | partial |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | component | transform | `mock-board-ui/src/components/MatchingRuleFields.tsx` (`RuleListFields`, `BodyRuleFields`) | exact (extend in place) |
| `mock-board-ui/src/components/MatchingRulesHelp.tsx` | component | request-response | `mock-board-ui/src/components/ScriptApiCheatSheet.tsx` | exact |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | component | CRUD | `mock-board-ui/src/components/EndpointDrawer.tsx` (`branchToForm`, `buildBranchPayload`) | exact (extend in place) |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | test | — | `mock-board-ui/src/components/EndpointDrawer.test.tsx` | role-match |
| `mock-board-ui/src/matching/matchSummaries.test.ts` | test | — | `mock-board-ui/src/components/ResponseBodyEditor.test.tsx` (isolated unit) | partial |
| `mock-board-ui/src/matching/matchingHelp.test.ts` | test | — | `mock-board-ui/src/matching/matchingHelp.ts` (enum key sync — new pattern) | no analog |
| `mock-board-ui/src/components/EndpointDrawer.test.tsx` | test | — | `mock-board-ui/src/components/EndpointDrawer.test.tsx` (`buildBranchPayload` save tests) | exact (extend in place) |
| `src/test/java/.../BodyMatcherTest.java` | test (read-only SoT) | — | — | reference only |

---

## Pattern Assignments

### `mock-board-ui/src/api/endpoints.ts` (model, transform)

**Analog:** `mock-board-ui/src/api/endpoints.ts` (extend existing match-rule types)

**Imports pattern** (lines 1–5):

```typescript
export type PathType = 'EXACT' | 'PARAM' | 'WILDCARD' | 'REGEX'

export type QueryMatchType = 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
export type HeaderMatchType = 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
export type BodyMatchType = 'JSON_EQUAL' | 'JSON_SUBSET' | 'JSON_PATH' | 'CONTAINS' | 'REGEX'
```

**Core type pattern** (lines 19–23 — extend `BodyMatchType` + add assert types):

```typescript
export type BodyRule = {
  type: BodyMatchType
  value?: string | null
  semanticMode?: 'EQUAL' | 'SUBSET' | null
}
```

**Phase 14 target shape** (align with `BodyRuleJsonAssertSerdeTest.java` + Phase 13 wire):

```typescript
export type JsonAssertOp =
  | 'EXISTS' | 'NOT_EXISTS' | 'EMPTY' | 'NOT_EMPTY' | 'EQ' | 'CONTAINS' | 'REGEX'

export type BodyAssert = {
  path: string
  op: JsonAssertOp
  value?: string
}

// BodyMatchType: add 'JSON_ASSERT'
// BodyRule: add asserts?: BodyAssert[]
```

**Error handling pattern** (lines 107–115 — unchanged; ASSERT_VALIDATION uses toast only in Phase 14):

```typescript
async function parseProblemDetail(
  res: Response,
): Promise<{ detail?: string; branchId?: string }> {
  try {
    const body = (await res.json()) as ProblemDetail
    return { detail: body.detail ?? body.title, branchId: body.branchId }
  } catch {
    return {}
  }
}
```

---

### `mock-board-ui/src/matching/matchSummaries.ts` (utility, transform)

**Analog:** `mock-board-ui/src/components/MatchingRuleFields.tsx` — pure mapper functions (`needsValueField`, `buildBodyRule`)

**Imports pattern** (from analog lines 1–3, 31–33):

```typescript
import type { BodyMatchType, HeaderMatchType, QueryMatchType } from '../api/endpoints'

export function needsValueField(type?: QueryMatchType | HeaderMatchType) {
  return type !== 'PRESENT' && type !== 'ABSENT'
}
```

**Core transform pattern** (analog lines 309–324 — mirror filter/map/strip-unused-fields):

```typescript
export function buildBodyRule(
  mode?: BodyMode | '',
  value?: string,
): import('../api/endpoints').BodyRule | undefined {
  if (!mode) {
    return undefined
  }
  if (mode === 'EMPTY_BODY') {
    return { type: 'JSON_EQUAL' as BodyMatchType, value: null, semanticMode: null }
  }
  const apiType = mode as BodyMatchType
  if (mode === 'JSON_SUBSET') {
    return { type: apiType, value, semanticMode: 'SUBSET' }
  }
  return { type: apiType, value, semanticMode: null }
}
```

**New module pattern** — export pure `summarizeBodyAssert(row)` + `truncatePreview(value, max)`; import `JsonAssertOp` from `../api/endpoints` and `needsAssertValueField` from `../components/MatchingRuleFields` (or co-locate helper in summaries to avoid circular import — planner discretion). Locked verb map per D-06; blank path → `（请填写路径）`.

**Validation** — no thrown errors; incomplete rows return muted placeholder string (D-07).

---

### `mock-board-ui/src/matching/matchingHelp.ts` (utility, transform)

**Analog:** `mock-board-ui/src/components/EndpointDrawer.tsx` (static help string constants) + `ScriptApiCheatSheet.tsx` (subsection structure)

**Help constant pattern** (EndpointDrawer.tsx lines 629–638):

```typescript
const HELP_NONE = '不注入扩展故障；响应按下方状态码与 Body 正常返回（可叠加延迟）。'
const HELP_TIMEOUT_CLOSE =
  '等待「响应延迟」后关闭已建立的连接，不返回完整 HTTP 响应。须配置延迟。'
const HELP_CONNECTION_RESET =
  '尽快（可叠加延迟）以 TCP RST 断开；客户端通常看到 Connection reset。与「超时 → 断连」不同：RST 为连接重置，断连为延迟后正常关闭。'
```

**Content subsection pattern** (ScriptApiCheatSheet.tsx lines 17–42):

```tsx
<div style={{ fontSize: 13, padding: '0 4px' }}>
  <Paragraph strong style={{ marginBottom: 4 }}>
    request 对象
  </Paragraph>
  <Text code>request.method</Text>
  ...
</div>
```

**Core export shape** (D-11):

```typescript
export type HelpEntry = {
  shortLabel?: string
  definition: string
  positive: string
  negative: string
}

export const JSON_ASSERT_OP_HELP: Record<JsonAssertOp, HelpEntry> = { ... }
export function getQueryTabHelp(): React.ReactNode | string  // or structured sections
export function getHeaderTabHelp(): ...
export function getBodyTabHelp(): ...
export function formatTooltipTitle(entry: HelpEntry): string  // multiline: definition + ✓ + ✗
```

**Semantics SoT** — author copy from `BodyMatcherTest.java` (read-only), e.g. EXISTS vs JSON_PATH split (lines 112–117, 210–217):

```java
void jsonAssertExistsMatchesEmptyObjectArrayStringButNotNull() {
    assertThat(matchAssert("{\"a\":{}}", exists("$.a"))).isTrue();
    assertThat(matchAssert("{\"a\":[]}", exists("$.a"))).isTrue();
    assertThat(matchAssert("{\"a\":\"\"}", exists("$.a"))).isTrue();
    assertThat(matchAssert("{\"a\":null}", exists("$.a"))).isFalse();
}
```

Wire EQ example from `BodyRuleJsonAssertSerdeTest.java` (lines 27–28, 41–42): `"value": "\"u1\""`.

---

### `mock-board-ui/src/components/MatchingRuleFields.tsx` (component, transform)

**Analog:** self — extend `RuleListFields` + `BodyRuleFields` + exported mappers

**Imports pattern** (lines 1–3):

```typescript
import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import { Button, Flex, Form, Input, Select, Tabs, Typography } from 'antd'
import type { BodyMatchType, HeaderMatchType, QueryMatchType } from '../api/endpoints'
```

**Type-driven value visibility** (lines 31–33, 76–111 — copy for assert rows):

```typescript
export function needsValueField(type?: QueryMatchType | HeaderMatchType) {
  return type !== 'PRESENT' && type !== 'ABSENT'
}

// Inside RuleListFields — shouldUpdate re-renders value field on type change:
<Form.Item
  noStyle
  shouldUpdate={(prev, cur) => {
    const prevRow = prev.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
    const curRow = cur.responses?.[prefix[1] as number]?.[listKey]?.[field.name]
    return prevRow?.type !== curRow?.type
  }}
>
  {({ getFieldValue }) => {
    const type = getFieldValue([...listName, field.name, 'type']) as QueryMatchType | undefined
    return (
      <>
        <Form.Item ... name={[field.name, 'type']} ...>
          <Select options={QUERY_TYPE_OPTIONS} disabled={disabled} />
        </Form.Item>
        {needsValueField(type) ? (
          <Form.Item ... name={[field.name, 'value']} label="值" ...>
            <Input placeholder={type === 'REGEX' ? '正则表达式' : '期望值'} />
          </Form.Item>
        ) : null}
      </>
    )
  }}
</Form.Item>
```

**Form.List row chrome** (lines 59–135 — assert list mirrors this):

```typescript
<Form.List name={listName}>
  {(fields, { add, remove }) => (
    <>
      {fields.length === 0 ? (
        <Typography.Text type="secondary">{emptyText}</Typography.Text>
      ) : null}
      {fields.map((field) => (
        <Flex key={field.key} gap={12} align="start" style={{ marginBottom: 12 }}>
          ...
          <Button type="text" danger icon={<DeleteOutlined />} aria-label="删除条件" ... style={{ marginTop: 30 }} />
        </Flex>
      ))}
      <Button type="dashed" block icon={<PlusOutlined />} onClick={() => add()}>添加条件</Button>
    </>
  )}
</Form.List>
```

**Body tier Segmented analog** — use `EndpointDrawer.tsx` response-body Segmented (lines 1271–1284):

```tsx
<Form.Item name={['responses', branchIndex, 'responseBodyMode']} label="响应体类型" ...>
  <Segmented
    data-testid="response-body-mode-segmented"
    aria-label="响应体类型"
    options={[
      { label: '静态', value: 'static' },
      { label: '模板', value: 'template' },
      { label: '脚本', value: 'script' },
    ]}
  />
</Form.Item>
```

Phase 14: `body-tier-segmented`, options `整段 Body` / `路径断言`, `value={undefined}` when `bodyTier === ''`.

**Legacy convert Alert** — `EndpointDrawer.tsx` info Alert with action button (lines 743–754):

```tsx
<Alert
  type="error"
  showIcon
  style={{ marginBottom: 16 }}
  message="配置已被他人修改，请重新加载后再保存"
  action={
    <Button size="small" onClick={() => void handleReload()}>重新加载</Button>
  }
/>
```

UI-SPEC: `type="info"`, message `(旧) 路径非空`, primary button `转换为路径断言`.

**Mapper load/save** (lines 326–340 — extend for `JSON_ASSERT`):

```typescript
export function bodyRuleToForm(bodyRule?: import('../api/endpoints').BodyRule | null): {
  bodyMode?: BodyMode | ''
  bodyValue?: string
} {
  if (!bodyRule) {
    return { bodyMode: '', bodyValue: undefined }
  }
  if (bodyRule.value === null && bodyRule.type === 'JSON_EQUAL') {
    return { bodyMode: 'EMPTY_BODY' }
  }
  if (bodyRule.semanticMode === 'SUBSET') {
    return { bodyMode: 'JSON_SUBSET', bodyValue: bodyRule.value ?? undefined }
  }
  return { bodyMode: bodyRule.type as BodyMode, bodyValue: bodyRule.value ?? undefined }
}
```

Extend signatures: `buildBodyRule(bodyTier, bodyMode, bodyValue, bodyAsserts)`; `bodyRuleToForm` returns `{ bodyTier, bodyMode, bodyValue, bodyAsserts }`. On tier switch clear opposing fields (D-02).

**Collapse help** — top of each tab before section helper; import from `matchingHelp.ts` or optional `MatchingRulesHelp.tsx`.

---

### `mock-board-ui/src/components/MatchingRulesHelp.tsx` (component, request-response) — OPTIONAL

**Analog:** `mock-board-ui/src/components/ScriptApiCheatSheet.tsx`

**Imports pattern** (lines 1–3):

```typescript
import { Collapse, Typography } from 'antd'

const { Text, Paragraph } = Typography
```

**Core Collapse pattern** (lines 7–12):

```tsx
<div data-testid="script-api-cheat-sheet">
  <Collapse
    ghost
    size="small"
    style={{ marginBottom: 8 }}
    items={[
      {
        key: 'script-api',
        label: '脚本 API 速查',
        children: ( ... ),
      },
    ]}
  />
</div>
```

Phase 14: label `匹配规则说明`; `data-testid` per tab (`matching-rules-help-query` | `-header` | `-body`); **default collapsed** (no `defaultActiveKey`); children from `matchingHelp.ts`.

---

### `mock-board-ui/src/components/EndpointDrawer.tsx` (component, CRUD)

**Analog:** self — `BranchFormValues`, `branchToForm`, `buildBranchPayload`, `createDefaultBranch`

**BranchFormValues pattern** (lines 66–85 — add `bodyTier`, `bodyAsserts`):

```typescript
type BranchFormValues = {
  id: string
  ...
  bodyMode?: BodyMode | ''
  bodyValue?: string
  responseBodyMode?: ResponseBodyMode
  ...
}
```

**Load mapping** (lines 259–280):

```typescript
function branchToForm(branch: ResponseBranch): BranchFormValues {
  const bodyForm = bodyRuleToForm(branch.bodyRule)
  return {
    ...
    bodyMode: bodyForm.bodyMode,
    bodyValue: bodyForm.bodyValue,
    responseBodyMode: branch.bodyMode ?? 'static',
    ...
  }
}
```

Extend: spread `bodyTier`, `bodyAsserts` from extended `bodyRuleToForm`. **Naming pitfall:** matching `bodyMode` ≠ response `responseBodyMode` / API `ResponseBranch.bodyMode` (lines 274–275, 314).

**Save mapping** (lines 301–329):

```typescript
function buildBranchPayload(branch: BranchFormValues): ResponseBranch {
  const payload: ResponseBranch = {
    ...
    bodyRule: buildBodyRule(branch.bodyMode, branch.bodyValue),
    ...
    bodyMode: branch.responseBodyMode ?? 'static',
    body: branch.body ?? '',
  }
  ...
  return payload
}
```

Change to: `buildBodyRule(branch.bodyTier, branch.bodyMode, branch.bodyValue, branch.bodyAsserts)`.

**Default branch init** (lines 215–228):

```typescript
function createDefaultBranch(): BranchFormValues {
  return {
    ...
    bodyMode: '',
    responseBodyMode: 'static',
  }
}
```

Add `bodyTier: ''`, `bodyAsserts: []`.

---

### `mock-board-ui/src/components/MatchingRuleFields.test.tsx` (test)

**Analog:** `mock-board-ui/src/components/EndpointDrawer.test.tsx`

**Test wrapper pattern** (lines 64–86):

```tsx
function renderDrawer(props = {}, onSaved = vi.fn()) {
  return {
    onSaved,
    onClose: props.onClose ?? vi.fn(),
    ...render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <AntApp>
          <EndpointDrawer mode="create" open ... />
        </AntApp>
      </ConfigProvider>,
    ),
  }
}
```

**Isolated MatchingRuleFields wrapper** (from RESEARCH):

```tsx
<ConfigProvider theme={{ token: { motion: false } }}>
  <AntApp>
    <Form initialValues={{ responses: [{ bodyTier: 'path_assert', bodyAsserts: [] }] }}>
      <MatchingRuleFields prefix={['responses', 0]} />
    </Form>
  </AntApp>
</ConfigProvider>
```

**Ant Design Select helper** (lines 640–655):

```typescript
async function selectFaultOption(user, optionLabel: string, comboboxName = '故障类型') {
  const select = screen.getByRole('combobox', { name: comboboxName })
  await user.click(select)
  await waitFor(() => {
    expect(document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)')).toBeTruthy()
  })
  const dropdown = document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)') as HTMLElement
  const option = within(dropdown).getByText(optionLabel)
  await user.click(option)
}
```

Reuse for op Select (`操作符`) and body tier Segmented clicks.

**Save payload assertion pattern** (lines 259–274):

```typescript
await waitFor(() => expect(createSpy).toHaveBeenCalled())
const payload = createSpy.mock.calls[0][0]
expect(payload.config.responses![0].bodyMode).toBe('template')
```

For mappers: import and unit-test `buildBodyRule` / `bodyRuleToForm` directly without full drawer when possible.

**Test cases to cover:** tier switch clears opposing fields; value hidden for EXISTS/NOT_EXISTS/EMPTY/NOT_EMPTY; JSON_PATH Alert + convert; Collapse expand; summaries visible; enum tooltips smoke.

---

### `mock-board-ui/src/matching/matchSummaries.test.ts` (test)

**Analog:** `mock-board-ui/src/components/ResponseBodyEditor.test.tsx` (minimal isolated unit)

**Structure pattern** (lines 1–6, 37–54):

```typescript
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import { afterEach, describe, expect, it, vi } from 'vitest'

describe('ResponseBodyEditor', () => {
  afterEach(() => { cleanup() })
  it('...', () => { expect(...).toBe(...) })
})
```

Pure fn tests need no RTL render — import `summarizeBodyAssert` and assert locked examples from D-06 (`$.items 为空`, `$.user.id 等于 "u1"`, blank path placeholder).

---

### `mock-board-ui/src/matching/matchingHelp.test.ts` (test)

**Analog:** none (enum key sync guard is new)

**Recommended pattern** (from RESEARCH — mirror Java enum completeness):

```typescript
const ALL_OPS = ['EXISTS', 'NOT_EXISTS', 'EMPTY', 'NOT_EMPTY', 'EQ', 'CONTAINS', 'REGEX'] as const

it('every JsonAssertOp has help entry (D-12)', () => {
  for (const op of ALL_OPS) {
    expect(JSON_ASSERT_OP_HELP[op]).toBeDefined()
    expect(JSON_ASSERT_OP_HELP[op].positive).toBeTruthy()
    expect(JSON_ASSERT_OP_HELP[op].negative).toBeTruthy()
  }
  expect(Object.keys(JSON_ASSERT_OP_HELP).sort()).toEqual([...ALL_OPS].sort())
})
```

Duplicate for `QueryMatchType` and `HeaderMatchType` entries.

---

### `mock-board-ui/src/components/EndpointDrawer.test.tsx` (test, extend)

**Analog:** self — `buildBranchPayload` integration tests (lines 259–274, 610–626)

**Extend with JSON_ASSERT fixture:**

```typescript
const editEndpointWithAssert: endpointsApi.Endpoint = {
  ...
  config: {
    responses: [{
      id: 'branch-1',
      ...
      bodyRule: {
        type: 'JSON_ASSERT',
        asserts: [{ path: '$.user.id', op: 'NOT_EMPTY' }],
      },
    }],
  },
}
```

Assert load shows path_assert tier; save round-trips `asserts[]` without `value`/`semanticMode`.

---

## Shared Patterns

### Form.List + conditional value field (Query/Header/Assert)

**Source:** `mock-board-ui/src/components/MatchingRuleFields.tsx` lines 31–33, 76–111  
**Apply to:** Assert row editor (D-04), existing Query/Header rows (unchanged structure + tooltips)

```typescript
export function needsValueField(type?: QueryMatchType | HeaderMatchType) {
  return type !== 'PRESENT' && type !== 'ABSENT'
}
// Phase 14: needsAssertValueField(op) => op === 'EQ' | 'CONTAINS' | 'REGEX'
```

On op change when value hidden: `form.setFieldValue([...prefix, 'bodyAsserts', index, 'value'], undefined)`.

### Collapse in-editor help chrome

**Source:** `mock-board-ui/src/components/ScriptApiCheatSheet.tsx` lines 7–12  
**Apply to:** Query/Header/Body tab tops (`MatchingRulesHelp` or inline)

```tsx
<Collapse ghost size="small" style={{ marginBottom: 8 }} items={[...]} />
```

### Segmented mode switch

**Source:** `mock-board-ui/src/components/EndpointDrawer.tsx` lines 1276–1284  
**Apply to:** Body tier `整段 Body` | `路径断言`

```tsx
<Segmented data-testid="..." aria-label="Body 匹配方式" options={[...]} />
```

### build*Rule / *RuleToForm mappers

**Source:** `mock-board-ui/src/components/MatchingRuleFields.tsx` lines 277–340  
**Apply to:** `buildBodyRule`, `bodyRuleToForm`, `buildQueryRules`, `buildHeaderRules`

Filter empty rows; strip `value` when type/op does not need it; return `undefined` when dimension unconfigured.

### Vitest + Ant Design test harness

**Source:** `mock-board-ui/src/components/EndpointDrawer.test.tsx` lines 73–74, 640–655  
**Apply to:** All new component tests

- `ConfigProvider theme={{ token: { motion: false } }}`
- Wrap interactive forms in `AntApp`
- Portal-safe Select: wait for `.ant-select-dropdown:not(.ant-select-dropdown-hidden)`

### Wire shape alignment (backend SoT)

**Source:** `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` lines 20–42  
**Apply to:** `endpoints.ts`, `buildBodyRule`, drawer save tests

```java
// JSON_ASSERT: value null, semanticMode null, asserts populated
assertThat(restored.type()).isEqualTo(BodyMatchType.JSON_ASSERT);
assertThat(restored.value()).isNull();
assertThat(restored.asserts().get(1).value()).isEqualTo("\"u1\"");
```

### Help semantics (engine op matrix)

**Source:** `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` lines 109–166  
**Apply to:** `matchingHelp.ts` only — do not duplicate in JSX

Critical callouts: REGEX find not full match; EMPTY only `[]`/`{}`/`""`; EXISTS true for empty collections; NOT_EMPTY ≈ legacy JSON_PATH non-empty; EXISTS ≠ JSON_PATH on `{}`/`[]`/`""`.

---

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `mock-board-ui/src/matching/matchingHelp.test.ts` | test | — | No existing enum-coverage test in frontend; use RESEARCH Pattern 5 template |
| `src/test/java/.../BodyMatcherTest.java` | test (read-only) | — | Backend SoT reference only — do not modify in Phase 14 |

---

## Metadata

**Analog search scope:** `mock-board-ui/src/components/`, `mock-board-ui/src/api/`, `src/test/java/com/mockboard/`  
**Files scanned:** ~15 primary + grep cross-refs  
**Pattern extraction date:** 2026-07-30

---

## PATTERN MAPPING COMPLETE

**Phase:** 14 - Body Assert UI + In-Editor Help  
**Files classified:** 11  
**Analogs found:** 9 / 11

### Coverage
- Files with exact analog: 5 (`endpoints.ts`, `MatchingRuleFields.tsx`, `EndpointDrawer.tsx`, `MatchingRulesHelp.tsx` → `ScriptApiCheatSheet`, `EndpointDrawer.test.tsx`)
- Files with role-match analog: 3 (`matchSummaries.ts`, `MatchingRuleFields.test.tsx`, `matchSummaries.test.ts`)
- Files with no analog: 2 (`matchingHelp.test.ts` enum sync; `BodyMatcherTest.java` read-only SoT)

### Key Patterns Identified
- Assert rows copy Query/Header `Form.List` + `shouldUpdate` + `needsValueField` gating; add `needsAssertValueField` for JSON_ASSERT ops
- Body tier uses `Segmented` like response `responseBodyMode`; separate `bodyTier` from whole-body `bodyMode` to avoid `JSON_ASSERT` in inner Select
- Collapse「匹配规则说明」mirrors `ScriptApiCheatSheet` ghost/small chrome; all copy in `matchingHelp.ts`
- `buildBodyRule` / `bodyRuleToForm` / `branchToForm` / `buildBranchPayload` extend existing mapper pipeline; wire shape matches `BodyRuleJsonAssertSerdeTest`
- Vitest uses `ConfigProvider` motion-off + portal-safe Select helper from `EndpointDrawer.test.tsx`

### File Created
`D:\Work\99_Code\01_Java\mock-board\.planning\phases\14-body-assert-ui-in-editor-help\14-PATTERNS.md`

### Ready for Planning
Pattern mapping complete. Planner can now reference analog patterns in PLAN.md files.
