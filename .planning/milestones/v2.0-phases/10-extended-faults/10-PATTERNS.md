# Phase 10: Extended Faults - Pattern Map

**Mapped:** 2026-07-21
**Files analyzed:** 22
**Analogs found:** 20 / 22

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `domain/MockConfig.java` (`ResponseBranch` + enums) | model | CRUD | same file (`BodyMode` + `delayMs`) | exact |
| `engine/matching/IndexedBranch.java` | model | transform | same file (`delayMs` field) | exact |
| `engine/matching/MatchResult.java` | model | transform | same file (`from` + `delayMs`) | exact |
| `engine/routing/RouteRegistry.java` | service | transform | same file (`toIndexedEndpoint`) | exact |
| `admin/BranchConfigValidator.java` | utility | request-response | same file (template/script compile gate) | exact |
| `admin/EndpointMigrationRunner.java` | service | batch | same file (`ResponseBranch` constructors) | role-match |
| `dispatch/MockDispatchFilter.java` | middleware | request-response | same file (`dispatchWithDelay` / saturated) | exact |
| `dispatch/MockDispatchFilterConfig.java` | config | request-response | same file (`DelayScheduler` bean wiring) | exact |
| `dispatch/DelayScheduler.java` | service | request-response | **reuse as-is** | exact |
| `dispatch/ExtendedFaultExecutor.java` *(new)* | service | request-response | `MockDispatchFilter.writeDelayPoolSaturated` + `writeMatchedResponse` branch | role-match |
| `dispatch/MalformedResponseFactory.java` *(new)* | utility | transform | RESEARCH byte rules; unit style from `GraalJsContextFactoryTest` | partial |
| `dispatch/TomcatConnectionFaults.java` *(new)* | utility | request-response | none in-repo (Tomcat socket unwrap) | none |
| `logging/AttributionBuilder.java` (+ filter log path) | utility | request-response | same file (`summarize` / `DELAY_SATURATED`) | role-match |
| `test/.../FaultDispatchIT.java` | test | request-response | same file (delay + live reload) | exact |
| `test/.../FaultDispatchSaturatedIT.java` | test | request-response | same file (tiny pool 503) | exact |
| `test/.../MalformedResponseFactoryTest.java` *(new)* | test | transform | `GraalJsContextFactoryTest` | role-match |
| `test/.../MockEndpointApiTest.java` | test | CRUD | same file (`rejectsDelayMsZero`) | exact |
| `mock-board-ui/src/api/endpoints.ts` | model | CRUD | same file (`delayMs` on `ResponseBranch`) | exact |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | component | CRUD | same file (delay Form.Item + Tags + copy) | exact |
| `mock-board-ui/src/components/EndpointDrawer.test.tsx` | test | CRUD | same file (`describe('delayMs')`) | exact |
| `mock-board-ui/e2e/faults.spec.ts` | test | request-response | same file (Phase 6 journeys) | exact |
| `mock-board-ui/e2e/helpers/endpoint.ts` | utility | request-response | same file (`setBranchDelay` / `fillBranchResponse`) | exact |

## Pattern Assignments

### `domain/MockConfig.java` (model, CRUD)

**Analog:** `src/main/java/com/mockboard/domain/MockConfig.java`

**Imports / enum wire style** (lines 53–59) — copy for `FaultMode` / `TimeoutStyle` / `MalformedPreset`:
```java
public enum BodyMode {
    @JsonProperty("static")
    STATIC,
    @JsonProperty("template")
    TEMPLATE,
    @JsonProperty("script")
    SCRIPT;
```

**Flat nullable field + Bean Validation** (lines 193–198) — append fault fields after `delayMs` the same way:
```java
@Schema(
                description = "Fixed response delay in milliseconds; omit or null for no delay",
                example = "500")
        @Min(1)
        @Max(60_000)
        Integer delayMs) {}
```

**Constructor churn:** every `new ResponseBranch(...)` in `emptyDefaultBranch` / `ensureResponses` and all tests must grow trailing `null, null, null` (or typed values) for `faultMode`, `timeoutStyle`, `malformedPreset`. Keep `@JsonIgnoreProperties(ignoreUnknown = true)` on the outer record — no Flyway.

---

### `IndexedBranch.java` + `MatchResult.java` (model, transform)

**Analog:** same records — Phase 6 `delayMs` threading.

**IndexedBranch** (lines 11–25):
```java
public record IndexedBranch(
        String branchId,
        // ... matchers + response payload ...
        MockConfig.BodyMode bodyMode,
        String body,
        Integer delayMs) {}
```

**MatchResult.from** (lines 30–41) — extend constructor + `from` to carry `faultMode` / `timeoutStyle` / `malformedPreset` (body string already present for malformed raw source):
```java
public static MatchResult from(IndexedEndpoint endpoint, IndexedBranch branch, Map<String, String> urlParams) {
    return new MatchResult(
            endpoint.endpointId(),
            endpoint.endpointVersion(),
            branch.branchId(),
            branch.bodyMode(),
            urlParams,
            branch.statusCode(),
            branch.body(),
            branch.contentType(),
            branch.headers() != null ? branch.headers() : List.of(),
            branch.delayMs());
}
```

---

### `RouteRegistry.java` (service, transform)

**Analog:** `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` `toIndexedEndpoint`

**Core indexing** (lines 121–146) — pass new fields alongside `rb.delayMs()`:
```java
branches.add(new IndexedBranch(
        rb.id(),
        i,
        rb.enabled(),
        rb.isDefault(),
        // ... compiled rules ...
        MockConfig.BodyMode.normalize(rb.bodyMode()),
        rb.body(),
        rb.delayMs()));
```

**Pitfall:** omitting fields here breaks LIVE-01 (DB has faultMode, mock plane ignores).

---

### `BranchConfigValidator.java` (utility, request-response)

**Analog:** `src/main/java/com/mockboard/admin/BranchConfigValidator.java`

**Imports + component shape** (lines 1–21):
```java
@Component
class BranchConfigValidator {
    private final TemplateRenderService templateRenderService;
    private final ScriptRenderService scriptRenderService;
    // ...
    void validate(List<MockConfig.ResponseBranch> responses) {
```

**Error handling** — throw `IllegalArgumentException` (mapped to 400 by `GlobalExceptionHandler`):
```java
if (defaultCount != 1) {
    throw new IllegalArgumentException("Exactly one response branch must have isDefault=true");
}
```

**Add cross-field loop** inside the existing `for (ResponseBranch branch : responses)` after compile checks:

| faultMode | Required | Forbidden |
|-----------|----------|-----------|
| null | — | `timeoutStyle`, `malformedPreset` null |
| timeout | `timeoutStyle`, `delayMs` | `malformedPreset` |
| connection_reset | — | `timeoutStyle`, `malformedPreset` |
| malformed | `malformedPreset` | `timeoutStyle` |

Field `@Min/@Max` on `delayMs` already rejects 0 / >60_000 via Bean Validation (`MockEndpointApiTest#rejectsDelayMsZero`).

**Auth:** none (admin API unauthenticated in v1).

---

### `MockDispatchFilter.java` (middleware, request-response)

**Analog:** same file — delay async spine.

**Async gate today** (lines 120–133) — broaden:
```java
if (result.delayMs() != null) {
    dispatchWithDelay(...);
    return;
}
```
→ `boolean needsAsync = result.delayMs() != null || result.faultMode() != null;`  
→ `long waitMs = result.delayMs() != null ? result.delayMs() : 0L;`  
Always `delayScheduler.schedule(waitMs, ...)` for extended faults (including 0).

**On-fire path** (lines 213–219) — branch before render:
```java
writeResult = writeMatchedResponse(asyncResponse, result, matchRequest, context, ...);
```
→ if `faultMode != null` call `extendedFaultExecutor.apply(...)`; else existing `writeMatchedResponse`.

**Saturated path — do not change** (lines 252–265, 379–394):
```java
if (delayResult instanceof DelayResult.Rejected) {
    ResponseWriteResult writeResult = writeDelayPoolSaturated(response);
    finalizeLog(..., LogOutcome.DELAY_SATURATED, ...);
}
```
Flat JSON `{"error":"delay pool saturated",...}` — gateway 504 must use the same flat `error` key style.

**Gateway write pattern** — mirror saturated / no-match:
```java
response.setStatus(504);
response.setContentType("application/json");
objectMapper.writeValue(response.getOutputStream(), Map.of("error", "gateway timeout"));
```

**Logging minimal** (lines 407–447): keep `LogOutcome.MATCHED` for applied faults; `statusCode` 504 / 200 / **0** for close|RST; prefix `attributionSummary` (e.g. `扩展故障:timeout/close`) via `AttributionBuilder` or a thin wrapper before `CallLogEvent`.

---

### `MockDispatchFilterConfig.java` (config, request-response)

**Analog:** same file — wire `DelayScheduler` then filter.

**Bean wiring** (lines 22–67):
```java
@Bean
public DelayScheduler delayScheduler(...) { return new DelayScheduler(poolSize, queueCapacity); }

@Bean
public FilterRegistrationBean<MockDispatchFilter> mockDispatchFilter(
        ...,
        DelayScheduler delayScheduler,
        RequestLogWriter requestLogWriter,
        ObjectMapper objectMapper) {
    registration.setFilter(new MockDispatchFilter(..., delayScheduler, requestLogWriter, objectMapper));
    registration.setAsyncSupported(true);
```

Add `@Bean ExtendedFaultExecutor` (and inject into filter ctor) the same way. Prefer package-private/public class under `dispatch/`.

---

### `DelayScheduler.java` (service, request-response) — **reuse**

**Analog:** itself. `schedule(0, onFire)` already supported (lines 42–66). Do **not** add a second pool. Unit regression: existing `DelaySchedulerTest`.

---

### `ExtendedFaultExecutor.java` *(new)* (service, request-response)

**Analog:** `MockDispatchFilter` write helpers + RESEARCH dispatch sketch.

**Core pattern to copy:**
1. Switch on `MatchResult.faultMode()`.
2. `timeout` + `gateway` → complete HTTP write (504 JSON) — **no** socket abort.
3. `timeout` + `close` → `TomcatConnectionFaults.closeEstablishedConnection(request)` (graceful FIN).
4. `connection_reset` → `TomcatConnectionFaults.resetConnection(request)` (`SO_LINGER(0)` then close).
5. `malformed` → `MalformedResponseFactory` then write bytes / CL / truncate + optional close.

Return `ResponseWriteResult`-compatible status/contentType/size for `finalizeLog` (filter-private record today — either package-visible result type or executor returns ints the filter wraps).

**Never** call `TemplateRenderService` / `ScriptRenderService` on this path.

---

### `MalformedResponseFactory.java` *(new)* (utility, transform)

**Analog:** none for production byte rules — follow RESEARCH locked table; unit style from `GraalJsContextFactoryTest`.

| Preset | Rule |
|--------|------|
| `truncated_body` | UTF-8 bytes (empty → `"{}"`); CL = full length; write `max(1, len/2)`; graceful close remainder |
| `wrong_content_length` | write all bytes; CL = `len + 17` |
| `invalid_json` | blank → `"!"`; else replace first char with `'!'`; correct CL; CT `application/json`; status 200 |

Pure static/factory methods — no Spring DI required.

---

### `TomcatConnectionFaults.java` *(new)* (utility, request-response)

**Analog:** **none** in codebase. Implement per RESEARCH Pattern 2 (unwrap Catalina `Request` → `SocketWrapperBase` → NIO `Socket`; close vs `setSoLinger(true, 0)`). Separate methods `closeEstablishedConnection` / `resetConnection` — D-08.

---

### `FaultDispatchIT.java` / `FaultDispatchSaturatedIT.java` (test, request-response)

**Analog:** same ITs.

**Scaffold** (FaultDispatchIT lines 44–75, 460–505):
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FaultDispatchIT {
    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) { ... }
    private RestClient mockClient() { return RestClient.create("http://localhost:" + mockPort); }
    private static MockConfig.ResponseBranch delayedBranch(int delayMs, String body) { ... }
}
```

**Add methods** (or sibling `ExtendedFaultDispatchIT`):
- `timeoutGateway` — RestClient assert 504 + `"error":"gateway timeout"` + elapsed ≥ delay.
- `timeoutCloseDistinctFromRst` / `connectionReset` — raw `HttpClient`/`Socket`; EOF vs `Connection reset`.
- At least **two** observable extended faults (roadmap success #6).
- Keep Phase 6 delay/error tests green.

**Saturation regression** — `FaultDispatchSaturatedIT` tiny pool (`pool-size=1`, `queue-capacity=0`); optionally fire concurrent `faultMode` schedules and assert same 503 JSON.

---

### `MockEndpointApiTest.java` (test, CRUD)

**Analog:** `rejectsDelayMsZero` / `rejectsDelayMsOverMax` / `acceptsNullDelayMs` (lines 821–864).

```java
@Test
void rejectsDelayMsZero() {
    MockConfig invalidConfig = new MockConfig(null, List.of(branch(..., 0)), ...);
    HttpStatusCode status = client.post().uri(base())
            .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
            .exchange((req, res) -> res.getStatusCode());
    assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
}
```

Mirror for: timeout without `delayMs` / without `timeoutStyle`; malformed without preset; unknown enum; forbidden child fields present.

Update private `branch(...)` overload when `ResponseBranch` arity grows.

---

### `MalformedResponseFactoryTest.java` *(new)* (test, transform)

**Analog:** `src/test/java/com/mockboard/engine/script/GraalJsContextFactoryTest.java` — focused AssertJ unit tests, no Spring.

```java
@Test
void create_rejectsJavaTypeHostClassLookup() {
    try (Context context = factory.create()) {
        assertThatThrownBy(() -> context.eval("js", "Java.type('java.lang.Runtime')"))
                .isInstanceOf(PolyglotException.class);
    }
}
```

Fixture fixed bodies; assert byte lengths, CL offset +17, first-char `!`.

---

### `endpoints.ts` + `EndpointDrawer.tsx` (model/component, CRUD)

**Analog:** same UI files — `delayMs` end-to-end.

**Types** (`endpoints.ts` 32–47):
```typescript
export type ResponseBranch = {
  // ...
  body?: string
  delayMs?: number | null
}
```
Add `faultMode?`, `timeoutStyle?`, `malformedPreset?` (wire: `'timeout' | 'connection_reset' | 'malformed'`, etc.).

**Form map / omit-null payload** (`EndpointDrawer.tsx` 193–251):
```typescript
delayMs: branch.delayMs ?? undefined,
// ...
if (branch.delayMs != null) {
  payload.delayMs = branch.delayMs
}
```
Same omit pattern for fault fields; on Select change clear irrelevant children.

**Copy inherit** (lines 561–575) — already `structuredClone` → D-20 free once fields on form values:
```typescript
const copy: BranchFormValues = {
  ...structuredClone(source),
  id: crypto.randomUUID(),
  isDefault: false,
  name: source.name ? `${source.name} 副本` : undefined,
}
```

**UI insertion point** — **above** delay Form.Item (~959): Select「故障类型」+ conditional Radio/Select + `Alert` warning + `Typography.Paragraph` help (D-14–D-17). Sidebar Tags (~826) add 超时/连接重置/畸形 **plus** existing orange `延迟 Nms`.

---

### `EndpointDrawer.test.tsx` (test, CRUD)

**Analog:** `describe('delayMs (06-03)')` (~276+) — RTL: labels, Tag visibility, POST payload include/omit, validation messages, edit-mode load, copy inherit.

---

### `e2e/faults.spec.ts` + `helpers/endpoint.ts` (test, request-response)

**Analog:** Phase 6 E2E + helpers.

```typescript
await fillBranchResponse(drawer, { delayMs, body, contentType: 'application/json' })
await saveDrawer(drawer)
const res = await request.get(`${mockPlaneBase}${path}`)
```

Extend `fillBranchResponse` options with `faultMode` / `timeoutStyle` / `malformedPreset`; prefer `@extended` gateway 504 journey (easiest observable). Reuse `setBranchDelay` when timeout requires delay.

---

## Shared Patterns

### Flat JSON document fields (no Flyway)
**Source:** `MockConfig.java` + `BodyMode` / `delayMs`  
**Apply to:** `faultMode`, `timeoutStyle`, `malformedPreset`  
Omit/null = off; snake_case via `@JsonProperty`; `@JsonIgnoreProperties(ignoreUnknown = true)`.

### Async delay bulkhead
**Source:** `DelayScheduler` + `MockDispatchFilter.dispatchWithDelay`  
**Apply to:** all extended faults (including `schedule(0)`)  
Never `Thread.sleep` on request/VT; saturated → 503 flat JSON unchanged.

### Flat mock-plane error JSON
**Source:** `writeDelayPoolSaturated` / `writeNoMatch` / `writeDynamicRenderFailure`  
**Apply to:** gateway timeout `{"error":"gateway timeout"}`  
Key is `error` string, optional `message`.

### Admin save validation gate
**Source:** Bean Validation on `ResponseBranch` + `BranchConfigValidator` + `GlobalExceptionHandler`  
**Apply to:** illegal faultMode combos → 400 ProblemDetail  
Do not soft-clamp.

### LIVE-01 indexing chain
**Source:** Phase 6 `delayMs` path  
**Apply to:** `ResponseBranch` → `RouteRegistry.toIndexedEndpoint` → `IndexedBranch` → `MatchResult.from` → filter  
Save → `registry.rebuild()` already on admin service.

### Frontend omit-null payload + Tag + copy
**Source:** `EndpointDrawer` `buildBranchPayload` / sidebar Tags / `handleCopyBranch`  
**Apply to:** fault Select/Alert/Tags/help; Vitest + Playwright mirror delayMs suites.

### Call-log minimal attribution
**Source:** `finalizeLog` + `AttributionBuilder.summarize`  
**Apply to:** status `0` sentinel for abort paths; summary prefix for fault kind; keep `MATCHED` outcome when branch hit.

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `dispatch/TomcatConnectionFaults.java` | utility | request-response | No Catalina/Coyote socket unwrap helpers yet — follow RESEARCH Pattern 2 + local SO_LINGER probe |
| `dispatch/MalformedResponseFactory.java` | utility | transform | New pure transformer; byte rules from RESEARCH; only unit-test style analog exists |

## Metadata

**Analog search scope:** `src/main/java/com/mockboard/{domain,admin,dispatch,engine,logging}`, `src/test/java/com/mockboard/{admin,dispatch,engine}`, `mock-board-ui/src/{api,components}`, `mock-board-ui/e2e/`  
**Files scanned:** ~45 relevant sources  
**Pattern extraction date:** 2026-07-21  
**Primary spine:** Phase 6 FAULT-01..03 (`DelayScheduler` + `MockDispatchFilter` + `FaultDispatchIT` + EndpointDrawer delay UI)
