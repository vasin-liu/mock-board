# Phase 24: Matching Studio + Try-match Multipart - Pattern Map

**Mapped:** 2026-08-10
**Files analyzed:** 16 (15 create/modify + 1 read-only SoT / verify)
**Analogs found:** 16 / 16

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `mock-board-ui/src/api/endpoints.ts` | model | transform | same file (`JsonAssertOp` / `BodyAssert` / `BodyRule`) | exact (extend in place) |
| `mock-board-ui/src/matching/matchingHelp.ts` | utility | transform | same file `JSON_ASSERT_OP_HELP` + `getBodyTabHelp()` | exact (clone + rewrite) |
| `mock-board-ui/src/matching/matchSummaries.ts` | utility | transform | same file `summarizeQueryRule` / `summarizeBodyAssert` | exact (add sibling) |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | component | transform | same file Phase 14 `bodyTier` + Phase 15 `RuleListFields` | exact (extend in place) |
| `mock-board-ui/src/api/tryMatch.ts` | model | request-response | same file `TryMatchSample` | exact (additive `parts`) |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | component | request-response | same file Body `TextArea` + `KvList` + `liveDisableReason` | exact (extend in place) |
| `src/main/java/.../dto/TryMatchRequest.java` | model | request-response | same file `Sample` + Phase 23 `MultipartPartView` shape | exact (additive) |
| `src/main/java/.../TryMatchService.java` | service | transform | same file `toBodySnapshot` + `BodySnapshot` 6-arg ctor | exact (parts branch) |
| `src/main/java/.../TryMatchLiveSender.java` | service | request-response | same file string `spec.body` + `MultipartDispatchIT` MultiValueMap | role-match |
| `mock-board-ui/src/matching/matchingHelp.test.ts` | test | — | same file enum-sync for `JSON_ASSERT_OP_HELP` | exact |
| `mock-board-ui/src/matching/matchSummaries.test.ts` | test | — | same file Q/H + assert summary cases | exact |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | test | — | same file `buildBodyRule` / `bodyRuleToForm` JSON_ASSERT | exact |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | test | — | same file evaluate/live Vitest | exact |
| `src/test/java/.../TryMatchServiceTest.java` | test | transform | same file evaluate fixtures + `BodyMatcherTest` multipart | role-match |
| `src/test/java/.../TryMatchLiveSenderTest.java` | test | request-response | same file + `MultipartDispatchIT` form body | role-match |
| `EndpointDrawer.tsx` | component | CRUD | same file `branchToForm` / `buildBranchPayload` | verify-only (may need `multipartFields` pass-through) |

**Read-only SoT (do not expand ops):** `MultipartFieldOp.java`, `BodyMatcher.java` / `BodyMatcherTest.java`, `RequestBodyReader.BodySnapshot`, `AttributionBuilder` multipart summary (Chinese Studio verbs differ — English Attribution stays).

**Leave untouched (Phase 25 / out of scope):** `CallLogsPage`, NearMissSection extract, `MultipartFieldOp` enum expansion, mime4j / raw MIME parse.

---

## Pattern Assignments

### `mock-board-ui/src/api/endpoints.ts` (model, transform)

**Analog:** same file — Phase 14 additive assert types (extend in place)

**Current lag** (lines 5–46) — TS omits `MULTIPART_FIELDS` / field rules:

```typescript
export type BodyMatchType =
  | 'JSON_EQUAL'
  | 'JSON_SUBSET'
  | 'JSON_PATH'
  | 'JSON_ASSERT'
  | 'CONTAINS'
  | 'REGEX'

export type JsonAssertOp =
  | 'EXISTS'
  | 'NOT_EXISTS'
  | 'EMPTY'
  | 'NOT_EMPTY'
  | 'EQ'
  | 'CONTAINS'
  | 'REGEX'

export type BodyAssert = {
  path: string
  op: JsonAssertOp
  value?: string
}

export type BodyRule = {
  type: BodyMatchType
  value?: string | null
  semanticMode?: 'EQUAL' | 'SUBSET' | null
  asserts?: BodyAssert[]
  assertGroups?: BodyAssert[][]
}
```

**Phase 24 target** (mirror Java `MockConfig.MultipartFieldRule` + `MultipartFieldOp`):

```typescript
export type MultipartFieldOp = 'PRESENT' | 'EQUALS' | 'CONTAINS' | 'FILENAME_EQUALS'

export type MultipartFieldRule = {
  name: string
  op: MultipartFieldOp
  value?: string
}

// BodyMatchType: add 'MULTIPART_FIELDS'
// BodyRule: add multipartFields?: MultipartFieldRule[]
```

**Java SoT** (`MockConfig.java` lines 259–275):

```java
public record BodyRule(
        BodyMatchType type,
        @Size(max = 1_048_576) String value,
        JsonSemanticMode semanticMode,
        List<BodyAssert> asserts,
        List<List<BodyAssert>> assertGroups,
        List<MultipartFieldRule> multipartFields) {}

public record MultipartFieldRule(String name, MultipartFieldOp op, String value) {}
```

**Copy for planner:** Additive only — never require `multipartFields` on non-multipart types. Ops list must stay 1:1 with `MultipartFieldOp` (no `FILENAME_CONTAINS`).

---

### `mock-board-ui/src/matching/matchingHelp.ts` (utility, transform)

**Analog:** same file — `JSON_ASSERT_OP_HELP` + `getBodyTabHelp()` multipart section

**HelpEntry + tooltip format** (lines 4–14):

```typescript
export type HelpEntry = {
  shortLabel?: string
  definition: string
  positive: string
  negative: string
}

export function formatTooltipTitle(entry: HelpEntry): string {
  return `${entry.definition}\n✓ ${entry.positive}\n✗ ${entry.negative}`
}
```

**Clone pattern — `JSON_ASSERT_OP_HELP`** (lines 16–28 excerpt):

```typescript
export const JSON_ASSERT_OP_HELP: Record<JsonAssertOp, HelpEntry> = {
  EXISTS: {
    shortLabel: '存在',
    definition:
      '路径存在且值不为 JSON null；空对象、空数组、空字符串仍算存在。',
    positive: '{"a":{}} / {"a":[]} / {"a":""} 命中',
    negative: '路径缺失或 {"a":null} 不命中',
  },
  // ...
}
```

**Landmine to kill** (lines 178–181):

```typescript
    section('multipart 与限制', [
      'multipart 请求不支持 Body 匹配。',
      '最多 8 个 OR 组，全部组合计最多 32 条断言；REGEX 断言值最长 512 字符（与后台校验一致）。',
    ]),
```

**Phase 24 target:**

```typescript
export const MULTIPART_FIELD_OP_HELP: Record<MultipartFieldOp, HelpEntry> = {
  PRESENT: {
    shortLabel: '存在',
    definition: '部件名存在即可（文本或文件部件均算）',
    positive: '…', // from BodyMatcherTest
    negative: '…',
  },
  EQUALS: { shortLabel: '等于', /* text-only exact */ },
  CONTAINS: { shortLabel: '包含', /* text substring; NOT raw MIME */ },
  FILENAME_EQUALS: { shortLabel: '文件名等于', /* file submittedFilename */ },
}
```

Rewrite `getBodyTabHelp()`: three tiers (整段 / 路径断言 / Multipart 字段); AND + first-part-wins; caps **32** parts / **64KiB** / total ≤ body max (`application.yml`); soft-miss on overflow; no binary equality; remove all `不支持 Body 匹配`. Retain OR-assert / JSON_PATH / REGEX topics for path_assert/whole.

**UI-SPEC tooltip callouts (locked intent):**

| Op | Callout |
|----|---------|
| PRESENT | 文本或文件均算 |
| EQUALS | 仅文本 `textValue`；文件不命中 |
| CONTAINS | 仅文本子串；禁止整段 MIME CONTAINS |
| FILENAME_EQUALS | 仅文件 `submittedFilename`；文本不命中 |

---

### `mock-board-ui/src/matching/matchSummaries.ts` (utility, transform)

**Analog:** `summarizeQueryRule` / `summarizeBodyAssert` + `truncatePreview`

**Assert summary pattern** (lines 24–58):

```typescript
export function needsAssertValueField(op?: JsonAssertOp): boolean {
  return op === 'EQ' || op === 'CONTAINS' || op === 'REGEX'
}

export function truncatePreview(value: string, max = PREVIEW_MAX): string {
  if (value.length <= max) {
    return value
  }
  return `${value.slice(0, max)}…`
}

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

**Query prefix pattern** (lines 86–111) — Studio Chinese, not Attribution English:

```typescript
function summarizeNamedMatchRule(scope: 'query' | 'header', row: NamedMatchRow): string {
  if (!row.name?.trim()) {
    return '（请填写名称）'
  }
  const prefix = `${scope}.${row.name.trim()}`
  // PRESENT → `${prefix} 存在`
  // EXACT + value → `${prefix} 精确 = "${truncatePreview(...)}"`
}
```

**Phase 24 `summarizeMultipartField` (UI-SPEC locked):**

| Condition | Summary |
|-----------|---------|
| blank name | `（请填写字段名）` |
| PRESENT | `multipart.{name} 存在` |
| EQUALS + value | `multipart.{name} 等于 "{preview}"` |
| CONTAINS + value | `multipart.{name} 包含 "{preview}"` |
| FILENAME_EQUALS + value | `multipart.{name} 文件名等于 "{preview}"` |
| value ops, empty value | verb only (no quotes) |

**Contrast — Attribution stays English** (`AttributionBuilder.java` 214–223) — do not copy into Studio:

```java
if (bodyRule.type() == BodyMatchType.MULTIPART_FIELDS) {
    // ...
    return "body multipart " + parts; // name + OP.name() && …
}
```

Export `needsMultipartValueField(op)` here or from `MatchingRuleFields` (same PRESENT-hides-value pattern as `needsValueField`).

---

### `mock-board-ui/src/components/MatchingRuleFields.tsx` (component, transform)

**Analogs:**
1. Phase 14 body tier exclusivity (`BodyTier`, `onTierChange`, `buildBodyRule` / `bodyRuleToForm`)
2. Phase 15 compact Q/H rows (`RuleListFields` Flex + summary)
3. `JSON_ASSERT_OP_HELP` → `ASSERT_OP_OPTIONS` via `optionsFromHelp`

**BodyTier today** (line 53) — extend:

```typescript
export type BodyTier = '' | 'whole' | 'path_assert'
// → '' | 'whole' | 'path_assert' | 'multipart'
```

**optionsFromHelp + ASSERT_OP_OPTIONS** (lines 74–113) — clone for multipart:

```typescript
function optionsFromHelp<T extends string>(
  order: T[],
  help: Record<T, HelpEntry>,
): HelpSelectOption<T>[] {
  return order.map((value) => {
    const entry = help[value]
    return {
      value,
      label: entry.shortLabel ?? value,
      title: formatTooltipTitle(entry),
    }
  })
}

export const ASSERT_OP_OPTIONS = optionsFromHelp(ASSERT_OP_ORDER, JSON_ASSERT_OP_HELP)
// ADD: MULTIPART_FIELD_OP_OPTIONS = optionsFromHelp(MULTIPART_OP_ORDER, MULTIPART_FIELD_OP_HELP)
```

**Tier exclusivity landmine** (lines 392–407) — today does not clear multipart; extend clear + switch:

```typescript
  const clearBodyCondition = () => {
    form.setFieldValue(bodyTierPath, '')
    form.setFieldValue(bodyModePath, '')
    form.setFieldValue(bodyValuePath, undefined)
    form.setFieldValue(bodyAssertGroupsPath, [])
    // ADD: clear multipartFields
  }

  const onTierChange = (next: BodyTier) => {
    form.setFieldValue(bodyTierPath, next)
    if (next === 'whole') {
      form.setFieldValue(bodyAssertGroupsPath, [])
      // ADD: clear multipartFields
    } else if (next === 'path_assert') {
      form.setFieldValue(bodyModePath, '')
      form.setFieldValue(bodyValuePath, undefined)
      // ADD: clear multipartFields
    }
    // ADD: else if next === 'multipart' → clear whole + assert groups
  }
```

**Stale intro** (line 422) — replace per UI-SPEC:

```tsx
未配置 Body 条件时不按 Body 过滤；multipart 请求不支持 Body 匹配
// → 未配置 Body 条件时不按 Body 过滤；Multipart 字段规则按部件名匹配（非整段原文）
```

**Segmented** (lines 426–433) — add third option `Multipart 字段` / `multipart`; keep `data-testid="body-tier-segmented"`.

**Compact row chrome (Phase 15) — preferred over assert labeled rows** (lines 186–297):

```tsx
<div key={field.key} style={{ marginBottom: 16 }}>
  <Flex gap={12} align="center">
    <Form.Item ... name={[field.name, 'name']} style={{ flex: 1, marginBottom: 0 }}>
      <Input placeholder={nameLabel} aria-label={nameLabel} />
    </Form.Item>
    {/* type Select width 140; value gated by needsValueField; delete NO marginTop:30 */}
  </Flex>
  <Typography.Text type="secondary" style={{ display: 'block', marginTop: 8 }}>
    {summary}
  </Typography.Text>
</div>
```

**Multipart list:** `Form.List` name `multipartFields`; `data-testid="body-multipart-fields"`; dashed「添加字段」`data-testid="body-multipart-add"`; default row `{ name: '', op: 'PRESENT' }`; optional AND one-liner under Segmented.

**Mapper — `buildBodyRule` / `bodyRuleToForm`** (lines 876–949) — add multipart branch mirroring JSON_ASSERT exclusivity:

```typescript
export function buildBodyRule(
  bodyTier?: BodyTier | null,
  bodyMode?: BodyMode | '',
  bodyValue?: string,
  bodyAssertGroups?: Array<Array<AssertRowForm>>,
  // ADD: multipartFields?: MultipartFieldRowForm[],
): BodyRule | undefined {
  if (!bodyTier) return undefined
  if (bodyTier === 'path_assert') {
    // existing JSON_ASSERT normalize…
  }
  // ADD: if bodyTier === 'multipart' → { type: 'MULTIPART_FIELDS', multipartFields }
  // whole tier — never emit JSON_ASSERT / MULTIPART_FIELDS
}
```

```typescript
  if (bodyRule.type === 'JSON_ASSERT') {
    return { bodyTier: 'path_assert', /* … */ }
  }
  // ADD: if bodyRule.type === 'MULTIPART_FIELDS' → bodyTier: 'multipart', multipartFields
```

Empty list after filter → UI block Chinese error (UI-SPEC); backend validator remains SoT.

---

### `EndpointDrawer.tsx` (component, CRUD — verify)

**Analog:** same file `branchToForm` / `buildBranchPayload` (lines 272–330)

```typescript
function branchToForm(branch: ResponseBranch): BranchFormValues {
  const bodyForm = bodyRuleToForm(branch.bodyRule)
  return {
    // …
    bodyTier: bodyForm.bodyTier,
    bodyMode: bodyForm.bodyMode,
    bodyValue: bodyForm.bodyValue,
    bodyAssertGroups: bodyForm.bodyAssertGroups ?? [],
    // ADD if mapper returns it: multipartFields: bodyForm.multipartFields ?? [],
  }
}

bodyRule: buildBodyRule(
  branch.bodyTier,
  branch.bodyMode,
  branch.bodyValue,
  branch.bodyAssertGroups,
  // ADD: branch.multipartFields,
),
```

**Copy for planner:** No chrome redesign. If `BranchFormValues` lacks `multipartFields`, wire it; otherwise mappers alone may suffice once Form.List path exists under `responses[n]`.

---

### `mock-board-ui/src/api/tryMatch.ts` (model, request-response)

**Analog:** same file `TryMatchSample` (lines 6–12)

```typescript
export type TryMatchSample = {
  method: string
  path: string
  query?: Record<string, string[]>
  headers?: Record<string, string>
  body?: string | null
  // ADD:
  // parts?: Array<{
  //   name: string
  //   file: boolean
  //   submittedFilename?: string | null
  //   textValue?: string | null
  // }>
}
```

Wire key **`parts`** (not `multipartParts`) — RESEARCH A1 / UI-SPEC locked. Map server-side to `BodySnapshot.multipartParts`.

---

### `mock-board-ui/src/components/TryMatchPanel.tsx` (component, request-response)

**Analogs:** Body TextArea + `KvList` Form.List; `buildSampleFromForm`; Phase 22 `liveDisableReason`

**Sample form → evaluate payload today** (lines 367–378):

```typescript
  function buildSampleFromForm() {
    const values = form.getFieldsValue(true) as SampleFormValues
    // …
    return {
      method: sampleMethod,
      path: samplePath,
      query: rowsToQuery(values.query),
      headers: rowsToHeaders(values.headers),
      body: values.body?.trim() ? values.body : undefined,
      // ADD when bodyMode === multipart: parts (omit blank names); ensure CT multipart
    }
  }
```

**Body UI today** (lines 583–584) — replace single TextArea-only with Segmented:

```tsx
        <Form.Item name="body" label="Body" style={{ marginBottom: 8, marginTop: 8 }}>
          <Input.TextArea rows={4} placeholder="可选；JSON 或其他原文" aria-label="Body" />
        </Form.Item>
```

**Phase 24 UI-SPEC layout:**

```
Body
Segmented「原文」|「Multipart 部件」  data-testid="try-match-body-mode"
[原文] TextArea (unchanged placeholder)
[Multipart] Form.List parts  data-testid="try-match-parts"
  [部件名] [文件 Switch] [文本值|提交文件名] [🗑]
  Button dashed「添加部件」 data-testid="try-match-parts-add"
```

Default part: `{ name: '', file: false, textValue: '' }`. Switch to 原文 → clear `parts`. When multipart mode / parts non-empty → upsert Header `Content-Type: multipart/form-data`.

**Live honesty gate** (lines 170–177) — extend:

```typescript
function liveDisableReason(
  endpointId: string | undefined,
  formDirty: boolean,
  // ADD: hasParts?: boolean, liveMultipartSupported?: boolean
): string | null {
  if (!endpointId) return '请先保存接口后再真发（仅已保存配置）'
  if (formDirty) return '表单有未保存更改；真发只会打到已保存配置，请先保存'
  // ADD: if hasParts && !liveMultipartSupported →
  //   'Multipart 样本暂不支持真发；请先运行试匹配，或改用原文 Body'
  return null
}
```

Wrap disabled live button in `<span>` + Tooltip (Phase 22 pattern unchanged). Never post `sample.body` string as fake multipart.

**Near-miss UI:** keep inline Phase 21 rendering — do **not** extract `NearMissSection` (D-12).

---

### `TryMatchRequest.java` (model, request-response)

**Analog:** same file `Sample` (lines 25–30) + `BodySnapshot.MultipartPartView`

**Current Sample (string-only):**

```java
    public record Sample(
            @NotBlank String method,
            @NotBlank String path,
            Map<String, List<String>> query,
            Map<String, String> headers,
            String body) {}
```

**Phase 24 additive:**

```java
    public record Sample(
            @NotBlank String method,
            @NotBlank String path,
            Map<String, List<String>> query,
            Map<String, String> headers,
            String body,
            List<SamplePart> parts) {}

    public record SamplePart(
            String name,
            boolean file,
            String submittedFilename,
            String textValue) {}
```

Jackson additive: existing clients omitting `parts` keep working. Prefer compact ctor / null-safe `parts()` → empty list if needed for call sites.

**Canonical part shape** (`RequestBodyReader.java` 58–75):

```java
    public record BodySnapshot(
            byte[] rawBytes,
            String decodedText,
            String contentType,
            List<MultipartPartView> multipartParts,
            boolean multipartOverflow,
            String multipartOverflowReason) {

        public BodySnapshot(byte[] rawBytes, String decodedText, String contentType) {
            this(rawBytes, decodedText, contentType, List.of(), false, null);
        }

        public record MultipartPartView(
                String name,
                boolean file,
                String submittedFilename,
                String textValue,
                boolean valueTruncated) {}
    }
```

Evaluate maps `SamplePart` → `MultipartPartView(..., valueTruncated=false)`; `decodedText=null`; do not MIME-parse `body`.

---

### `TryMatchService.java` (service, transform)

**Analog:** same file `toBodySnapshot` + `buildMatchRequest` (lines 229–259)

**String-only path today (landmine for multipart CT):**

```java
    private static MatchRequest buildMatchRequest(
            String method, String normalizedPath, TryMatchRequest.Sample sample) {
        Map<String, List<String>> query =
                sample.query() != null ? Map.copyOf(sample.query()) : Map.of();
        Map<String, String> headers = lowercaseHeaders(sample.headers());
        BodySnapshot bodySnapshot = toBodySnapshot(sample.body(), headers);
        return new MatchRequest(method, normalizedPath, query, headers, bodySnapshot);
    }

    private static BodySnapshot toBodySnapshot(String body, Map<String, String> headers) {
        if (body == null) {
            return null;
        }
        byte[] raw = body.getBytes(StandardCharsets.UTF_8);
        String contentType = headers.get("content-type");
        return new BodySnapshot(raw, body, contentType); // 3-arg → empty multipartParts
    }
```

**Phase 24 parts-aware sketch** (RESEARCH Pattern 3):

```java
// Prefer signature overload or Sample-aware method:
// if parts non-empty → 6-arg BodySnapshot(null, null, contentType, views, overflow, reason)
// else if CT multipart/* with empty parts → empty/unavailable parts (soft-miss path)
// else → existing string BodySnapshot
List<BodySnapshot.MultipartPartView> views = parts.stream()
    .map(p -> new BodySnapshot.MultipartPartView(
        p.name(), p.file(), p.submittedFilename(), p.textValue(), false))
    .toList();
return new BodySnapshot(null, null, contentType, views, overflow, overflowReason);
```

**Caps:** reuse `mock.matching.multipart-max-parts` (32), `multipart-max-part-bytes` (65536), `request-body-max-bytes` (1 MiB) from `application.yml`. Prefer soft-miss overflow flags for live parity (OPEN A2 — mark in PLAN).

**Hard rule (D-09):** evaluate still goes `BranchSelector` → `BodyMatcher` only — no parallel matcher.

---

### `TryMatchLiveSender.java` (service, request-response)

**Analog:** same file string body (88–89) + `MultipartDispatchIT` MultiValueMap live send

**Lying path today:**

```java
            if (sample.body() != null) {
                spec = spec.body(sample.body());
            }
```

**Honest live multipart** (`MultipartDispatchIT.java` 88–104):

```java
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("token", "abc");
        form.add(
                "file",
                new ByteArrayResource("x".getBytes()) {
                    @Override
                    public String getFilename() {
                        return "a.pdf";
                    }
                });

        Hit hit =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(MediaType.MULTIPART_FORM_DATA)
                        .body(form)
                        .exchange(/* … */);
```

**Copy for planner (D-10):** When `parts` present → MultiValueMap (text as String; file as `ByteArrayResource` + filename). If deferred wave: reject with Chinese `IllegalArgumentException` / ProblemDetail — **never** string body + multipart CT. Evaluate remains hard gate; live can ship later within phase if UI disables CTA.

---

## Test Pattern Assignments

### `matchingHelp.test.ts`

**Analog:** enum sync for `JSON_ASSERT_OP_HELP` (lines 30–39)

```typescript
  it('every JsonAssertOp has help entry with definition/positive/negative', () => {
    const keys = Object.keys(JSON_ASSERT_OP_HELP).sort()
    expect(keys).toEqual([...ALL_OPS].sort())
    // …
  })
```

**Extend:** every `MultipartFieldOp` key in `MULTIPART_FIELD_OP_HELP`; `JSON.stringify(getBodyTabHelp())` + intro **must not** match `/不支持 Body 匹配/`; must document caps / Multipart 字段.

### `matchSummaries.test.ts`

**Analog:** Q/H cases (e.g. `query.id 精确 = "42"`, blank → `（请填写名称）`).

**Extend:** `summarizeMultipartField` locked verbs + blank name + truncation via `truncatePreview`.

### `MatchingRuleFields.test.tsx`

**Analog:** JSON_ASSERT round-trip (lines 51–73):

```typescript
  it('mapper: path_assert round-trips JSON_ASSERT asserts without value/semanticMode', () => {
    const built = buildBodyRule('path_assert', 'JSON_EQUAL', '{"x":1}', [
      // …
    ])
    expect(built).toEqual({ type: 'JSON_ASSERT', asserts: [/* … */] })
    const form = bodyRuleToForm(built)
    expect(form.bodyTier).toBe('path_assert')
  })
```

**Extend:** `multipart` ↔ `MULTIPART_FIELDS`; tier change clears opposing fields; PRESENT hides value; RTL `body-multipart-fields` / Segmented three options; empty list client validation message.

### `TryMatchPanel.test.tsx`

**Analog:** existing evaluate/live Vitest.

**Extend:** body mode Multipart → `postTryMatch` sample includes `parts`; CT upsert; live disabled + honesty Tooltip when parts + unsupported live; raw mode omits parts.

### `TryMatchServiceTest.java`

**Analog:** existing evaluate hit/miss + `BodyMatcherTest` multipart fixtures (`multipartFieldsAndFold_emptyListMisses_firstPartWins` ~L421).

**Extend:** Sample with `parts` + `MULTIPART_FIELDS` rule → same hit/miss/diagnose as constructing identical `BodySnapshot` parts (or live-style fixture). Prove string-only `toBodySnapshot` path still works for non-multipart.

### `TryMatchLiveSenderTest.java`

**Analog:** existing live sender unit tests + IT MultiValueMap.

**Extend:** parts present → multipart entity **or** Chinese reject; assert never `body(string)` when parts non-empty.

---

## Cross-Cutting Pattern Summary

| Concern | Pattern source | Phase 24 application |
|---------|----------------|----------------------|
| Third body tier exclusivity | Phase 14 `onTierChange` / mappers | Add `multipart`; clear opposing fields |
| Compact name/op/value rows | Phase 15 `RuleListFields` | Multipart field editor (not assert Card chrome) |
| Op help + Select tooltips | `JSON_ASSERT_OP_HELP` + `optionsFromHelp` | `MULTIPART_FIELD_OP_HELP` |
| Chinese per-row summary | `summarizeQueryRule` / assert | `summarizeMultipartField` |
| Stale “unsupported” copy | `matchingHelp` + intro Paragraph | Rewrite + Vitest absence assert |
| Sample → BodySnapshot | `TryMatchService.toBodySnapshot` | Parts branch; 6-arg ctor; no MIME parse |
| Live multipart honesty | Phase 22 disable Tooltip + IT MultiValueMap | Real multipart or disable/error |
| Engine ops freeze | `MultipartFieldOp` (4 values) | UI 1:1; no FILENAME_CONTAINS |
| Near-miss panel | Phase 21 TryMatchPanel inline | Keep; extract = Phase 25 |

---

## Anti-Patterns (from RESEARCH — map to code)

| Anti-pattern | Where it bites today | Correct pattern |
|--------------|----------------------|-----------------|
| Leave “不支持 Body 匹配” | `MatchingRuleFields.tsx:422`, `matchingHelp.ts:179` | Rewrite both + grep test |
| Mix MULTIPART + JSON_ASSERT/whole | Mapper / tier switch incomplete | Exclusivity clear on tier change |
| Invent FILENAME_CONTAINS | Comment in `MultipartFieldOp.java` mentions Phase 24 | CONTEXT D-11 — still deferred |
| Parse Sample.body as MIME | Tempting shortcut in `toBodySnapshot` | Structured `parts` only |
| Parallel matcher | New code in TryMatchService | Reuse `BodyMatcher` |
| Live string lie | `TryMatchLiveSender` L88–89 | MultiValueMap or honest disable |
| Extract NearMissSection | Phase 25 scope | Leave TryMatchPanel as-is |

---

## Prior Phase Pattern Citations

| Phase | Artifact | Reuse |
|-------|----------|-------|
| 14 | `14-PATTERNS.md` / body tier + help ownership | Third Segmented option; `matchingHelp` + Vitest enum sync; mapper seam |
| 15 | Q/H compact rows UI-SPEC | Multipart row Flex `gap={12}` `align="center"`; no `marginTop: 30` |
| 18/21/22 | Try-match panel + live CTA | Body area only; `liveDisableReason` + Tooltip wrap; near-miss unchanged |
| 23 | Engine + `23-PATTERNS.md` | `BodySnapshot` / ops / caps / IT multipart send — consume, don’t re-implement |

---

## Metadata

**Confidence:** HIGH for Studio tier/help/mappers and evaluate parts path (code seams verified); MEDIUM for RestClient multipart typing on live send (IT proves MultiValueMap on mock client — adapt to `TryMatchLiveSender` RestClient).

**Mapped date:** 2026-08-10  
**Sources:** `24-CONTEXT.md`, `24-RESEARCH.md`, `24-UI-SPEC.md`, codebase analogs above

---

## PATTERN MAPPING COMPLETE

Phase 24 patterns documented for `/gsd-plan-phase 24`. No PLAN.md created; no product code implemented.
