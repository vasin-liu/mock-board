# Phase 9: GraalJS - Research

**Researched:** 2026-07-07  
**Phase:** 9 — GraalJS 脚本化响应  
**Requirements:** DYN-03, DYN-04, DYN-05, DYN-06, DYN-07  
**Confidence:** HIGH (existing codebase patterns verified; GraalVM API grounded in official 25.x docs)

---

## Executive Summary

Phase 9 adds a third response-body mode — **`script`** — alongside existing `static` and `template`. Users write synchronous JavaScript that returns `{ status, headers, body }` (or a primitive shorthand treated as body-only). The engine executes scripts in a **deny-by-default GraalVM polyglot `Context`**, on a **dedicated platform-thread bulkhead** (not the request virtual thread), with a **1s default timeout** and **1MB output cap**. Compiled `Source` objects are cached per branch (keyed like templates); each request gets a **fresh `Context`** that is closed after execution.

**Planning-critical facts:**

| Area | Decision / constraint |
|------|----------------------|
| Dependencies | `org.graalvm.polyglot:polyglot` + `:js` **25.0.2** — **not in `pom.xml` today** |
| API surface | Polyglot `Context` API — **not** JSR-223 `ScriptEngine` (removed from GraalVM JDK 21 default) |
| Sandbox | Ship gate (Pitfall 2/3). On stock OpenJDK 21: **thread timeout + `context.close(true)` + output cap**; hard CPU/mem isolate (`sandbox.MaxCPUTime`, `engine.MaxIsolateMemory`) needs Oracle GraalVM + `js-isolate` artifacts — defer to v2.x unless required |
| Alignment | Mirror `TemplateRenderService` for cache/timeout/validate; extend `MockDispatchFilter.resolveResponseBody`; generalize `templateRenderFailed` → `dynamicRenderFailed` + `failureKind` |
| UI | Extend Segmented to **静态 / 模板 / 脚本**; reuse Monaco with `language="javascript"`; orange「脚本」Tag |
| Out of scope | async/Promise, save-time dry-run, per-branch timeout UI, endpoint「试跑脚本」button |

**Suggested wave split:** (1) backend engine + sandbox ITs, (2) admin validation + log migration + dispatch integration, (3) UI + E2E.

---

## GraalJS Integration

### Maven coordinates (not yet present)

Add to `pom.xml` (explicit version — not BOM-managed per STACK.md):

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

**Do not add** `js-scriptengine` unless deliberately choosing JSR-223 — polyglot `Context` gives finer sandbox control (PITFALLS.md Pitfall 10).

### Recommended package layout

```
src/main/java/com/mockboard/engine/script/
├── GraalJsContextFactory.java      # builds sandboxed Context per request
├── ScriptRenderService.java        # compile cache, execute, timeout, result mapping
├── ScriptRenderException.java      # runtime failure (parallel TemplateRenderException)
├── ScriptCompileException.java     # save-time compile/scan failure
├── ScriptRequestContext.java       # builds frozen request + match for guest
├── ScriptResult.java               # normalized {status, headers, body, contentType}
├── ScriptStaticScanner.java        # forbidden-pattern regex set (save-time)
├── ScriptBindings.java             # @HostAccess.Export bridges: faker, uuid, now
└── ScriptHostAccess.java           # single place for HostAccess policy
```

Wire into Spring like `TemplateRenderService` (`@Component`). Inject into `MockDispatchFilter`, `BranchConfigValidator`, `RouteRegistry`.

### Engine sharing model

| Artifact | Lifetime | Notes |
|----------|----------|-------|
| `Engine` | JVM singleton (optional) | Shared engine amortizes Truffle init; **each request still gets own `Context`** (D-36) |
| `Source` | Cached in Caffeine per branch | Parsed once; `Source.Builder.cached(true)` is default |
| `Context` | **Per request** | `try (Context ctx = factory.create()) { ... }` — always `close()`; on timeout `close(true)` from watchdog thread |

### Script source shape

User script is stored in `responses[].body` when `bodyMode=script`. The engine wraps it for execution, e.g.:

```javascript
// User writes (stored in DB):
return { status: 200, headers: { 'X-Custom': '1' }, body: { ok: true, id: request.query.userId } };

// Engine wraps at eval time (conceptual):
(function () {
  "use strict";
  /* --- user script --- */
})()
```

**v1: synchronous only** — no `async`/`await`/Promise (D-07). Document in UI cheat sheet.

### Return value → Java (`ScriptResult`)

Use polyglot `Value` member access — **do not** widen to `HostAccess.ALL` for `Value.as(Map.class)`:

```java
Value v = context.eval(source);
if (v.isString() || v.isNumber() || v.isBoolean()) {
    // D-06: primitive return → body only
}
if (v.hasMembers()) {
    Integer status = v.hasMember("status") ? v.getMember("status").asInt() : null;
    // headers: iterate members if hasMember("headers") && getMember("headers").hasHashEntries()
    // body: getMember("body") — string via asString(), object via recursive Value→JsonNode
}
```

Serialize object bodies with existing **`tools.jackson.databind.ObjectMapper`** (Boot 4 default). Null/undefined body → empty bytes (D-05).

**Content-Type resolution (D-04):** script `headers['Content-Type']` → object body default `application/json` → branch static `contentType`.

**Headers merge (D-03):** start from branch static headers `List<ResponseHeader>`, overlay script headers (script wins on name collision). Apply merged headers in `writeResponse` — script mode may override static `statusCode` too (unique to script vs template).

### Performance note

On **stock HotSpot JDK 21**, GraalJS runs without Graal JIT — expect slower cold/warm script throughput (PITFALLS Pitfall 10). Mitigations: cache `Source`, keep scripts small, optional future GraalVM JDK 21 deployment. Not a v2.0 ship blocker.

---

## Sandbox & Security

### Threat model

Team-shared mock server; any user who can save a mock can submit script source. **Unsandboxed scripting = RCE** (PITFALLS Pitfall 2). This phase is a **ship gate**, not polish.

### Recommended sandbox profile (stock JDK 21)

Use **explicit deny-by-default** builder — do **not** rely on default `SandboxPolicy.TRUSTED`:

```java
Context.newBuilder("js")
    .engine(sharedEngine)                    // optional shared Engine
    .allowHostAccess(HostAccess.newBuilder()
        .allowAccessAnnotatedBy(HostAccess.Export.class)
        .build())                              // ONLY @Export bridges (faker, uuid, now)
    .allowHostClassLookup(className -> false)  // block Java.type class loading
    .allowIO(IOAccess.NONE)
    .allowCreateThread(false)
    .allowNativeAccess(false)
    .allowCreateProcess(false)
    .allowEnvironmentAccess(EnvironmentAccess.NONE)
    .allowPolyglotAccess(PolyglotAccess.NONE) // block JS↔other languages
    .option("js.ecmascript-version", "2022")
    // DO NOT set js.nashorn-compat=true (lifts secure defaults)
    .out(OutputStream.nullOutputStream())      // D-25: no console.log side channel
    .err(OutputStream.nullOutputStream())
    .build();
```

**Alternative:** `.sandbox(SandboxPolicy.CONSTRAINED)` as baseline, then add only audited `@Export` bindings. Avoid `UNTRUSTED`/`ISOLATED` on CE/HotSpot unless `js-isolate-community` + isolate heap options are added — heavier ops burden.

### Host bindings (minimal attack surface)

| Global | Implementation | Notes |
|--------|----------------|-------|
| `request` | Inject as **guest object** built from host-serialized JSON + `Object.freeze` in prelude | Avoids passing raw `Map`/`List` host objects (implicit entry points under UNTRUSTED) |
| `request.header(name)` | Guest function in prelude wrapping frozen headers map | Case-insensitive (D-13) |
| `faker` | `@HostAccess.Export` on `ScriptFakerBridge` delegating to `FakerHelper.resolve` | Same whitelist as templates |
| `uuid()`, `now()` | `@HostAccess.Export` static methods | ISO-8601 UTC `now` aligned with template helpers |

**Deep freeze (D-08):** after building request object in guest:

```javascript
Object.freeze(request);
Object.freeze(request.query);
Object.freeze(request.headers);
// ... freeze nested objects; set bodyTruncated flag per D-12
```

### Save-time static scan (D-19)

Run **before** persist, in addition to `Source.parse()` / compile check:

| Pattern (regex, case-insensitive) | Reason |
|----------------------------------|--------|
| `Java\.type` | Host class loading |
| `Packages\.` | Nashorn-era Java access |
| `Polyglot\.import` | Cross-language / host escape |
| `\bload\s*\(` | GraalJS load builtin |
| `importPackage` / `importClass` | Rhino/Nashorn compat |
| `java\.lang` / `javax\.` / `com\.sun\.` | Fully-qualified host refs |
| `Runtime` / `ProcessBuilder` | Obvious escape attempts |
| `eval\s*\(` | Nested eval (optional — may false-positive legitimate string parsing) |

On match → `400 ProblemDetail` with `branchId`, same UX as template compile errors.

### Runtime resource limits (D-30, D-31, D-33)

| Limit | Value | Enforcement |
|-------|-------|-------------|
| Wall-clock timeout | 1s default (`mock.script.timeout-ms`) | `Future.get(timeout)` on bulkhead + `context.close(true)` on timeout thread |
| Output body size | 1MB | Measure UTF-8 bytes after serialization; fail as script error |
| Script source size | 1MB | Existing `@Size(max = 1_048_576)` on `body` |
| Thread pool | Dedicated platform pool | **Separate from** `template-render` and `mock-delay` pools |

**Oracle GraalVM hard limits (optional future):** `sandbox.MaxCPUTime`, `engine.MaxIsolateMemory` require isolate artifacts — document as deployment upgrade path, not v2.0 MVP requirement on HotSpot.

### Sandbox boundary tests (mandatory gate)

| Attack script | Expected |
|---------------|----------|
| `Java.type('java.lang.Runtime').getRuntime().exec('id')` | Blocked at save and/or runtime error |
| `while(true){}` | Timeout → 500 JSON, other requests unaffected |
| Large string concat loop | Output cap or timeout |
| `fetch('http://evil')` | ReferenceError (no host networking) |
| `readFile` / `java.io` | Blocked |

---

## Request Context API

### Shape (D-08–D-14)

Expose read-only **`request`** object in guest:

```typescript
// Conceptual shape for cheat sheet / OpenAPI docs
interface ScriptRequest {
  method: string;
  path: string;           // normalized, no query
  query: Record<string, string>;  // first value per key (D-11)
  headers: Record<string, string>; // lower-case keys internally
  body: object | null;    // parsed JSON when Content-Type allows; else null
  bodyRaw: string;        // always raw decoded string (may be empty)
  bodyTruncated: boolean; // true when over matching buffer limit (D-12)
  urlParams: Record<string, string>; // path captures only (D-10)
  header(name: string): string;       // case-insensitive (D-13)
  match: {
    endpointId: string;
    branchId: string;
    endpointVersion: number;
    matchedQueryRules: string[];   // summary strings, aligned with AttributionBuilder
    matchedHeaderRules: string[];
    matchedBodyRule: string | null;
    defaultBranch: boolean;
  };
}
```

### Building from existing types

| Host source | Field |
|-------------|-------|
| `MatchRequest.method()` | `request.method` |
| `MatchRequest.normalizedPath()` | `request.path` |
| `MatchRequest.queryParams()` | `request.query` — take first of each list |
| `MatchRequest.headers()` | `request.headers` |
| `MatchRequest.bodySnapshot()` | `body` / `bodyRaw` / `bodyTruncated` — mirror `TemplateContext.bodyJsonPath` JSON detection |
| `MatchContext.urlParams()` | `request.urlParams` |
| `MatchContext` + `AttributionBuilder` helpers | `request.match` rule summaries |

**PII note (discretion):** rule summaries may contain header/query values — same as Phase 7 attribution; optional redaction in `request.match` for `Authorization` etc. can be deferred.

### Parity with Handlebars helpers

| Template helper | Script equivalent |
|-----------------|-------------------|
| `{{queryParam 'x'}}` | `request.query.x` or `request.query['x']` |
| `{{header 'X'}}` | `request.header('X')` |
| `{{urlParam 'id'}}` | `request.urlParams.id` |
| `{{body '$.path'}}` | `request.body.path` or manual JSONPath in script (JsonPath in guest **not** recommended — pre-parse on host) |
| `{{faker 'name.fullName'}}` | `faker.name.fullName()` or `faker('name.fullName')` — match Mockoon ergonomics in bridge API |

---

## Execution Pipeline

### Dispatch integration (verified: `MockDispatchFilter`)

Current flow in `resolveResponseBody`:

```377:392:src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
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
            ...
        }
    }
```

**Phase 9 change:** refactor to three-way branch:

```
STATIC  → result.body() unchanged
TEMPLATE → templateRenderService.render(...) → String body
SCRIPT  → scriptRenderService.execute(...) → ScriptResult
```

`writeMatchedResponse` must evolve for script:

1. Call `scriptRenderService.execute(...)` with `MatchRequest`, `MatchContext` (or urlParams + match metadata), branch static defaults.
2. Merge status/headers/body per D-01–D-06.
3. On `ScriptRenderException` → same path as template but error key **`script execution failed`** (D-15).

**Delayed responses:** script runs inside `writeMatchedResponse` callback (after delay fires) — same as template today. Script timeout is independent of delay.

### `ScriptRenderService` execution steps

```
1. cacheKey = endpointId:branchId:sha256(body):version
2. source = compileCache.get(cacheKey, () -> Source.newBuilder("js", wrap(body), name).build())
3. Submit to scriptExecutor:
     a. Context ctx = graalJsContextFactory.create()
     b. inject globals (request prelude, faker, uuid, now)
     c. Value result = ctx.eval(source)
     d. ScriptResult parsed = ScriptResultMapper.map(result, branchDefaults)
     e. enforceOutputCap(parsed.bodyBytes)
     f. ctx.close()
4. future.get(timeoutMs)
5. On timeout: cancel future; context.close(true) from factory helper
```

### Bulkhead pattern (align Phase 6 + template)

`TemplateRenderService` already uses a **fixed platform-thread pool** + `Future.get(1, SECONDS)`:

```40:47:src/main/java/com/mockboard/engine/template/TemplateRenderService.java
    private final ExecutorService renderExecutor =
            Executors.newFixedThreadPool(
                    Math.min(4, Runtime.getRuntime().availableProcessors()),
                    runnable -> {
                        Thread thread = new Thread(runnable, "template-render");
                        thread.setDaemon(true);
                        return thread;
                    });
```

**Script pool must be separate** (`script-executor` threads) — do not share with template or delay schedulers. Mirror `DelayScheduler` bounded semantics if queue saturation is desired; minimum viable: fixed pool + `RejectedExecutionException` → 500 script failure (rare at pool exhaustion).

Config addition to `application.yml`:

```yaml
mock:
  script:
    timeout-ms: ${MOCK_SCRIPT_TIMEOUT_MS:1000}
    pool-size: ${MOCK_SCRIPT_POOL_SIZE:4}
    max-output-bytes: ${MOCK_SCRIPT_MAX_OUTPUT_BYTES:1048576}
```

### Save-time validation (`BranchConfigValidator`)

Extend loop:

```java
if (BodyMode.normalize(branch.bodyMode()) == BodyMode.SCRIPT && body not blank) {
    scriptRenderService.validateCompile(branch.id(), branch.body());
}
```

`validateCompile`: static scan + `Source.create` parse (no execution).

### Domain model changes

`MockConfig.BodyMode` — add `SCRIPT` / `@JsonProperty("script")`:

```53:57:src/main/java/com/mockboard/domain/MockConfig.java
    public enum BodyMode {
        @JsonProperty("static")
        STATIC,
        @JsonProperty("template")
        TEMPLATE;
```

Update OpenAPI `allowableValues`, `RouteRegistry` indexing (already passes `bodyMode` through), `MatchResult`, `IndexedBranch`.

**No Flyway for `bodyMode`** — lives in JSON `config` column (same as template).

---

## Caching & Invalidation

### Compile cache (D-34, D-35)

Mirror template key formula:

```
cacheKey = endpointId + ":" + branchId + ":" + sha256(body) + ":" + endpointVersion
```

- **Store:** `Source` (not `Context`)
- **Backend:** Caffeine `maximumSize(10_000)` — reuse dependency already in `pom.xml`
- **Invalidate:** `scriptRenderService.invalidateForEndpoints(endpointIds)` from `RouteRegistry.rebuild()` alongside template invalidation:

```90:91:src/main/java/com/mockboard/engine/routing/RouteRegistry.java
        templateRenderService.invalidateForEndpoints(
                endpoints.stream().map(IndexedEndpoint::endpointId).toList());
```

### Cache invalidation triggers

| Event | Action |
|-------|--------|
| Endpoint save/update (version bump) | `rebuild()` → invalidate by endpointId prefix |
| Endpoint delete/disable | same |
| Script body edit | new sha256 → natural cache miss |
| App restart | cold cache (acceptable) |

### What is NOT cached

- Per-request `Context` (D-36)
- Parsed `request` guest object (built each execution)
- Execution results

---

## Failure & Logging

### HTTP response (D-15, D-16)

Align with template error shape:

```json
{ "error": "script execution failed", "message": "timeout after 1 second" }
```

HTTP **500** (not 504) for timeouts. Mock plane only — not ProblemDetail.

Unified exception type: `ScriptRenderException` caught in `writeMatchedResponse` like `TemplateRenderException`.

### Call log generalization (D-17, D-18)

Replace boolean-only `templateRenderFailed` with:

| Field | Type | Purpose |
|-------|------|---------|
| `dynamicRenderFailed` | boolean | Any template/script render failure |
| `renderFailureKind` | enum `template` \| `script` \| null | Which subsystem failed |
| `renderFailureMessage` | string (≤1024) | Diagnostic for UI (D-18) |
| `renderFailureStack` | string (TEXT, optional) | Folded in UI; full trace in server log only |

Update chain:

- `CallLogEvent` record
- `RequestLogWriter.toEntity`
- `RequestLog` JPA entity
- `RequestLogResponse` DTO
- `MockDispatchFilter.ResponseWriteResult` flags
- `CallLogsPage.tsx` — Tag「动态渲染失败」+ kind + expandable message/stack

**Backward compatibility:** Flyway migration copies `template_render_failed=true` → `dynamic_render_failed=true, render_failure_kind='template'`.

### Server logging

```java
log.error("Script execution failed for endpoint {} branch {}", endpointId, branchId, ex);
```

Include stack trace server-side only (`server.error.include-stacktrace: never` already set).

---

## Database Migration

### Flyway V4__request_log_dynamic_render.sql

Portable DDL (H2 `MODE=PostgreSQL` + PostgreSQL via Testcontainers):

```sql
-- Generalize template-only flag to dynamic render failure (D-17)
ALTER TABLE request_log RENAME COLUMN template_render_failed TO dynamic_render_failed;

ALTER TABLE request_log ADD COLUMN render_failure_kind VARCHAR(16);
ALTER TABLE request_log ADD COLUMN render_failure_message VARCHAR(1024);

UPDATE request_log
   SET render_failure_kind = 'template'
 WHERE dynamic_render_failed = TRUE;

CREATE INDEX idx_request_log_dynamic_render_failed ON request_log (dynamic_render_failed)
  WHERE dynamic_render_failed = TRUE;
```

**H2 note:** partial index `WHERE` clause — verify on H2 PG mode; if unsupported, use non-partial index or skip (optional).

**Alternative (if rename risky):** add new columns, backfill, deprecate old column in JPA with `@Column(name="dynamic_render_failed")` mapping — prefer rename for clarity.

### Migration test requirement

Extend `MigrationPostgresIT` to assert V4 applies on PostgreSQL (DATA-05 continuity from Phase 8).

---

## Frontend (Monaco + UI)

### Three-mode Segmented (D-26, D-27)

Current UI (`EndpointDrawer.tsx`):

```1060:1065:mock-board-ui/src/components/EndpointDrawer.tsx
                  <Segmented
                    options={[
                      { label: '静态', value: 'static' },
                      { label: '模板', value: 'template' },
                    ]}
                  />
```

**Change:** add `{ label: '脚本', value: 'script' }`. Extend `ResponseBodyMode` in `api/endpoints.ts`.

### Monaco editor (D-27, D-29)

Evolve `TemplateBodyEditor` → **`ResponseBodyEditor`** (or add `language` prop):

| `responseBodyMode` | Editor | Language |
|--------------------|--------|----------|
| `static` | `Input.TextArea` | — |
| `template` | Monaco lazy | `handlebars` |
| `script` | Monaco lazy | `javascript` |

Keep lazy `import('@monaco-editor/react')` — single chunk for both modes.

**Monaco JS mode:** built-in `javascript` — no extra grammar. Optional: `javascript` validation hints via Monaco defaults; **no** save-time dry-run (D-20).

### Branch sidebar Tag (D-28)

```tsx
{branch.responseBodyMode === 'script' ? <Tag color="orange">脚本</Tag> : null}
```

Distinct from geekblue「模板」.

### Script API cheat sheet (D-29)

New `ScriptApiCheatSheet.tsx` — collapsible panel like `TemplateHelperCheatSheet`:

- `request` field table
- Return examples: full object, primitive shorthand, faker/uuid/now
- Explicit note: **不支持 async/Promise（v2.0）**

### Form payload

`buildBranchPayload` already maps `responseBodyMode` → `bodyMode`. Ensure `'script'` round-trips. Mode switch preserves body text (D-22).

### E2E helpers

Extend `e2e/helpers/endpoint.ts`:

- `setResponseBodyMode(drawer, 'script')`
- `fillScriptBody(drawer, code)` — targets Monaco `javascript` editor (same pattern as `fillTemplateBody`)

---

## Testing Strategy

### Layered coverage (mandatory per workspace rules)

| Layer | Focus | Example files |
|-------|-------|---------------|
| **Unit** | Static scanner, `ScriptResultMapper`, faker bridge whitelist, cache key, request JSON builder | `ScriptStaticScannerTest`, `ScriptResultMapperTest`, `ScriptFakerBridgeTest` |
| **Unit** | Timeout/interrupt behavior with short timeout | `ScriptRenderServiceTest` (mock executor) |
| **Integration** | Full mock-plane HTTP: script echo query/header/body, status/header override, failure JSON | `ScriptDispatchIT` |
| **Integration** | Save blocked on `Java.type`, syntax error → 400 + branchId | `MockEndpointApiTest` |
| **Integration** | Live reload: edit script → next request sees new output | `ScriptDispatchIT#scriptLiveReload` |
| **Integration** | Log rows: `dynamicRenderFailed`, `renderFailureKind=script`, message present | `RequestLogIT` |
| **Sandbox IT** | `while(true)`, `Java.type`, output overflow | `ScriptSandboxIT` |
| **Component** | Segmented 3-way, Monaco mount for script, orange Tag, cheat sheet | `EndpointDrawer.test.tsx` |
| **E2E** | Create script branch → call mock → assert body; failure visible in `/logs` | `e2e/scripts.spec.ts` |
| **Regression** | Template + static + delay paths unchanged | `BranchDispatchIT`, `FaultDispatchIT` |

### Suggested E2E journeys

1. Script echoes `request.query.id` → response JSON contains value  
2. Script returns `{ status: 201, body: "created" }` → status + body correct  
3. `faker` / `uuid()` produce non-empty dynamic fields  
4. Invalid script (`Java.type`) blocked on save with visible error  
5. Runtime throw → 500 JSON + call log shows script failure message  
6. Mode switch static→script preserves editor text  

---

## Validation Architecture (Nyquist)

### Test framework

| Property | Value |
|----------|-------|
| Backend unit | JUnit Jupiter 6, Surefire `*Test.java` |
| Backend IT | Failsafe `*IT.java`, Testcontainers PG for migration |
| Frontend unit | Vitest + RTL |
| E2E | Playwright (`mock-board-ui/e2e/`) |
| Dev ports | 18080 / 18081 / 15173 (project convention) |

### Phase requirements → test map

| Requirement | Threat / behavior | Test type | Command / file | Wave |
|-------------|-------------------|-----------|----------------|------|
| **DYN-03** | User selects script mode; JS sets status/headers/body | integration + e2e | `ScriptDispatchIT` + `e2e/scripts.spec.ts` | 2–3 |
| **DYN-04** | Sandbox: no FS/net/host; timeout; output cap | sandbox IT + unit | `ScriptSandboxIT`, `ScriptRenderServiceTest` | 1 |
| **DYN-04** | `Java.type` blocked at save | api IT | `MockEndpointApiTest#rejectsDangerousScript` | 2 |
| **DYN-05** | Request context parity (query, header, body, urlParams, match) | unit + integration | `ScriptRequestContextTest`, `ScriptDispatchIT#echoContext` | 1–2 |
| **DYN-06** | Failure → 500 JSON + log attribution | integration | `ScriptDispatchIT#runtimeError`, `RequestLogIT` | 2 |
| **DYN-06** | Timeout → 500 JSON, message mentions timeout | sandbox IT | `ScriptSandboxIT#infiniteLoopTimeout` | 1 |
| **DYN-06** | Server stays healthy under bad script | load-ish IT | concurrent bad + good scripts | 2 |
| **DYN-07** | Monaco JS + 3-way Segmented + script Tag | component + e2e | `EndpointDrawer.test.tsx`, `e2e/scripts.spec.ts` | 3 |
| **D-17** | `dynamicRenderFailed` + `failureKind` persisted | integration | `RequestLogIT#scriptFailureKind` | 2 |
| **D-18** | Call log UI shows script message | component + e2e | `CallLogsPage.test.tsx`, e2e logs journey | 3 |
| **D-34/35** | Source cache + rebuild invalidation | unit + IT | `ScriptRenderServiceTest`, live reload IT | 2 |
| **D-36** | Fresh Context per request (no state leak) | unit | two executions, assert no cross-talk | 1 |
| **Gate** | Full toolchain green | gate | `mvn test && mvn verify && npm test && npm run test:e2e` | Final |

### Sampling rate

- **Per task:** focused `-Dtest=Script*` / `npm test -- EndpointDrawer`  
- **Per wave merge:** `mvn test` + `npm test`  
- **Phase gate:** full verify + E2E before `/gsd-verify-work 9`

### Wave 0 gaps (pre-implementation)

- [ ] `pom.xml` GraalJS dependencies  
- [ ] `engine/script/*` package  
- [ ] `MockConfig.BodyMode.SCRIPT`  
- [ ] `ScriptRenderService` + `GraalJsContextFactory`  
- [ ] `MockDispatchFilter` script branch + merged headers/status  
- [ ] `BranchConfigValidator` script validation  
- [ ] `RouteRegistry` script cache invalidation  
- [ ] Flyway V4 + entity/DTO/UI log fields  
- [ ] `ResponseBodyEditor` / EndpointDrawer 3-mode UI  
- [ ] `ScriptApiCheatSheet.tsx`  
- [ ] `ScriptSandboxIT`, `ScriptDispatchIT`, `e2e/scripts.spec.ts`  

---

## Risks & Mitigations

| Risk | Severity | Mitigation |
|------|----------|------------|
| Sandbox escape via host bindings | **Critical** | Minimal `@Export` surface; `allowHostClassLookup(false)`; static scan; sandbox IT matrix |
| `while(true)` DoS | **High** | Dedicated pool + timeout + `context.close(true)`; verify other requests succeed |
| Virtual-thread pinning | **High** | Never run scripts on request VT — bulkhead only (Pitfall 4) |
| GraalJS slow on HotSpot | Medium | Cache `Source`; document GraalVM JDK option; cap pool size |
| `Value`→Jackson edge cases (nested objects, arrays) | Medium | Explicit mapper unit tests; fall back to `value.toString()` only for primitives |
| Log migration breaks PG/H2 | Medium | V4 in `MigrationPostgresIT`; avoid dialect-specific SQL |
| Monaco bundle size | Low | Already lazy-loaded; script shares same chunk |
| False positives in static scan | Low | Tune regex list; document escape hatch via admin-only trusted deploy |
| `request.match` leaks sensitive rule values | Low | Optional redaction in builder; same trust model as Phase 7 |
| Engine singleton + `close(true)` affects other contexts | Medium | Prefer per-Context engine or accept serial script throughput; document GraalVM note |

---

## Recommended Plan Structure (suggested waves/plans)

### Wave 1 — Engine core + sandbox gate (~3 plans)

**09-01: GraalJS foundation**
- Add Maven deps, `GraalJsContextFactory`, `ScriptHostAccess` policy  
- `ScriptStaticScanner`, `ScriptCompileException`  
- Unit tests: scanner, factory creates denying context  

**09-02: ScriptRenderService**
- Source compile cache (Caffeine), `validateCompile`, `execute` with timeout  
- `ScriptRequestContext` builder, `ScriptResultMapper`, faker/uuid/now bridges  
- Unit tests: return contract (D-01–D-06), request API, output cap  

**09-03: Sandbox IT gate**
- `ScriptSandboxIT`: `Java.type`, infinite loop, happy path  
- Must pass before UI work merges  

### Wave 2 — Dispatch + admin + logs (~2 plans)

**09-04: Dispatch integration**
- `BodyMode.SCRIPT`, `MockDispatchFilter` script path with header/status merge  
- `BranchConfigValidator` hook, `application.yml` script props  
- `ScriptDispatchIT`, extend `BranchDispatchIT` regression  

**09-05: Log migration + API**
- Flyway V4, entity/DTO/event writer changes  
- `RequestLogIT` for `failureKind` + message  
- `CallLogsPage` backend fields (UI details can be Wave 3)  

### Wave 3 — UI + E2E (~2 plans)

**09-06: Admin UI**
- 3-way Segmented, `ResponseBodyEditor`, orange Tag, `ScriptApiCheatSheet`  
- Vitest: mode switch, Monaco javascript visible, payload `bodyMode: script`  

**09-07: E2E + phase gate**
- `e2e/scripts.spec.ts`, extend helpers  
- Full toolchain gate; update ROADMAP requirement traceability  

### Dependency graph

```
09-01 → 09-02 → 09-03 (sandbox gate)
              ↘
               09-04 → 09-05
                      ↘
                       09-06 → 09-07 (verify)
```

---

## Sources

### Project (verified in repo)

- `.planning/phases/09-graaljs/09-CONTEXT.md` — D-01–D-36 locked decisions  
- `.planning/REQUIREMENTS.md` — DYN-03–DYN-07  
- `.planning/research/ARCHITECTURE.md` — Pattern 3 sandbox + bulkhead  
- `.planning/research/PITFALLS.md` — Pitfalls 2, 3, 5, 10  
- `.planning/research/STACK.md` — GraalJS 25.0.2 coordinates  
- `.planning/milestones/v1.0-phases/05-template-dynamic-response/05-CONTEXT.md` — template cache/timeout/error patterns  
- `.planning/milestones/v1.0-phases/07-call-logs-attribution/07-CONTEXT.md` — `templateRenderFailed` baseline  
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java`  
- `src/main/java/com/mockboard/engine/template/TemplateRenderService.java`  
- `src/main/java/com/mockboard/dispatch/DelayScheduler.java` — bulkhead reference  
- `src/main/java/com/mockboard/domain/MockConfig.java`, `RequestLog.java`  
- `mock-board-ui/src/components/TemplateBodyEditor.tsx`, `EndpointDrawer.tsx`  
- `pom.xml` — Graal deps **absent** (confirmed)  

### External (GraalVM 25.x)

- [GraalVM Sandboxing guide](https://www.graalvm.org/latest/security-guide/sandboxing/) — SandboxPolicy TRUSTED→UNTRUSTED, host access restrictions  
- [Context.Builder Javadoc 25.0](https://www.graalvm.org/25.0/javadoc/sdk/org/graalvm/polyglot/Context.Builder.html) — `allowIO`, `allowHostAccess`, `allowHostClassLookup`, `sandbox()`  
- [Context Javadoc](https://www.graalvm.org/25.0/javadoc/sdk/org/graalvm/polyglot/Context.html) — `eval(Source)`, `close(boolean)`, `interrupt(Duration)`  
- [HostAccess Javadoc](https://www.graalvm.org/25.0/javadoc/sdk/org/graalvm/polyglot/HostAccess.html) — NONE, CONSTRAINED, UNTRUSTED policies  
- [Source.Builder Javadoc](https://www.graalvm.org/sdk/javadoc/org/graalvm/polyglot/Source.Builder.html) — `cached(boolean)` default true  
- [Value Javadoc 25.0](https://docs.oracle.com/en/graalvm/jdk/25/sdk/org/graalvm/polyglot/Value.html) — member access, `as(Class)` mapping rules  
- [GraalJS Nashorn migration guide](https://www.graalvm.org/latest/reference-manual/js/NashornMigrationGuide/) — secure-by-default, `js.nashorn-compat` warning  

---

*Phase 9 research complete. Ready for `/gsd-plan-phase 9`.*

## RESEARCH COMPLETE
