# Phase 6: 故障注入 - Research

**Researched:** 2026-06-30
**Domain:** Per-branch fixed delay (FAULT-01) + HTTP error responses via existing status/body (FAULT-02) + async bulkhead scheduling (FAULT-03) on JDK 21 virtual-thread Spring MVC mock dispatch spine
**Confidence:** HIGH (CONTEXT D-01–D-43 locked; integration points verified in `MockDispatchFilter`, `MockConfig`, `RouteRegistry`, `TemplateRenderService`; Servlet async + pinning guidance from Oracle JDK 21 docs and project PITFALLS.md)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### 延迟管线与时序
- **D-01:** Dispatch 顺序：**分支命中 → 延迟等待 → 渲染模板/取静态体 → 写响应**（延迟在渲染**之前**）。
- **D-02:** 延迟从**分支选定之后**起算；**不含**请求体读取时间。
- **D-03:** 延迟仅作用于**命中分支的正常响应路径**；全局兜底链**不**配置延迟。
- **D-04:** 无延迟：`responses[].delayMs` **省略或 null**（不设显式 `0` 语义）。
- **D-05:** `bodyMode=template` 且渲染失败：**先完成延迟，再渲染**；失败仍 **HTTP 500** + `{"error":"template render failed","message":"..."}`。
- **D-06:** 延迟等待或排队期间**客户端断开** → **取消**后续渲染/发送。

#### 错误响应（FAULT-02）
- **D-07:** **不新增**独立「故障模式」或 `fault*` 字段；**复用** `statusCode` / `body` / `headers` / `contentType`。
- **D-08:** FAULT-02 = 用户将分支配成 **4xx/5xx + 可选 body**；**无单独「故障」Tag**。
- **D-09:** 错误响应 **body 可选**（204/空体合法）。
- **D-10:** 错误响应 **继承分支 `bodyMode`**。
- **D-11:** **Reason-Phrase** 由容器自动生成。
- **D-12:** 本阶段「异常响应」**仅限 HTTP 层**；**不**模拟 TCP reset/断连（FAULT-04）。
- **D-13:** `enabled=false` 的分支 **不**执行延迟也不返回该分支响应。

#### 延迟与错误叠加
- **D-14:** **允许叠加**：同一分支可同时 `delayMs` + 任意 `statusCode`/body（含 4xx/5xx、204）。
- **D-15:** 延迟 + 非 2xx **不**做 UI 软提示。
- **D-16:** **默认分支**也可配置 `delayMs` 与错误 status。
- **D-17:** 每分支 **仅一个** `delayMs` 整数（固定延迟）。
- **D-18:** **复制分支**时 **继承** `delayMs`。

#### 数据模型与 API
- **D-19:** 字段 **`responses[].delayMs`**（`Integer`）；校验 **1–60_000** ms。
- **D-20:** API：无延迟时 PUT **可省略或 null**；GET **省略字段或 null**。
- **D-21:** Bean Validation + 前端保存：**非法值阻止保存** + 字段级错误。
- **D-22:** `delayMs` 随 POST/PUT 整包提交；OpenAPI 文档化。

#### 延迟 UI
- **D-23:** 控件位于分支 **「响应」区**（与 `statusCode` 同组）。
- **D-24:** **数字输入框（毫秒）** + 快捷预设 **500 / 1000 / 3000**；**「清除延迟」** 清空为 null。
- **D-25:** 字段标签 **「响应延迟 (ms)」**。
- **D-26:** 分支侧栏：有 `delayMs` 时显示 **「延迟 Nms」Tag**（orange）。

#### 异步调度与饱和（FAULT-03）
- **D-27:** 延迟在 **隔离的平台线程池**（bulkhead）上异步调度；**禁止**在虚拟线程/请求线程上 `Thread.sleep`。
- **D-28:** 池大小与有界队列深度 **仅 `application.yml`** 配置。
- **D-29:** 有空闲槽位 → 调度延迟；槽位满 → **进入有界队列等待**。
- **D-30:** **队列也满** → 立即 **HTTP 503**，固定 JSON `{"error":"delay pool saturated","message":"..."}`；**覆盖**分支 status/body；**不**执行模板渲染。
- **D-31:** 排队等待期间客户端断开 → **取消**队列项/任务。
- **D-32:** 饱和事件本阶段 **不强制 UI**。

#### 即时生效与错误 JSON 形态
- **D-33:** `delayMs` 保存后 **`registry.rebuild()` 立即生效**（LIVE-01）。
- **D-34:** 引擎错误 JSON 统一 **扁平 `error` 键**：`404 no mock matched`、`500 template render failed`、`503 delay pool saturated`。

#### 验收与自动化测试（硬性门槛）
- **D-35:** Phase 6 **不得标记完成**，除非下列命令 **全部 exit 0**：
  1. `mvn test`
  2. `mvn verify`
  3. `cd mock-board-ui && npm test`
  4. `cd mock-board-ui && npm run test:e2e`
  5. `scripts/phase06-smoke-playwright-cli.ps1` / `.sh`
- **D-36:** 本阶段新增行为同 PR 交付测试。
- **D-37（后端单元）:** `delayMs` Bean Validation；`DelayScheduler` 调度/取消/不阻塞；饱和 503 JSON。
- **D-38（后端 IT）:** FAULT-01 耗时；FAULT-02 status/body；D-14 叠加；FAULT-03 高并发不死锁 + 503 饱和；LIVE-01；D-05 template 延迟后 500。
- **D-39（前端 Vitest）:** 延迟输入/预设/清除；非法值；侧栏 Tag；复制继承。
- **D-40（Playwright E2E）:** `e2e/faults.spec.ts` — UI 配置延迟/500/叠加/回显。
- **D-41（playwright-cli）:** `scripts/phase06-smoke-playwright-cli.*` — ≥3 条等价旅程，exit code 成败。
- **D-42:** UAT 不依赖纯人工点击；行为以 D-35 全绿为准。
- **D-43:** 执行期维护 `06-VALIDATION.md`。

### Claude's Discretion
- bulkhead 默认 core/max、队列容量具体数值。
- 延迟调度实现细节（`ScheduledExecutorService` vs `CompletableFuture.delayedExecutor` 等）与 `MockDispatchFilter` 异步写回方式。
- IT/E2E 耗时断言阈值与并发数。

### Deferred Ideas (OUT OF SCOPE)
- **FAULT-04** — 超时断连、连接重置、畸形/空响应体
- **随机/区间延迟** — `delayMin`/`delayMax`
- **全局兜底 / catchall 延迟**
- **嵌套 `fault{}` 对象**
- **bulkhead 池参数 UI**
- **延迟/饱和 Actuator 指标** — Phase 7 联动
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| FAULT-01 | 可为响应配置固定延迟 | `responses[].delayMs` on `ResponseBranch`; `DelayScheduler` + `MockDispatchFilter` async path; UI `InputNumber` + presets |
| FAULT-02 | 可注入自定义错误码/异常响应 | Reuse `statusCode`/`body`/`headers` — no new fault type; already partially proven in `BranchDispatchIT#statusCodeFromBranch` |
| FAULT-03 | 延迟不阻塞服务线程 | `AsyncContext` + platform-thread `ScheduledExecutorService` bulkhead; never `Thread.sleep` on request virtual thread (D-27, PITFALLS Pitfall 4) |
</phase_requirements>

## Summary

Phase 6 extends the Phase 4/5 dispatch spine with **optional per-branch fixed delay** and **HTTP-layer error injection** without new fault abstractions. After a branch match, the mock plane must **schedule delay off the request thread**, then **render template or write static body**, then flush the response. Error responses are ordinary branches with `statusCode` 4xx/5xx — FAULT-02 requires no engine fork beyond what Phase 4 already provides.

The critical engineering work is **FAULT-03**: with `spring.threads.virtual.enabled: true`, deliberate multi-second waits must not run on the servlet request virtual thread. The locked decision (D-27) forbids `Thread.sleep` on that path even though JDK 21 virtual threads *can* unmount during sleep — project PITFALLS.md and STATE.md treat intentional delay as a **bulkhead workload** that must be isolated on a **bounded platform-thread pool** with a **bounded wait queue**, failing fast with **503** when saturated (D-30).

**Primary recommendation:** Add nullable `delayMs` to `MockConfig.ResponseBranch` and thread it through `IndexedBranch` → `MatchResult`; introduce a Spring `@Component` **`DelayScheduler`** backed by a **dedicated `ScheduledThreadPoolExecutor`** (platform threads, daemon) plus **slot/queue accounting**; refactor `MockDispatchFilter` hit path to **`request.startAsync()`** when `delayMs != null`, register **`AsyncListener`** for client disconnect (D-06/D-31), schedule completion on the bulkhead, then run existing `resolveResponseBody` → `writeResponse` on the async callback and `asyncContext.complete()`. Saturated enqueue returns **503 JSON immediately** without starting async. No-delay hits and all fallback paths remain **synchronous** (unchanged latency).

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `delayMs` persistence & validation | API / Backend (admin) | Browser (form) | Bean Validation on `MockConfig.ResponseBranch` before DB write (D-19/D-21) |
| Bulkhead delay scheduling | API / Backend (mock dispatch) | — | FAULT-03; must not block Tomcat virtual-thread carriers |
| Client disconnect cancellation | API / Backend (Servlet async) | — | `AsyncListener.onError` / cancelled `ScheduledFuture` (D-06/D-31) |
| Template/static render after delay | API / Backend (existing) | — | D-01 ordering; reuse `TemplateRenderService` platform pool for render timeout only |
| HTTP error responses (4xx/5xx) | API / Backend (existing) | — | FAULT-02 = existing branch fields; no new injector |
| Delay UI (`InputNumber`, presets, Tag) | Browser / Client | — | D-23–D-26 per `06-UI-SPEC.md` |
| Saturation 503 | API / Backend (`DelayScheduler`) | — | D-30; overrides branch status/body |
| Live reload of `delayMs` | API / Backend (`RouteRegistry.rebuild`) | — | D-33; same snapshot swap as Phase 4/5 |

## Project Constraints (from CLAUDE.md)

- **Stack:** JDK 21 + Spring Boot 4.1.0, Spring MVC servlet, virtual threads enabled in `application.yml` [VERIFIED]
- **Dispatch:** `MockDispatchFilter` on dedicated `mock.port` — admin plane untouched [VERIFIED]
- **Template render:** Already uses **platform-thread** `ExecutorService` with 1s timeout in `TemplateRenderService` — precedent for bulkhead isolation [VERIFIED]
- **Storage:** `delayMs` inside `responses[]` JSON document — **no Flyway migration** (`@JsonIgnoreProperties(ignoreUnknown = true)`)
- **Testing:** D-35 gate — JUnit `*Test` + Failsafe `*IT` + Vitest + Playwright + playwright-cli smoke scripts
- **Core value:** Save → `registry.rebuild()` → instantly callable (D-33)

## Standard Stack

### Core

| Library / API | Version | Purpose | Why Standard |
|---------------|---------|---------|--------------|
| JDK 21 `ScheduledExecutorService` | 21 LTS | Fire delayed completion callbacks on **platform threads** | Built-in; no new dependency; ideal for wall-clock delay without parking request thread |
| Jakarta Servlet `AsyncContext` + `AsyncListener` | Servlet 6.1 (Boot 4 / Tomcat 11) | Release request thread during delay; detect client abort | Standard servlet async model for long-lived mock responses [CITED: jakarta.servlet.AsyncListener] |
| Spring MVC `OncePerRequestFilter` | Spring 7 / Boot 4.1 | Existing dispatch entry point | Extend `MockDispatchFilter` — no WebFlux migration |
| Bean Validation (`@Min`/`@Max`) | Jakarta Validation 3.1 | `delayMs` 1–60000, null allowed | Same pattern as `statusCode` on `ResponseBranch` [VERIFIED: `MockConfig.java`] |
| Jackson 3 (`tools.jackson.*`) | BOM-managed | Serialize/deserialize nullable `delayMs` | Boot 4 default; record field omission for null |
| Ant Design `InputNumber` + `Tag` | antd 6.4.5 | Delay field + sidebar tag | Locked by `06-UI-SPEC.md` |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Awaitility | 4.x (add test scope) | Assert async delay completion without `Thread.sleep` in tests | `DelaySchedulerTest`, optional IT timing assertions (D-37) |
| Playwright `@playwright/test` | 1.61 | E2E delay timing + UI | `e2e/faults.spec.ts` (D-40) |
| playwright-cli | skill / npm global | Smoke script independent of `@playwright/test` runner | `scripts/phase06-smoke-playwright-cli.*` (D-41) |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| **`AsyncContext` + `DelayScheduler`** (recommended) | Blocking `Thread.sleep` on virtual request thread | **Rejected by D-27** — even when sleep unmounts, thousands of multi-second waits consume scheduler/memory; PITFALLS Pitfall 4 mandates bulkhead |
| `ScheduledThreadPoolExecutor` bulkhead | `CompletableFuture.delayedExecutor(delay, unit, executor)` | CF delayed executor is fine **if** custom platform `Executor` is passed; default uses `ForkJoinPool.commonPool()` — **no isolation** [CITED: `CompletableFuture.delayedExecutor` Javadoc] |
| Dedicated `DelayScheduler` bean | Spring `@Async` on service method | `@Async` with virtual threads enabled routes to virtual executor — **wrong thread kind** for sleeping workers; adds proxy indirection without bulkhead control |
| `ThreadPoolExecutor` + `schedule` wrapper | Pure `ScheduledThreadPoolExecutor` | STPE natively models delay; combine with `Semaphore` or custom queue for D-29 two-tier (slots + wait queue) |
| Servlet async | Spring MVC `DeferredResult` / `Callable` | Possible on `@Controller` paths; **filter is not a controller** — `AsyncContext` is the direct fit |

**Recommended bulkhead defaults (discretion — tune in `application.yml`):**

```yaml
mock:
  delay:
    pool-size: 64          # concurrent in-flight delays (platform threads)
    queue-capacity: 256    # waiting requests when pool full
    # thread-name-prefix: mock-delay-
```

Rationale: 64 concurrent 60s delays ≪ carrier pool (~256); queue absorbs bursts; saturation tests use `@DynamicPropertySource` with `pool-size: 2`, `queue-capacity: 2` to force 503 deterministically.

## Architecture Patterns

### System Architecture Diagram

```
[Admin UI — EndpointDrawer]
    InputNumber delayMs + presets 500/1000/3000 + 清除延迟
    POST/PUT /api/endpoints  { responses[].delayMs, statusCode, body, ... }
         ↓
[MockEndpointService] — Bean Validation on MockConfig.ResponseBranch
         ↓ persist + @Version bump
[RouteRegistry.rebuild()] — IndexedBranch.delayMs in immutable snapshot
         ↓

[Mock plane request on mock.port]
         ↓
[MockDispatchFilter]
    read body → MatchRequest → RoutingTable.match
         ↓ miss → catchall / 404 (no delay, sync)
         ↓ hit, delayMs == null → resolveResponseBody → writeResponse (sync, unchanged)
         ↓ hit, delayMs != null
    try DelayScheduler.enqueue(delayMs, task, onSaturated)
         ├─ saturated → 503 {"error":"delay pool saturated",...} (sync, D-30)
         └─ accepted → AsyncContext.startAsync + AsyncListener (disconnect → cancel)
                ↓ (platform ScheduledExecutorService fires after delayMs)
            if (!cancelled) resolveResponseBody → writeResponse → asyncContext.complete()
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── config/
│   └── MockDelayProperties.java       # @ConfigurationProperties mock.delay.*
├── dispatch/
│   ├── MockDispatchFilter.java        # async branch for delayMs != null
│   └── DelayScheduler.java            # bulkhead: slots + queue + schedule + cancel
├── domain/MockConfig.java             # ResponseBranch + @Min(1) @Max(60000) Integer delayMs
├── engine/matching/
│   ├── IndexedBranch.java             # + Integer delayMs
│   └── MatchResult.java               # + Integer delayMs (or read from branch in filter)
└── engine/routing/RouteRegistry.java  # index delayMs from ResponseBranch

src/main/resources/application.yml     # mock.delay.pool-size, queue-capacity

src/test/java/com/mockboard/
├── dispatch/DelaySchedulerTest.java   # unit: schedule, cancel, saturated, non-blocking
├── dispatch/FaultDispatchIT.java      # FAULT-01/02/03, LIVE-01, D-05, D-14
└── admin/MockEndpointApiTest.java     # extend: delayMs validation 400

mock-board-ui/src/
├── components/EndpointDrawer.tsx      # delay field, tag, copy inherit
├── api/endpoints.ts                   # delayMs?: number | null
└── e2e/faults.spec.ts                 # D-40 journeys

scripts/
├── phase06-smoke-playwright-cli.ps1   # D-41
└── phase06-smoke-playwright-cli.sh
```

### Pattern 1: Servlet async + bulkhead delay (D-27, FAULT-03) — **RECOMMENDED**

**What:** On delayed branch hit, call `request.startAsync(request, response)`, return immediately from `doFilterInternal` so the Tomcat worker/virtual thread is released. Register `AsyncListener` to cancel the scheduled task on `onError` (client disconnect). Schedule `resolveResponseBody` + `writeResponse` + `asyncContext.complete()` on **`DelayScheduler`**'s `ScheduledExecutorService` (platform threads).

**When to use:** Any branch with non-null `delayMs`.

**Why:** Combines non-blocking servlet lifecycle with isolated delay workers. Matches ARCHITECTURE.md Pattern 4 and PITFALLS Pitfall 4 mitigation.

**Example sketch:**

```java
// After match, delayMs != null:
AsyncContext async = request.startAsync(request, response);
async.setTimeout(0); // no container timeout; delay bounded by branch config + queue policy

DelayHandle handle = delayScheduler.schedule(delayMs, () -> {
    if (handle.isCancelled()) return;
    try {
        String body = resolveResponseBody(result, matchRequest);
        writeResponse(response, result.statusCode(), body, result.contentType(), result.headers());
    } catch (TemplateRenderException ex) {
        writeTemplateError(response, ex);
    } finally {
        async.complete();
    }
});

async.addListener(new AsyncListener() {
    public void onError(AsyncEvent e) { handle.cancel(); }
    public void onComplete(AsyncEvent e) { handle.cancel(); }
    // onTimeout: cancel if ever configured
});
// doFilter returns — request thread free
```

### Pattern 2: Two-tier bulkhead (D-29, D-30)

**What:** Separate **concurrent delay slots** (active scheduled tasks) from **bounded wait queue** (tasks waiting for a slot).

**Implementation options (pick one in plan):**

| Approach | Slots | Queue | Saturated signal |
|----------|-------|-------|------------------|
| **A — `Semaphore` + `ArrayBlockingQueue`** | `Semaphore(poolSize)` | Queue holds pending `Runnable` metadata | `offer` fails → 503 |
| **B — `ThreadPoolExecutor(core=max=poolSize, queue=capacity)`** | active threads | built-in queue | `RejectedExecutionException` → 503 |
| **C — STPE + atomic counter** | `AtomicInteger` in-flight | `BlockingQueue` of waiters | enqueue reject |

**Recommendation:** **A or C with `ScheduledThreadPoolExecutor`** — delay waiting should **not** occupy a platform thread for the full `delayMs` (unlike `ThreadPoolExecutor` worker blocked in sleep). Flow:

1. Enqueue task metadata (delayMs, callback, cancel flag).
2. When slot available, `scheduler.schedule(callback, delayMs, MILLISECONDS)`; on fire, release slot and drain queue.
3. Queue full → immediate 503 JSON.

### Pattern 3: Dispatch ordering (D-01, D-05, D-14)

**What:** In the delayed callback (not before enqueue):

1. `resolveResponseBody` (template render or static)
2. `writeResponse` with branch `statusCode` (may be 500, 404, 204, etc.)

**Saturated path (D-30):** Skip steps 1–2 branch content; write fixed 503 JSON synchronously **before** `startAsync`.

**Template failure (D-05):** Delay completes first; then render throws → 500 JSON (existing catch block).

### Pattern 4: Data model threading (D-19, D-33)

**What:** Add to `ResponseBranch`:

```java
@Schema(description = "Fixed response delay in milliseconds; omit or null for no delay", example = "500")
@Min(1) @Max(60_000)
Integer delayMs
```

Index in `RouteRegistry`:

```java
branches.add(new IndexedBranch(..., rb.body(), rb.delayMs()));
```

Extend `MatchResult.from` to expose `delayMs` for dispatch.

**Jackson:** Nullable `Integer` serializes as omitted/null naturally on records; optional class-level `@JsonInclude(NON_NULL)` if GET payloads must strip nulls (D-20).

**OpenAPI:** `@Schema` on field (D-22).

### Pattern 5: FAULT-02 — zero new engine path

**What:** Error injection = `statusCode` 500 + JSON body (or 204 empty). Already works in `BranchDispatchIT#statusCodeFromBranch`. Phase 6 only adds **delay before** the same write path.

**UI:** No new section; status/body fields unchanged (`06-UI-SPEC.md`).

### Anti-Patterns to Avoid

- **`Thread.sleep(delayMs)` in `MockDispatchFilter` on request thread** — violates D-27; risks carrier pressure under concurrent delayed mocks (PITFALLS Pitfall 4).
- **`CompletableFuture.delayedExecutor` without custom executor** — shares `ForkJoinPool.commonPool()`; no bulkhead.
- **Spring `@Async` with virtual-thread executor for delay** — wrong isolation; sleep/work on virtual threads defeats FAULT-03 intent.
- **Rendering template before delay** — violates D-01 (`{{now}}` would reflect pre-wait time).
- **Applying delay on catchall / global fallback / 404** — violates D-03.
- **`delayMs: 0` as sentinel** — violates D-04; use null/omit only.
- **Silent clamp 60001 → 60000** — violates D-21.
- **`synchronized` around delay + registry read** — pinning risk on JDK 21; use `RouteRegistry.current()` immutable snapshot without holding locks across wait.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Wall-clock delay | Busy-wait / `LockSupport.parkNanos` on request thread | `ScheduledExecutorService.schedule` on bulkhead | Correct thread isolation; tested JDK API |
| Client disconnect detection | Polling `InputStream` | `AsyncListener.onError` + cancel `ScheduledFuture` | Container signals I/O failure [CITED: AsyncListener] |
| Concurrency cap | Unbounded `ConcurrentLinkedQueue` | `Semaphore` + bounded queue or `ThreadPoolExecutor` with bounded queue | D-29/D-30 require backpressure → 503 |
| Delay field validation | Manual if-checks only in filter | Jakarta `@Min`/`@Max` on `ResponseBranch` | Consistent with Phase 4 admin validation |
| E2E timing | `page.waitForTimeout` alone | Playwright `request` + `Date.now()` delta assertion with CI slack | D-40; tolerate jitter (e.g. 500ms delay → assert ≥ 400ms) |

## Common Pitfalls

### Pitfall 1: Virtual-thread sleep misconception

**What goes wrong:** Developer assumes `Thread.sleep` on virtual thread is "free" and implements delay synchronously in the filter.

**Why it happens:** JDK 21 docs state blocking I/O (and sleep) unmounts virtual threads from carriers.

**Why still wrong for mock-board:** PROJECT **locks D-27** and PITFALLS Pitfall 4 require **bulkhead platform pool** — intentional multi-second sleeps are a **fault-injection workload**, not request I/O. Thousands of concurrent 30s mocks would still allocate virtual threads, scheduler bookkeeping, and async state.

**How to avoid:** `AsyncContext` + `DelayScheduler` only.

### Pitfall 2: Carrier pinning via `synchronized`

**What goes wrong:** Server hangs under load with no obvious blocked threads.

**Why it happens:** Blocking inside `synchronized` on JDK 21 pins carrier (fixed JDK 24+).

**How to avoid:** Do not hold monitor across `schedule`, render, or write; `RouteRegistry.current()` already returns immutable snapshot — read once, no lock.

### Pitfall 3: Saturated 503 still renders template

**What goes wrong:** CPU spike during delay storms; wrong response body.

**Why it happens:** Saturation check after `resolveResponseBody`.

**How to avoid:** Enqueue rejection → **immediate** 503 JSON; never call `TemplateRenderService` (D-30).

### Pitfall 4: Client disconnect leaks slots

**What goes wrong:** Bulkhead exhaustion; legitimate requests get 503.

**Why it happens:** Scheduled task fires after client gone; no cancel on disconnect.

**How to avoid:** `AsyncListener.onError` → `scheduledFuture.cancel(false)` + release slot (D-06/D-31). Before write, check `response.isCommitted()` / cancelled flag.

### Pitfall 5: `delayMs` not in `IndexedBranch`

**What goes wrong:** Live reload updates DB but mock plane ignores new delay until code path reads stale snapshot field.

**How to avoid:** Index `delayMs` in `RouteRegistry.toIndexedEndpoint`; include in `MatchResult` (D-33).

### Pitfall 6: Frontend omits `delayMs` on save

**What goes wrong:** Clear delay doesn't persist; edit regression.

**How to avoid:** `buildBranchPayload` — omit key when undefined (same as optional `name`); Vitest asserts null/omit (D-39).

### Pitfall 7: IT timing flakes

**What goes wrong:** `delayMs=500` assertion fails on slow CI.

**How to avoid:** Use generous lower bound (e.g. ≥ 350ms for 500ms delay); avoid upper bound unless testing "no delay". Document in `FaultDispatchIT`.

### Pitfall 8: High-concurrency IT blocks on `RestClient` serial calls

**What goes wrong:** FAULT-03 test doesn't actually stress pool.

**How to avoid:** `java.util.concurrent` virtual-thread or platform-thread fan-out (50+ concurrent GETs), assert all complete without global timeout; separate test shrinks pool via `@DynamicPropertySource` for 503.

## Code Examples

### `DelayScheduler` enqueue contract

```java
public sealed interface DelayResult {
    record Accepted(DelayHandle handle) implements DelayResult {}
    record Rejected() implements DelayResult {} // caller writes 503
}

public interface DelayHandle {
    void cancel();
    boolean isCancelled();
}

// DelayScheduler.schedule(delayMs, Runnable onFire) → Accepted | Rejected
// Must return immediately (< 1ms); no Thread.sleep in caller thread
```

### 503 saturated JSON (D-30, D-34)

```java
response.setStatus(503);
response.setContentType("application/json");
objectMapper.writeValue(response.getOutputStream(), Map.of(
    "error", "delay pool saturated",
    "message", "Too many concurrent delayed responses; retry later"));
```

### Bean Validation on `delayMs`

```java
@Min(1) @Max(60_000)
@Schema(description = "Response delay in ms; omit when no delay", example = "1000")
Integer delayMs
// null → valid (no delay, D-04)
// 0 → invalid (D-04: no zero sentinel)
```

### `FaultDispatchIT` timing assertion (illustrative)

```java
long start = System.nanoTime();
Hit hit = mockClient().get().uri(path)
    .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
assertThat(elapsedMs).isGreaterThanOrEqualTo(350); // 500ms delay, CI slack
assertThat(hit.status().value()).isEqualTo(200);
```

### `FaultDispatchIT` saturation with tiny pool

```java
@DynamicPropertySource
static void tinyPool(DynamicPropertyRegistry r) {
    r.add("mock.delay.pool-size", () -> 1);
    r.add("mock.delay.queue-capacity", () -> 0);
}
// Fire 2 concurrent delayed requests → one 200 after delay, one immediate 503
```

### Frontend delay payload (D-24, D-39)

```tsx
// buildBranchPayload excerpt
delayMs: branch.delayMs ?? undefined, // omit when cleared

// InputNumber
<Form.Item name={['responses', index, 'delayMs']} label="响应延迟 (ms)">
  <InputNumber min={1} max={60000} precision={0} />
</Form.Item>
```

### playwright-cli smoke shape (D-41)

```bash
#!/usr/bin/env bash
set -euo pipefail
ADMIN="${ADMIN_BASE:-http://127.0.0.1:18080}"
# health check ports 18080/18081/15173 per start-dev
playwright-cli open "$ADMIN"
playwright-cli snapshot
# Journey 1: create endpoint, set delay 500, save, curl mock plane timing
# Journey 2: set status 500 + body, assert mock response
# Journey 3: delay + 500 overlay
playwright-cli close
```

## Codebase Integration

### Touchpoints (verified)

| File | Change |
|------|--------|
| `MockConfig.ResponseBranch` | Add nullable `Integer delayMs` with `@Min(1) @Max(60000)` |
| `IndexedBranch` | Add `Integer delayMs` field |
| `MatchResult` | Add `Integer delayMs` (or derive in filter from branch) |
| `RouteRegistry.toIndexedEndpoint` | Pass `rb.delayMs()` into `IndexedBranch` constructor |
| `MockDispatchFilter` | Branch hit: if `delayMs != null` → async + scheduler; else sync path |
| `application.yml` | `mock.delay.pool-size`, `mock.delay.queue-capacity` |
| `EndpointDrawer.tsx` | Form field, presets, clear, orange Tag, `buildBranchPayload` / `branchToForm` |
| `mock-board-ui/src/api/endpoints.ts` | `delayMs?: number` on `ResponseBranch` |

### Established patterns to reuse

- **Mock-plane error JSON:** flat `error` key — extend with `delay pool saturated` [VERIFIED: `MockDispatchFilter` 404/500]
- **IT setup:** `@SpringBootTest(RANDOM_PORT)` + `@DynamicPropertySource` mock.port + `RestClient` [VERIFIED: `BranchDispatchIT`]
- **Platform executor precedent:** `TemplateRenderService.renderExecutor` — separate pool for delay (do not share; delay tasks are long-lived) [VERIFIED]
- **E2E helpers:** `e2e/helpers/endpoint.ts` — extend `fillBranchResponse` with `delayMs` [VERIFIED]
- **Live reload IT pattern:** `BranchDispatchIT#templateLiveReload` — PUT then re-GET [VERIFIED]

### FAULT-02 scope note

No backend feature flag or `fault` enum. QA configures `statusCode: 500` and body in UI. Engine already writes arbitrary status from `MatchResult.statusCode()`. Phase 6 work is **documentation + E2E proof**, not a parallel error pipeline.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 (Surefire); Failsafe `*IT.java`; Vitest 4.x + RTL; Playwright 1.61; playwright-cli |
| Config file | `pom.xml`; `mock-board-ui/vite.config.ts`; `mock-board-ui/playwright.config.ts` |
| Quick run command | `mvn test -Dtest=DelaySchedulerTest` + `cd mock-board-ui && npm test -- EndpointDrawer` |
| Full suite command | D-35 five commands (see table below) |
| Estimated runtime | ~130s backend + ~50s Vitest + ~120s E2E (delay ITs add wall-clock) |

### Phase Requirements → Test Map (Nyquist / D-43)

| Requirement | Threat/behavior | Test type | Command | Wave |
|-------------|-----------------|-----------|---------|------|
| **D-35 gate** | Phase cannot complete unless full toolchain green | gate | `mvn test && mvn verify && cd mock-board-ui && npm test && npm run test:e2e && scripts/phase06-smoke-playwright-cli.*` | Gate |
| **FAULT-01** | Fixed `delayMs` waits before response | integration | `mvn verify -Dit.test=FaultDispatchIT#*Delay*` | 1 |
| **FAULT-02** | Custom 4xx/5xx status + body | integration | `mvn verify -Dit.test=FaultDispatchIT#*Error*` | 1 |
| **FAULT-03** | High concurrency delayed requests do not deadlock / starve | integration | `mvn verify -Dit.test=FaultDispatchIT#*Concurrent*` | 1 |
| **FAULT-03** | Pool saturation → 503 JSON | integration + unit | `mvn verify -Dit.test=FaultDispatchIT#*Saturated*` + `mvn test -Dtest=DelaySchedulerTest#*Saturated*` | 1 |
| **D-01** | Delay before template render (`{{now}}` post-wait) | integration | `mvn verify -Dit.test=FaultDispatchIT#delayBeforeTemplateNow` | 2 |
| **D-05** | Template failure after delay → 500 | integration | `mvn verify -Dit.test=FaultDispatchIT#templateFailureAfterDelay` | 2 |
| **D-06/D-31** | Client disconnect cancels delayed work | unit | `mvn test -Dtest=DelaySchedulerTest#*Cancel*` | 1 |
| **D-14** | `delayMs` + `statusCode=500` stacked | integration + e2e | `FaultDispatchIT#delayPlus500` + `npx playwright test e2e/faults.spec.ts -g overlay` | 2 |
| **D-19/D-21** | `delayMs` 1–60000; null ok; 0 invalid | unit + api | `mvn test -Dtest=MockConfig*Test,MockEndpointApiTest#*delay*` | 1 |
| **D-27** | Scheduler returns immediately (no blocking caller) | unit | `mvn test -Dtest=DelaySchedulerTest#enqueueDoesNotBlock` | 1 |
| **D-30/D-34** | 503 flat JSON shape | unit | `mvn test -Dtest=DelaySchedulerTest#saturatedJson` | 1 |
| **D-33 / LIVE-01** | PUT `delayMs` → next request picks up | integration | `mvn verify -Dit.test=FaultDispatchIT#delayLiveReload` | 2 |
| **D-39** | UI delay input, presets, clear, tag, copy | component | `cd mock-board-ui && npm test -- EndpointDrawer.test.tsx -g delay` | 2 |
| **D-40** | UI configure delay/500/overlay + edit echo | e2e | `cd mock-board-ui && npx playwright test e2e/faults.spec.ts` | 3 |
| **D-41** | playwright-cli smoke ≥3 journeys | smoke script | `scripts/phase06-smoke-playwright-cli.ps1` or `.sh` | 3 |
| **D-13** | Disabled branch skips delay | integration | `mvn verify -Dit.test=FaultDispatchIT#disabledBranchNoDelay` | 2 |
| **D-03** | Fallback / 404 paths have no delay | integration | `mvn verify -Dit.test=FaultDispatchIT#fallbackNoDelay` | 2 |
| **Regression** | Phase 5 template + Phase 4 branch dispatch | integration | `mvn verify -Dit.test=BranchDispatchIT` | Gate |

### Sampling Rate

- **Per task commit:** focused `mvn test -Dtest=...` + `npm test -- EndpointDrawer`
- **Per wave merge:** `mvn test` + `npm test`
- **Phase gate (D-35):** all five commands exit 0 before `/gsd-verify-work 6`

### Wave 0 Gaps

- [ ] `com.mockboard.dispatch.DelayScheduler` + `MockDelayProperties`
- [ ] `MockConfig.ResponseBranch.delayMs` + validation tests
- [ ] `IndexedBranch` / `MatchResult` / `RouteRegistry` indexing
- [ ] `MockDispatchFilter` async delay path
- [ ] `src/test/java/com/mockboard/dispatch/DelaySchedulerTest.java`
- [ ] `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java`
- [ ] `mock-board-ui` — `EndpointDrawer` delay UI + Vitest
- [ ] `mock-board-ui/e2e/faults.spec.ts`
- [ ] `scripts/phase06-smoke-playwright-cli.ps1` + `.sh`
- [ ] `.planning/phases/06-fault-injection/06-VALIDATION.md` (execution artifact per D-43)
- [ ] `application.yml` — `mock.delay.*` defaults

## Security Domain

### Applicable ASVS Categories (Level 1)

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V5 Input Validation | **yes** | `@Min(1) @Max(60_000)` on `delayMs`; reject on save (D-21) |
| V7 Error Handling | **yes** | 503/500 JSON without stack traces (D-34; `server.error.include-stacktrace: never`) |
| V13 API / DoS | **yes** | Bulkhead + bounded queue → 503; caps blast radius (D-30, FAULT-03) |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Delay exhaustion (million concurrent 60s waits) | Denial of Service | `pool-size` + `queue-capacity`; 503 when full (D-30) |
| Extreme `delayMs` (hours) | DoS | Hard cap 60_000 ms (D-19) |
| Client slowloris during async | DoS | Container + `AsyncListener` cancel; optional `async.setTimeout(delayMs + slack)` |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `AsyncContext` works from `OncePerRequestFilter` on Tomcat 11 with virtual threads | Architecture | Spike filter async in Wave 1; fallback `DeferredResult` wrapper filter |
| A2 | `ScheduledThreadPoolExecutor` + slot queue meets D-29 two-tier semantics | Architecture | Use explicit `Semaphore` + queue (Pattern 2A) |
| A3 | `AsyncListener.onError` fires on client abort for mock port | Pitfall 4 | Supplement with `IOException` on write + cancelled flag |
| A4 | Awaitility not yet in pom — add test scope for unit tests | Validation | Use `CountDownLatch` + timeout in pure JUnit |
| A5 | playwright-cli available where smoke script runs | D-41 | Document install in script header; `npx` fallback if packaged |

## Open Questions

**Status: RESOLVED for planning (discretion filled with recommendations)**

1. **Async mechanism** — **RESOLVED: `AsyncContext` + `DelayScheduler`**
   - Rationale: Filter-based dispatch; releases request thread; standard disconnect listener.

2. **Timer implementation** — **RESOLVED: dedicated `ScheduledThreadPoolExecutor` (platform, daemon)**
   - Not `CompletableFuture.delayedExecutor()` without custom executor (no bulkhead).
   - Not `@Async` (virtual-thread executor under Boot 4 defaults).

3. **Default pool sizing** — **RESOLVED: pool-size=64, queue-capacity=256** in `application.yml`
   - IT saturation uses `@DynamicPropertySource` override to tiny values.

4. **IT timing threshold** — **RESOLVED: lower bound only, ≥70% of configured delay** (e.g. 350ms for 500ms)
   - No upper bound except optional sanity `< delayMs + 5s`.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Backend build/test | ⚠️ | Maven toolchain 21 (PATH may show 1.8) | `toolchains.xml` [VERIFIED: prior phases] |
| Node 20.19+ | Frontend | ✓ | v24.5.0 per Phase 5 research | — |
| Playwright browsers | E2E | ✓ assumed | CI installs via `npx playwright install` | — |
| playwright-cli | D-41 smoke | ⚠️ | User-global CLI per skill | Script prints install hint |

## Sources

### Primary (HIGH confidence)

- `.planning/phases/06-fault-injection/06-CONTEXT.md` — D-01–D-43 locked decisions
- `.planning/phases/06-fault-injection/06-UI-SPEC.md` — delay UI contract
- `.planning/ROADMAP.md` — Phase 6 goal, 06-01/06-02 hints
- Codebase: `MockDispatchFilter.java`, `MockConfig.java`, `IndexedBranch.java`, `MatchResult.java`, `RouteRegistry.java`, `TemplateRenderService.java`, `BranchDispatchIT.java`, `EndpointDrawer.tsx`, `application.yml` [VERIFIED: read]
- Oracle JDK 21 Virtual Threads — https://docs.oracle.com/en/java/javase/21/core/virtual-threads.html (pinning / blocking semantics)
- Jakarta Servlet `AsyncListener` — https://jakarta.ee/specifications/servlet/6.0/apidocs/jakarta.servlet/jakarta/servlet/AsyncListener.html
- `.planning/research/PITFALLS.md` Pitfall 4 — fault delay + virtual-thread pinning
- `.planning/research/ARCHITECTURE.md` — async delay Pattern 4, bulkhead

### Secondary (MEDIUM confidence)

- `.planning/STATE.md` — Phase 6 blocker: delay must be async
- `.planning/phases/05-template-dynamic-response/05-RESEARCH.md` — format reference, `TemplateRenderService` platform executor precedent
- `C:\Users\vasin\.claude\skills\playwright-cli\SKILL.md` — smoke script command shapes
- `java.util.concurrent.CompletableFuture.delayedExecutor` Javadoc — requires explicit executor for bulkhead

### Tertiary (LOW confidence — verify at implementation)

- Tomcat 11 virtual-thread + async interaction edge cases (client disconnect event delivery)
- Optimal default `pool-size` under GraalVM vs HotSpot — tune via FAULT-03 concurrency IT

## Metadata

**Confidence breakdown:**

- Standard stack: **HIGH** — no new runtime dependencies for core delay path; Servlet + `ScheduledExecutorService` are JDK/servlet baseline
- Architecture: **HIGH** — clear insertion point in verified `MockDispatchFilter`; Phase 5 template ordering precedent
- Pitfalls: **HIGH** — D-27 and PITFALLS Pitfall 4 align; async disconnect may need IT spike (A3)
- Test mapping: **HIGH** — D-35–D-43 enumerate commands explicitly in CONTEXT

**Research date:** 2026-06-30
**Valid until:** 2026-07-30 (30 days — servlet/async stable; re-verify Tomcat async on plan day)

## RESEARCH COMPLETE
