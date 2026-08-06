# Phase 20: Request Snapshot - Pattern Map

**Mapped:** 2026-08-04
**Files analyzed:** 21
**Analogs found:** 20 / 21

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `src/main/resources/db/migration/V5__request_log_snapshot.sql` | migration | CRUD | `src/main/resources/db/migration/V4__request_log_dynamic_render.sql` | exact |
| `src/main/java/com/mockboard/logging/SeedCompleteness.java` | model | transform | `src/main/java/com/mockboard/logging/LogOutcome.java` | exact |
| `src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java` | utility | transform | `src/main/java/com/mockboard/dispatch/RequestBodyReader.java` + `RequestLogWriter.truncateMessage` | role-match |
| `src/main/java/com/mockboard/logging/RequestSnapshotPayload.java` (or nested on event) | model | transform | `src/main/java/com/mockboard/logging/AttributionPayload.java` | exact |
| `src/main/java/com/mockboard/logging/CallLogEvent.java` | model | event-driven | self + `AttributionPayload` nested-record pattern | exact |
| `src/main/java/com/mockboard/domain/RequestLog.java` | model | CRUD | self (`@JdbcTypeCode` JSONB columns) | exact |
| `src/main/java/com/mockboard/logging/RequestLogWriter.java` | service | event-driven | self (`toEntity` mapping) | exact |
| `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` | middleware | request-response | self (`finalizeLog` enqueue) | exact |
| `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` | config | request-response | self (`mock.logs.*` `@Value` beans) | exact |
| `src/main/resources/application.yml` | config | request-response | self (`mock.logs` block) | exact |
| `src/main/java/com/mockboard/admin/RequestLogController.java` | controller | request-response | `src/main/java/com/mockboard/admin/MockEndpointController.java` (`GET /{id}`) | exact |
| `src/main/java/com/mockboard/admin/RequestLogService.java` | service | CRUD | self list + `MockEndpointService` findById 404 | exact |
| `src/main/java/com/mockboard/admin/dto/RequestLogResponse.java` | model | request-response | self (`from(entity)` factory) | exact |
| `mock-board-ui/src/api/logs.ts` | utility | request-response | self `listLogs` + `endpoints.ts` `getEndpoint` | exact |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | component | request-response | self (`handleLogSeed`) | exact |
| `mock-board-ui/src/components/CallLogsPage.tsx` | component | request-response | self (`LogExpandPanel` Descriptions) | exact |
| `src/test/java/com/mockboard/dispatch/RequestSnapshotCaptureTest.java` | test | transform | `src/test/java/com/mockboard/dispatch/RequestBodyReaderTest.java` | exact |
| `src/test/java/com/mockboard/admin/RequestLogIT.java` | test | request-response | self (`@DynamicPropertySource` nested cases) | exact |
| `src/test/java/com/mockboard/logging/RequestLogWriterTest.java` | test | event-driven | self (`sampleEvent` / `CallLogEvent` ctor) | exact |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | test | request-response | self (log-seed Vitest matrix) | exact |
| `mock-board-ui/src/components/CallLogsPage.test.tsx` | test | request-response | self (vi.mock `../api/logs`) | exact |

## Pattern Assignments

### `V5__request_log_snapshot.sql` (migration, CRUD)

**Analog:** `V4__request_log_dynamic_render.sql`

**Core pattern** (lines 1–9) — additive `ALTER TABLE request_log` only; no table recreate:
```sql
-- V4: generalize template-only failure flag to dynamic render failure (D-17).
ALTER TABLE request_log RENAME COLUMN template_render_failed TO dynamic_render_failed;

ALTER TABLE request_log ADD COLUMN render_failure_kind VARCHAR(16);
ALTER TABLE request_log ADD COLUMN render_failure_message VARCHAR(1024);
```

**JSONB lineage** — also copy column style from `V3__request_log.sql` line 22 (`attribution JSONB`) and H2 domain alias from `application.yml` (`INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON`).

**Apply:** Add nullable `request_query_json` / `request_headers_json` JSONB, `request_body_text` CLOB/TEXT, `request_snapshot_present` / `request_snapshot_truncated` BOOLEAN NOT NULL DEFAULT FALSE. No partial indexes unless proven portable (V4 comment warns H2 may reject `CREATE INDEX ... WHERE`).

---

### `SeedCompleteness.java` (model, transform)

**Analog:** `LogOutcome.java` (API snake/UPPER enum + `toApiValue`)

**Imports + enum pattern** (lines 1–22):
```java
package com.mockboard.logging;

import java.util.Locale;

public enum LogOutcome {
    MATCHED,
    CATCHALL,
    GLOBAL_FALLBACK,
    NO_MATCH,
    DELAY_SATURATED;

    public String toApiValue() {
        return switch (this) {
            case MATCHED -> "matched";
            // ...
        };
    }
}
```

**Secondary analog:** `RenderFailureKind.java` — simpler `name().toLowerCase(Locale.ROOT)` style if wire values are `method_path_only` etc.

**Apply:** `METHOD_PATH_ONLY | QUERY_HEADERS | BODY_PARTIAL | BODY_FULL` with `toApiValue()` emitting lowercase snake_case for JSON. Derive in `RequestLogService` / DTO factory per RESEARCH Pattern 3 table — do not invent client-side completeness.

---

### `RequestSnapshotCapture.java` (utility, transform)

**Analog (bound + decode):** `RequestBodyReader.java`

**Core BodySnapshot + charset decode** (lines 29–59):
```java
public record BodySnapshot(byte[] rawBytes, String decodedText, String contentType) {}

@Nullable
public BodySnapshot read(HttpServletRequest request) throws IOException {
    // ...
    String decodedText = new String(decodedBytes, charset);
    return new BodySnapshot(raw, decodedText, contentType);
}
```

**Analog (string cap):** `RequestLogWriter.truncateMessage` (lines 164–168):
```java
private static String truncateMessage(String message) {
    if (message == null || message.length() <= 1024) {
        return message;
    }
    return message.substring(0, 1024);
}
```

**Header key normalization source** — `MockDispatchFilter.headers` (lines 535–545):
```java
private static Map<String, String> headers(HttpServletRequest request) {
    Map<String, String> headers = new HashMap<>();
    Enumeration<String> names = request.getHeaderNames();
    if (names != null) {
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            headers.put(name.toLowerCase(Locale.ROOT), request.getHeader(name));
        }
    }
    return headers;
}
```

**Apply:** Pure static/helper: copy query map; copy headers then denylist-replace (`authorization`, `proxy-authorization`, `cookie`, `set-cookie`) with `[REDACTED]`; UTF-8 **byte**-safe truncate ≤ `snapshot-body-max-bytes` (do **not** copy char-based `truncateMessage` for body). Input is already-buffered `MatchRequest` — never call `request.getInputStream()`.

**No exact redaction analog** — first-party denylist map copy (RESEARCH “Don't Hand-Roll”).

---

### `RequestSnapshotPayload.java` / nested payload (model, transform)

**Analog:** `AttributionPayload.java`

**Record + defensive copy** (lines 8–21):
```java
public record AttributionPayload(
        String explanation,
        String scoringNarrative,
        String pathMatchType,
        List<String> matchedQueryRules,
        List<String> matchedHeaderRules,
        String matchedBodyRule,
        boolean defaultBranch,
        Long endpointVersion) {

    public AttributionPayload {
        matchedQueryRules = matchedQueryRules != null ? List.copyOf(matchedQueryRules) : List.of();
        matchedHeaderRules = matchedHeaderRules != null ? List.copyOf(matchedHeaderRules) : List.of();
    }
}
```

**Apply:** Nested optional payload on `CallLogEvent` preferred (RESEARCH A1) to limit ctor blast radius: query map, headers map, body text, `present`, `truncated`. Use `Map.copyOf` / null-safe empties consistent with AttributionPayload.

---

### `CallLogEvent.java` (model, event-driven)

**Analog:** self (extend record)

**Current shape** (lines 11–32):
```java
public record CallLogEvent(
        Instant timestamp,
        String method,
        String normalizedPath,
        int statusCode,
        LogOutcome outcome,
        long durationMs,
        String clientIp,
        UUID endpointId,
        String branchId,
        Long endpointVersion,
        Integer requestBodySizeBytes,
        boolean requestBodyTruncated,
        String responseContentType,
        int responseBodySizeBytes,
        Integer delayMs,
        boolean delaySaturated,
        boolean dynamicRenderFailed,
        RenderFailureKind failureKind,
        String failureMessage,
        String attributionSummary,
        AttributionPayload attribution) {}
```

**Apply:** Add nullable `RequestSnapshotPayload snapshot` (or flat snapshot fields). Update **all** `new CallLogEvent(...)` sites — notably `MockDispatchFilter.finalizeLog` and `RequestLogWriterTest.sampleEvent` (lines 128–159).

---

### `RequestLog.java` (model, CRUD)

**Analog:** self — JSONB + boolean columns

**Javadoc contract to revise** (lines 20–25) — D-04:
```java
/**
 * Persisted mock-plane call log row (D-01–D-06, D-15).
 *
 * <p>v1 stores no Authorization/Cookie redaction — team LAN debugging assumption (D-05).
 * Request/response bodies and response headers are never stored (D-02–D-04).
 */
```

**JSONB mapping pattern** (lines 96–98):
```java
@JdbcTypeCode(SqlTypes.JSON)
@Column(name = "attribution", columnDefinition = "jsonb")
private AttributionPayload attribution;
```

**Apply:** Same `@JdbcTypeCode(SqlTypes.JSON)` for query/headers maps; `String`/`@Lob` body text; boolean flags default false. Revise javadoc: bodies/headers never stored **unless** opt-in snapshot path; response body/headers still never stored; redaction applies on snapshot write.

---

### `RequestLogWriter.java` (service, event-driven)

**Analog:** self `toEntity`

**Core mapping** (lines 138–161):
```java
private RequestLog toEntity(CallLogEvent event) {
    RequestLog log = new RequestLog();
    log.setTimestamp(event.timestamp());
    // ... existing fields ...
    log.setAttributionSummary(event.attributionSummary());
    log.setAttribution(event.attribution());
    return log;
}
```

**Enqueue contract** (lines 73–78) — keep async; never sync DB on dispatch thread:
```java
public boolean enqueue(CallLogEvent event) {
    if (queue.offer(event)) {
        return true;
    }
    droppedCount.incrementAndGet();
    return false;
}
```

**Apply:** Map snapshot fields from event payload when non-null; leave null/false when disabled. Retention `deleteOldest` already deletes whole rows (D-17) — no new purge logic.

---

### `MockDispatchFilter.java` (middleware, request-response)

**Analog:** self `finalizeLog`

**Capture seam** (lines 427–477) — already has `MatchRequest`; enqueue only:
```java
void finalizeLog(
        Instant start,
        String clientIp,
        String method,
        String normalizedPath,
        LogOutcome outcome,
        MatchContext context,
        MatchRequest matchRequest,
        ResponseWriteResult writeResult,
        MatchResult matchResult,
        RequestMetrics requestMetrics) {
    // ... attribution ...
    CallLogEvent event =
            new CallLogEvent(
                    start,
                    method,
                    normalizedPath,
                    // ... existing args ...,
                    summary,
                    attribution);
    requestLogWriter.enqueue(event);
}
```

**MatchRequest fields available** — `MatchRequest.java` lines 11–16:
```java
public record MatchRequest(
        String method,
        String normalizedPath,
        Map<String, List<String>> queryParams,
        Map<String, String> headers,
        BodySnapshot bodySnapshot) {
```

**Apply:** If `snapshotEnabled`, call `RequestSnapshotCapture` from `matchRequest` before constructing `CallLogEvent`; else pass null/absent. Keep `requestBodyTruncated` from `requestMetrics` unchanged (match-buffer). Wire new ctor deps via `MockDispatchFilterConfig` filter bean.

---

### `MockDispatchFilterConfig.java` + `application.yml` (config)

**Analog:** self `@Value` wiring (lines 36–44) + yml `mock.logs` (lines 11–15):

```java
public RequestLogWriter requestLogWriter(
        RequestLogRepository repository,
        PlatformTransactionManager transactionManager,
        @Value("${mock.logs.queue-capacity:1000}") int queueCapacity,
        @Value("${mock.logs.batch-size:50}") int batchSize,
        @Value("${mock.logs.flush-interval-ms:500}") long flushIntervalMs,
        @Value("${mock.logs.retention-limit:10000}") int retentionLimit) {
```

```yaml
  logs:
    retention-limit: ${MOCK_LOG_RETENTION_LIMIT:10000}
    queue-capacity: ${MOCK_LOG_QUEUE_CAPACITY:1000}
    batch-size: ${MOCK_LOG_BATCH_SIZE:50}
    flush-interval-ms: ${MOCK_LOG_FLUSH_INTERVAL_MS:500}
```

**Apply:** Add under `mock.logs`:
```yaml
snapshot-enabled: ${MOCK_LOG_SNAPSHOT_ENABLED:false}
snapshot-body-max-bytes: ${MOCK_LOG_SNAPSHOT_BODY_MAX_BYTES:65536}
# optional: snapshot-redact-headers
```
Inject into filter (or capture helper bean), **not** Settings UI.

---

### `RequestLogController.java` (controller, request-response)

**Analog:** `MockEndpointController.get` (lines 54–58):

```java
@GetMapping("/{id}")
public MockEndpointResponse get(@PathVariable UUID id) {
    MockEndpoint endpoint = repository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Mock endpoint not found: " + id));
    return MockEndpointResponse.from(endpoint);
}
```

**Existing list surface** — `RequestLogController` lines 31–39 (`GET /api/logs` only today).

**404 handler** — `GlobalExceptionHandler` lines 46–50:
```java
@ExceptionHandler(EntityNotFoundException.class)
public ProblemDetail handleNotFound(EntityNotFoundException ex) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    detail.setTitle("Resource Not Found");
    return detail;
}
```

**Apply:** Add `@GetMapping("/{id}")` → `service.get(id)` throwing `EntityNotFoundException("Request log not found: " + id)`. List endpoint stays; response factory omits body/query/headers on list.

---

### `RequestLogService.java` (service, CRUD)

**Analog:** self `list` + `MockEndpointService` findById

**List mapping** (lines 38–54):
```java
Page<RequestLog> page = repository.findAll(spec, pageable);
List<RequestLogResponse> content = page.getContent().stream().map(RequestLogResponse::from).toList();
return new RequestLogPageResponse(content, page.getTotalElements(), page.getNumber(), page.getSize(), retentionLimit);
```

**404 pattern** — `MockEndpointService` line 63:
```java
repository.findById(id).orElseThrow(() -> new EntityNotFoundException("Mock endpoint not found: " + id));
```

**Apply:** `get(UUID id)` loads entity → `RequestLogResponse.fromDetail(entity)` (full snapshot). List continues `from` / `fromList` with flags + `seedCompleteness` + optional `warnings[]`, **without** query/headers/body. Completeness derivation lives here (server owns honesty).

---

### `RequestLogResponse.java` (model, request-response)

**Analog:** self `from(RequestLog)` (lines 35–59)

**Apply:** Extend record with:
- Always (list+detail): `requestSnapshotPresent`, `requestSnapshotTruncated`, `seedCompleteness`, `warnings`
- Detail-only populated: `requestQuery`, `requestHeaders`, `requestBodyText` (null/absent on list)

Prefer two factories (`fromList` / `fromDetail`) over dumping bodies on every list row (D-14).

---

### `mock-board-ui/src/api/logs.ts` (utility, request-response)

**Analog:** self `listLogs` + `endpoints.ts` `getEndpoint`

**listLogs** (lines 92–98):
```typescript
export async function listLogs(params: ListLogsParams = {}): Promise<RequestLogPage> {
  const res = await fetch(`/api/logs${buildQuery(params)}`)
  if (!res.ok) {
    throw new Error(`listLogs failed: ${res.status}`)
  }
  return res.json() as Promise<RequestLogPage>
}
```

**get-by-id pattern** (`endpoints.ts` lines 149–155):
```typescript
export async function getEndpoint(id: string): Promise<Endpoint> {
  const res = await fetch(`/api/endpoints/${id}`)
  if (!res.ok) {
    throw new Error(`getEndpoint failed: ${res.status}`)
  }
  return res.json() as Promise<Endpoint>
}
```

**Apply:** Extend `RequestLogEntry` with snapshot flags + optional detail fields + `seedCompleteness` / `warnings`. Add `getLog(id: string)` → `GET /api/logs/${id}`. Plain `fetch` only — no TanStack Query (RESEARCH stack).

---

### `TryMatchPanel.tsx` (component, request-response)

**Analog:** self `handleLogSeed` (lines 209–235)

```typescript
async function handleLogSeed() {
  if (!endpointId) return
  setSeedLoading(true)
  setEmptyLogsMessage(null)
  try {
    const page = await listLogs({ endpointId, page: 1, size: 20 })
    const newest = page.content[0]
    if (!newest) {
      setSeedWarningVisible(false)
      setEmptyLogsMessage('该接口暂无调用日志可填充')
      return
    }
    const next: SampleFormValues = {
      ...(form.getFieldsValue(true) as SampleFormValues),
      method: newest.method,
      path: newest.normalizedPath,
    }
    form.setFieldsValue({ method: newest.method, path: newest.normalizedPath })
    syncSampleReady(next)
    setSeedWarningVisible(true) // ← must become completeness-aware
  } catch {
    // ...
  } finally {
    setSeedLoading(false)
  }
}
```

**KV helpers already present** (lines 47–68) — invert for seed: map query `Record<string,string[]>` / headers `Record<string,string>` → `KvRow[]`.

**Locked testids / chrome** — `try-match-log-seed`, `try-match-log-seed-warning`; Alert title `日志填充不完整` (UI-SPEC).

**Apply:** After newest list row → `getLog(newest.id)` → set method/path/query/headers/body → `seedWarningVisible = seedCompleteness !== 'BODY_FULL'`; description from `warnings[]` or UI-SPEC matrix. Keep empty-logs copy. Error path: `无法加载调用日志详情，请稍后重试`.

---

### `CallLogsPage.tsx` (component, request-response)

**Analog:** self `LogExpandPanel` request/response Descriptions (lines 91–150)

```tsx
<div style={{ padding: 16, background: '#fff', borderLeft: '2px solid #1677ff' }}>
  <Typography.Title level={5} style={{ marginTop: 0 }}>
    请求信息
  </Typography.Title>
  <Descriptions bordered size="small" column={2}>
    {/* ... */}
    <Descriptions.Item label="请求体超限">
      {boolLabel(record.requestBodyTruncated)}
    </Descriptions.Item>
  </Descriptions>

  <Typography.Title level={5} style={{ marginTop: 24 }}>
    响应信息
  </Typography.Title>
```

**Expand wiring** (lines 638–646) — single expanded key already enforced.

**Apply:** Between 请求信息 and 响应信息, when `record.requestSnapshotPresent`, fetch `getLog(record.id)` and render **请求快照** (`data-testid="log-request-snapshot"`): 快照截断 + Tag `已截断` (`log-snapshot-truncated-tag`), Query/Header/Body monospace. Keep match-buffer label **请求体超限** separate from snapshot **已截断** (D-07). No secondary seed CTA (UI-SPEC).

---

### `RequestSnapshotCaptureTest.java` (test, transform)

**Analog:** `RequestBodyReaderTest.java` — plain JUnit + AssertJ, no Spring:

```java
@Test
void returnsNullWhenBodyExceedsMax() throws IOException {
    var reader = new RequestBodyReader(4);
    // ...
}
```

**Apply:** Unit tests for: denylist redaction (Authorization/Cookie → `[REDACTED]`); UTF-8 byte truncate + truncated flag; disabled/null body paths; case-insensitive header names.

---

### `RequestLogIT.java` (test, request-response)

**Analog:** self — `@SpringBootTest` + RestClient mock/admin + nested `@DynamicPropertySource` (lines 42–52, 323–338)

```java
@DynamicPropertySource
static void registerMockPort(DynamicPropertyRegistry registry) {
    mockPort = findFreePort();
    registry.add("mock.port", () -> mockPort);
    registry.add(
            "spring.datasource.url",
            () -> "jdbc:h2:mem:reqlog-"
                    + UUID.randomUUID()
                    + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
}
```

**Apply:** Nested cases / property overrides for `mock.logs.snapshot-enabled=true/false`, oversize body, Auth header redaction; assert list omits bodies; `GET /api/logs/{id}` detail + 404 ProblemDetail; completeness/warnings. Prefer RestClient pattern already in this IT (not MockMvc unless suite already mixes).

---

### `RequestLogWriterTest.java` (test, event-driven)

**Analog:** self `sampleEvent` (lines 128–159) — every `new CallLogEvent(...)` must gain snapshot arg (null for existing tests).

---

### `TryMatchPanel.test.tsx` (test, request-response)

**Analog:** self incomplete-seed test (lines 230–274) + `vi.hoisted` `listLogs` mock (lines 9–27)

**Apply:** Mock `getLog`; matrix BODY_FULL (no warning) / BODY_PARTIAL / QUERY_HEADERS / METHOD_PATH_ONLY; keep empty-list test. Prefer host Vitest `--maxWorkers=1 --pool=threads`.

---

### `CallLogsPage.test.tsx` (test, request-response)

**Analog:** self `vi.mock('../api/logs')` pattern

**Apply:** Expand row with `requestSnapshotPresent` → assert `getLog` called; Tag `已截断` when truncated; absent snapshot → no 请求快照 section.

---

## Shared Patterns

### Dual-plane logging (mock only)
**Source:** `MockDispatchFilter.finalizeLog` → `RequestLogWriter.enqueue`
**Apply to:** Capture path only. Try-match evaluate stays dry-run (no log writes). Never re-read servlet stream in finalizeLog.

### Async bounded writer
**Source:** `RequestLogWriter` offer/drop + batch flush
**Apply to:** Snapshot payload rides on `CallLogEvent`; keep 64 KiB cap to limit queue memory.

### Admin GET-by-id + ProblemDetail 404
**Source:** `MockEndpointController` + `GlobalExceptionHandler.handleNotFound`
**Apply to:** `GET /api/logs/{id}`

### List vs detail DTO split
**Source:** New for Phase 20 (motivated by D-14); list factory pattern from existing `RequestLogResponse.from`
**Apply to:** Flags on list; full redacted snapshot on detail only.

### Config via yml `@Value` (no Settings UI)
**Source:** `MockDispatchFilterConfig` / `application.yml` `mock.logs.*`
**Apply to:** `snapshot-enabled` (default false), `snapshot-body-max-bytes` (65536)

### Frontend plain fetch API modules
**Source:** `logs.ts` / `endpoints.ts`
**Apply to:** `getLog(id)` and type extensions

### Completeness-aware UI Alerts
**Source:** Upgrade of Phase 18 `TryMatchPanel` Alert + UI-SPEC matrix
**Apply to:** Show warning only when `seedCompleteness !== 'BODY_FULL'`; never leave hardcoded method/path-only Alert after full/partial snapshot seed

### Automated testing gate
**Source:** `.cursor/rules/automated-testing.mdc`
**Apply to:** Capture/redaction/completeness ITs + Vitest seed/expand matrix in same change

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| Header redaction denylist (logic inside `RequestSnapshotCapture`) | utility | transform | No existing sensitive-header redaction; closest patterns are lowercase header maps + string truncate — implement first-party denylist per RESEARCH |

`seedCompleteness` derivation table has no prior code — use RESEARCH Pattern 3 + UI-SPEC Alert matrix.

## Metadata

**Analog search scope:** `src/main/java/com/mockboard/{dispatch,logging,domain,admin}`, `src/main/resources/db/migration`, `src/main/resources/application.yml`, `src/test/java/com/mockboard/{admin,logging,dispatch}`, `mock-board-ui/src/{api,components}`
**Files scanned:** ~35 primary + greps across admin/dispatch/logging
**Pattern extraction date:** 2026-08-04
)
