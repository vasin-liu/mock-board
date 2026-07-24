# Phase 7: 调用日志与命中归因 - Pattern Map

**Mapped:** 2026-07-01
**Phase:** 07-call-logs-attribution
**Source documents:** 07-CONTEXT.md, 07-RESEARCH.md, 07-UI-SPEC.md
**Files analyzed:** 27 new/modified files
**Analogs found:** 24 / 27

---

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `src/main/resources/db/migration/V3__request_log.sql` | migration | batch | `V1__init.sql` | exact |
| `src/main/java/com/mockboard/domain/RequestLog.java` | model | CRUD | `domain/MockEndpoint.java` | exact |
| `src/main/java/com/mockboard/repository/RequestLogRepository.java` | repository | CRUD + batch | `repository/MockEndpointRepository.java` | role-match |
| `src/main/java/com/mockboard/logging/LogOutcome.java` | model | transform | `domain/MockConfig.BodyMode` (enum) | partial |
| `src/main/java/com/mockboard/logging/CallLogEvent.java` | model | event-driven | `engine/matching/MatchRequest.java` | role-match |
| `src/main/java/com/mockboard/logging/AttributionPayload.java` | model | transform | `domain/MockConfig` (JSON document) | role-match |
| `src/main/java/com/mockboard/logging/AttributionBuilder.java` | utility | transform | `engine/matching/MatchScorer.java` + `BranchSelector.java` | exact |
| `src/main/java/com/mockboard/engine/matching/MatchContext.java` | model | request-response | `engine/matching/MatchResult.java` | exact |
| `src/main/java/com/mockboard/logging/RequestLogWriter.java` | service | event-driven + batch | `dispatch/DelayScheduler.java` | exact |
| `src/main/java/com/mockboard/admin/RequestLogService.java` | service | CRUD | `admin/GlobalSettingsService.java` | role-match |
| `src/main/java/com/mockboard/admin/RequestLogController.java` | controller | request-response | `admin/MockEndpointController.java` | role-match |
| `src/main/java/com/mockboard/admin/dto/RequestLogResponse.java` | model | transform | `admin/dto/MockEndpointResponse.java` | exact |
| `src/main/java/com/mockboard/admin/dto/RequestLogPageResponse.java` | model | transform | *(none — first paginated response)* | no analog |
| `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` | middleware | request-response | self | exact |
| `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` | config | config | self | exact |
| `src/main/java/com/mockboard/engine/routing/RoutingTable.java` | service | request-response | self | exact |
| `src/main/resources/application.yml` | config | config | self (`mock.delay.*`) | exact |
| `mock-board-ui/src/api/logs.ts` | utility | request-response | `api/endpoints.ts` + `api/settings.ts` | exact |
| `mock-board-ui/src/components/CallLogsPage.tsx` | component | request-response | `EndpointTable.tsx` + `GlobalFallbackSettings.tsx` | exact |
| `mock-board-ui/src/App.tsx` | route | request-response | self | exact |
| `mock-board-ui/src/components/EndpointTable.tsx` | component | request-response | self | exact |
| `src/test/java/com/mockboard/logging/RequestLogWriterTest.java` | test | batch | `dispatch/DelaySchedulerTest.java` | exact |
| `src/test/java/com/mockboard/logging/AttributionBuilderTest.java` | test | transform | `engine/matching/MatchScorerTest.java` | role-match |
| `src/test/java/com/mockboard/admin/RequestLogIT.java` | test | request-response | `dispatch/FallbackDispatchIT.java` | exact |
| `mock-board-ui/src/components/CallLogsPage.test.tsx` | test | request-response | `GlobalFallbackSettings.test.tsx` | exact |
| `mock-board-ui/src/components/EndpointTable.test.tsx` | test | request-response | self | exact |
| `mock-board-ui/e2e/logs.spec.ts` | test | request-response | `e2e/create-call.spec.ts` + `e2e/faults.spec.ts` | exact |

---

## Pattern Assignments

### `src/main/resources/db/migration/V3__request_log.sql` (migration, batch)

**Analog:** `src/main/resources/db/migration/V1__init.sql`

**Core DDL pattern** (lines 1–19):
```sql
-- V1: mock_endpoint aggregate root (DATA-01/DATA-03).
CREATE TABLE mock_endpoint (
    id         UUID         NOT NULL PRIMARY KEY,
    method     VARCHAR(16)  NOT NULL,
    path       VARCHAR(512) NOT NULL,
    ...
    config     JSONB        NOT NULL,
    ...
);

CREATE UNIQUE INDEX idx_mock_endpoint_method_path ON mock_endpoint (method, path);
CREATE INDEX idx_mock_endpoint_enabled ON mock_endpoint (enabled);
```

**Apply to V3:**
- Use `UUID` PK, `JSONB` for `attribution`, `TIMESTAMP` for `timestamp`
- Add filter indexes: `(timestamp DESC)`, `(endpoint_id, timestamp DESC)`, `(status_code)`, `(outcome)`
- No seed row required (logs are runtime-generated)
- Retention delete via native `@Query` in repository (not in migration)

---

### `src/main/java/com/mockboard/domain/RequestLog.java` (model, CRUD)

**Analog:** `src/main/java/com/mockboard/domain/MockEndpoint.java`

**Imports / entity pattern** (lines 1–30):
```java
package com.mockboard.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mock_endpoint")
public class MockEndpoint {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
```

**JSONB column pattern** (lines 48–50):
```java
@JdbcTypeCode(SqlTypes.JSON)
@Column(name = "config", columnDefinition = "jsonb", nullable = false)
private MockConfig config;
```

**Apply to RequestLog:**
- `@Entity @Table(name = "request_log")` — no `@EntityListeners` (logs are append-only, no audit fields)
- `@GeneratedValue(strategy = GenerationType.UUID)` for `id`
- `@JdbcTypeCode(SqlTypes.JSON)` + `columnDefinition = "jsonb"` for `attribution`
- `@Enumerated(EnumType.STRING)` or plain `String` for `outcome` (VARCHAR 32)
- Flat scalar columns for list/filter fields per RESEARCH Pattern 6

---

### `src/main/java/com/mockboard/repository/RequestLogRepository.java` (repository, CRUD + batch)

**Analog:** `src/main/java/com/mockboard/repository/MockEndpointRepository.java`

**Core pattern** (lines 1–20):
```java
package com.mockboard.repository;

import com.mockboard.domain.MockEndpoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MockEndpointRepository extends JpaRepository<MockEndpoint, UUID> {
    Optional<MockEndpoint> findByMethodAndPath(String method, String path);
    List<MockEndpoint> findByEnabledTrue();
}
```

**Extend for Phase 7:**
```java
public interface RequestLogRepository
        extends JpaRepository<RequestLog, UUID>, JpaSpecificationExecutor<RequestLog> {

    long count();

    @Modifying
    @Transactional
    @Query(value = """
        DELETE FROM request_log WHERE id IN (
          SELECT id FROM request_log ORDER BY timestamp ASC LIMIT :excess
        )
        """, nativeQuery = true)
    int deleteOldest(@Param("excess") int excess);
}
```

**Note:** `JpaSpecificationExecutor` + dynamic `Specification` for endpoint/method/status/time filters — **no existing codebase analog**; follow Spring Data docs + parameterized queries only (never string-concat SQL).

---

### `src/main/java/com/mockboard/logging/RequestLogWriter.java` (service, event-driven + batch)

**Analog:** `src/main/java/com/mockboard/dispatch/DelayScheduler.java`

**Bounded queue + non-blocking offer** (lines 22–57):
```java
public class DelayScheduler {
    private final ArrayBlockingQueue<PendingDelay> waitQueue;

    public DelayScheduler(int poolSize, int queueCapacity) {
        this.queueCapacity = Math.max(0, queueCapacity);
        this.waitQueue =
                this.queueCapacity > 0 ? new ArrayBlockingQueue<>(this.queueCapacity) : null;
        // ...
    }

    public DelayResult schedule(long delayMs, Runnable onFire) {
        // ...
        if (queueCapacity > 0 && waitQueue.offer(pending)) {
            return new DelayResult.Accepted(handle);
        }
        return new DelayResult.Rejected();
    }
```

**Daemon worker thread factory** (lines 103–110):
```java
private static ThreadFactory daemonFactory(String prefix) {
    return runnable -> {
        Thread thread = new Thread(runnable);
        thread.setName(prefix + thread.threadId());
        thread.setDaemon(true);
        return thread;
    };
}
```

**Lifecycle** (lines 98–101):
```java
@PreDestroy
public void shutdown() {
    executor.shutdownNow();
}
```

**Apply to RequestLogWriter:**
- `ArrayBlockingQueue<CallLogEvent>` with `offer()` — drop on full, increment `droppedCount`
- Platform daemon worker thread (not virtual) draining batches
- `@Transactional` batch `saveAll()` + retention `deleteOldest()` on worker thread only
- Flush on `batch-size` OR `flush-interval-ms` (whichever first)
- `forTest(...)` factory mirroring `DelayScheduler.forTest`

**Enqueue never blocks — verified by test analog** (`DelaySchedulerTest.java` lines 80–87):
```java
@Test
void enqueueDoesNotBlockCallerThread() {
    scheduler = DelayScheduler.forTest(1, 8);
    long start = System.nanoTime();
    scheduler.schedule(2_000, () -> {});
    long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);
    assertThat(elapsedMs).isLessThan(200);
}
```

---

### `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` (middleware, request-response)

**Analog:** self — integrate logging at all outcome paths

**Port gate + match entry** (lines 72–98):
```java
@Override
protected void doFilterInternal(
        HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {
    if (request.getLocalPort() != mockPort) {
        filterChain.doFilter(request, response);
        return;
    }

    String method = request.getMethod();
    String path = PathNormalizer.normalizeDecode(request.getRequestURI());
    RoutingTable table = registry.current();
    BodySnapshot bodySnapshot = bodyReader.read(request);
    MatchRequest matchRequest =
            new MatchRequest(method, path, queryParams(request), headers(request), bodySnapshot);

    Optional<MatchResult> hit = table.match(matchRequest);
    if (hit.isPresent()) {
        MatchResult result = hit.get();
        request.setAttribute(MATCHED_ENDPOINT_ID_ATTR, result.endpointId());
        request.setAttribute(MATCHED_BRANCH_ID_ATTR, result.branchId());
```

**Fallback + 404 paths** (lines 101–112):
```java
    FallbackConfig fallback = table.fallback();
    if (fallback.configured()) {
        int status = fallback.status() != null ? fallback.status() : HttpServletResponse.SC_OK;
        writeResponse(response, status, fallback.body(), fallback.contentType(), List.of());
        return;
    }

    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
    response.setContentType("application/json");
    objectMapper.writeValue(
            response.getOutputStream(),
            Map.of("error", "no mock matched", "method", method, "path", path));
```

**Async delay completion** (lines 126–166):
```java
        () -> {
            // ...
            try {
                // write response
            } catch (TemplateRenderException ex) {
                // 500 JSON
            } finally {
                async.complete();
            }
        });
```

**Delay saturated 503** (lines 224–233):
```java
private void writeDelayPoolSaturated(HttpServletResponse response) throws IOException {
    response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
    response.setContentType("application/json");
    objectMapper.writeValue(
            response.getOutputStream(),
            Map.of(
                    "error",
                    "delay pool saturated",
                    "message",
                    "Too many concurrent delayed responses; retry later"));
}
```

**Apply:**
- `Instant start = Instant.now()` at filter entry (after port check)
- Single `finalizeLog(...)` helper called from **all five** outcome paths (D-12)
- For delayed dispatch: enqueue only in `onFire` `finally` (after response written) — **not** at schedule entry
- Inject `RequestLogWriter` via constructor (update `MockDispatchFilterConfig` bean wiring)
- Response body size from existing `writeResponse` byte array (lines 293–294)

---

### `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` (config)

**Analog:** self

**@Value config + bean registration** (lines 18–48):
```java
@Bean
public DelayScheduler delayScheduler(
        @Value("${mock.delay.pool-size:64}") int poolSize,
        @Value("${mock.delay.queue-capacity:256}") int queueCapacity) {
    return new DelayScheduler(poolSize, queueCapacity);
}

@Bean
public FilterRegistrationBean<MockDispatchFilter> mockDispatchFilter(
        @Value("${mock.port:8081}") int mockPort,
        RouteRegistry registry,
        RequestBodyReader bodyReader,
        TemplateRenderService templateRenderService,
        DelayScheduler delayScheduler,
        ObjectMapper objectMapper) {
    registration.setFilter(
            new MockDispatchFilter(
                    mockPort, registry, bodyReader, templateRenderService, delayScheduler, objectMapper));
```

**Add:**
```java
@Bean
public RequestLogWriter requestLogWriter(
        RequestLogRepository repository,
        @Value("${mock.logs.queue-capacity:1000}") int queueCapacity,
        @Value("${mock.logs.batch-size:50}") int batchSize,
        @Value("${mock.logs.flush-interval-ms:500}") long flushIntervalMs,
        @Value("${mock.logs.retention-limit:10000}") int retentionLimit) {
    return new RequestLogWriter(repository, queueCapacity, batchSize, flushIntervalMs, retentionLimit);
}
```

Pass `RequestLogWriter` into `MockDispatchFilter` constructor.

---

### `src/main/java/com/mockboard/engine/routing/RoutingTable.java` + `MatchContext.java` (service/model)

**Analog:** `RoutingTable.match` + `MatchResult.from`

**Stage 1 + Stage 2 match** (lines 36–54):
```java
public Optional<MatchResult> match(MatchRequest request) {
    Comparator<IndexedEndpoint> order = MatchScorer.winnerOrder(request.method());
    return endpoints.stream()
            .filter(ep -> MatchScorer.methodScore(ep.method(), request.method()) != Integer.MAX_VALUE)
            .filter(ep -> PathMatcher.matches(
                    ep.pathType(),
                    ep.compiledPathMatcher(),
                    ep.path(),
                    request.normalizedPath()))
            .min(order)
            .flatMap(ep -> {
                Map<String, String> urlParams =
                        PathMatcher.extractUrlParams(
                                ep.pathType(),
                                ep.compiledPathMatcher(),
                                request.normalizedPath());
                return BranchSelector.select(ep, request, objectMapper)
                        .map(branch -> MatchResult.from(ep, branch, urlParams));
            });
}
```

**Add `matchContext` returning richer context:**
```java
public record MatchContext(IndexedEndpoint endpoint, IndexedBranch branch, Map<String, String> urlParams) {}

public Optional<MatchContext> matchContext(MatchRequest request) {
    // same stream/min logic; return MatchContext instead of MatchResult
}
```

Keep existing `match()` delegating to `matchContext().map(...)` for backward compatibility.

---

### `src/main/java/com/mockboard/logging/AttributionBuilder.java` (utility, transform)

**Analog:** `MatchScorer.java` + `IndexedEndpoint.java` + `IndexedBranch.java`

**Scoring narrative inputs** (`MatchScorer.java` lines 13–24):
```java
public static int methodScore(String routeMethod, String requestMethod) {
    if ("ANY".equalsIgnoreCase(routeMethod)) {
        return 1;
    }
    return routeMethod.equalsIgnoreCase(requestMethod) ? 0 : Integer.MAX_VALUE;
}

public static Comparator<IndexedEndpoint> winnerOrder(String requestMethod) {
    return Comparator.comparingInt((IndexedEndpoint endpoint) -> methodScore(endpoint.method(), requestMethod))
            .thenComparingInt(IndexedEndpoint::pathSpecificityScore)
            .thenComparingInt(IndexedEndpoint::priority)
            .thenComparing(IndexedEndpoint::sortId);
}
```

**Endpoint shell fields** (`IndexedEndpoint.java` lines 9–19):
```java
public record IndexedEndpoint(
        UUID endpointId,
        long endpointVersion,
        String method,
        String path,
        PathType pathType,
        Object compiledPathMatcher,
        int pathSpecificityScore,
        int priority,
        String sortId,
        List<IndexedBranch> branches) {
```

**Branch rule fields** (`IndexedBranch.java` lines 11–25):
```java
public record IndexedBranch(
        String branchId,
        // ...
        boolean isDefault,
        List<QueryMatcher.CompiledQueryRule> queryRules,
        List<HeaderMatcher.CompiledHeaderRule> headerRules,
        MockConfig.BodyRule bodyRule,
        // ...
```

**Apply:**
- `build(MatchContext, MatchRequest)` → `AttributionPayload` with scoring narrative, path type label, matched rules summaries
- Static explanation strings for `global_fallback`, `no_match`, `delay_saturated`, `catchall` per UI-SPEC
- `isDefaultBranch` from `IndexedBranch.isDefault()`
- `attributionSummary` one-liner (~80 chars) for table column

---

### `src/main/java/com/mockboard/admin/RequestLogController.java` (controller, request-response)

**Analog:** `MockEndpointController.java` + `GlobalSettingsController.java`

**REST controller skeleton** (`MockEndpointController.java` lines 36–52):
```java
@RestController
@RequestMapping("/api/endpoints")
@Tag(name = "Mock endpoints", description = "Configure mock HTTP endpoints and response branches")
public class MockEndpointController {

    private final MockEndpointRepository repository;
    private final MockEndpointService service;

    @GetMapping
    public List<MockEndpointResponse> list() {
        return repository.findAll().stream().map(MockEndpointResponse::from).toList();
    }
```

**DELETE pattern** (lines 85–88):
```java
@DeleteMapping("/{id}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void delete(@PathVariable UUID id) {
    service.delete(id);
}
```

**Apply to RequestLogController:**
```java
@RestController
@RequestMapping("/api/logs")
@Tag(name = "Call logs", description = "Mock plane request logs and match attribution")
public class RequestLogController {

    @GetMapping
    public RequestLogPageResponse list(
            @RequestParam(required = false) UUID endpointId,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant to,
            @PageableDefault(size = 20, sort = "timestamp", direction = Sort.Direction.DESC)
                    Pageable pageable) {
        return service.list(endpointId, method, status, from, to, pageable);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearAll() {
        service.deleteAll();
    }
}
```

**Path convention:** `/api/logs` (not `/admin/logs`) — matches `/api/endpoints`, `/api/settings`.

---

### `src/main/java/com/mockboard/admin/dto/RequestLogResponse.java` (model, transform)

**Analog:** `MockEndpointResponse.java`

**Record + static factory** (lines 15–43):
```java
public record MockEndpointResponse(
        UUID id,
        String method,
        String path,
        String pathType,
        int priority,
        boolean enabled,
        MockConfig config,
        long version,
        Instant createdAt,
        Instant updatedAt,
        String updatedBy) {

    public static MockEndpointResponse from(MockEndpoint e) {
        String normalizedPath = PathNormalizer.normalize(e.getPath());
        String pathType = PathPatternClassifier.classify(normalizedPath).name();
        return new MockEndpointResponse(
                e.getId(),
                e.getMethod(),
                // ...
        );
    }
}
```

**Apply:** `RequestLogResponse.from(RequestLog entity)` — decouple JPA from wire contract; include full `attribution` JSON for expand panel (no N+1 detail fetch).

---

### `src/main/resources/application.yml` (config)

**Analog:** self — `mock.delay.*` block

**Existing pattern** (lines 1–10):
```yaml
mock:
  port: ${MOCK_PORT:8081}
  matching:
    request-body-max-bytes: ${MOCK_REQUEST_BODY_MAX_BYTES:1048576}
  delay:
    pool-size: ${MOCK_DELAY_POOL_SIZE:64}
    queue-capacity: ${MOCK_DELAY_QUEUE_CAPACITY:256}
```

**Add sibling block:**
```yaml
  logs:
    retention-limit: ${MOCK_LOG_RETENTION_LIMIT:10000}
    queue-capacity: ${MOCK_LOG_QUEUE_CAPACITY:1000}
    batch-size: ${MOCK_LOG_BATCH_SIZE:50}
    flush-interval-ms: ${MOCK_LOG_FLUSH_INTERVAL_MS:500}
```

---

### `mock-board-ui/src/api/logs.ts` (utility, request-response)

**Analog:** `api/endpoints.ts` + `api/settings.ts`

**Fetch + error pattern** (`endpoints.ts` lines 111–117):
```typescript
export async function listEndpoints(): Promise<Endpoint[]> {
  const res = await fetch('/api/endpoints')
  if (!res.ok) {
    throw new Error(`listEndpoints failed: ${res.status}`)
  }
  return res.json() as Promise<Endpoint[]>
}
```

**DELETE pattern** (`endpoints.ts` lines 169–174):
```typescript
export async function deleteEndpoint(id: string): Promise<void> {
  const res = await fetch(`/api/endpoints/${id}`, { method: 'DELETE' })
  if (res.status !== 204) {
    const { detail } = await parseProblemDetail(res)
    throw new Error(detail ?? `deleteEndpoint failed: ${res.status}`)
  }
}
```

**Apply:**
```typescript
export type LogOutcome = 'matched' | 'catchall' | 'global_fallback' | 'no_match' | 'delay_saturated'

export async function listLogs(params: ListLogsParams): Promise<RequestLogPage> {
  const qs = new URLSearchParams()
  // page: antdCurrent - 1  (0-based Spring Pageable)
  if (params.page != null) qs.set('page', String(params.page))
  if (params.size != null) qs.set('size', String(params.size))
  // ... filters
  const res = await fetch(`/api/logs?${qs}`)
  if (!res.ok) throw new Error(`listLogs failed: ${res.status}`)
  return res.json()
}

export async function clearLogs(): Promise<void> {
  const res = await fetch('/api/logs', { method: 'DELETE' })
  if (res.status !== 204) throw new Error(`clearLogs failed: ${res.status}`)
}
```

Types mirror `07-UI-SPEC.md` `RequestLogEntry` / `RequestLogPage`.

---

### `mock-board-ui/src/components/CallLogsPage.tsx` (component, request-response)

**Analog:** `EndpointTable.tsx` + `GlobalFallbackSettings.tsx` + `App.tsx` data-fetch shell

**Table + Tag colors** (`EndpointTable.tsx` lines 7–14, 110–117):
```typescript
const METHOD_COLORS: Record<string, string> = {
  GET: 'blue',
  POST: 'green',
  PUT: 'gold',
  PATCH: 'geekblue',
  DELETE: 'red',
  ANY: 'purple',
}

render: (method: string) => (
  <Tag color={METHOD_COLORS[method] ?? 'default'}>{method}</Tag>
),
```

**Modal.confirm destructive flow** (`EndpointTable.tsx` lines 91–107):
```typescript
const handleDelete = (row: Endpoint) => {
  modal.confirm({
    title: '确认删除接口？',
    content: `${row.method} ${row.path}`,
    okText: '删除',
    okType: 'danger',
    cancelText: '取消',
    onOk: async () => {
      try {
        await deleteEndpoint(row.id)
        message.success('接口已删除')
        onDeleted()
      } catch {
        message.error('删除失败，请稍后重试')
      }
    },
  })
}
```

**Page load + error toast** (`GlobalFallbackSettings.tsx` lines 13–37):
```typescript
useEffect(() => {
  let cancelled = false
  ;(async () => {
    try {
      const data = await getSettings()
      if (!cancelled) {
        form.setFieldsValue({ /* ... */ })
      }
    } catch {
      if (!cancelled) {
        message.error('全局设置加载失败')
      }
    } finally {
      if (!cancelled) {
        setLoading(false)
      }
    }
  })()
  return () => { cancelled = true }
}, [form, message])
```

**Refetch shell** (`App.tsx` lines 74–83):
```typescript
const refetch = useCallback(async () => {
  setLoading(true)
  try {
    setData(await listEndpoints())
  } catch {
    message.error('接口列表加载失败')
  } finally {
    setLoading(false)
  }
}, [message])
```

**Apply to CallLogsPage:**
- Reuse `METHOD_COLORS` (import or duplicate per EndpointTable)
- Server pagination: `pagination={{ current, pageSize, total, onChange }}` with `page: current - 1`
- `useSearchParams()` for `?endpointId=` deep link (D-21)
- `expandable={{ expandedRowKeys, onExpandedRowsChange: (keys) => setExpandedRowKeys(keys.slice(-1)) }}` — accordion (no existing codebase analog; standard Ant Design API)
- Double `Modal.confirm` for clear all per UI-SPEC
- `Descriptions bordered size="small" column={2}` in expand panel
- Outcome/status tag colors per `07-UI-SPEC.md` tables

---

### `mock-board-ui/src/App.tsx` (route)

**Analog:** self

**Menu + Routes** (lines 89–114):
```typescript
const selectedKey = location.pathname === '/settings' ? '/settings' : '/'

<Menu
  mode="horizontal"
  selectedKeys={[selectedKey]}
  items={[
    { key: '/', label: <Link to="/">接口管理</Link> },
    {
      key: '/settings',
      icon: <SettingOutlined />,
      label: <Link to="/settings">全局设置</Link>,
    },
  ]}
/>

<Routes>
  <Route path="/" element={<EndpointsPage ... />} />
  <Route path="/settings" element={<GlobalFallbackSettings />} />
</Routes>
```

**Add:**
```typescript
import { FileTextOutlined } from '@ant-design/icons'
import { CallLogsPage } from './components/CallLogsPage'

const selectedKey =
  location.pathname === '/settings' ? '/settings'
  : location.pathname === '/logs' ? '/logs'
  : '/'

// Menu items: add between endpoints and settings
{ key: '/logs', icon: <FileTextOutlined />, label: <Link to="/logs">调用日志</Link> }

<Route path="/logs" element={<CallLogsPage />} />
```

---

### `mock-board-ui/src/components/EndpointTable.tsx` (component, modify)

**Analog:** self

**Actions column** (lines 168–188):
```typescript
{
  title: '操作',
  key: 'actions',
  width: 96,
  render: (_: unknown, row: Endpoint) => (
    <>
      <Button type="text" icon={<EditOutlined />} ... />
      <Button type="text" danger icon={<DeleteOutlined />} ... />
    </>
  ),
},
```

**Add `Link` from react-router-dom:**
```typescript
import { Link } from 'react-router-dom'

// width: 160 per UI-SPEC
<Link to={`/logs?endpointId=${row.id}`} aria-label="查看此接口的调用日志">
  查看日志
</Link>
```

---

## Test Pattern Assignments

### `RequestLogWriterTest.java`

**Analog:** `DelaySchedulerTest.java`

Copy structure: `@AfterEach shutdown()`, `forTest()` factory, `enqueueDoesNotBlockCallerThread`, saturation/drop assertions.

### `AttributionBuilderTest.java`

**Analog:** `MatchScorerTest.java` — pure unit tests on scoring narrative, default branch, catchall detection.

### `RequestLogIT.java`

**Analog:** `FallbackDispatchIT.java` + `FaultDispatchIT.java`

**IT scaffold** (`FallbackDispatchIT.java` lines 26–50):
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FallbackDispatchIT {

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    private RestClient adminClient() {
        return RestClient.create("http://localhost:" + serverPort);
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }
```

**Test flow:** mock call → poll `GET /api/logs` (allow batch flush ~500ms) → assert outcome/attribution/duration.

### `CallLogsPage.test.tsx`

**Analog:** `GlobalFallbackSettings.test.tsx` + `EndpointTable.test.tsx`

**Render wrapper** (`GlobalFallbackSettings.test.tsx` lines 7–14):
```typescript
function renderSettings() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <GlobalFallbackSettings />
      </AntApp>
    </ConfigProvider>,
  )
}
```

**API mock** (`EndpointTable.test.tsx` lines 9–15):
```typescript
vi.mock('../api/endpoints', async () => {
  const actual = await vi.importActual<typeof endpointsApi>('../api/endpoints')
  return { ...actual, deleteEndpoint: vi.fn() }
})
```

Mock `../api/logs` similarly; test filters, expand, double confirm, `?endpointId=` prefill.

### `e2e/logs.spec.ts`

**Analog:** `e2e/create-call.spec.ts` + `e2e/faults.spec.ts`

**Mock plane call** (`create-call.spec.ts` lines 32–35):
```typescript
const mockResponse = await request.get(`${mockPlaneBase}${path}`)
expect(mockResponse.status()).toBe(200)
```

**Delay timing tolerance** (`faults.spec.ts` lines 27–33):
```typescript
const start = Date.now()
const res = await request.get(`${mockPlaneBase}${path}`)
const elapsed = Date.now() - start
expect(elapsed).toBeGreaterThanOrEqual(350)
```

E2E journey: create/call mock → navigate `/logs` → refresh → expand row → assert attribution tags.

---

## Shared Patterns

### Admin API REST Conventions
**Source:** `MockEndpointController.java`, `GlobalSettingsController.java`  
**Apply to:** `RequestLogController.java`

- `@RestController` + `@RequestMapping("/api/...")` prefix
- Constructor injection of service/repository
- `@Tag` for OpenAPI
- DELETE returns `204 NO_CONTENT`
- DTO records with static `from(entity)` factories — never expose JPA entities

### Error Handling
**Source:** `GlobalExceptionHandler.java`  
**Apply to:** filter param validation in `RequestLogService`

```java
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail handleNotFound(EntityNotFoundException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        detail.setTitle("Resource Not Found");
        return detail;
    }
}
```

Validate `status` 100–599, `method` enum, `page`/`size` bounds in service layer → `IllegalArgumentException`.

### Non-Blocking Async (LOG-03)
**Source:** `DelayScheduler.java`  
**Apply to:** `RequestLogWriter.java`, `MockDispatchFilter.java`

- Dispatch thread: `offer()` only — never `put()`, never sync `repository.save()`
- Daemon worker owns DB I/O
- Drop-new on queue full; mock response always wins

### Frontend Data Fetch + Toast
**Source:** `App.tsx`, `GlobalFallbackSettings.tsx`, `EndpointTable.tsx`  
**Apply to:** `CallLogsPage.tsx`

- `useCallback` refetch with `loading` state
- `message.error` on failure; silent success on refresh (UI-SPEC)
- `ConfigProvider theme={{ token: { motion: false } }}` in tests
- `App.useApp()` for `message` + `modal`

### Flyway + JSONB Portability
**Source:** `V1__init.sql`, `MockEndpoint.java`  
**Apply to:** `V3__request_log.sql`, `RequestLog.java`

- `JSONB` column type (H2 domain alias + PostgreSQL native)
- UUID PK, indexed filter columns
- No Flyway placeholder needed unless seed data

### Integration Test Scaffold
**Source:** `FallbackDispatchIT.java`  
**Apply to:** `RequestLogIT.java`

- `@SpringBootTest(RANDOM_PORT)` + `@DynamicPropertySource` for `mock.port`
- Separate `adminClient()` / `mockClient()` RestClient instances
- UUID-randomized paths to avoid collisions

---

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `admin/dto/RequestLogPageResponse.java` | model | transform | First paginated API response in project — use Spring `Page` → custom wrapper per UI-SPEC (`content`, `totalElements`, `page`, `size`, `retentionLimit`) |
| `JpaSpecificationExecutor` usage | repository | CRUD | No dynamic-filter repository exists yet — follow Spring Data `Specification` docs; parameterized only |
| Ant Design `Table.expandable` accordion | component | request-response | No expandable rows in codebase — standard Ant Design 6 API; manual `expandedRowKeys.slice(-1)` |

---

## Metadata

**Analog search scope:** `src/main/java/com/mockboard/**`, `mock-board-ui/src/**`, `src/test/**`, `src/main/resources/**`, `.planning/phases/0{2-6}-*/**-PATTERNS.md`  
**Files scanned:** ~45 source + test files  
**Prior phase PATTERNS referenced:** `05-PATTERNS.md` (format), `06-fault-injection/06-RESEARCH.md` (DelayScheduler precedent — no `06-PATTERNS.md` exists)  
**Pattern extraction date:** 2026-07-01

**Key cross-cutting decisions from CONTEXT (planner must not re-litigate):**
- All five dispatch outcomes logged with explicit `LogOutcome` enum (D-12/D-13)
- No request/response body storage (D-02/D-03/D-04)
- Async bounded queue + batch JPA write (D-18) — clone DelayScheduler semantics
- Server-side pagination default 20, retention 10k FIFO (D-16/D-17)
- Row expand (not Drawer) for attribution detail (D-22)
- `/api/logs` admin path (matches `/api/endpoints`)
