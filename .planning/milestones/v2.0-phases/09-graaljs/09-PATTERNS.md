# Phase 9: GraalJS 脚本化响应 - Pattern Map

**Mapped:** 2026-07-07
**Phase:** 09-graaljs
**Source documents:** 09-CONTEXT.md, 09-RESEARCH.md
**Files analyzed:** 28 create/modify targets
**Analogs found:** 28 / 28 (GraalJS deps have no in-repo analog; STACK.md + RESEARCH coordinates only)

---

## File Inventory

| File | Action | Role | Requirement IDs | Closest Analog | Match Quality |
|------|--------|------|-----------------|----------------|---------------|
| `pom.xml` | **EXTEND** | GraalJS Maven deps | DYN-04 | self (Caffeine explicit dep) | role-match |
| `src/main/java/com/mockboard/engine/script/ScriptRenderService.java` | **CREATE** | compile cache, execute, timeout | DYN-03, D-30–36 | `TemplateRenderService.java` | exact |
| `src/main/java/com/mockboard/engine/script/GraalJsContextFactory.java` | **CREATE** | per-request sandboxed Context | DYN-04, D-36 | `TemplateRenderService` executor isolation | role-match |
| `src/main/java/com/mockboard/engine/script/ScriptStaticScanner.java` | **CREATE** | save-time forbidden patterns | D-19 | `TemplateRenderService.rejectForbiddenConstructs` | role-match |
| `src/main/java/com/mockboard/engine/script/ScriptRequestContext.java` | **CREATE** | frozen `request` guest object | DYN-05, D-08–14 | `TemplateContext.java` | exact |
| `src/main/java/com/mockboard/engine/script/ScriptBindings.java` | **CREATE** | faker/uuid/now `@Export` bridges | D-23, D-24 | `MockboardHandlebars.java` + `FakerHelper` | exact |
| `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` | **EXTEND** | script branch in response pipeline | DYN-03, D-01–06, D-15 | self (`resolveResponseBody`, `writeMatchedResponse`) | exact |
| `src/main/java/com/mockboard/domain/MockConfig.java` | **EXTEND** | `BodyMode.SCRIPT` enum + OpenAPI | D-26, DYN-03 | self (`BodyMode.TEMPLATE`) | exact |
| `src/main/java/com/mockboard/admin/BranchConfigValidator.java` | **EXTEND** | save-time script compile/scan | D-19 | self (template `validateCompile` loop) | exact |
| `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` | **EXTEND** | script cache invalidation on rebuild | D-35 | self (`templateRenderService.invalidateForEndpoints`) | exact |
| `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` | **EXTEND** | inject `ScriptRenderService`, script pool props | D-33, D-32 | self (`DelayScheduler` bean) | exact |
| `src/main/resources/application.yml` | **EXTEND** | `mock.script.*` config | D-30–32 | self (`mock.delay.*`) | exact |
| `src/main/resources/db/migration/V4__request_log_dynamic_render.sql` | **CREATE** | log column generalization | D-17 | `V3__request_log.sql` | exact |
| `src/main/java/com/mockboard/domain/RequestLog.java` | **EXTEND** | `dynamicRenderFailed` + kind/message | D-17, D-18 | self (`templateRenderFailed`) | exact |
| `src/main/java/com/mockboard/logging/CallLogEvent.java` | **EXTEND** | same fields as entity | D-17 | self | exact |
| `src/main/java/com/mockboard/logging/RequestLogWriter.java` | **EXTEND** | map new event fields | D-17 | self (`toEntity`) | exact |
| `src/main/java/com/mockboard/admin/dto/RequestLogResponse.java` | **EXTEND** | API DTO fields | D-17, D-18 | self | exact |
| `src/main/java/com/mockboard/admin/GlobalExceptionHandler.java` | **EXTEND** (optional) | script save error detail text | D-19 | self (`branchId=` prefix handler) | exact |
| `mock-board-ui/src/components/TemplateBodyEditor.tsx` | **EXTEND** → `ResponseBodyEditor` | Monaco language switch | D-27 | self | exact |
| `mock-board-ui/src/components/ScriptApiCheatSheet.tsx` | **CREATE** | script API collapsible panel | D-29 | `TemplateHelperCheatSheet.tsx` | exact |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | **EXTEND** | 3-way Segmented, orange Tag | D-26, D-28 | self (template mode blocks) | exact |
| `mock-board-ui/src/api/endpoints.ts` | **EXTEND** | `ResponseBodyMode` + `'script'` | D-26 | self (`'template'`) | exact |
| `mock-board-ui/src/api/logs.ts` | **EXTEND** | `dynamicRenderFailed`, `renderFailureKind` | D-17, D-18 | self (`templateRenderFailed`) | exact |
| `mock-board-ui/src/components/CallLogsPage.tsx` | **EXTEND** | failure Tag + expandable message | D-18 | self (`templateRenderFailed` Tag) | exact |
| `mock-board-ui/e2e/helpers/endpoint.ts` | **EXTEND** | `setResponseBodyMode('script')`, `fillScriptBody` | DYN-07 | self (`fillTemplateBody`) | exact |
| `src/test/java/com/mockboard/engine/script/*Test.java` | **CREATE** | unit: scanner, mapper, faker bridge | DYN-04, D-19 | `TemplateRenderServiceTest`, `FakerHelperTest` | exact |
| `src/test/java/com/mockboard/dispatch/ScriptSandboxIT.java` | **CREATE** | sandbox gate IT | DYN-04 | `FaultDispatchIT` (template failure) | role-match |
| `src/test/java/com/mockboard/dispatch/ScriptDispatchIT.java` | **CREATE** | full mock-plane script journeys | DYN-03, DYN-05, DYN-06 | `BranchDispatchIT` (template tests) | exact |
| `mock-board-ui/e2e/scripts.spec.ts` | **CREATE** | E2E script mode journey | DYN-07 | `e2e/templates.spec.ts` | exact |

**Out of scope (no file changes):** async/Promise scripts, per-branch timeout UI, save-time dry-run, endpoint「试跑脚本」button.

---

## Pattern Map

### `TemplateRenderService` → `ScriptRenderService` (engine core)

**Role:** Compile cache, platform-thread execution with timeout, save-time validation, endpoint-scoped invalidation.
**Analog:** `src/main/java/com/mockboard/engine/template/TemplateRenderService.java`

**Caffeine compile cache + cache key formula** (lines 39, 79, 116–121, 164–166):

```java
private final Cache<String, Template> compileCache = Caffeine.newBuilder().maximumSize(10_000).build();
// ...
String cacheKey = cacheKey(endpointId, branchId, templateSource, endpointVersion);
Template template = compileCache.get(cacheKey, key -> compileInline(templateSource));
// ...
public void invalidateForEndpoints(Collection<UUID> endpointIds) {
    compileCache.asMap().keySet().removeIf(key -> endpointIds.stream().anyMatch(id -> key.startsWith(id + ":")));
}
private static String cacheKey(UUID endpointId, String branchId, String body, long version) {
    return endpointId + ":" + branchId + ":" + sha256(body) + ":" + version;
}
```

**Dedicated platform-thread pool + 1s timeout** (lines 40–47, 82–113):

```java
private final ExecutorService renderExecutor =
        Executors.newFixedThreadPool(
                Math.min(4, Runtime.getRuntime().availableProcessors()),
                runnable -> {
                    Thread thread = new Thread(runnable, "template-render");
                    thread.setDaemon(true);
                    return thread;
                });
// ...
Future<String> future = renderExecutor.submit(() -> { /* render */ });
return future.get(1, TimeUnit.SECONDS);
```

**Save-time validation** (lines 53–68):

```java
public void validateCompile(String branchId, String templateSource) {
    if (templateSource == null || templateSource.isBlank()) {
        return;
    }
    // forbidden constructs + faker whitelist
    try {
        handlebars.compileInline(templateSource);
    } catch (IOException | HandlebarsException ex) {
        throw new IllegalArgumentException(
                "branchId=" + branchId + " Template compile failed: " + ex.getMessage(), ex);
    }
}
```

**Apply to `ScriptRenderService`:**
- Package: `com.mockboard.engine.script`; `@Component` like template service
- Cache `Source` (not `Context`) with **same key formula** (D-34): `endpointId:branchId:sha256(body):version`
- **Separate** `script-executor` pool (D-33) — do **not** share `template-render` threads
- `validateCompile(branchId, source)`: `ScriptStaticScanner.scan()` then `Source.create("js", wrap(source))`
- `execute(...)`: submit to script pool → per-request `Context` from `GraalJsContextFactory` → `ctx.eval(source)` → `ScriptResultMapper` → output cap → `ctx.close()`; on timeout `future.cancel(true)` + `context.close(true)`
- `invalidateForEndpoints(Collection<UUID>)` — identical prefix removal pattern
- Exception types: `ScriptCompileException` (save), `ScriptRenderException` (dispatch) — mirror `TemplateRenderException`

**Exception analog** (`TemplateRenderException.java`):

```java
public class TemplateRenderException extends RuntimeException {
    public TemplateRenderException(String message) { super(message); }
    public TemplateRenderException(String message, Throwable cause) { super(message, cause); }
}
```

---

### `MockDispatchFilter.resolveResponseBody` extension (dispatch pipeline)

**Role:** Three-way body resolution: STATIC | TEMPLATE | SCRIPT.
**Analog:** `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java`

**Current two-way `resolveResponseBody`** (lines 377–393):

```java
private String resolveResponseBody(MatchResult result, MatchRequest matchRequest) {
    if (result.bodyMode() != MockConfig.BodyMode.TEMPLATE) {
        return result.body();
    }
    try {
        TemplateContext context = TemplateContext.of(matchRequest, result.urlParams());
        return templateRenderService.render(
                result.endpointId(),
                result.endpointVersion(),
                result.branchId(),
                result.body(),
                context);
    } catch (TemplateRenderException ex) {
        log.error("Template render failed for endpoint {} branch {}", result.endpointId(), result.branchId(), ex);
        throw ex;
    }
}
```

**Template failure → 500 JSON + log flag** (`writeMatchedResponse`, lines 275–298):

```java
private ResponseWriteResult writeMatchedResponse(
        HttpServletResponse response, MatchResult result, MatchRequest matchRequest) throws IOException {
    try {
        String responseBody = resolveResponseBody(result, matchRequest);
        return writeResponse(
                response,
                result.statusCode(),
                responseBody,
                result.contentType(),
                result.headers());
    } catch (TemplateRenderException ex) {
        log.error("Template render failed for endpoint {} branch {}", result.endpointId(), result.branchId(), ex);
        response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        response.setContentType("application/json");
        objectMapper.writeValue(
                response.getOutputStream(),
                Map.of("error", "template render failed", "message", ex.getMessage()));
        return new ResponseWriteResult(
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "application/json", 0, true);
    }
}
```

**Log event wiring** (`finalizeLog`, lines 345–366):

```java
CallLogEvent event = new CallLogEvent(
        // ...
        writeResult.templateRenderFailed(),
        summary,
        attribution);
```

**Apply — refactor for script (D-01–D-06, D-15):**
- **STATIC:** unchanged — `result.body()` as today
- **TEMPLATE:** keep existing path
- **SCRIPT:** call `scriptRenderService.execute(endpointId, version, branchId, body, matchRequest, urlParams, matchContext)` → `ScriptResult`
- Script mode may override **status**, **headers**, **body** — merge headers (branch static base, script overlay wins on name collision D-03)
- Refactor `resolveResponseBody` → `resolveResponse(MatchResult, MatchRequest, MatchContext)` returning a small record `{status, headers, body, contentType, dynamicRenderFailed, failureKind, failureMessage}`
- Catch `ScriptRenderException` alongside template; error JSON: `{"error":"script execution failed","message":"..."}` (D-15)
- `ResponseWriteResult` rename flag: `templateRenderFailed` → `dynamicRenderFailed` + add `renderFailureKind` (`template`|`script`|null) + `renderFailureMessage`
- Delayed responses: script runs inside `writeMatchedResponse` callback (after `DelayScheduler` fires) — same as template today

**IT assertion analog** (`BranchDispatchIT.templateRenderFailure500`, lines 405–416):

```java
assertThat(hit.status().value()).isEqualTo(500);
assertThat(hit.body()).contains("Template render failed");
```

Script IT should assert `"script execution failed"` instead.

---

### `MockConfig.BodyMode` enum (domain + OpenAPI)

**Role:** Third body interpretation mode for branch responses.
**Analog:** `src/main/java/com/mockboard/domain/MockConfig.java`

**Current enum** (lines 52–62):

```java
/** Response body interpretation: static literal or Handlebars template (D-02/D-03). */
public enum BodyMode {
    @JsonProperty("static")
    STATIC,
    @JsonProperty("template")
    TEMPLATE;

    public static BodyMode normalize(BodyMode mode) {
        return mode != null ? mode : STATIC;
    }
}
```

**`ResponseBranch` OpenAPI + field** (lines 181–190):

```java
@Schema(
        description = "Response body mode: static literal or Handlebars template",
        allowableValues = {"static", "template"},
        example = "template")
        BodyMode bodyMode,
@Schema(
        description = "Response body; Handlebars when bodyMode=template",
        example = "{\"name\":\"{{faker 'name.fullName'}}\"}")
        @Size(max = 1_048_576)
        String body,
```

**Indexed through routing** (`RouteRegistry.toIndexedEndpoint`, lines 137–138):

```java
MockConfig.BodyMode.normalize(rb.bodyMode()),
rb.body(),
```

**MatchResult carries bodyMode** (`MatchResult.java`, lines 13–23):

```java
public record MatchResult(
        UUID endpointId,
        long endpointVersion,
        String branchId,
        MockConfig.BodyMode bodyMode,
        // ...
```

**Apply:**
- Add `SCRIPT` with `@JsonProperty("script")`
- Update `@Schema.allowableValues` to `{"static", "template", "script"}`
- Update body `@Schema.description` to mention JavaScript when `bodyMode=script`
- **No Flyway** — `bodyMode` lives in JSON `config` column (same as template)
- Frontend `ResponseBodyMode` in `endpoints.ts` must add `'script'` in parallel

---

### `BranchConfigValidator` template validation → script (admin save)

**Role:** Block save on compile/scan failure with `branchId` in exception message.
**Analog:** `src/main/java/com/mockboard/admin/BranchConfigValidator.java`

**Template validation loop** (lines 27–32):

```java
for (MockConfig.ResponseBranch branch : responses) {
    if (MockConfig.BodyMode.normalize(branch.bodyMode()) == MockConfig.BodyMode.TEMPLATE
            && branch.body() != null
            && !branch.body().isBlank()) {
        templateRenderService.validateCompile(branch.id(), branch.body());
    }
```

**ProblemDetail + branchId UX** (`GlobalExceptionHandler.java`, lines 24–38):

```java
@ExceptionHandler(IllegalArgumentException.class)
public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
    String message = ex.getMessage();
    if (message != null && message.startsWith("branchId=")) {
        String remainder = message.substring("branchId=".length());
        int space = remainder.indexOf(' ');
        String branchId = space > 0 ? remainder.substring(0, space) : remainder;
        detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "分支模板语法错误");
        detail.setProperty("branchId", branchId);
    }
```

**IT analog — invalid template → 400 + branchId** (`MockEndpointApiTest.invalidTemplateReturns400WithBranchId`, lines 641–682):

```java
MockConfig.BodyMode.TEMPLATE,
"{{#if x}}y{{/if}}",
// ...
assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
assertThat(response.getBody()).contains("\"branchId\":\"" + branchId + "\"");
```

**Apply:**
- Inject `ScriptRenderService` alongside `TemplateRenderService`
- Add parallel branch:
  ```java
  if (BodyMode.normalize(branch.bodyMode()) == BodyMode.SCRIPT && body not blank) {
      scriptRenderService.validateCompile(branch.id(), branch.body());
  }
  ```
- `validateCompile` throws `IllegalArgumentException("branchId=" + branchId + " Script compile failed: ...")` or static-scan message
- Reuse existing `branchId=` prefix — GlobalExceptionHandler already maps to 400 + `branchId` property
- Optional: broaden ProblemDetail detail text to「分支动态渲染语法错误」when message contains `Script`
- Add IT `rejectsDangerousScript` — `Java.type` in body → 400 + branchId (mirror `invalidFakerProviderReturns400WithBranchId`)

---

### `RouteRegistry` cache invalidation (compile cache lifecycle)

**Role:** Invalidate compiled artifacts when routing snapshot rebuilds.
**Analog:** `src/main/java/com/mockboard/engine/routing/RouteRegistry.java`

**Rebuild + template invalidation** (lines 72–92):

```java
public void rebuild() {
    List<IndexedEndpoint> endpoints = new ArrayList<>();
    for (MockEndpoint endpoint : repository.findByEnabledTrue()) {
        // ... toIndexedEndpoint ...
    }
    // ... sort, fallback ...
    routingRef.set(new RoutingTable(endpoints, fallback, objectMapper));
    templateRenderService.invalidateForEndpoints(
            endpoints.stream().map(IndexedEndpoint::endpointId).toList());
}
```

**Constructor injection** (lines 45–60):

```java
private final TemplateRenderService templateRenderService;
// ...
public RouteRegistry(..., TemplateRenderService templateRenderService) {
    this.templateRenderService = templateRenderService;
}
```

**Apply:**
- Inject `ScriptRenderService scriptRenderService`
- After `routingRef.set(...)`, call **both**:
  ```java
  templateRenderService.invalidateForEndpoints(endpointIds);
  scriptRenderService.invalidateForEndpoints(endpointIds);
  ```
- Natural cache miss on body edit (new sha256) — no extra hook needed
- Live-reload IT analog: `BranchDispatchIT.templateLiveReload` — script variant edits body, next request sees new output

---

### `RequestLog` `templateRenderFailed` → `dynamicRenderFailed` (logging chain)

**Role:** Generalize dynamic render failure attribution for template and script.
**Analog:** V3 schema + entity/DTO/event chain

**V3 DDL baseline** (`V3__request_log.sql`, lines 19–20):

```sql
template_render_failed   BOOLEAN       NOT NULL DEFAULT FALSE,
```

**JPA entity** (`RequestLog.java`, lines 82–83):

```java
@Column(name = "template_render_failed", nullable = false)
private boolean templateRenderFailed;
```

**Immutable event DTO** (`CallLogEvent.java`, line 26):

```java
boolean templateRenderFailed,
```

**Writer mapping** (`RequestLogWriter.toEntity`, line 156):

```java
log.setTemplateRenderFailed(event.templateRenderFailed());
```

**API DTO** (`RequestLogResponse.java`, lines 29, 52):

```java
boolean templateRenderFailed,
// ...
entity.isTemplateRenderFailed(),
```

**Apply — Flyway V4 + full chain (D-17, D-18):**

Target migration (from RESEARCH):

```sql
ALTER TABLE request_log RENAME COLUMN template_render_failed TO dynamic_render_failed;
ALTER TABLE request_log ADD COLUMN render_failure_kind VARCHAR(16);
ALTER TABLE request_log ADD COLUMN render_failure_message VARCHAR(1024);
UPDATE request_log SET render_failure_kind = 'template' WHERE dynamic_render_failed = TRUE;
```

| Layer | Old | New |
|-------|-----|-----|
| Column | `template_render_failed` | `dynamic_render_failed` |
| New columns | — | `render_failure_kind`, `render_failure_message` |
| `CallLogEvent` | `templateRenderFailed` | `dynamicRenderFailed`, `RenderFailureKind failureKind`, `String failureMessage` |
| `ResponseWriteResult` | `templateRenderFailed` | same rename + kind + message |
| Frontend `logs.ts` | `templateRenderFailed?` | `dynamicRenderFailed?`, `renderFailureKind?`, `renderFailureMessage?` |

Backward compat: migration copies existing `true` rows → `render_failure_kind='template'`.

---

### `TemplateBodyEditor` → `ResponseBodyEditor` extension (Monaco)

**Role:** Lazy Monaco editor with language switching for template vs script.
**Analog:** `mock-board-ui/src/components/TemplateBodyEditor.tsx`

**Lazy import + handlebars language** (lines 1–42):

```tsx
const MonacoEditor = lazy(() => import('@monaco-editor/react'))

export function TemplateBodyEditor({ value, onChange, 'aria-label': ariaLabel = '模板响应体' }: TemplateBodyEditorProps) {
  return (
    <Suspense fallback={<Spin tip="加载编辑器…" />}>
      <div data-testid="template-body-editor" aria-label={ariaLabel} style={{ minHeight: 240, height: 240, width: '100%' }}>
        <MonacoEditor
          height="240px"
          language="handlebars"
          theme="vs"
          value={value ?? ''}
          onChange={(next) => onChange?.(next ?? '')}
          options={{ minimap: { enabled: false }, wordWrap: 'on', scrollBeyondLastLine: false, fontSize: 13 }}
        />
      </div>
    </Suspense>
  )
}
```

**Apply — evolve to `ResponseBodyEditor` (D-27):**
- Add prop `language: 'handlebars' | 'javascript'` (or derive from `bodyMode`)
- `data-testid`: keep `template-body-editor` for backward compat **or** rename to `response-body-editor` and update E2E helpers
- Script mode: `language="javascript"`, `aria-label="脚本响应体"`
- **Single** lazy `import('@monaco-editor/react')` chunk for both modes
- `EndpointDrawer` conditional:
  ```tsx
  {branchBodyMode === 'template' || branchBodyMode === 'script' ? (
    <ResponseBodyEditor language={branchBodyMode === 'script' ? 'javascript' : 'handlebars'} />
  ) : (
    <Input.TextArea rows={6} />
  )}
  ```
- Mode switch preserves body text (D-22) — no Form field reset on Segmented change
- Vitest: extend `TemplateBodyEditor.test.tsx` or add `ResponseBodyEditor.test.tsx`

---

### `EndpointDrawer` Segmented body mode (3-way UI)

**Role:** Operator selects static / template / script per branch.
**Analog:** `mock-board-ui/src/components/EndpointDrawer.tsx`

**Payload mapping** (`buildBranchPayload`, lines 231–246):

```tsx
function buildBranchPayload(branch: BranchFormValues): ResponseBranch {
  const payload: ResponseBranch = {
    // ...
    bodyMode: branch.responseBodyMode ?? 'static',
    body: branch.body ?? '',
  }
```

**Branch sidebar Tag — template** (lines 801–803):

```tsx
{branch.responseBodyMode === 'template' ? (
  <Tag color="geekblue">模板</Tag>
) : null}
```

**Segmented control** (lines 1055–1078):

```tsx
<Form.Item name={['responses', branchIndex, 'responseBodyMode']} label="响应体类型">
  <Segmented
    options={[
      { label: '静态', value: 'static' },
      { label: '模板', value: 'template' },
    ]}
  />
</Form.Item>

{branchBodyMode === 'template' ? <TemplateHelperCheatSheet /> : null}

<Form.Item name={['responses', branchIndex, 'body']} label="响应体">
  {branchBodyMode === 'template' ? (
    <TemplateBodyEditor aria-label="模板响应体" />
  ) : (
    <Input.TextArea rows={6} placeholder='{"ok": true}' />
  )}
</Form.Item>
```

**Save error for template** (lines 454–457, 623–626):

```tsx
message.error('无法保存：存在模板语法错误')
// form field error: `分支「${branchName}」模板语法错误`
```

**Apply (D-26, D-28, D-29):**
- Segmented options: add `{ label: '脚本', value: 'script' }`
- Sidebar Tag: `{branch.responseBodyMode === 'script' ? <Tag color="orange">脚本</Tag> : null}`
- Cheat sheet: `{branchBodyMode === 'script' ? <ScriptApiCheatSheet /> : null}` (mirror `TemplateHelperCheatSheet` Collapse ghost pattern)
- Save error messages: extend to「模板/脚本语法错误」when `branchId` returned for script
- `ResponseBodyMode` type: `'static' | 'template' | 'script'` in `api/endpoints.ts`

---

### `CallLogsPage` failure display (diagnostic UI)

**Role:** Surface dynamic render failures with kind and message in call logs.
**Analog:** `mock-board-ui/src/components/CallLogsPage.tsx`

**Expand panel — template failure bool** (lines 122–125):

```tsx
<Descriptions.Item label="模板失败">
  {boolLabel(record.templateRenderFailed)}
</Descriptions.Item>
```

**Summary row Tag** (lines 217–218):

```tsx
{record.templateRenderFailed ? <Tag color="red">模板失败</Tag> : null}
```

**Apply (D-17, D-18):**
- Replace `templateRenderFailed` with `dynamicRenderFailed` in `logs.ts` `RequestLogEntry`
- Summary Tag:
  ```tsx
  {record.dynamicRenderFailed ? (
    <Tag color="red">
      {record.renderFailureKind === 'script' ? '脚本失败' : '模板失败'}
    </Tag>
  ) : null}
  ```
- Expand panel: label「动态渲染失败」+ kind + `renderFailureMessage` (truncate + Tooltip)
- Optional Collapse for `renderFailureStack` if backend exposes it (server log always has full trace)
- Extend `CallLogsPage.test.tsx` with script failure row fixture

---

### `FakerHelper` / template helpers → script globals (host bindings)

**Role:** Expose faker whitelist and time/uuid shortcuts to guest JS.
**Analog:** `FakerHelper.java`, `TimeHelpers.java`, `MockboardHandlebars.java`

**Faker whitelist + zh_CN locale** (`FakerHelper.java`, lines 14–50):

```java
private static final Faker FAKER = new Faker(new Locale("zh", "CN"));

public static final Set<String> WHITELISTED_PROVIDERS =
        Set.of("name", "internet", "phone", "address", "date", "number", "lorem", "uuid");

public static Object resolve(String path) {
    // provider whitelist check
    String provider = parts[0];
    if (!WHITELISTED_PROVIDERS.contains(provider)) {
        throw new TemplateRenderException("Faker provider not allowed: " + provider);
    }
```

**Time/uuid helpers** (`TimeHelpers.java`, lines 15–25):

```java
public static Helper<Object> now() {
    return (context, options) -> Instant.now().toString();
}
public static Helper<Object> uuid() {
    return (context, options) -> UUID.randomUUID().toString();
}
```

**Helper registration** (`MockboardHandlebars.java`, lines 17–28):

```java
handlebars.registerHelper("faker", FakerHelper.faker());
handlebars.registerHelper("now", TimeHelpers.now());
handlebars.registerHelper("uuid", TimeHelpers.uuid());
```

**Request context analog** (`TemplateContext.java`, lines 36–69):

```java
/** First query value for name; empty when absent (D-15/D-21). */
public String queryParamFirst(String name) { /* first of list */ }

/** Header lookup case-insensitive (D-14/D-21). */
public String headerIgnoreCase(String name) { /* ... */ }

public String urlParam(String name) { /* from urlParams map */ }
```

**Apply — `ScriptBindings` + `ScriptRequestContext` (D-23, D-24, D-08):**
- Global `faker` via `@HostAccess.Export` delegating to **`FakerHelper.resolve(path)`** — same whitelist
- Global functions `uuid()`, `now()` via `@Export` static methods — align `TimeHelpers` (ISO-8601 UTC `now`)
- `request` object: build host-side JSON from `MatchRequest` + `urlParams` + `AttributionBuilder` match summaries → inject as guest object + `Object.freeze` prelude (D-08)
- Parity table:

  | Template | Script |
  |----------|--------|
  | `{{queryParam 'x'}}` | `request.query.x` |
  | `{{header 'X'}}` | `request.header('X')` |
  | `{{urlParam 'id'}}` | `request.urlParams.id` |
  | `{{body '$.path'}}` | `request.body.path` (host pre-parsed JSON) |
  | `{{faker 'name.fullName'}}` | `faker.name.fullName()` or bridge call |
  | `{{uuid}}` / `{{now}}` | `uuid()` / `now()` |

- **Disable `console.log`** — `Context.Builder.out(OutputStream.nullOutputStream())` (D-25)

---

### Phase 6 bulkhead thread pool pattern for script execution

**Role:** Isolate script CPU work from request virtual threads and from template/delay pools.
**Analog:** `TemplateRenderService` render pool + `DelayScheduler` bulkhead

**Template render pool** (`TemplateRenderService.java`, lines 40–47):

```java
Executors.newFixedThreadPool(
        Math.min(4, Runtime.getRuntime().availableProcessors()),
        runnable -> {
            Thread thread = new Thread(runnable, "template-render");
            thread.setDaemon(true);
            return thread;
        });
```

**Delay bulkhead** (`DelayScheduler.java`, lines 13–36):

```java
/**
 * Bulkhead for per-branch response delays (FAULT-03, D-27–D-31).
 * Uses a ScheduledThreadPoolExecutor on platform daemon threads with bounded in-flight slots.
 */
public class DelayScheduler {
    private final ScheduledThreadPoolExecutor executor;
    private final Semaphore slots;
    // ...
    public DelayScheduler(int poolSize, int queueCapacity) { /* bounded */ }
}
```

**Config wiring** (`MockDispatchFilterConfig.java`, lines 21–26):

```java
@Bean
public DelayScheduler delayScheduler(
        @Value("${mock.delay.pool-size:64}") int poolSize,
        @Value("${mock.delay.queue-capacity:256}") int queueCapacity) {
    return new DelayScheduler(poolSize, queueCapacity);
}
```

**application.yml delay section** (lines 8–10):

```yaml
delay:
  pool-size: ${MOCK_DELAY_POOL_SIZE:64}
  queue-capacity: ${MOCK_DELAY_QUEUE_CAPACITY:256}
```

**Apply (D-30–33):**
- **Third** dedicated pool in `ScriptRenderService` — thread name `script-executor`, daemon, platform threads
- **Never** run `context.eval()` on the servlet virtual thread (Pitfall 4)
- Config block to add:
  ```yaml
  mock:
    script:
      timeout-ms: ${MOCK_SCRIPT_TIMEOUT_MS:1000}
      pool-size: ${MOCK_SCRIPT_POOL_SIZE:4}
      max-output-bytes: ${MOCK_SCRIPT_MAX_OUTPUT_BYTES:1048576}
  ```
- Timeout: `Future.get(timeoutMs, MILLISECONDS)` on script pool; on timeout → cancel + `context.close(true)`
- Pool exhaustion → 500 script failure JSON (minimum viable; optional bounded queue like delay later)
- `@PreDestroy shutdownExecutor()` — mirror template service

---

### `pom.xml` GraalJS dependencies (new)

**Role:** Polyglot Context API for sandboxed JS execution.
**Analog:** explicit Caffeine dep (not BOM-managed)

```xml
<dependency>
    <groupId>com.github.benmanes.caffeine</groupId>
    <artifactId>caffeine</artifactId>
</dependency>
```

**Apply — add explicit versions (STACK.md, not BOM-managed):**

```xml
<dependency>
    <groupId>org.graalvm.polyglot</groupId>
    <artifactId>polyglot</artifactId>
    <version>25.0.2</version>
</dependency>
<dependency>
    <groupId>org.graalvm.polyglot</groupId>
    <artifactId>js</artifactId>
    <version>25.0.2</version>
    <type>pom</type>
</dependency>
```

**Do not add** `js-scriptengine` (JSR-223) — use `Context` API directly.

---

### `ScriptApiCheatSheet.tsx` (UI — create)

**Role:** Collapsible script API reference when `bodyMode=script`.
**Analog:** `mock-board-ui/src/components/TemplateHelperCheatSheet.tsx`

```tsx
export function TemplateHelperCheatSheet() {
  return (
    <Collapse ghost size="small" style={{ marginBottom: 8 }}
      items={[{
        key: 'helpers',
        label: '模板 helper 速查',
        children: (/* queryParam, header, body, faker, now, uuid examples */),
      }]}
    />
  )
}
```

**Apply (D-29):**
- Label:「脚本 API 速查」
- Sections: `request` field table, return examples (`{ status, headers, body }`, primitive shorthand), `faker`/`uuid()`/`now()` snippets
- Explicit note: **不支持 async/Promise（v2.0）** (D-07)
- Collapsed by default (no `defaultActiveKey`) — same as template cheat sheet

---

### E2E helpers extension

**Role:** Playwright helpers for script mode journeys.
**Analog:** `mock-board-ui/e2e/helpers/endpoint.ts`

**`setResponseBodyMode` + `fillTemplateBody`** (lines 104–127):

```typescript
export async function setResponseBodyMode(drawer: Locator, mode: ResponseBodyMode): Promise<void> {
  if (mode === 'static') return
  const formItem = drawer.locator('.ant-form-item').filter({ hasText: '响应体类型' })
  const templateOption = formItem.locator('.ant-segmented-item').filter({ hasText: '模板' })
  // ...
  await drawer.getByTestId('template-body-editor').waitFor({ state: 'visible', timeout: 15_000 })
}

export async function fillTemplateBody(drawer: Locator, body: string): Promise<void> {
  const editor = drawer.getByTestId('template-body-editor')
  await editor.locator('.monaco-editor').click()
  await drawer.page().keyboard.press('ControlOrMeta+a')
  await drawer.page().keyboard.insertText(body)
}
```

**Apply:**
- Extend `ResponseBodyMode` to include `'script'`
- `setResponseBodyMode(drawer, 'script')`: click Segmented「脚本」, wait for Monaco `javascript` editor
- `fillScriptBody(drawer, code)`: same Monaco fill pattern as `fillTemplateBody`
- New `e2e/scripts.spec.ts` — mirror `e2e/templates.spec.ts` journeys

---

## Integration Points

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         Mock Dispatch Pipeline (mock.port)                   │
├─────────────────────────────────────────────────────────────────────────────┤
│  MatchResult.bodyMode                                                        │
│       │                                                                      │
│       ├── STATIC  ──▶ result.body() ──────────────────────────▶ writeResponse│
│       │                                                                      │
│       ├── TEMPLATE ─▶ TemplateRenderService.render() [template-render pool] │
│       │                 └─ timeout 1s, Caffeine Template cache             │
│       │                                                                      │
│       └── SCRIPT  ──▶ ScriptRenderService.execute() [script-executor pool]  │
│                         ├─ GraalJsContextFactory → per-request Context     │
│                         ├─ ScriptRequestContext + ScriptBindings (faker…)    │
│                         ├─ timeout 1s, Caffeine Source cache               │
│                         └─ ScriptResult → merge status/headers/body        │
│                                                                              │
│  Failure ──▶ 500 JSON {error, message} + CallLogEvent.dynamicRenderFailed   │
└─────────────────────────────────────────────────────────────────────────────┘

Admin save path:
  BranchConfigValidator ──▶ validateCompile (template | script)
       └─ IllegalArgumentException("branchId=…") ──▶ GlobalExceptionHandler 400

Cache invalidation:
  Endpoint save/delete ──▶ RouteRegistry.rebuild()
       ├─ templateRenderService.invalidateForEndpoints(ids)
       └─ scriptRenderService.invalidateForEndpoints(ids)

UI:
  EndpointDrawer Segmented ──▶ bodyMode in JSON config
       ├─ static → TextArea
       ├─ template → ResponseBodyEditor(handlebars) + TemplateHelperCheatSheet
       └─ script → ResponseBodyEditor(javascript) + ScriptApiCheatSheet
```

| Integration | From | To | Mechanism |
|-------------|------|-----|-----------|
| Body mode enum | `MockConfig.BodyMode` | `MatchResult`, `IndexedBranch`, UI `ResponseBodyMode` | JSON `bodyMode` field round-trip |
| Script execution | `MockDispatchFilter` | `ScriptRenderService` | `bodyMode == SCRIPT` branch in response resolver |
| Sandbox | `GraalJsContextFactory` | Graal `Context` | deny-by-default builder; per-request create/close |
| Faker parity | `FakerHelper.resolve` | `ScriptBindings` `@Export` | same `WHITELISTED_PROVIDERS` |
| Request API | `TemplateContext` semantics | `ScriptRequestContext` | host-built frozen guest `request` object |
| Match debug | `AttributionBuilder` summaries | `request.match` | endpointId, branchId, matched rules |
| Compile cache | `RouteRegistry.rebuild()` | both render services | `invalidateForEndpoints` by endpointId prefix |
| Save validation | `BranchConfigValidator` | compile + static scan | 400 ProblemDetail + `branchId` |
| Call logs | `ResponseWriteResult` flags | `request_log` V4 columns | `dynamic_render_failed`, `render_failure_kind`, `render_failure_message` |
| Config | `application.yml` | `ScriptRenderService` | `mock.script.timeout-ms`, `pool-size`, `max-output-bytes` |

**Pitfall guards (from RESEARCH + PITFALLS):**
- Never run GraalJS on request virtual thread — script bulkhead only
- Separate pools: `mock-delay-*`, `template-render`, `script-executor`
- Per-request `Context` — do not pool contexts (D-36)
- `allowHostClassLookup(className -> false)` + static scan for `Java.type`
- Output cap 1MB after serialization — fail as script error

---

## Test Patterns

### Framework split

| Pattern | Surefire (`*Test`) | Failsafe (`*IT`) |
|---------|-------------------|------------------|
| Config | `pom.xml` `<include>**/*Test.java</include>` | `<include>**/*IT.java</include>` |
| Script unit | `ScriptStaticScannerTest`, `ScriptResultMapperTest`, `ScriptFakerBridgeTest` | — |
| Script integration | — | `ScriptSandboxIT`, `ScriptDispatchIT` |
| Frontend | Vitest `EndpointDrawer.test.tsx`, `ResponseBodyEditor.test.tsx` | Playwright `e2e/scripts.spec.ts` |
| Gate | `mvn test` | `mvn verify` + E2E |

### Phase 9 test matrix

| Req | Behavior | Test class | Analog test |
|-----|----------|------------|-------------|
| DYN-03 | Script sets status/headers/body | `ScriptDispatchIT` + `e2e/scripts.spec.ts` | `BranchDispatchIT.templateQueryParamEcho` |
| DYN-04 | Sandbox: no FS/net/host | `ScriptSandboxIT` | — (new gate) |
| DYN-04 | `Java.type` blocked at save | `MockEndpointApiTest#rejectsDangerousScript` | `invalidTemplateReturns400WithBranchId` |
| DYN-04 | `while(true)` timeout | `ScriptSandboxIT#infiniteLoopTimeout` | — |
| DYN-05 | Request context echo | `ScriptRequestContextTest`, `ScriptDispatchIT#echoContext` | `templateHeaderEcho`, `templateUrlParamEcho` |
| DYN-06 | Runtime error → 500 JSON | `ScriptDispatchIT#runtimeError` | `templateRenderFailure500` |
| DYN-06 | Log `dynamicRenderFailed` + kind | `RequestLogIT#scriptFailureKind` | Phase 7 log IT patterns |
| DYN-07 | 3-way Segmented + Monaco JS | `EndpointDrawer.test.tsx` | existing template mode tests |
| D-34/35 | Source cache + live reload | `ScriptRenderServiceTest`, `ScriptDispatchIT#scriptLiveReload` | `templateLiveReload` |
| D-17 | V4 migration on PG | `MigrationPostgresIT` (extend) | V1–V3 schema assertions |
| Gate | Full toolchain | `mvn verify` + `npm run test:e2e` | Phase 8 gate pattern |

### Dispatch IT helper pattern (from `BranchDispatchIT`)

```java
private static MockConfig.ResponseBranch templateBranch(String body) {
    return new MockConfig.ResponseBranch(
            UUID.randomUUID().toString(), null, true, null, true,
            null, null, null, 200, "application/json", null,
            MockConfig.BodyMode.TEMPLATE, body, null);
}
```

Script variant: `MockConfig.BodyMode.SCRIPT` + JS source string.

### Sandbox IT matrix (mandatory gate)

| Attack script | Expected |
|---------------|----------|
| `Java.type('java.lang.Runtime')...` | Blocked at save and/or runtime |
| `while(true){}` | Timeout → 500 JSON, other requests OK |
| `fetch('http://evil')` | ReferenceError |
| Large output loop | Output cap or timeout failure |

### Frontend component test targets

- Segmented shows 3 options; selecting「脚本」mounts Monaco with `javascript`
- Orange「脚本」Tag in branch sidebar when `responseBodyMode === 'script'`
- `ScriptApiCheatSheet` visible only in script mode
- `buildBranchPayload` emits `bodyMode: 'script'`
- Copy branch inherits `responseBodyMode` (extend `copyBranchInheritsResponseBodyMode`)

---

## PATTERN MAPPING COMPLETE

**Output:** `.planning/phases/09-graaljs/09-PATTERNS.md`
