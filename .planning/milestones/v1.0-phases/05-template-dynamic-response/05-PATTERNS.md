# Phase 5: 模板化动态响应 - Pattern Map

**Generated:** 2026-06-29
**Phase:** 05-template-dynamic-response
**Source documents:** 05-CONTEXT.md, 05-RESEARCH.md
**Codebase scan:** Phase 4 final state

---

## File Classification Table

| # | File (to create / modify) | Action | Category | Analog File |
|---|--------------------------|--------|----------|-------------|
| 1 | `pom.xml` | MODIFY | Build / Dependencies | self (`json-path` explicit pin) |
| 2 | `mock-board-ui/package.json` | MODIFY | Build / Dependencies | self |
| 3 | `domain/MockConfig.java` | MODIFY | Domain | self (`ResponseBranch`) |
| 4 | `engine/template/TemplateRenderService.java` | CREATE | Engine Core – Service | `engine/routing/RouteRegistry.java` (singleton + cache lifecycle) |
| 5 | `engine/template/MockboardHandlebars.java` | CREATE | Engine Core – Config | `config/JsonPathConfig.java` (one-time provider setup) |
| 6 | `engine/template/TemplateContext.java` | CREATE | Engine Core – Value Object | `engine/matching/MatchRequest.java` |
| 7 | `engine/template/TemplateCompileException.java` | CREATE | Engine Core – Exception | `admin` `IllegalArgumentException` → 400 path |
| 8 | `engine/template/TemplateRenderException.java` | CREATE | Engine Core – Exception | `dispatch/MockDispatchFilter.java` (mock-plane 500 JSON) |
| 9 | `engine/template/helper/RequestHelpers.java` | CREATE | Engine Core – Helper | `engine/matching/QueryMatcher.java`, `HeaderMatcher.java`, `BodyMatcher.java` |
| 10 | `engine/template/helper/TimeHelpers.java` | CREATE | Engine Core – Helper | *(no close analog — pure functions)* |
| 11 | `engine/template/helper/FakerHelper.java` | CREATE | Engine Core – Helper | *(no close analog — Datafaker integration)* |
| 12 | `engine/matching/PathMatcher.java` | MODIFY | Engine Core – Matcher | self (`matches` switch) |
| 13 | `engine/matching/IndexedBranch.java` | MODIFY | Engine Core – Value Object | self (`body` field) |
| 14 | `engine/matching/MatchResult.java` | MODIFY | Engine Core – Value Object | self |
| 15 | `engine/routing/RoutingTable.java` | MODIFY | Engine Core | self (Stage 1 path filter) |
| 16 | `engine/routing/RouteRegistry.java` | MODIFY | Engine Core | self (`rebuild`, `toIndexedEndpoint`) |
| 17 | `dispatch/MockDispatchFilter.java` | MODIFY | Dispatch | self (`writeResponse` hook point) |
| 18 | `admin/BranchConfigValidator.java` | MODIFY | Admin Validation | self (`validate` loop) |
| 19 | `admin/MockEndpointService.java` | MODIFY | Admin API | self (save → rebuild) |
| 20 | `admin/GlobalExceptionHandler.java` | MODIFY | Admin API | self (`IllegalArgumentException` → 400) |
| 21 | `admin/MockEndpointController.java` | MODIFY | Admin API / OpenAPI | self (DTO exposure) |
| 22 | `mock-board-ui/src/api/endpoints.ts` | MODIFY | Frontend API | self (`ResponseBranch` type) |
| 23 | `mock-board-ui/src/components/TemplateBodyEditor.tsx` | CREATE | UI Component | *(no close analog — new Monaco wrapper)* |
| 24 | `mock-board-ui/src/components/EndpointDrawer.tsx` | MODIFY | UI Component | self (TextArea, Segmented, Tag sidebar) |
| 25 | `test/.../engine/template/TemplateRenderServiceTest.java` | CREATE | Unit Test | `config/JsonPathConfigTest.java` (service config) |
| 26 | `test/.../engine/template/RequestHelpersTest.java` | CREATE | Unit Test | `engine/matching/QueryMatcherTest.java` (parameterized matrix) |
| 27 | `test/.../engine/template/TimeHelpersTest.java` | CREATE | Unit Test | `engine/matching/QueryMatcherTest.java` |
| 28 | `test/.../engine/template/FakerHelperTest.java` | CREATE | Unit Test | `engine/matching/BodyMatcherTest.java` (JsonPath setup) |
| 29 | `test/.../engine/matching/PathMatcherTest.java` | MODIFY | Unit Test | self (`paramPathMatches`) |
| 30 | `test/.../dispatch/BranchDispatchIT.java` | MODIFY | Integration Test | self (`multiBranchQueryHit`) |
| 31 | `mock-board-ui/src/components/TemplateBodyEditor.test.tsx` | CREATE | Frontend Test | `components/EndpointDrawer.test.tsx` |
| 32 | `mock-board-ui/src/components/EndpointDrawer.test.tsx` | MODIFY | Frontend Test | self |
| 33 | `mock-board-ui/e2e/templates.spec.ts` | CREATE | E2E Test | `e2e/branches.spec.ts` |
| 34 | `mock-board-ui/e2e/helpers/endpoint.ts` | MODIFY | E2E Helpers | self (branch fill helpers) |

**Total: 34 files (11 CREATE, 21 MODIFY, 2 NO CHANGE implied by omission)**

**Explicitly NO CHANGE (Phase 5):** `domain/MockEndpoint.java` (reuse `@Version` for cache key), `dispatch/MockDispatchFilterConfig.java`, `config/JsonPathConfig.java` (reuse defaults), Flyway migrations (`bodyMode` in JSON document only — D-02/D-03).

---

## Pattern Assignments

### 1. `pom.xml` — MODIFY

**Analog:** self — existing explicit non-BOM dependency pin for `json-path`  
**Change:** Add Handlebars.java 4.5.1, Datafaker 2.5.4; optional Caffeine for compile cache (D-36 discretion).

**Existing pattern:**
```xml
<!-- pom.xml — json-path explicit version (not BOM-managed) -->
<dependency>
    <groupId>com.jayway.jsonpath</groupId>
    <artifactId>json-path</artifactId>
    <version>3.0.0</version>
</dependency>
```

**New dependencies (same explicit-pin style):**
```xml
<dependency>
    <groupId>com.github.jknack</groupId>
    <artifactId>handlebars</artifactId>
    <version>4.5.1</version>
</dependency>
<dependency>
    <groupId>net.datafaker</groupId>
    <artifactId>datafaker</artifactId>
    <version>2.5.4</version>
</dependency>
```

---

### 2. `domain/MockConfig.java` — MODIFY (self-analog)

**Analog:** self — `ResponseBranch` record evolution (Phase 4 pattern)  
**Change:** Add `bodyMode` enum field; normalize omitted → `static` in `ensureResponses` / service layer (D-02/D-03).

**Existing pattern:**
```java
// src/main/java/com/mockboard/domain/MockConfig.java  lines 151-163
public record ResponseBranch(
        @NotBlank String id,
        @Size(max = 128) String name,
        boolean enabled,
        String description,
        boolean isDefault,
        List<QueryRule> queryRules,
        List<HeaderRule> headerRules,
        BodyRule bodyRule,
        @Min(100) @Max(599) Integer statusCode,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String contentType,
        @Valid @AssertNoDuplicateHeaderLines @Size(max = 64) List<ResponseHeader> headers,
        @Size(max = 1_048_576) String body) {}
```

**Extended record (additive — no Flyway split):**
```java
public enum BodyMode { static, template }

public record ResponseBranch(
        // ... existing fields ...
        BodyMode bodyMode,  // null → normalize to static (D-03)
        @Size(max = 1_048_576) String body) {}
```

Update `emptyDefaultBranch()` and legacy wrap in `ensureResponses()` to pass `BodyMode.static` (or `null` if normalization is centralized).

---

### 3. `engine/template/TemplateRenderService.java` — CREATE

**Analog:** `engine/routing/RouteRegistry.java` — `@Component` singleton owning mutable cache invalidated on `rebuild()`  
**Why:** Compiled templates are server-side artifacts keyed by endpoint version (D-36/D-37, Pitfall 5).

**Analog excerpt:**
```java
// src/main/java/com/mockboard/engine/routing/RouteRegistry.java  lines 44-45, 68-86
private final AtomicReference<RoutingTable> routingRef =
        new AtomicReference<>(new RoutingTable(...));

public void rebuild() {
    // ... build snapshot ...
    routingRef.set(new RoutingTable(endpoints, fallback, objectMapper));
}
```

**New service pattern:**
```java
@Component
public class TemplateRenderService {
    // Cache key: endpointId + branchId + sha256(body) + version (D-36)
    public void validateCompile(String branchId, String source) { /* compileOrThrow → 400 */ }
    public String render(UUID endpointId, long version, String branchId,
                         String templateSource, TemplateContext ctx) { /* ≤1s timeout */ }
    public void invalidateForEndpoints(Collection<UUID> endpointIds) { /* D-37 */ }
}
```

Hook `invalidateForEndpoints` from `RouteRegistry.rebuild()` after computing changed endpoint ids (or invalidate all on full rebuild — discretion).

---

### 4. `engine/template/MockboardHandlebars.java` — CREATE

**Analog:** `config/JsonPathConfig.java` — single configured provider stack at startup  
**Why:** One `Handlebars` instance with registered helpers only (D-09/D-45).

**Analog excerpt:**
```java
// src/main/java/com/mockboard/config/JsonPathConfig.java  lines 20-40
@PostConstruct
void configureJsonPath() {
    com.jayway.jsonpath.Configuration.setDefaults(new com.jayway.jsonpath.Configuration.Defaults() {
        // Jackson3JsonProvider, Jackson3MappingProvider
    });
}
```

**New pattern:**
```java
@Configuration
public class MockboardHandlebars {
  @Bean
  Handlebars handlebars() {
    Handlebars hb = new Handlebars();
    // register method, path, queryParam, header, body, urlParam, now, date, uuid, faker
    // reject {{# / {{> at compile time if builtins cannot be disabled (D-45, Open Q2)
    return hb;
  }
}
```

---

### 5. `engine/template/TemplateContext.java` — CREATE

**Analog:** `engine/matching/MatchRequest.java` — immutable request snapshot for engine  
**Why:** Helpers read normalized request + path captures; no bare `request` object in Handlebars root (D-09).

**Analog excerpt:**
```java
// src/main/java/com/mockboard/engine/matching/MatchRequest.java  lines 11-16
public record MatchRequest(
        String method,
        String normalizedPath,
        Map<String, List<String>> queryParams,
        Map<String, String> headers,
        BodySnapshot bodySnapshot) {}
```

**New record:**
```java
public record TemplateContext(
        MatchRequest request,
        Map<String, String> urlParams) {

    public String queryParamFirst(String name) { /* first value or "" (D-15/D-21) */ }
    public String headerIgnoreCase(String name) { /* D-14 */ }
    public String bodyRaw() { /* decoded string or "" */ }
    public String bodyJsonPath(String path) { /* Jayway, same as matchers (D-13) */ }
}
```

---

### 6. `engine/template/helper/RequestHelpers.java` — CREATE

**Analog:** `QueryMatcher`, `HeaderMatcher`, `BodyMatcher` — dimension-specific read logic  
**Why:** Template helpers mirror matching semantics (case-insensitive headers, JSONPath, first query value).

**Query analog:**
```java
// src/main/java/com/mockboard/engine/matching/QueryMatcher.java  lines 28-35
@Test
void exactMatchWithMultiValueOr() {
    // Phase 3: ANY value satisfies match
    assertThat(QueryMatcher.matches(List.of(compiled), Map.of("tag", List.of("guest", "vip")))).isTrue();
}
// Phase 5 template: queryParam helper takes FIRST only (D-15)
```

**Header analog:**
```java
// src/main/java/com/mockboard/engine/matching/HeaderMatcher.java  lines 50-61
normalized.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
String ruleName = rule.name() != null ? rule.name().toLowerCase(Locale.ROOT) : null;
```

**Body JSONPath analog:**
```java
// src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java  lines 76-79
void jsonPathMatch() {
    var rule = new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.data.id", ...);
    assertThat(BodyMatcher.matches(rule, snapshot("{\"data\":{\"id\":42}}", ...), MAPPER)).isTrue();
}
```

**Helper registration pattern (Handlebars):**
```java
handlebars.registerHelper("queryParam", (context, options) -> {
    String name = options.param(0, "");
    return templateContext.queryParamFirst(name); // "" if missing (D-21)
});
String out = template.apply(Collections.emptyMap()); // helpers-only root (D-09)
```

---

### 7. `engine/matching/PathMatcher.java` — MODIFY

**Analog:** self — `matches()` switch on `PathType`  
**Change:** Add `extractUrlParams(type, compiled, normalizedPath)` using `PathPattern.matchAndExtract` for `PARAM` only (D-11/D-12).

**Existing pattern:**
```java
// src/main/java/com/mockboard/engine/matching/PathMatcher.java  lines 16-31
public static boolean matches(
        PathType type,
        Object compiledMatcher,
        String storedPath,
        String normalizedRequestPath) {
    return switch (type) {
        case EXACT -> storedPath.equals(normalizedRequestPath);
        case PARAM, WILDCARD -> {
            PathPattern pathPattern = (PathPattern) compiledMatcher;
            yield pathPattern.matches(PathContainer.parsePath(normalizedRequestPath));
        }
        case REGEX -> { /* Pattern matcher */ }
    };
}
```

**New extraction (PARAM only):**
```java
public static Map<String, String> extractUrlParams(PathType type, Object compiled, String normalizedPath) {
    if (type != PathType.PARAM || !(compiled instanceof PathPattern pattern)) {
        return Map.of();
    }
    PathPattern.PathMatchInfo info = pattern.matchAndExtract(PathContainer.parsePath(normalizedPath));
    if (info == null) return Map.of();
    // URL-decode values (D-11)
    return info.getUriVariables().entrySet().stream()
        .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey,
            e -> UriUtils.decode(e.getValue(), StandardCharsets.UTF_8)));
}
```

---

### 8. `engine/matching/IndexedBranch.java` — MODIFY

**Analog:** self  
**Change:** Add `BodyMode bodyMode` (or `String`) alongside `body`.

**Existing:**
```java
// src/main/java/com/mockboard/engine/matching/IndexedBranch.java  lines 11-23
public record IndexedBranch(
        String branchId,
        int listIndex,
        boolean enabled,
        boolean isDefault,
        // ... matchers ...
        int statusCode,
        String contentType,
        List<MockConfig.ResponseHeader> headers,
        String body) {}
```

**Extended:** append `MockConfig.BodyMode bodyMode` after `body`; default `static` when null at index time in `RouteRegistry`.

---

### 9. `engine/matching/MatchResult.java` — MODIFY

**Analog:** self — `from(IndexedEndpoint, IndexedBranch)` factory  
**Change:** Carry `bodyMode` and `urlParams` for dispatch render decision.

**Existing:**
```java
// src/main/java/com/mockboard/engine/matching/MatchResult.java  lines 12-31
public record MatchResult(
        UUID endpointId,
        String branchId,
        int statusCode,
        String body,
        String contentType,
        List<MockConfig.ResponseHeader> headers) {

    public static MatchResult from(IndexedEndpoint endpoint, IndexedBranch branch) {
        return new MatchResult(
                endpoint.endpointId(),
                branch.branchId(),
                branch.statusCode(),
                branch.body(),
                branch.contentType(),
                branch.headers() != null ? branch.headers() : List.of());
    }
}
```

**Extended factory:** add `bodyMode`, `Map<String,String> urlParams`; update `RoutingTable.match` to pass captures from `PathMatcher.extractUrlParams` on winning endpoint.

---

### 10. `engine/routing/RoutingTable.java` — MODIFY

**Analog:** self — Stage 1 path filter + `MatchResult.from`  
**Change:** After path match, extract urlParams once and thread into `MatchResult`.

**Existing:**
```java
// src/main/java/com/mockboard/engine/routing/RoutingTable.java  lines 35-46
return endpoints.stream()
        .filter(ep -> PathMatcher.matches(ep.pathType(), ep.compiledPathMatcher(), ep.path(), request.normalizedPath()))
        .min(order)
        .flatMap(ep -> BranchSelector.select(ep, request, objectMapper)
                .map(branch -> MatchResult.from(ep, branch)));
```

**Extended:** `MatchResult.from(ep, branch, PathMatcher.extractUrlParams(...))`.

---

### 11. `engine/routing/RouteRegistry.java` — MODIFY

**Analog:** self — `toIndexedEndpoint` branch mapping  
**Change:** Map `rb.bodyMode()` into `IndexedBranch`; call `templateRenderService.invalidateForEndpoints` on rebuild (D-37).

**Existing branch mapping:**
```java
// src/main/java/com/mockboard/engine/routing/RouteRegistry.java  lines 108-131
branches.add(new IndexedBranch(
        rb.id(),
        i,
        rb.enabled(),
        rb.isDefault(),
        // ... compiled matchers ...
        rb.statusCode() != null ? rb.statusCode() : 200,
        rb.contentType(),
        rb.headers() != null ? List.copyOf(rb.headers()) : List.of(),
        rb.body()));
```

**Add:** `normalizeBodyMode(rb.bodyMode())`, inject `TemplateRenderService` for invalidation hook at end of `rebuild()`.

---

### 12. `dispatch/MockDispatchFilter.java` — MODIFY

**Analog:** self — hit path → `writeResponse`  
**Change:** Between match and write, conditionally render template body (D-38/D-27).

**Existing hook point:**
```java
// src/main/java/com/mockboard/dispatch/MockDispatchFilter.java  lines 68-78
if (hit.isPresent()) {
    MatchResult result = hit.get();
    request.setAttribute(MATCHED_ENDPOINT_ID_ATTR, result.endpointId());
    request.setAttribute(MATCHED_BRANCH_ID_ATTR, result.branchId());
    writeResponse(
            response,
            result.statusCode(),
            result.body(),
            result.contentType(),
            result.headers());
    return;
}
```

**New branch:**
```java
String body = result.body();
if (result.bodyMode() == BodyMode.template) {
    try {
        body = templateRenderService.render(
            result.endpointId(), endpointVersion, result.branchId(),
            result.body(), TemplateContext.of(matchRequest, result.urlParams()));
    } catch (TemplateRenderException ex) {
        // D-34: 500 JSON, log stack server-side
        writeTemplateError(response, ex.getMessage());
        return;
    }
}
writeResponse(response, result.statusCode(), body, ...);
```

`bodyMode=static` must skip Handlebars entirely — literal `{{faker 'name'}}` returned as-is (D-27).

**Mock-plane error analog (miss path):**
```java
// lines 89-93
objectMapper.writeValue(response.getOutputStream(),
        Map.of("error", "no mock matched", "method", method, "path", path));
// Template error: Map.of("error", "template render failed", "message", ...)
```

---

### 13. `admin/BranchConfigValidator.java` — MODIFY

**Analog:** self — per-branch validation loop throwing `IllegalArgumentException`  
**Change:** For each branch with `bodyMode=template`, call `templateRenderService.validateCompile(branch.id(), branch.body())` (D-35).

**Existing pattern:**
```java
// src/main/java/com/mockboard/admin/BranchConfigValidator.java  lines 12-19
static void validate(List<MockConfig.ResponseBranch> responses) {
    if (responses == null || responses.isEmpty()) {
        throw new IllegalArgumentException("At least one response branch is required");
    }
    long defaultCount = responses.stream().filter(MockConfig.ResponseBranch::isDefault).count();
    if (defaultCount != 1) {
        throw new IllegalArgumentException("Exactly one response branch must have isDefault=true");
    }
```

**Add inside loop:**
```java
if (normalizeBodyMode(branch.bodyMode()) == BodyMode.template) {
    templateRenderService.validateCompile(branch.id(), branch.body());
}
```

Message should include `branchId` for Drawer mapping (D-35): `"branchId=" + branch.id() + ": " + ex.getMessage()`.

---

### 14. `admin/MockEndpointService.java` — MODIFY

**Analog:** self — `BranchConfigValidator.validate` then `registry.rebuild()`  
**Change:** Inject `TemplateRenderService` into validator (or pass through); ensure rebuild triggers cache invalidation.

**Existing pattern:**
```java
// src/main/java/com/mockboard/admin/MockEndpointService.java  lines 44-49
BranchConfigValidator.validate(config.responses());
endpoint.setConfig(config);
MockEndpoint saved = repository.save(endpoint);
registry.rebuild();
```

No structural change beyond validator gaining template compile checks; optional explicit `templateRenderService.invalidateForEndpoint(saved.getId())` before rebuild if invalidation is not inside `RouteRegistry`.

---

### 15. `admin/GlobalExceptionHandler.java` — MODIFY

**Analog:** self — `IllegalArgumentException` → 400 ProblemDetail  
**Change:** Optionally parse `branchId=` prefix or add custom property for template compile errors (D-35 discretion).

**Existing:**
```java
// src/main/java/com/mockboard/admin/GlobalExceptionHandler.java  lines 24-28
@ExceptionHandler(IllegalArgumentException.class)
public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    detail.setTitle("Bad Request");
    return detail;
}
```

---

### 16. `mock-board-ui/src/api/endpoints.ts` — MODIFY

**Analog:** self — `ResponseBranch` type  
**Change:** Add `bodyMode?: 'static' | 'template'`.

**Existing:**
```typescript
// mock-board-ui/src/api/endpoints.ts  lines 30-43
export type ResponseBranch = {
  id: string
  name?: string
  enabled: boolean
  description?: string
  isDefault: boolean
  queryRules?: QueryRule[]
  headerRules?: HeaderRule[]
  bodyRule?: BodyRule
  statusCode?: number
  contentType?: string
  headers?: ResponseHeader[]
  body?: string
}
```

---

### 17. `mock-board-ui/src/components/TemplateBodyEditor.tsx` — CREATE

**Analog:** *(no close analog)* — see No Analog section  
**Pattern from RESEARCH:** lazy `React.lazy(() => import('@monaco-editor/react'))`, `language="handlebars"`, `theme="vs"`, resizable height ~10 rows (D-28–D-32).

```tsx
const MonacoEditor = lazy(() => import('@monaco-editor/react'))

export function TemplateBodyEditor({ value, onChange }: Props) {
  return (
    <Suspense fallback={<Spin />}>
      <MonacoEditor
        height="240px"
        language="handlebars"
        theme="vs"
        value={value}
        onChange={onChange}
        options={{ minimap: { enabled: false } }}
      />
    </Suspense>
  )
}
```

---

### 18. `mock-board-ui/src/components/EndpointDrawer.tsx` — MODIFY

**Analog:** self — Phase 4 branch editor, `Segmented`, `Input.TextArea`, sidebar `Tag`  
**Critical:** Rename form field for **response** body mode to `responseBodyMode` — do **not** overload matching `bodyMode` (Pitfall 2).

**Existing collision (matching body rule):**
```typescript
// mock-board-ui/src/components/EndpointDrawer.tsx  lines 69-70, 173-174
bodyMode?: BodyMode | ''   // BodyMatchType UI — NOT response bodyMode
bodyMode: bodyForm.bodyMode, // from bodyRuleToForm(branch.bodyRule)
```

**Response body area (replace TextArea):**
```tsx
// lines 880-886 — current static-only
<Form.Item name={['responses', selectedBranchIndex, 'body']} label="响应体">
  <Input.TextArea rows={6} placeholder='{"ok": true}' />
</Form.Item>
```

**Target pattern:**
```tsx
<Form.Item name={['responses', selectedBranchIndex, 'responseBodyMode']} label="响应体模式">
  <Segmented options={[
    { label: '静态', value: 'static' },
    { label: '模板', value: 'template' },
  ]} />
</Form.Item>
<Collapse items={[{ key: 'helpers', label: '模板 helper 速查', children: <HelperCheatSheet /> }]} />
{responseBodyMode === 'template'
  ? <Form.Item name={['responses', selectedBranchIndex, 'body']}><TemplateBodyEditor /></Form.Item>
  : <Form.Item name={['responses', selectedBranchIndex, 'body']}><Input.TextArea rows={6} /></Form.Item>}
```

**Sidebar Tag (D-33)** — extend lines 699-702:
```tsx
{branch.responseBodyMode === 'template' ? <Tag color="geekblue">模板</Tag> : null}
```

**`buildBranchPayload`:** map `responseBodyMode` → API `bodyMode`; default `'static'` when omitted.

---

### 19. `test/.../engine/template/*HelperTest.java` — CREATE

**Analog:** `QueryMatcherTest.java` — one behavior per `@Test` / `@ParameterizedTest`  
**Rule:** Per-helper matrix per D-49 (missing → `""`, header case-insensitive, faker whitelist, zh_CN).

**Parameterized pattern to follow:**
```java
// Extend QueryMatcherTest style with @ParameterizedTest @CsvSource
@ParameterizedTest
@CsvSource({
    "id, 42, 42",
    "missing, , ''",
})
void queryParamHelper(String param, String queryValue, String expected) { ... }
```

---

### 20. `test/.../dispatch/BranchDispatchIT.java` — MODIFY

**Analog:** self — dual-port admin + mock plane verification  
**Change:** Add template echo, urlParam, faker presence, static regression with literal `{{`.

**Existing fixture pattern:**
```java
// src/test/java/com/mockboard/dispatch/BranchDispatchIT.java  lines 48-91
@Test
void multiBranchQueryHit() {
    MockConfig.ResponseBranch branchA = new MockConfig.ResponseBranch(..., "A");
    postEndpointWithBranches("GET", path, List.of(branchA, branchB));
    Hit withQuery = mockClient().get().uri(uri -> uri.path(path).queryParam("a", "1").build())...
    assertThat(withQuery.body()).isEqualTo("A");
}
```

**New tests:** template body `{"id":"{{queryParam 'id'}}"}`, path `/users/{id}` + `{{urlParam 'id'}}`, `bodyMode=static` with `{{not rendered}}`.

---

### 21. `mock-board-ui/e2e/templates.spec.ts` — CREATE

**Analog:** `e2e/branches.spec.ts` — helper imports + mock plane assertions (D-46–D-48)

**Analog excerpt:**
```typescript
// mock-board-ui/e2e/branches.spec.ts  lines 31-57
test('multi-branch — query branch vs default', async ({ page, request }) => {
  const drawer = await openCreateDrawer(page)
  await fillEndpointShell(drawer, { path })
  await fillBranchResponse(drawer, { body: '{"branch":"default"}', ... })
  await saveDrawer(drawer)
  const hit = await request.get(`${mockPlaneBase}${path}?key=hit`)
  expect(await hit.text()).toBe('{"branch":"hit"}')
})
```

**Journeys to add:** template mode + Monaco visible, invalid template save blocked (400), faker field non-empty, edit template → immediate mock update.

---

## Shared Patterns

### SP-1: Helpers-only empty root context (D-09)
**Used in:** `TemplateRenderService`, all helpers  
**Rule:** `template.apply(Collections.emptyMap())` — no `request` object in Handlebars root.

### SP-2: Save-time compile, dispatch-time cached apply (D-35/D-36/D-38)
**Used in:** `BranchConfigValidator`, `TemplateRenderService`, `MockDispatchFilter`  
**Analog:** Phase 4 per-branch matcher compile at `rebuild()` only (SP-6 in 04-PATTERNS)  
**Rule:** Never `compileInline` per request; cache key includes `MockEndpoint.@Version`.

### SP-3: Mock-plane vs admin-plane errors (D-34/D-35)
**Used in:** `MockDispatchFilter`, `GlobalExceptionHandler`  
**Analog:** 04-PATTERNS SP-3  
**Rule:** Template runtime → 500 JSON `template render failed`; compile at save → 400 ProblemDetail with branch id.

### SP-4: `registry.rebuild()` after persist + cache invalidation (D-37, Pitfall 5)
**Used in:** `MockEndpointService`, `RouteRegistry`, `TemplateRenderService`  
**Analog:** 04-PATTERNS SP-4  
**Rule:** Rebuild must invalidate template cache for changed endpoints before next mock request.

### SP-5: JSON document evolution without Flyway column split
**Used in:** `MockConfig.ResponseBranch.bodyMode`  
**Analog:** 04-PATTERNS SP-2 (`@JsonIgnoreProperties(ignoreUnknown = true)`)  
**Rule:** Omit `bodyMode` → treat as `static`; existing rows need zero migration (D-03).

### SP-6: Reuse `MatchRequest` + `BodySnapshot` for template context (D-20)
**Used in:** `MockDispatchFilter`, `TemplateContext`, `body` helper  
**Analog:** `MockDispatchFilter` lines 64-66 — single body read  
**Rule:** Do not re-read request body stream; oversize/null snapshot → helpers return `""`.

### SP-7: Jayway JsonPath 3.x + Jackson 3 provider
**Used in:** `body` helper  
**Analog:** `JsonPathConfig.java`, `BodyMatcherTest` `@BeforeAll` setup  
**Rule:** Same configuration as body matching (D-13).

### SP-8: Case-insensitive header lookup
**Used in:** `header` helper  
**Analog:** `HeaderMatcher.normalizeHeaders`  
**Rule:** Lowercase keys in map; helper name lookup case-insensitive (D-14).

### SP-9: Frontend distinct form keys for homonymous API concepts (Pitfall 2)
**Used in:** `EndpointDrawer` — `responseBodyMode` vs matching `bodyMode`  
**Rule:** API field `responses[].bodyMode`; form field `responseBodyMode` or similar; never bind both concepts to one form key.

### SP-10: Lazy Monaco bundle (D-31)
**Used in:** `TemplateBodyEditor.tsx`  
**Rule:** `React.lazy` + `Suspense`; load only when user selects template mode.

### SP-11: Static body never interprets `{{` (D-27)
**Used in:** `MockDispatchFilter`, `BranchDispatchIT`, E2E static regression  
**Rule:** Check `bodyMode` before invoking `TemplateRenderService`.

### SP-12: PARAM-only urlParam capture (D-11/D-12)
**Used in:** `PathMatcher.extractUrlParams`, `urlParam` helper  
**Rule:** EXACT/WILDCARD/REGEX → empty map; decode captured values.

---

## No Analog Found

### `engine/template/TemplateRenderService.java` (compile cache + timeout executor)
**Why no analog:** Phase 4 has no secondary compile cache — only immutable routing snapshot.  
**Guidance:** Caffeine `Cache<String, Template>` or `ConcurrentHashMap` + version in key; render on small platform-thread pool with `Future.get(1, SECONDS)` (D-39). Invalidate by endpoint id prefix on rebuild.

### `engine/template/helper/FakerHelper.java`
**Why no analog:** No Datafaker usage in codebase yet.  
**Guidance:** `new Faker(new Locale("zh", "CN"))`; whitelist providers `name|internet|phone|address|date|number|lorem|uuid`; map `name.fullName` → `faker.name().fullName()`; invalid path throws at render time (D-26).

### `engine/template/helper/TimeHelpers.java`
**Why no analog:** Pure UTC time/uuid helpers.  
**Guidance:** `now` → `Instant.now().toString()`; `date` → `LocalDate.now(ZoneOffset.UTC)`; `uuid` → `UUID.randomUUID()`.

### `mock-board-ui/src/components/TemplateBodyEditor.tsx`
**Why no analog:** Phase 4 uses AntD `Input.TextArea` only — no code editor dependency.  
**Guidance:** `@monaco-editor/react` 4.x; register snippets on `onMount` (D-32); fallback `language="html"` if `handlebars` id missing (D-29 discretion).

### Handlebars security subset (D-45)
**Why no analog:** No template engine in v1–4.  
**Guidance:** Custom helpers only; compile-time reject `{{#` and `{{>`; document forbidden features in cheat-sheet; spike whether builtins can be disabled (Open Q2 in RESEARCH).

### `TemplateCompileException` / `TemplateRenderException`
**Why no analog:** Phase 4 validation is `IllegalArgumentException` only.  
**Guidance:** Compile → wrap as `IllegalArgumentException` with branchId for admin; runtime → dedicated type caught in filter for 500 JSON.

---

## Source File Quick-Reference

| Source File | Key Lines | What It Shows |
|-------------|-----------|---------------|
| `domain/MockConfig.java` | 151-163 | `ResponseBranch` record + `@Size` on body |
| `domain/MockEndpoint.java` | 52 | `@Version` for cache key |
| `engine/matching/MatchRequest.java` | 11-20 | Request snapshot for helpers |
| `engine/matching/MatchResult.java` | 12-31 | Dispatch result factory |
| `engine/matching/IndexedBranch.java` | 11-23 | Branch response payload in snapshot |
| `engine/matching/PathMatcher.java` | 16-31 | PathType switch + PathPattern |
| `engine/routing/RoutingTable.java` | 35-46 | Stage 1 match + branch select |
| `engine/routing/RouteRegistry.java` | 68-131 | rebuild + IndexedBranch mapping |
| `dispatch/MockDispatchFilter.java` | 64-78, 121-137 | Body read, match, writeResponse |
| `admin/BranchConfigValidator.java` | 12-33 | Per-branch IllegalArgumentException |
| `admin/MockEndpointService.java` | 44-49 | validate → save → rebuild |
| `admin/GlobalExceptionHandler.java` | 24-28 | ProblemDetail 400 |
| `config/JsonPathConfig.java` | 20-40 | JsonPath global defaults |
| `engine/matching/HeaderMatcher.java` | 50-61 | Case-insensitive header keys |
| `engine/matching/QueryMatcher.java` | 28-35 | Multi-value query (match vs template first) |
| `mock-board-ui/src/api/endpoints.ts` | 30-43 | ResponseBranch TS type |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | 69-70, 173-174, 699-702, 880-886 | bodyMode collision, Tags, TextArea |
| `test/.../QueryMatcherTest.java` | 19-35 | Unit test matrix style |
| `test/.../BodyMatcherTest.java` | 76-79 | JSONPath test setup |
| `test/.../BranchDispatchIT.java` | 48-91 | Dual-port IT pattern |
| `mock-board-ui/e2e/branches.spec.ts` | 31-57 | E2E drawer + mock plane |
| `pom.xml` | 87+ | Explicit non-BOM dependency pin |

---

## Plan Slice → File Map

| Plan | Primary Files |
|------|---------------|
| **05-01** (engine + path capture) | `pom.xml`, `MockConfig`, `engine/template/*`, `PathMatcher`, `IndexedBranch`, `MatchResult`, `RoutingTable`, `RouteRegistry`, `*HelperTest.java`, `TemplateRenderServiceTest`, `PathMatcherTest` |
| **05-02** (dispatch + admin validation) | `MockDispatchFilter`, `BranchConfigValidator`, `MockEndpointService`, `GlobalExceptionHandler`, `BranchDispatchIT`, `MockEndpointApiTest` (invalid template 400) |
| **05-03** (UI + E2E) | `package.json`, `endpoints.ts`, `TemplateBodyEditor.tsx`, `EndpointDrawer.tsx`, `EndpointDrawer.test.tsx`, `TemplateBodyEditor.test.tsx`, `e2e/templates.spec.ts`, `e2e/helpers/endpoint.ts` |

---

## Requirement Traceability

| Req ID | Primary Files | Test Files |
|--------|---------------|------------|
| DYN-01 | `RequestHelpers`, `PathMatcher`, `MatchResult`, `MockDispatchFilter` | `RequestHelpersTest`, `BranchDispatchIT#template*` |
| DYN-02 | `TimeHelpers`, `FakerHelper` | `TimeHelpersTest`, `FakerHelperTest`, `e2e/templates.spec.ts` |
| D-35 | `BranchConfigValidator`, `TemplateRenderService` | `TemplateRenderServiceTest`, E2E invalid save |
| D-27 | `MockDispatchFilter` | `BranchDispatchIT#staticBodyWithMustacheLiteral` |
| D-46–48 | `EndpointDrawer`, `TemplateBodyEditor` | `e2e/templates.spec.ts`, `EndpointDrawer.test.tsx` |

---

*Phase: 5-template-dynamic-response*
*Patterns mapped: 2026-06-29*

## PATTERN MAPPING COMPLETE
