# Phase 7: 调用日志与命中归因 - Research

**Researched:** 2026-07-01
**Domain:** Async bounded call logging, match attribution, admin paginated API, Ant Design log viewer
**Confidence:** HIGH

## Summary

Phase 7 adds observability on top of the completed Phase 6 dispatch pipeline without blocking mock responses. The codebase already has the critical non-blocking async precedent in `DelayScheduler` (bounded `ArrayBlockingQueue`, `offer()` rejection, platform daemon worker threads). Call logging should mirror that pattern: dispatch threads only enqueue immutable `CallLogEvent` records; a dedicated background worker batches JPA inserts and enforces FIFO retention.

Attribution data is not persisted today — `MatchResult` carries only IDs and response payload. The matching engine (`RoutingTable`, `BranchSelector`, `MatchScorer`) already encodes all information needed for LOG-02 summaries (method specificity scores, path type, priority, branch rules). The prescriptive approach is to introduce a dispatch-time `AttributionBuilder` that consumes the winning `IndexedEndpoint` + `IndexedBranch` at match time (via a thin `MatchContext` wrapper from `RoutingTable`) rather than extending `MatchResult` or re-querying the registry.

Admin API pagination does not exist yet (`MockEndpointController` returns full lists). Phase 7 introduces the project's first Spring Data `Pageable` endpoint — follow Spring Boot 4 / Spring Data conventions (`page` 0-based, `size` default 20, `Sort` on `timestamp` DESC). Frontend follows established Ant Design patterns from `EndpointTable` and `GlobalFallbackSettings`; expandable rows are new to this codebase but are standard Ant Design `Table` `expandable` API with no new packages.

**Primary recommendation:** Implement `RequestLogWriter` (clone `DelayScheduler` queue semantics) + Flyway `request_log` table + `GET/DELETE /api/logs` + `CallLogsPage` with server pagination and row-expand attribution — all wired from `MockDispatchFilter` on every outcome path including delayed async completion.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### 日志字段与粒度
- **D-01:** 请求侧记录 **最小元数据集**：`timestamp`、`method`、`normalizedPath`、`statusCode`、`endpointId`、`branchId`、`endpointVersion`、**总耗时**（wall-clock，含延迟等待）、**clientIp**（`remoteAddr`，若有 `X-Forwarded-For` 则优先记录）。
- **D-02:** **不记录** 请求 body 原文；仅记 **body 大小**（字节）及是否触及匹配侧体积上限标记。
- **D-03:** **不记录** 响应 body 原文；记 `statusCode`、`contentType`、**响应体大小**（字节）。
- **D-04:** **不记录** 响应 header。
- **D-05:** v1 **不脱敏** — Authorization/Cookie 等原样不单独处理（团队内网调试工具假设）。
- **D-06:** 记录 Phase 6 路径标记：`delayMs`（若配置）、`delaySaturated`（503 饱和）、`templateRenderFailed`（模板渲染失败）等布尔/数值标记；不强制存完整 error message 文本。

#### 命中归因（LOG-02）
- **D-07:** 默认展示 **摘要归因**：接口胜出原因 + 分支命中原因（非完整候选淘汰追踪）。
- **D-08:** **接口级（Stage 1）**：展示 method 特异性、**priority 值**、path 类型（精确 / 路径参数 / 正则）等 **计分说明**。
- **D-09:** **分支级（Stage 2）**：展示 **命中的 query/header/body 规则摘要列表**；默认分支兜底时明确标注「默认分支兜底」。
- **D-10:** UI 呈现：**行内 Tag 摘要** + **点击行展开**完整归因与请求元数据（与表格行展开详情合一）。
- **D-11:** 记录命中时刻的 **`endpointVersion`**（`MatchResult` 已有字段），归因区可标注配置版本。

#### 未命中与兜底路径
- **D-12:** **全部 dispatch 路径都写日志**：`matched`、`catchall`、`global_fallback`、`no_match`（404）、`delay_saturated`（503）。
- **D-13:** 使用 **`outcome` 枚举类型标记**（非仅靠空 endpointId）；与 status 并列展示。
- **D-14:** 未命中/兜底归因区展示 **文字说明**（如「无接口匹配 method+path」「所有非默认分支不匹配，走默认分支」）。

#### 存储、保留与异步写入（LOG-03）
- **D-15:** 日志持久化到 **数据库表**（JPA 实体 + Flyway），与现有 H2 存储模式一致。
- **D-16:** 容量策略：**按条数上限**，超出 **删除最旧** 记录（FIFO 淘汰）。
- **D-17:** 默认上限 **10,000 条**；分页默认 **20 条/页**；异步写入队列默认深度 **1,000** — 均可 **`application.yml` 覆盖**（MVP **不暴露 UI 配置**，与 Phase 6 delay pool 一致）。
- **D-18:** 异步模型：**有界队列 + 后台 worker 批量写 DB**；请求/dispatch 线程 **仅 enqueue**，不得在响应路径上做同步 DB 写入。
- **D-19:** 提供 **UI「清空全部」** 按钮 + **二次确认**；对应 Admin API 删除全部日志。

#### 日志 UI 与导航（LOG-01）
- **D-20:** 顶栏新增 **「调用日志」** 菜单项，独立 **`/logs`** 路由页面。
- **D-21:** 接口列表 **操作列** 增加「查看日志」，跳转 `/logs` 并 **预填 endpoint 过滤**。
- **D-22:** 单条详情：**表格行展开**（非独立 Drawer/详情页路由）。
- **D-23:** 基础过滤：**endpoint**、**method**、**status**、**时间范围**。
- **D-24:** 列表更新：**手动刷新**按钮（与接口列表一致）；v1 不做自动轮询/WebSocket。

### Claude's Discretion
- `outcome` 枚举精确命名与 DB 列类型；归因 JSON 结构与序列化格式。
- 异步队列满时的降级策略（丢弃新日志 vs 阻塞 enqueue — 须保证不阻塞响应线程）。
- 批量写入批次大小与 flush 间隔；淘汰最旧记录的执行时机（同步于写入 vs 定时任务）。
- Admin REST API 路径命名、分页参数、OpenAPI 文档细节。
- 归因引擎实现方式（dispatch 时构建 vs 匹配引擎扩展返回 `MatchExplanation`）。
- E2E 测试具体断言与耗时阈值。

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| LOG-01 | UI 可查看调用日志/请求记录 | `GET /api/logs` with Spring Data pagination; `CallLogsPage` at `/logs`; filters per D-23; manual refresh per D-24; deep link from `EndpointTable` |
| LOG-02 | 日志展示本次命中的响应分支及原因（"为何命中"） | `AttributionBuilder` at dispatch; JSONB `attribution` column + `attributionSummary` denormalized field; expandable row per UI-SPEC |
| LOG-03 | 日志异步写入且有容量上限/保留策略（不拖垮服务） | `RequestLogWriter` mirroring `DelayScheduler` non-blocking queue; FIFO retention 10k; yml-configurable limits; no sync DB on dispatch thread |
</phase_requirements>

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Call log capture (metadata, timing, outcome) | API / Backend (mock dispatch filter) | — | All mock traffic terminates in `MockDispatchFilter`; only dispatch tier has wall-clock timing and response sizes |
| Match attribution assembly | API / Backend (matching + dispatch) | — | Attribution derives from `IndexedEndpoint`/`IndexedBranch` at match time; must not be recomputed in browser |
| Async bounded persistence | API / Backend (`RequestLogWriter` worker) | Database | Queue + batch insert isolates DB latency from response path (LOG-03) |
| FIFO retention enforcement | Database / Storage | API / Backend worker | Count + delete-oldest after batch write; storage owns row lifecycle |
| Log list/query/clear API | API / Backend (admin controllers) | — | Admin plane on `server.port`; JPA repository with dynamic specs |
| Log viewer UI (table, filters, expand) | Browser / Client | API / Backend | React renders paginated data; server-side filter/pagination per UI-SPEC |
| Deep link prefill (`?endpointId=`) | Browser / Client | — | URL param read on `CallLogsPage` mount; triggers filtered fetch |

## Project Constraints (from .cursor/rules/)

- All new **features** and **UI behavior** must include automated tests in the same change.
- **Backend**: JUnit (`*Test.java`), integration (`*IT.java` via failsafe).
- **Frontend**: Vitest + RTL for components; Playwright for user journeys.
- Pure visual style/layout (colors, spacing, typography) — human UI-SPEC sign-off only.
- Interactive behavior (submit, validation, API errors, list refresh, expand, clear confirm) — **must** have automated tests.
- Do not mark work complete without passing tests; bug fixes need regression tests.

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Spring Data JPA | BOM-managed (Boot 4.1.0) | `RequestLog` entity, `JpaRepository`, `Pageable`, `@Query` retention delete | Already in project; first pagination use case [VERIFIED: codebase] |
| Flyway | BOM-managed 11.x | `V3__request_log.sql` migration | Existing pattern (`V1__init.sql`, `V2__phase3_schema.sql`) [VERIFIED: codebase] |
| H2 (PostgreSQL mode) | BOM-managed 2.3.x | v1 log storage | Locked D-15; `MODE=PostgreSQL` in `application.yml` [VERIFIED: codebase] |
| Jackson 3 (`tools.jackson`) | BOM-managed | Serialize `attribution` JSONB column | Boot 4 default; matches existing `ObjectMapper` usage [VERIFIED: codebase] |
| Ant Design | 6.4.5 | `Table` expandable rows, filters, `Modal.confirm` | Locked UI stack; no new UI packages [VERIFIED: codebase `package.json`] |
| React Router | 7.18.0 | `/logs` route, `?endpointId=` deep link | Existing `App.tsx` pattern [VERIFIED: codebase] |
| Vitest + RTL | 4.1.9 / 16.3.2 | `CallLogsPage.test.tsx` | Project test standard [VERIFIED: codebase] |
| Playwright | 1.61.0 | E2E call → logs → expand | Existing `e2e/*.spec.ts` pattern [VERIFIED: codebase] |
| JUnit Jupiter 6 | BOM-managed | Unit + `*IT.java` | Boot 4 test stack [VERIFIED: codebase] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `java.util.concurrent.ArrayBlockingQueue` | JDK 21 | Bounded log event queue | Same primitive as `DelayScheduler` [VERIFIED: codebase] |
| Spring `@Transactional` on worker | Boot 4.1.0 | Batch insert + retention in one transaction | Worker thread only — never on dispatch thread |
| Ant Design `Descriptions` | 6.4.5 | Expand panel metadata sections | Per `07-UI-SPEC.md` |
| Ant Design `DatePicker.RangePicker` | 6.4.5 | Time range filter | Per `07-UI-SPEC.md` D-23 |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| In-process queue + JPA batch | `@Async` + per-event `@Transactional` save | Per-event async still hammers DB under load; batching required for LOG-03 |
| `MatchResult` extension | Dispatch-time `AttributionBuilder` | Extending `MatchResult` couples response payload to observability; builder keeps matching record lean |
| `/admin/logs` path | `/api/logs` | **Use `/api/logs`** — matches existing `/api/endpoints`, `/api/settings` convention [VERIFIED: codebase] |
| Client-side pagination | Server-side `Pageable` | 10k retention cap makes client-side tempting but filters + scale require server pagination |

**Installation:** No new dependencies. Extend `application.yml` only:

```yaml
mock:
  logs:
    retention-limit: ${MOCK_LOG_RETENTION_LIMIT:10000}
    queue-capacity: ${MOCK_LOG_QUEUE_CAPACITY:1000}
    batch-size: ${MOCK_LOG_BATCH_SIZE:50}
    flush-interval-ms: ${MOCK_LOG_FLUSH_INTERVAL_MS:500}
```

## Package Legitimacy Audit

> Phase 7 installs **no new external packages**. All capabilities use existing Maven/npm dependencies.

| Package | Registry | Verdict | Disposition |
|---------|----------|---------|-------------|
| (none new) | — | — | N/A |

**Packages removed due to SLOP verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
Mock Client Request (mock.port)
        │
        ▼
┌───────────────────────────────────────────────────────────┐
│ MockDispatchFilter                                         │
│  1. startTimer + read body (RequestBodyReader)             │
│  2. RoutingTable.match → MatchContext (endpoint+branch)    │
│  3. BranchSelector / fallback / 404 / delay saturated      │
│  4. write response (sync or DelayScheduler async)          │
│  5. on complete → build CallLogEvent + AttributionBuilder  │
│  6. RequestLogWriter.enqueue(event)  ← non-blocking offer   │
└───────────────────────────────────────────────────────────┘
        │ enqueue (never blocks)
        ▼
┌───────────────────────────────────────────────────────────┐
│ RequestLogWriter (platform daemon worker)                  │
│  • drain queue into batches (size/interval)                │
│  • JPA saveAll(batch) @Transactional                       │
│  • if count > retention → DELETE oldest FIFO               │
└───────────────────────────────────────────────────────────┘
        │
        ▼
┌───────────────────────────────────────────────────────────┐
│ H2 request_log table (Flyway V3)                           │
└───────────────────────────────────────────────────────────┘
        ▲ read
        │
┌───────────────────────────────────────────────────────────┐
│ RequestLogController  GET /api/logs  DELETE /api/logs      │
│  (server.port admin plane)                                 │
└───────────────────────────────────────────────────────────┘
        ▲ fetch
        │
┌───────────────────────────────────────────────────────────┐
│ CallLogsPage (/logs) — filters, Table expand, refresh      │
└───────────────────────────────────────────────────────────┘
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── domain/
│   └── RequestLog.java              # JPA entity
├── repository/
│   └── RequestLogRepository.java    # JpaRepository + retention query
├── logging/
│   ├── LogOutcome.java              # enum: matched, catchall, ...
│   ├── CallLogEvent.java            # immutable enqueue DTO
│   ├── AttributionPayload.java      # JSON-serializable attribution
│   ├── AttributionBuilder.java      # builds from MatchContext
│   └── RequestLogWriter.java        # bounded queue + batch worker
├── admin/
│   ├── RequestLogController.java    # GET/DELETE /api/logs
│   ├── RequestLogService.java
│   └── dto/                         # RequestLogResponse, page wrapper
├── dispatch/
│   └── MockDispatchFilter.java      # integrate logging all paths
└── engine/matching/
    └── MatchContext.java            # endpoint + branch + MatchResult

src/main/resources/db/migration/
└── V3__request_log.sql

mock-board-ui/src/
├── api/logs.ts
├── components/CallLogsPage.tsx
├── components/CallLogsPage.test.tsx
└── App.tsx                          # nav + route

src/test/java/com/mockboard/
├── logging/RequestLogWriterTest.java
├── logging/AttributionBuilderTest.java
└── admin/RequestLogIT.java
```

### Pattern 1: Non-Blocking Bounded Queue (mirror DelayScheduler)

**What:** Dispatch threads call `writer.enqueue(event)` which uses `queue.offer(event)` — returns immediately; on full queue, **drop the event** and increment a dropped counter (optional SLF4J debug). Never `put()`, never block.

**When to use:** All log enqueue from `MockDispatchFilter` and async delay completion callbacks.

**Why drop-new (not block):** Locked discretion requires not blocking response thread; dropping observability data under overload is acceptable for v1 team-debug tool — mock responses must always win.

**Example:**
```java
// Pattern source: src/main/java/com/mockboard/dispatch/DelayScheduler.java
public boolean enqueue(CallLogEvent event) {
    if (queue.offer(event)) {
        return true;
    }
    droppedCount.incrementAndGet();
    return false;
}
```

### Pattern 2: Log After Response Complete (wall-clock duration)

**What:** Capture `Instant start = Instant.now()` at mock-filter entry. Enqueue log only after response bytes are written (or 503 saturated path returns). For delayed dispatch, enqueue inside the `onFire` runnable's `finally` block (and in `writeDelayPoolSaturated` for immediate 503).

**When to use:** Every outcome in D-12. `durationMs = Duration.between(start, Instant.now()).toMillis()` includes delay wait per D-01.

### Pattern 3: Outcome Classification at Dispatch

**What:** Set `LogOutcome` explicitly per path — do not infer from null `endpointId` alone (D-13).

| Dispatch path | `LogOutcome` | Detection |
|---------------|--------------|-----------|
| `RoutingTable.match` hit, not catchall | `matched` | Winner found; NOT (`ANY` + `/**`) |
| `RoutingTable.match` hit catchall | `catchall` | `endpoint.method()` equals `ANY` AND `endpoint.path()` equals `/**` [VERIFIED: FallbackDispatchIT catchall pattern] |
| `table.fallback().configured()` | `global_fallback` | No match; fallback settings present |
| Fixed 404 JSON | `no_match` | No match; no fallback |
| `DelayResult.Rejected` | `delay_saturated` | Before async dispatch; `delaySaturated=true` |

### Pattern 4: AttributionBuilder at Match Time

**What:** Add `RoutingTable.matchContext(MatchRequest)` returning `Optional<MatchContext(IndexedEndpoint, IndexedBranch, Map urlParams)>`. `AttributionBuilder.build(MatchContext, MatchRequest)` produces:
- `scoringNarrative`: human text from `MatchScorer.methodScore`, `pathSpecificityScore`, `priority`
- `pathMatchType`: from `IndexedEndpoint.pathType()` → 精确/参数/通配/正则 labels
- `matchedQueryRules` / `matchedHeaderRules` / `matchedBodyRule`: from winning branch's rules (summary only, not full candidate list per D-07)
- `isDefaultBranch` + explanation when default branch selected
- `attributionSummary`: one-line for table column (max ~80 chars in UI)

**When to use:** `matched` and `catchall` outcomes. For `global_fallback`, `no_match`, `delay_saturated` — use static `explanation` strings per UI-SPEC templates (D-14).

### Pattern 5: Spring Data Paginated Admin API

**What:** First paginated endpoint in project. Use `Pageable` with defaults `size=20`, `sort=timestamp,desc`.

```java
@GetMapping
public RequestLogPageResponse list(
    @RequestParam(required = false) UUID endpointId,
    @RequestParam(required = false) String method,
    @RequestParam(required = false) Integer status,
    @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant from,
    @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant to,
    @PageableDefault(size = 20, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {
    // ...
}
```

**Response shape:** Align with UI-SPEC `RequestLogPage` — `content`, `totalElements`, `page`, `size`, optional `retentionLimit`.

### Pattern 6: Flyway Table Design (H2 + PostgreSQL portable)

**What:** New `request_log` table in `V3__request_log.sql`:

| Column | Type | Notes |
|--------|------|-------|
| `id` | UUID PK | `GenerationType.UUID` |
| `timestamp` | TIMESTAMP NOT NULL | Request start time |
| `method` | VARCHAR(16) | |
| `normalized_path` | VARCHAR(1024) | |
| `status_code` | INTEGER | |
| `outcome` | VARCHAR(32) | `LogOutcome` enum string |
| `duration_ms` | BIGINT | |
| `client_ip` | VARCHAR(64) | |
| `endpoint_id` | UUID nullable | |
| `branch_id` | VARCHAR(64) nullable | |
| `endpoint_version` | BIGINT nullable | |
| `request_body_size_bytes` | INTEGER nullable | |
| `request_body_truncated` | BOOLEAN | true when `BodySnapshot == null` due to limit |
| `response_content_type` | VARCHAR(128) nullable | |
| `response_body_size_bytes` | INTEGER | |
| `delay_ms` | INTEGER nullable | |
| `delay_saturated` | BOOLEAN DEFAULT FALSE | |
| `template_render_failed` | BOOLEAN DEFAULT FALSE | |
| `attribution_summary` | VARCHAR(256) nullable | Denormalized for list column |
| `attribution` | JSONB nullable | Full expand payload |

**Indexes:** `(timestamp DESC)`, `(endpoint_id, timestamp DESC)`, `(status_code)`, `(outcome)` — support filters.

**Retention delete (FIFO):**
```sql
-- Native query after insert batch; H2/PG portable with subquery limit
DELETE FROM request_log WHERE id IN (
  SELECT id FROM request_log ORDER BY timestamp ASC LIMIT :excess
)
```

Run retention check **after each batch flush** (not separate scheduled job) — simpler, sufficient at 10k cap.

### Pattern 7: Frontend CallLogsPage

**What:** New page per `07-UI-SPEC.md`. Key implementation notes:
- `Table` `expandable={{ expandedRowRender, expandedRowKeys, onExpand }}` with accordion (single expanded row)
- Server pagination: pass `page`, `size` from Ant Design `pagination` callbacks
- `useSearchParams()` for `endpointId` deep link (D-21)
- Double `Modal.confirm` for clear all (copy from UI-SPEC)
- `api/logs.ts` following `api/endpoints.ts` fetch style
- **No expandable rows exist yet** in codebase — reference Ant Design 6 `Table` expandable API [CITED: ant.design/components/table]

### Anti-Patterns to Avoid

- **Sync `repository.save()` in filter:** Violates D-18; blocks virtual thread carrier under load.
- **Blocking `queue.put()`:** Violates discretion constraint; use `offer()` + drop.
- **Storing request/response bodies:** Violates D-02/D-03; only sizes.
- **Inferring outcome from null endpointId:** Violates D-13; `global_fallback` may also have null endpointId.
- **Logging before delay completes:** Under-reports `durationMs`; must log in async callback `finally`.
- **Client-side full log download:** Does not scale; server pagination required.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Bounded async queue | Custom lock-free ring buffer | `ArrayBlockingQueue` + daemon worker (like `DelayScheduler`) | Proven in Phase 6; JDK primitive is sufficient |
| Pagination | Manual LIMIT/OFFSET strings | Spring Data `Pageable` + `JpaSpecificationExecutor` | Dynamic filters (endpoint, method, status, time range) |
| JSON attribution storage | Separate normalized rule tables | Single JSONB `attribution` column | v1 read-heavy, write-batched; matches `MockConfig` JSON pattern |
| HTTP client IP | Full proxy-chain parser | First `X-Forwarded-For` token else `getRemoteAddr()` | Matches D-01; sufficient for team LAN deployment |
| Table expand UI | Custom accordion component | Ant Design `Table.expandable` | UI-SPEC locked; built-in a11y |
| Log retention scheduler | Quartz / @Scheduled job | Post-batch COUNT + DELETE | 10k cap makes per-batch eviction O(1) amortized |

**Key insight:** The project already solved FAULT-03's "never block the request thread" problem. Reuse that architecture verbatim for LOG-03 rather than introducing messaging infrastructure.

## Common Pitfalls

### Pitfall 1: Logging Only Matched Paths
**What goes wrong:** Fallback and 404 calls invisible in UI — LOG-01/02 incomplete.
**Why it happens:** Logging hook added only inside `hit.isPresent()` branch.
**How to avoid:** Single `finalizeLog(...)` helper called from all five outcome paths (D-12).
**Warning signs:** IT shows logs for `/hello` but not for unknown paths.

### Pitfall 2: Duration Excludes Delay
**What goes wrong:** `durationMs` shows ~5ms for 3000ms delayed branch — violates D-01.
**Why it happens:** Timer started after delay or stopped at match time.
**How to avoid:** Start timer at filter entry; stop in response-write `finally` including async path.
**Warning signs:** FaultDispatchIT delay tests pass but log duration field is wrong.

### Pitfall 3: Async Delay Log Enqueued Twice
**What goes wrong:** Duplicate rows for one request.
**Why it happens:** Log call in both `dispatchWithDelay` entry and `onFire` without guard.
**How to avoid:** Exactly one enqueue per request — only in completion path.
**Warning signs:** IT count assertions fail intermittently.

### Pitfall 4: Catchall Misclassified as `matched`
**What goes wrong:** UI shows `正常命中` for ANY `/**` endpoints.
**Why it happens:** All `RoutingTable.match` hits treated equally.
**How to avoid:** Explicit `isCatchall(endpoint)` check → `LogOutcome.catchall`.
**Warning signs:** FallbackDispatchIT catchall scenario shows wrong outcome tag color.

### Pitfall 5: Queue Backpressure Blocks Responses
**What goes wrong:** Mock plane latency spikes under log burst.
**Why it happens:** Using blocking queue or sync DB write.
**How to avoid:** `offer()` only; monitor `droppedCount` in tests.
**Warning signs:** Load test shows dispatch threads waiting on queue.

### Pitfall 6: Pagination Off-by-One (0 vs 1)
**What goes wrong:** UI page 1 shows empty or duplicates rows.
**Why it happens:** Ant Design `current` is 1-based; Spring `Pageable` is 0-based.
**How to avoid:** Document in `api/logs.ts`: `page: antdCurrent - 1`.
**Warning signs:** RTL pagination test fails on page 2.

### Pitfall 7: Expand Panel N+1 Queries
**What goes wrong:** Slow list load if each row triggers detail fetch.
**Why it happens:** Planner splits list/detail APIs unnecessarily.
**How to avoid:** Include full `attribution` in list response (UI-SPEC assumption #4).
**Warning signs:** Network tab shows per-row GETs.

## Code Examples

### Client IP Resolution (D-01)
```java
static String resolveClientIp(HttpServletRequest request) {
    String xff = request.getHeader("X-Forwarded-For");
    if (xff != null && !xff.isBlank()) {
        return xff.split(",")[0].trim();
    }
    return request.getRemoteAddr();
}
```

### Request Body Size from BodySnapshot
```java
// BodySnapshot null → truncated/over-limit (RequestBodyReader returns null when > maxBytes)
int bodySize = snapshot != null ? snapshot.rawBytes().length : 0;
boolean truncated = snapshot == null && request.getContentLengthLong() > 0;
```

### Response Body Size (already in writeResponse path)
```java
byte[] bytes = body != null ? body.getBytes(StandardCharsets.UTF_8) : new byte[0];
int responseBodySize = bytes.length;
response.getOutputStream().write(bytes);
```

### Attribution Scoring Narrative (Stage 1)
```java
// Uses existing MatchScorer.methodScore + IndexedEndpoint fields
String narrative = String.format(
    "在候选接口中按方法特异性(%d)、路径特异性(%d)、优先级(%d)选中",
    MatchScorer.methodScore(ep.method(), req.method()),
    ep.pathSpecificityScore(),
    ep.priority());
```

### Ant Design Expandable Table (frontend)
```tsx
const [expandedRowKeys, setExpandedRowKeys] = useState<string[]>([])

<Table
  expandable={{
    expandedRowKeys,
    onExpandedRowsChange: (keys) => setExpandedRowKeys(keys.slice(-1) as string[]),
    expandedRowRender: (record) => <LogExpandPanel record={record} />,
  }}
/>
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| No call logging | Phase 7 introduces full pipeline | Phase 7 | New table, filter hooks, admin API |
| Sync dispatch only | Async delay via `DelayScheduler` | Phase 6 | Log must hook async completion |
| Full list admin API | Server pagination for logs | Phase 7 | First `Pageable` endpoint |
| `MatchResult` IDs only | Attribution at dispatch | Phase 7 | `MatchContext` + `AttributionBuilder` |

**Deprecated/outdated:**
- Logging via servlet filter attributes only (`MATCHED_ENDPOINT_ID_ATTR`) — insufficient for LOG-02/03; replace with structured `CallLogEvent`.

## Claude's Discretion — Prescriptive Recommendations

| Discretion area | Recommendation | Rationale |
|-----------------|----------------|-----------|
| `outcome` enum naming | Java `LogOutcome` enum: `MATCHED`, `CATCHALL`, `GLOBAL_FALLBACK`, `NO_MATCH`, `DELAY_SATURATED`; API JSON lowercase snake: `matched`, `catchall`, etc. (per UI-SPEC) | Matches UI-SPEC table exactly; `@Enumerated(STRING)` on VARCHAR(32) |
| Attribution JSON | JSONB column matching UI-SPEC `attribution` type; separate `attributionSummary` VARCHAR(256) | List payload size control; expand without second fetch |
| Queue overflow | **Drop new** via `offer()`; increment `droppedCount`; optional debug log | Never blocks response thread; mirrors delay pool reject |
| Batch size / flush | `batch-size: 50`, `flush-interval-ms: 500`; flush on whichever threshold first | Balances latency vs DB round-trips at ~1000 queue depth |
| Retention timing | After each successful batch `saveAll`, COUNT → DELETE oldest excess | No extra scheduler; FIFO per D-16 |
| Admin API path | `GET /api/logs`, `DELETE /api/logs` | Consistent with `/api/endpoints` [VERIFIED: codebase] |
| Pagination | 0-based `page` param (Spring default); `size` default 20; fixed `sort=timestamp,desc` | Spring Data standard; UI converts Ant Design 1-based `current` |
| Attribution engine | **Dispatch-time `AttributionBuilder`** fed by new `MatchContext` from `RoutingTable` | Avoids changing `MatchResult` transport; keeps matching tests stable |
| E2E timing | Delay log `durationMs >= 300` when configured 500ms (40% tolerance); use `toPass({ timeout: 10000 })` for async log flush | Absorbs CI jitter; batch flush up to 500ms |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Ant Design 6 `Table.expandable` accordion mode needs manual `expandedRowKeys.slice(-1)` | Pattern 7 | Minor UI fix if API differs |
| A2 | H2 supports `DELETE ... WHERE id IN (SELECT id ... ORDER BY ... LIMIT n)` subquery | Pattern 6 | May need alternate retention query on PG IT |
| A3 | Full attribution in list payload fits comfortably under 10k rows × ~2KB | Pattern 6 | May need detail endpoint if payloads grow |

## Open Questions

1. **Branch display name in attribution**
   - What we know: `IndexedBranch` has `branchId` but not `name`; branch names live in `MockConfig.responses[].name`.
   - What's unclear: Whether to join config at log time for `branchName`.
   - Recommendation: Resolve `branchName` from `IndexedBranch` if indexed during `rebuild()`, or from `MatchContext` carrying name from route index — avoids DB join on read.

2. **Log visibility latency after mock call**
   - What we know: Batch flush up to 500ms; E2E must poll or wait.
   - Recommendation: E2E uses `expect.poll` or retry refresh with 2s timeout — document in `07-VALIDATION.md`.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Backend build/test | ✓ | 21 (pom.xml) | — |
| Maven 3.9+ | Backend tests | ✓ | (project uses Maven wrapper) | — |
| H2 file DB | Log persistence | ✓ | BOM-managed | — |
| Node 20.19+ | Frontend tests | ✓ | (Vite 8 requirement) | — |
| Playwright | E2E | ✓ | 1.61.0 | — |

**Missing dependencies with no fallback:** none

## Validation Architecture

> `workflow.nyquist_validation: true` in `.planning/config.json` — section required.

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 (backend), Vitest 4.1.9 + RTL 16.3.2 (frontend), Playwright 1.61.0 (E2E) |
| Config file | `pom.xml` (failsafe surefire), `mock-board-ui/vitest.config.ts`, `mock-board-ui/playwright.config.ts` |
| Quick run command | `mvn test -Dtest=RequestLogWriterTest,AttributionBuilderTest` and `cd mock-board-ui && npm test -- CallLogsPage` |
| Full suite command | `mvn verify` and `cd mock-board-ui && npm test && npm run test:e2e` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| LOG-01 | Paginated log list API | integration | `mvn verify -Dit.test=RequestLogIT#listLogsPaginated` | ❌ Wave 0 |
| LOG-01 | UI table renders rows + filters | unit (RTL) | `cd mock-board-ui && npm test -- CallLogsPage` | ❌ Wave 0 |
| LOG-01 | Deep link `?endpointId=` prefills filter | unit (RTL) | `cd mock-board-ui && npm test -- CallLogsPage` | ❌ Wave 0 |
| LOG-01 | 查看日志 link from endpoint table | unit (RTL) | `cd mock-board-ui && npm test -- EndpointTable` | ❌ Wave 0 (extend existing) |
| LOG-02 | Attribution in API response | integration | `mvn verify -Dit.test=RequestLogIT#attributionOnMatchedBranch` | ❌ Wave 0 |
| LOG-02 | Expand row shows Stage 1/2 sections | unit (RTL) | `cd mock-board-ui && npm test -- CallLogsPage` | ❌ Wave 0 |
| LOG-02 | Catchall/global_fallback/no_match explanations | integration | `mvn verify -Dit.test=RequestLogIT#outcomeAttributionVariants` | ❌ Wave 0 |
| LOG-03 | Enqueue does not block (offer under load) | unit | `mvn test -Dtest=RequestLogWriterTest#enqueueNeverBlocks` | ❌ Wave 0 |
| LOG-03 | FIFO retention at 10k cap | integration | `mvn verify -Dit.test=RequestLogIT#retentionFifoEviction` | ❌ Wave 0 |
| LOG-03 | Queue full drops without affecting mock response | integration | `mvn verify -Dit.test=RequestLogIT#queueOverflowDropsLogs` | ❌ Wave 0 |
| LOG-03 | Delayed response logs total duration | integration | `mvn verify -Dit.test=RequestLogIT#delayDurationIncludesWait` | ❌ Wave 0 |
| LOG-01/02/03 | E2E: call mock → open logs → expand | e2e | `cd mock-board-ui && npm run test:e2e -- logs.spec` | ❌ Wave 0 |
| D-19 | DELETE clear all + double confirm UI | unit (RTL) | `cd mock-board-ui && npm test -- CallLogsPage` | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** `mvn test -Dtest=RequestLogWriterTest,AttributionBuilderTest` + `cd mock-board-ui && npm test -- CallLogsPage`
- **Per wave merge:** `mvn verify` + `cd mock-board-ui && npm test`
- **Phase gate:** Full suite green (`mvn verify`, `npm test`, `npm run test:e2e`) before `/gsd-verify-work 7`

### Wave 0 Gaps

- [ ] `src/test/java/com/mockboard/logging/RequestLogWriterTest.java` — covers LOG-03 enqueue/batch/drop
- [ ] `src/test/java/com/mockboard/logging/AttributionBuilderTest.java` — covers LOG-02 narrative/rules
- [ ] `src/test/java/com/mockboard/admin/RequestLogIT.java` — covers LOG-01/02/03 API + dispatch integration
- [ ] `src/main/resources/db/migration/V3__request_log.sql` — schema prerequisite
- [ ] `mock-board-ui/src/components/CallLogsPage.test.tsx` — covers LOG-01 UI behaviors
- [ ] `mock-board-ui/e2e/logs.spec.ts` — E2E journey
- [ ] Extend `mock-board-ui/src/components/EndpointTable.test.tsx` — 查看日志 link

## Security Domain

> `security_enforcement: true`, `security_asvs_level: 1` in `.planning/config.json`.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V1 Architecture | yes | Log write path isolated from admin read; mock plane cannot read logs |
| V2 Authentication | no | v1 no auth (out of scope per REQUIREMENTS.md) |
| V3 Session Management | no | — |
| V4 Access Control | partial | Admin API on `server.port` only; mock plane isolated (existing `PlaneIsolationIT`) |
| V5 Input Validation | yes | Validate filter params: `status` 100–599, `method` enum, `from`/`to` ISO dates, `page`/`size` bounds |
| V7 Error Handling | yes | Admin errors follow existing pattern; no stack traces (`server.error.include-stacktrace: never`) |
| V14 Configuration | yes | Retention/queue via yml only; H2 console disabled |

### Known Threat Patterns for Phase 7

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Log injection via forged headers | Tampering | Store header **values used in matching** only in attribution summaries; no raw header dump (D-04) |
| SQL injection via filter params | Tampering | JPA parameterized queries / `Specification` — never string-concat SQL (follow `MockEndpointController` pattern) |
| DoS via log flood | Denial of Service | Bounded queue + drop-new + FIFO cap 10k (LOG-03) |
| Sensitive data in logs | Information Disclosure | No body storage (D-02/D-03); v1 no redaction per D-05 (team LAN assumption — document risk) |
| X-Forwarded-For spoofing | Spoofing | Accept first XFF token per D-01; document trusted-proxy assumption for production |
| Mass log deletion | Elevation | `DELETE /api/logs` unauthenticated in v1 — same posture as endpoint delete; note for future auth phase |

## Sources

### Primary (HIGH confidence)
- Codebase: `DelayScheduler.java`, `MockDispatchFilter.java`, `RoutingTable.java`, `BranchSelector.java`, `MatchScorer.java`, `MockEndpoint.java`, `MockEndpointController.java`, `application.yml`
- `.planning/phases/07-call-logs-attribution/07-CONTEXT.md` — locked decisions D-01–D-24
- `.planning/phases/07-call-logs-attribution/07-UI-SPEC.md` — UI contract, API shape, outcome tags

### Secondary (MEDIUM confidence)
- `.planning/phases/06-fault-injection/06-CONTEXT.md` — async delay completion semantics
- `FallbackDispatchIT.java` — catchall/global_fallback/no_match behavior
- `FaultDispatchIT.java` — delay duration and template failure paths

### Tertiary (LOW confidence)
- Ant Design 6 Table expandable API — standard component behavior [ASSUMED: matches UI-SPEC]

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new packages; mirrors proven Phase 6 async pattern
- Architecture: HIGH — dispatch integration points verified in source
- Pitfalls: HIGH — derived from Phase 6 async lessons and UI-SPEC edge cases

**Research date:** 2026-07-01
**Valid until:** 2026-07-31 (stable domain; internal codebase-driven)
