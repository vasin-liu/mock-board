# Phase 10: 扩展故障注入 - Research

**Researched:** 2026-07-19
**Domain:** Extended per-branch fault modes (timeout close/gateway, connection reset, malformed presets) on the Phase 6 DelayScheduler + MockDispatchFilter async spine (FAULT-04..FAULT-08)
**Confidence:** HIGH (CONTEXT D-01–D-20 locked; Phase 6/7/9 touchpoints verified in repo; Tomcat 11.0.22 socket APIs inspected; SO_LINGER RST vs graceful close probed on Windows JDK)

## User Constraints

### Locked Decisions (from 10-CONTEXT.md — verbatim)

#### 故障类型数据模型
- **D-01:** 使用扁平字段 **`faultMode` 枚举** + 并列参数字段（与现有 `delayMs` 风格一致）；**不**引入嵌套 `fault{}`。
- **D-02:** `faultMode` 取值至少：`timeout` | `connection_reset` | `malformed`；**无扩展故障时省略或 null**（不强制写 `"none"`），与 `delayMs` 省略语义一致。
- **D-03:** 启用扩展故障时，dispatch **忽略**分支 `statusCode` / `body` / `headers` / `contentType` 的常规写出；配置值**保留**在文档中，切回无故障时可复用。
- **D-04:** 非法组合（缺必填参数、未知枚举等）**阻止保存**——Bean Validation + 字段级错误（不静默钳制）。

#### 超时行为（FAULT-04）
- **D-05:** `faultMode=timeout` 提供子模式字段 **`timeoutStyle`**：`close` | `gateway`。
- **D-06:** 超时前等待**复用 `delayMs`**；`faultMode=timeout` 时 `delayMs` **必填**（沿用 1–60_000 ms 校验）。
- **D-07:** `timeoutStyle=gateway` → 固定 **HTTP 504** + 扁平 JSON `{"error":"gateway timeout"}`（对齐 mock 平面 404/500/503 风格）。
- **D-08:** `timeoutStyle=close` 与 `faultMode=connection_reset` **必须可区分**：close = 先等 `delayMs` 再掐已建立连接；RST = 尽快连接重置（`delayMs` **可选**叠加）。日志文案、UI 标签、IT 断言均按语义区分，禁止「实现相同仅改名字」。

#### 畸形响应（FAULT-06）
- **D-09:** 第一批预设枚举（字段如 `malformedPreset`）：`truncated_body` | `wrong_content_length` | `invalid_json`。
- **D-10:** 畸形原材料 = 分支**已保存的 body 文本**（不跑 template/script 渲染）；在原文上截断/改 CL/破坏 JSON。
- **D-11:** 允许与 **`delayMs` 叠加**（先延迟再畸形写出）；**禁止**先渲染再破坏。
- **D-12:** 畸形响应 HTTP status **固定 200**（不读分支 `statusCode`）。

#### 异步调度（FAULT-07）
- **D-13:** 扩展故障的等待/排队复用 Phase 6 **`DelayScheduler` bulkhead** 路径（或等价隔离平台线程池）；**禁止**在请求/虚拟线程上 `Thread.sleep`。饱和时行为延续 Phase 6：**503** + `{"error":"delay pool saturated",...}`，覆盖分支配置。

#### 管理 UI（FAULT-08）
- **D-14:** 在分支**响应区上方**增加「故障类型」Select：无 / 超时 / 连接重置 / 畸形；其下按类型显示子控件（`timeoutStyle`、`malformedPreset` 等）。
- **D-15:** 选中扩展故障时：status/body/headers **保持可编辑**，顶部 **Alert** 说明「当前不会写出这些字段」。
- **D-16:** 分支侧栏新增故障 Tag（「超时」「连接重置」「畸形」）；有 `delayMs` 时**仍并列**「延迟 Nms」Tag。
- **D-17:** Select 下方固定 **1–2 句中文行为说明**，随 `faultMode` / `timeoutStyle` / `malformedPreset` 切换（不做折叠面板或仅 tooltip）。

#### 即时生效与测试门槛
- **D-18:** 扩展故障字段随 POST/PUT 整包保存后 **`registry.rebuild()` 立即生效**（LIVE-01）。
- **D-19:** 遵循 `.cursor/rules/automated-testing.mdc`：本阶段新增行为同 PR 交付测试。后端 IT 至少覆盖 **两种**扩展故障可观测行为（成功标准 #6）；Vitest 覆盖故障 Select/Alert/Tag/校验；Playwright 覆盖至少一条 UI→可观测故障旅程。
- **D-20:** 复制分支时 **继承** `faultMode` 及子字段（与 `delayMs` 继承一致）。

### Claude's Discretion (from 10-CONTEXT.md — verbatim)

- 枚举/字段精确 Java/TS 命名（`faultMode` vs `FaultMode` JSON 风格已定扁平）；`connection_reset` 在 Tomcat/Servlet 上实现 RST/abort 的具体 API。
- `truncated_body` / `wrong_content_length` / `invalid_json` 的精确字节规则（截断比例、CL 偏移值、破坏字符位置）——须稳定可测。
- 调用日志如何记录 close/RST/gateway/malformed（outcome 字段、status 可空等）——对齐 Phase 7 归因模型，不阻塞本阶段核心交付时可最小扩展。
- `DelayScheduler` 扩展 vs 新调度器包装的类结构；OpenAPI schema 示例文案。

### Deferred Ideas (from 10-CONTEXT.md — verbatim)

- 额外畸形预设（如 `empty_with_200`）
- 随机/区间延迟、全局兜底故障
- bulkhead 池参数 UI / Actuator 饱和面板
- 嵌套 `fault{}` 对象（若未来字段爆炸再评估）
- 调用日志 UI 对扩展故障的深度可视化（本阶段可最小后端字段）

None — discussion stayed within phase scope for folded capabilities.

---

## Project Constraints (from CLAUDE.md)

- **Stack:** JDK 21 + Spring Boot 4.1.0, Spring MVC (servlet), **not** WebFlux; virtual threads enabled (`spring.threads.virtual.enabled=true`) [VERIFIED: `application.yml`]
- **Mock engine:** Custom engine inspired by WireMock/Mockoon — **do not embed WireMock** as the fault injector; reuse patterns only [CITED: CLAUDE.md / STACK]
- **Storage:** Fault fields live inside `mock_endpoint.config` JSON document (`responses[]`) — **no Flyway migration** required (`@JsonIgnoreProperties(ignoreUnknown = true)` already on `MockConfig`) [VERIFIED]
- **Dispatch:** Dual-port; `MockDispatchFilter` terminates mock plane on `mock.port` [VERIFIED]
- **Bulkhead precedent:** Phase 6 `DelayScheduler` (platform `ScheduledThreadPoolExecutor` + Semaphore slots + bounded queue → 503) [VERIFIED: `DelayScheduler.java`, `MockDispatchFilterConfig`]
- **Error JSON style:** Flat `error` string key (404 / template|script failed / delay saturated) — gateway timeout must match [VERIFIED: `MockDispatchFilter`]
- **Testing DoD:** Same-change automated tests; JUnit `*Test` + Failsafe `*IT` + Vitest + Playwright [CITED: CONVENTIONS.md, automated-testing.mdc]
- **Core value:** Save → `registry.rebuild()` → instantly callable (D-18 / LIVE-01)

---

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| FAULT-04 | Timeout: delay then close **or** gateway timeout response | `faultMode=timeout` + `timeoutStyle` close\|gateway; reuse `delayMs` (required) |
| FAULT-05 | Connection reset (RST / abnormal disconnect) | `faultMode=connection_reset`; Tomcat socket `SO_LINGER(0)` vs graceful close |
| FAULT-06 | Malformed presets: truncated / wrong CL / invalid JSON | `malformedPreset`; raw saved body; fixed status 200 |
| FAULT-07 | Async bulkhead — no request/VT sleep | Reuse `DelayScheduler`; enter async when fault **or** delay; 503 on saturation |
| FAULT-08 | UI type select + behavior copy | EndpointDrawer Select + Alert + Tags + Chinese help text |

---

## Summary

Phase 10 extends Phase 6’s **delay-before-render** async path into **typed network/HTTP faults**. The locked model is **flat** (`faultMode` + `timeoutStyle` / `malformedPreset` + existing `delayMs`) — not nested `fault{}`. When `faultMode` is set, dispatch **skips** normal status/body/headers/contentType write and template/script rendering (D-03/D-10/D-11), but **keeps** those fields in the saved document for round-trip editing.

**Primary recommendation:** Thread new fields through `ResponseBranch` → `IndexedBranch` → `MatchResult`; broaden `MockDispatchFilter` async entry to `delayMs != null || faultMode != null`; after `DelayScheduler` fires, branch into a new **`ExtendedFaultExecutor`** (gateway write / malformed byte write / Tomcat socket close vs RST). Reuse the existing 503 saturated path unchanged. Extend admin validation (Bean Validation + `BranchConfigValidator`) and EndpointDrawer UI per D-14–D-17. Prove with `FaultDispatchIT` (at least two observable extended faults) + Vitest + one Playwright journey.

---

## Standard Stack

### Core

| Library / API | Version | Purpose | Why Standard |
|---------------|---------|---------|--------------|
| Existing `DelayScheduler` | in-repo | Wall-clock wait + saturation bulkhead | D-13; already proven FAULT-03 [VERIFIED] |
| Jakarta Servlet `AsyncContext` + `AsyncListener` | Servlet 6.1 / Tomcat 11 | Release request VT during wait; cancel on client abort | Same Phase 6 pattern [VERIFIED: `MockDispatchFilter`] |
| Embedded Tomcat `catalina` / `coyote` / `SocketWrapperBase` | 11.0.22 (Boot BOM) | Access underlying `Socket`/`SocketChannel` for close vs RST | Servlet API has **no** portable RST; Tomcat is the locked server [VERIFIED: javap + Boot transitive] |
| `java.net.Socket.setSoLinger(true, 0)` | JDK 21 | Force TCP RST on close | WireMock `CONNECTION_RESET_BY_PEER` pattern [CITED: wiremock.org/docs/simulating-faults]; **verified on Windows** → `SocketException: Connection reset` [VERIFIED: local probe 2026-07-19] |
| Bean Validation + custom branch validator | Jakarta Validation 3.1 | Cross-field faultMode rules (D-04) | Same save-gate as delayMs / script compile [VERIFIED: `BranchConfigValidator`, `MockEndpointApiTest#rejectsDelayMsZero`] |
| Ant Design `Select` + `Alert` + `Tag` + `Radio` | antd 6.4.x | FAULT-08 UI | Matches EndpointDrawer patterns [VERIFIED] |
| Jackson 3 enums `@JsonProperty` | BOM | `timeout` / `connection_reset` / snake_case wire values | Same as `BodyMode` [VERIFIED: `MockConfig.BodyMode`] |

### Supporting

| Library | Purpose | When |
|---------|---------|------|
| JDK `HttpClient` or raw `Socket` in IT | Observe EOF vs Connection reset (RestClient often normalizes errors) | FAULT-04 close + FAULT-05 ITs |
| Awaitility (if already present) / nanoTime | Timing assertions for timeout delay | Extend `FaultDispatchIT` |
| Playwright `request` API | E2E gateway 504 / malformed body | `e2e/faults.spec.ts` extension |

### Alternatives Considered (rejected when CONTEXT locks)

| Instead of | Could Use | Why Not |
|------------|-----------|---------|
| Flat `faultMode` | Nested `fault{}` | **Rejected D-01** |
| `timeoutStyle=close` = same as RST | Single abort API | **Rejected D-08** — must be distinguishable |
| Render then corrupt body | Raw body mutate | **Rejected D-10/D-11** |
| `Thread.sleep` on VT | “Sleep is free on Loom” | **Rejected D-13** + Phase 6 PITFALL |
| Embed WireMock fault injector | Custom Tomcat path | Project forbids embedding WireMock engine [CITED: CLAUDE.md] |
| WebFlux / Netty abort | Stay on MVC | Stack locks MVC [CITED: CLAUDE.md] |

---

## Architecture Patterns

### System flow (prescriptive)

```
[EndpointDrawer]
  faultMode Select + timeoutStyle / malformedPreset + delayMs
  POST/PUT /api/endpoints  { responses[].faultMode, timeoutStyle, malformedPreset, delayMs, ... }
       ↓
[BranchConfigValidator + Bean Validation]  — illegal combos → 400 field errors (D-04)
       ↓ persist + registry.rebuild() (D-18)
[IndexedBranch / MatchResult]  carries fault fields + raw body string

[Mock plane hit]
  if delayMs==null && faultMode==null → existing sync writeMatchedResponse
  else → DelayScheduler.schedule(effectiveDelayMs, onFire)
         ├─ Rejected → 503 delay pool saturated (unchanged)
         └─ Accepted → startAsync + AsyncListener cancel
                onFire:
                  if faultMode != null → ExtendedFaultExecutor.apply(...)  // skip render
                  else → writeMatchedResponse (Phase 6 path)
```

**`effectiveDelayMs` rule (discretion, locked for planner):**

| Mode | delayMs null | delayMs set |
|------|--------------|-------------|
| no fault | sync (today) | schedule(delayMs) |
| `timeout` | **invalid** (save blocked D-06) | schedule(delayMs) then close **or** 504 |
| `connection_reset` | schedule(**0**) then RST | schedule(delayMs) then RST |
| `malformed` | schedule(**0**) then malformed write | schedule(delayMs) then malformed write |

Always route extended faults through `DelayScheduler` (including 0 ms) so saturation accounting stays one pool (D-13). Never `Thread.sleep` in the filter.

### Pattern 1: Flat fault fields on `ResponseBranch` (D-01/D-02)

**Use** JSON snake_case enum values via `@JsonProperty`, nullable fields omitted when unused:

```java
public enum FaultMode {
  @JsonProperty("timeout") TIMEOUT,
  @JsonProperty("connection_reset") CONNECTION_RESET,
  @JsonProperty("malformed") MALFORMED
}
public enum TimeoutStyle {
  @JsonProperty("close") CLOSE,
  @JsonProperty("gateway") GATEWAY
}
public enum MalformedPreset {
  @JsonProperty("truncated_body") TRUNCATED_BODY,
  @JsonProperty("wrong_content_length") WRONG_CONTENT_LENGTH,
  @JsonProperty("invalid_json") INVALID_JSON
}
```

Add to `ResponseBranch` (after `delayMs`): `FaultMode faultMode`, `TimeoutStyle timeoutStyle`, `MalformedPreset malformedPreset`.

Thread through: `IndexedBranch`, `MatchResult.from`, `RouteRegistry` indexing, `EndpointMigrationRunner` / test helpers that construct `ResponseBranch`, frontend `endpoints.ts` + `buildBranchPayload` / `branchToForm` / `structuredClone` copy (D-20 already inherits via clone).

**No Flyway.** [VERIFIED: JSON document column]

### Pattern 2: Distinguish close vs RST on Tomcat (D-08) — **REQUIRED**

Servlet 6.1 cannot express TCP RST. **Use** embedded Tomcat socket access:

1. Unwrap `HttpServletRequest` / response to `org.apache.catalina.connector.Request` (unwrap wrappers; if `RequestFacade`, reflective field `request` — cache `MethodHandle`).
2. Obtain `SocketWrapperBase<?>` from the Coyote processor / request notes (Tomcat 11.0.22: processor holds `socketWrapper`).
3. Resolve `java.net.Socket` via `NioChannel.getIOChannel().socket()` when channel is NIO.

**Behaviors (must differ in IT):**

| Fault | After wait | Socket action | Client observation |
|-------|------------|---------------|--------------------|
| `timeout` + `close` | `delayMs` | Close **without** `SO_LINGER(0)` (graceful FIN) — **no HTTP response bytes** | Read EOF / incomplete HTTP; **not** “Connection reset” |
| `connection_reset` | 0 or `delayMs` | `socket.setSoLinger(true, 0)` then close | `SocketException: Connection reset` (or HttpClient “Connection reset”) |

**Local verification (Windows 10.0.26200 + JDK):** graceful close → client `read() == -1`; linger-0 → `SocketException: Connection reset`. [VERIFIED: 2026-07-19 probe]

WireMock documents Windows hang risk for Jetty linger-0 [CITED: wiremock.org simulating-faults]. On this project’s OS/JDK probe, RST works — still write ITs to assert **message/exception class**, and document if CI OS differs.

**`timeout` + `gateway`:** After delay, write **complete** HTTP response: status **504**, `Content-Type: application/json`, body `{"error":"gateway timeout"}` — same flat style as 503 saturated. Do **not** close the socket early.

### Pattern 3: Malformed presets — stable byte rules (discretion → **locked for implementation**)

Source body: `MatchResult.body()` / indexed raw string — **UTF-8**. Never call `TemplateRenderService` / `ScriptRenderService` on this path (D-10/D-11).

| Preset | Status | Headers / body rules |
|--------|--------|----------------------|
| `truncated_body` | 200 | Let `bytes = utf8(rawBody)` (empty → use `"{}"`). Set `Content-Type: application/json` (ignore branch contentType for fault write). Set `Content-Length: bytes.length`. Write only first `max(1, bytes.length / 2)` bytes, then **graceful** close of output/socket so client sees short body vs CL. |
| `wrong_content_length` | 200 | Write **all** `bytes`. Set `Content-Length: bytes.length + 17` (fixed offset **+17**). Keep connection open after write (normal complete). Clients that trust CL may hang/timeout waiting for 17 more bytes — IT may use raw socket or assert header vs body length via low-level client. |
| `invalid_json` | 200 | `Content-Type: application/json`. Body string rule: if `rawBody` null/blank → `"!"`; else replace **first character** with `'!'` (UTF-16 code unit 0). Deterministic; breaks `{...}` / `[...]`. Write full body with correct CL for the corrupted string. |

Unit-test these three transformers in isolation (`MalformedResponseFactoryTest`) with fixed fixtures so IT does not re-derive rules.

### Pattern 4: Dispatch integration in `MockDispatchFilter`

**Change async gate** from `result.delayMs() != null` to needing delay/fault:

```java
boolean async = result.delayMs() != null || result.faultMode() != null;
long waitMs = result.delayMs() != null ? result.delayMs() : 0L;
```

On fire:

```java
if (result.faultMode() != null) {
  writeResult = extendedFaultExecutor.apply(asyncRequest, asyncResponse, result);
} else {
  writeResult = writeMatchedResponse(...); // existing
}
```

Saturated path unchanged — still overrides extended faults (D-13).

### Pattern 5: Validation (D-04/D-06)

**Use** both:

1. Field annotations: `@Min(1) @Max(60000)` on `delayMs` (existing).
2. Cross-field in `BranchConfigValidator` (or `@AssertTrue` / custom constraint on `ResponseBranch`):

| faultMode | Required | Forbidden |
|-----------|----------|-----------|
| null | — | `timeoutStyle`, `malformedPreset` must be null |
| timeout | `timeoutStyle`, `delayMs` | `malformedPreset` |
| connection_reset | — | `timeoutStyle`, `malformedPreset` |
| malformed | `malformedPreset` | `timeoutStyle` |

Unknown enum → Jackson/Bean Validation 400 (do not clamp).

Admin API tests: extend `MockEndpointApiTest` with reject/accept cases mirroring `rejectsDelayMsZero`.

### Pattern 6: Admin UI (FAULT-08)

Insert **above** the existing delay `Form.Item` in the branch response pane (`EndpointDrawer.tsx` ~line 959):

1. `Select`「故障类型」: 无 | 超时 | 连接重置 | 畸形 (`undefined` / `timeout` / `connection_reset` / `malformed`).
2. Conditional: `Radio.Group` for `timeoutStyle` (断连 / 网关 504); `Select` for `malformedPreset`.
3. `Alert` type=`warning` when faultMode set: 「当前已启用扩展故障：保存后 Mock 面不会写出下方的状态码、Header 与 Body（字段仍可编辑，切回「无」后生效）。」
4. Fixed help paragraph (1–2 Chinese sentences) under Select — **not** tooltip-only (D-17). Prescriptive copy:

| Selection | Copy |
|-----------|------|
| 无 | 不注入扩展故障；响应按下方状态码与 Body 正常返回（可叠加延迟）。 |
| 超时 / 断连 | 等待「响应延迟」后关闭已建立的连接，不返回完整 HTTP 响应。须配置延迟。 |
| 超时 / 网关 | 等待「响应延迟」后返回 HTTP 504 与 `{"error":"gateway timeout"}`。须配置延迟。 |
| 连接重置 | 尽快（可叠加延迟）以 TCP RST 断开；客户端通常看到 Connection reset。 |
| 畸形 / truncated | 固定 200：按已保存 Body 原文截断写出（不渲染模板/脚本）。 |
| 畸形 / wrong CL | 固定 200：Body 完整写出但 Content-Length 故意偏大。 |
| 畸形 / invalid JSON | 固定 200：破坏已保存 Body 首字符，Content-Type 为 JSON。 |

Sidebar Tags (D-16): `超时` / `连接重置` / `畸形` (suggest `magenta` / `red` / `purple`) **plus** existing orange `延迟 Nms` when `delayMs` set.

`handleCopyBranch` already `structuredClone`s — inherits fault fields once present on form values (D-20).

### Pattern 7: Call-log attribution (minimal — discretion)

**Do not** block Phase 10 on deep log UI. Minimal backend:

- Keep `LogOutcome.MATCHED` for successful fault application (still a branch hit).
- `statusCode`: gateway → `504`; malformed → `200`; close/RST → use **`0`** as “no HTTP status” sentinel (column is `NOT NULL` int — avoid Flyway) [VERIFIED: `RequestLog.statusCode`].
- Put fault kind in `attributionSummary` prefix, e.g. `扩展故障:timeout/close` / `connection_reset` / `malformed:truncated_body`.
- Optional later: `faultMode` column — **deferred** with UI depth (CONTEXT deferred).

Saturation remains `DELAY_SATURATED` / 503.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| TCP RST | Custom native JNI / packet crafting | `Socket.setSoLinger(true,0)` + close via Tomcat `SocketWrapper`/`NioChannel` | Standard OS RST; WireMock-proven [CITED] |
| Wall-clock wait | Second sleep pool / VT sleep | Existing `DelayScheduler` | D-13; one saturation story |
| Malformed JSON corruption | Run template then mutate | `MalformedResponseFactory` on raw string | D-10/D-11 |
| Portable Servlet abort | Hope `response.sendError` resets TCP | Tomcat-specific socket close/RST | Servlet cannot RST [ASSUMED: no Servlet 6.1 RST API] |
| Nested fault DTO | `fault: { type, ... }` | Flat fields | D-01 |
| Soft-clamp invalid combos | Rewrite nulls on save | 400 validation errors | D-04 |
| Embed WireMock | `wiremock-standalone` fault injector | In-process Tomcat executor | Project constraint |

---

## Common Pitfalls

### Pitfall 1: Implementing close and RST with the same close()

**What goes wrong:** D-08 violated; IT cannot tell modes apart; UI labels lie.

**How to avoid:** Graceful close (EOF) vs `SO_LINGER(0)` (reset). Separate methods `closeEstablishedConnection()` / `resetConnection()`. Assert different client exceptions in IT.

### Pitfall 2: Sleeping on the request virtual thread for timeout

**What goes wrong:** FAULT-07 / carrier pressure (Phase 6 Pitfall 1).

**How to avoid:** Only `DelayScheduler.schedule`; filter returns after `startAsync`.

### Pitfall 3: Rendering template/script before malformed/timeout

**What goes wrong:** Violates D-10/D-11; script side effects; wrong body.

**How to avoid:** Fault branch **before** `writeMatchedResponse` / `resolveResponseBody`.

### Pitfall 4: Async gate still only checks `delayMs`

**What goes wrong:** `connection_reset` / `malformed` with null delay never runs fault path (or runs sync on VT).

**How to avoid:** Gate on `faultMode != null || delayMs != null`; use `schedule(0)` when delay omitted.

### Pitfall 5: Writing gateway 504 then also closing socket

**What goes wrong:** Client may not see clean 504 JSON.

**How to avoid:** `gateway` = normal complete write; only `close` / `connection_reset` abort socket.

### Pitfall 6: `wrong_content_length` IT using RestClient expecting clean body

**What goes wrong:** Flaky hang or buffered read succeeds anyway.

**How to avoid:** Prefer raw `Socket`/`HttpClient` with bounded read timeout; assert `Content-Length` header == `bodyBytes + 17` and body length == original; do not require hang.

### Pitfall 7: Forgetting to index new fields in `RouteRegistry`

**What goes wrong:** LIVE-01 fails — DB has faultMode, mock plane ignores.

**How to avoid:** Extend `IndexedBranch` + `MatchResult` + registry mapping (same as `delayMs` Phase 6 pitfall).

### Pitfall 8: Frontend omits fault fields or clears children incorrectly

**What goes wrong:** Switching Select leaves stale `timeoutStyle` saved; invalid combo passes UI.

**How to avoid:** On faultMode change, clear irrelevant child fields; `buildBranchPayload` omit nulls; Vitest covers payload + validation.

### Pitfall 9: Call-log NOT NULL status on abort paths

**What goes wrong:** Insert fails for close/RST if status left null.

**How to avoid:** Use status `0` sentinel + summary text (minimal); no Flyway in this phase unless planner explicitly expands.

### Pitfall 10: Saturating pool during extended-fault IT accidentally

**What goes wrong:** Intermittent 503 instead of RST/504.

**How to avoid:** Default pool sizes for functional ITs; dedicated tiny-pool test only for 503 reuse regression.

---

## Code Examples

### Effective wait + fault dispatch sketch

```java
long waitMs = result.delayMs() != null ? result.delayMs().longValue() : 0L;
boolean needsAsync = result.faultMode() != null || result.delayMs() != null;
if (!needsAsync) {
  return writeMatchedResponse(...); // sync
}
DelayResult dr = delayScheduler.schedule(waitMs, () -> {
  try {
    if (result.faultMode() != null) {
      faultExecutor.apply(request, response, result); // no template/script
    } else {
      writeMatchedResponse(response, result, ...);
    }
  } finally {
    async.complete();
  }
});
if (dr instanceof DelayResult.Rejected) {
  writeDelayPoolSaturated(response); // unchanged JSON
}
```

### Tomcat RST vs close (illustrative)

```java
Socket socket = TomcatSockets.underlyingSocket(request); // unwrap + NioChannel
if (reset) {
  socket.setSoLinger(true, 0); // RST
}
socket.close(); // close alone → FIN/EOF for clients
```

### Gateway 504 (D-07)

```java
response.setStatus(504);
response.setContentType("application/json");
objectMapper.writeValue(response.getOutputStream(), Map.of("error", "gateway timeout"));
```

### Malformed truncated (locked rule)

```java
byte[] bytes = rawBody.getBytes(StandardCharsets.UTF_8);
if (bytes.length == 0) bytes = "{}".getBytes(StandardCharsets.UTF_8);
int send = Math.max(1, bytes.length / 2);
response.setStatus(200);
response.setContentType("application/json");
response.setContentLength(bytes.length); // full declared
response.getOutputStream().write(bytes, 0, send);
response.getOutputStream().flush();
// then graceful connection close without writing remainder
```

### Cross-field validation sketch

```java
if (branch.faultMode() == FaultMode.TIMEOUT) {
  if (branch.timeoutStyle() == null || branch.delayMs() == null) {
    throw new IllegalArgumentException("timeout requires timeoutStyle and delayMs");
  }
  if (branch.malformedPreset() != null) { /* reject */ }
}
```

### Chinese UI help binding

```tsx
const faultHelp = useMemo(() => describeFault(faultMode, timeoutStyle, malformedPreset), [...])
// <Typography.Paragraph type="secondary">{faultHelp}</Typography.Paragraph>
```

### IT observation strategies

```java
// gateway — RestClient OK
assertThat(status).isEqualTo(504);
assertThat(body).contains("\"error\":\"gateway timeout\"");

// close — raw HttpClient / Socket: expect EOF or IncompleteResponse without "Connection reset"
// RST — expect SocketException message containing "Connection reset" (case-insensitive)
```

---

## Validation Architecture (Nyquist)

### Test framework

| Property | Value |
|----------|-------|
| Backend unit | JUnit Jupiter 6, Surefire `*Test.java` |
| Backend IT | Failsafe `*IT.java` (`FaultDispatchIT` extended or `ExtendedFaultDispatchIT`) |
| Frontend unit | Vitest + RTL (`EndpointDrawer.test.tsx`) |
| E2E | Playwright (`e2e/faults.spec.ts` + helpers) |
| Dev ports | 18080 / 18081 / 15173 (project convention) |

### Phase requirements → test map

| Requirement / Decision | Threat / behavior | Test type | Command / file | Wave |
|------------------------|-------------------|-----------|----------------|------|
| **FAULT-04 gateway** | After delay → 504 + `gateway timeout` JSON | integration | `FaultDispatchIT` / `ExtendedFaultDispatchIT#timeoutGateway` | 1 |
| **FAULT-04 close** | After delay → EOF / no HTTP status; **not** RST | integration | `#timeoutCloseDistinctFromRst` (raw client) | 1 |
| **FAULT-05** | RST → `Connection reset` (optional delay) | integration | `#connectionReset` | 1 |
| **D-08** | close vs RST distinguishable | integration | same dual assertion | 1 |
| **FAULT-06 truncated** | CL full, body half | unit + integration | `MalformedResponseFactoryTest` + IT | 1 |
| **FAULT-06 wrong CL** | CL = len+17, body full | unit + integration | factory + IT | 1 |
| **FAULT-06 invalid_json** | First char `!`, status 200 | unit + integration | factory + IT | 1 |
| **D-10/D-11** | template/script **not** executed on malformed | integration | branch `bodyMode=template` with bad helper → still corrupt raw, not 500 template | 1 |
| **FAULT-07** | No sleep on caller; schedule returns fast | unit | `DelaySchedulerTest` regression + filter path uses scheduler for faultMode | 1 |
| **FAULT-07 / D-13** | Saturation still 503 flat JSON | integration | tiny pool + concurrent extended faults | 2 |
| **D-04/D-06** | timeout without delayMs / bad combo → 400 | api | `MockEndpointApiTest#rejects*` | 1 |
| **D-18 LIVE-01** | PUT faultMode → next mock call changes | integration | live reload IT | 2 |
| **FAULT-08** | Select / Alert / Tag / help text / copy inherit | component | `EndpointDrawer.test.tsx` fault describe | 2 |
| **D-19 E2E** | UI configure ≥1 extended fault → observable | e2e | `e2e/faults.spec.ts` `@extended` (prefer gateway 504 — easiest) | 3 |
| **Success #6** | ≥2 extended faults observable in IT | gate | two IT methods green | Gate |
| **Regression** | Phase 6 delay / 500 / saturated still pass | integration | existing `FaultDispatchIT` | Gate |
| **Gate** | Full toolchain | gate | `mvn test && mvn verify && npm test && npm run test:e2e` | Final |

### Sampling rate

- **Per task:** focused `-Dtest=Malformed*,ExtendedFault*` / `npm test -- EndpointDrawer`
- **Per wave merge:** `mvn test` + `npm test`
- **Phase gate:** `mvn verify` + Playwright faults specs before `/gsd-verify-work 10`

### Coverage targets

| Layer | Target |
|-------|--------|
| Unit | 100% of `MalformedResponseFactory` rules; validator matrix for faultMode combos; Tomcat socket helper happy-path if mockable |
| IT | ≥2 extended fault behaviors (roadmap success #6); plus D-08 distinction strongly recommended as one of them (close **or** RST + gateway) |
| Vitest | Select options, Alert visible, Tags, payload omit/include, copy inherit, client-side required delay for timeout |
| E2E | ≥1 journey UI → mock-plane observable fault (gateway preferred) |

### Wave 0 gaps (pre-implementation)

- [ ] `ResponseBranch` + enums `faultMode` / `timeoutStyle` / `malformedPreset`
- [ ] `IndexedBranch` / `MatchResult` / `RouteRegistry` / migration helper constructors
- [ ] `BranchConfigValidator` cross-field rules + `MockEndpointApiTest`
- [ ] `MalformedResponseFactory` + unit tests
- [ ] `TomcatConnectionFaults` (close vs RST) + IT on mock port
- [ ] `ExtendedFaultExecutor` + `MockDispatchFilter` async gate change
- [ ] Call-log status `0` + summary prefix (minimal)
- [ ] `EndpointDrawer` Select/Alert/Tags/help + Vitest
- [ ] `e2e/faults.spec.ts` extended journey
- [ ] OpenAPI `@Schema` examples on new fields

---

## Recommended Plan Structure (for planner)

### Wave 1 — Model + engine + IT proofs

1. **Domain/API validation** — fields, enums, validator, OpenAPI, api reject tests  
2. **Malformed factory + Tomcat close/RST helper** — unit tests for byte rules; socket probe-style unit if feasible  
3. **Dispatch integration** — filter + executor + extend `FaultDispatchIT` (gateway + RST or close; D-08)

### Wave 2 — Live reload + saturation regression + logs minimal

4. LIVE-01 IT; saturated 503 still wins; attribution summary prefix  

### Wave 3 — UI + E2E

5. EndpointDrawer FAULT-08 + Vitest  
6. Playwright journey + phase gate  

```
10-01 (model/validation) → 10-02 (malformed+tomcat) → 10-03 (dispatch IT)
                                    ↘ 10-04 (logs/LIVE/saturation)
                                         ↘ 10-05 (UI) → 10-06 (E2E/gate)
```

---

## Codebase Integration Map

| File | Role |
|------|------|
| `domain/MockConfig.java` | Add flat fault fields on `ResponseBranch` |
| `engine/matching/IndexedBranch.java` / `MatchResult.java` | Index + expose fault fields + raw body |
| `engine/routing/RouteRegistry.java` | Pass new fields in `toIndexedEndpoint` |
| `dispatch/DelayScheduler.java` | **Reuse as-is** (schedule 0 supported) |
| `dispatch/MockDispatchFilter.java` | Async gate + fault branch before render |
| `dispatch/MockDispatchFilterConfig.java` | Wire `ExtendedFaultExecutor` bean |
| `admin/BranchConfigValidator.java` | Cross-field fault rules |
| `logging/*` | Minimal summary/status for abort paths |
| `FaultDispatchIT.java` | Baseline to extend |
| `EndpointDrawer.tsx` / `endpoints.ts` | FAULT-08 UI + types |
| `e2e/faults.spec.ts` | Extended journey |

---

## Sources

### Project (verified)

- `.planning/phases/10-extended-faults/10-CONTEXT.md` — D-01–D-20 locked  
- `.planning/REQUIREMENTS.md` — FAULT-04..FAULT-08  
- `.planning/ROADMAP.md` — Phase 10 success criteria  
- `.planning/milestones/v1.0-phases/06-fault-injection/06-CONTEXT.md` / `06-RESEARCH.md` — DelayScheduler, 503, async  
- `.planning/milestones/v1.0-phases/07-call-logs-attribution/07-CONTEXT.md` — outcome/status model  
- `src/main/java/com/mockboard/dispatch/{MockDispatchFilter,DelayScheduler,MockDispatchFilterConfig}.java`  
- `src/main/java/com/mockboard/domain/MockConfig.java`, `RequestLog.java`  
- `src/main/java/com/mockboard/engine/matching/{IndexedBranch,MatchResult}.java`  
- `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java`  
- `mock-board-ui/src/components/EndpointDrawer.tsx`, `e2e/faults.spec.ts`  
- Tomcat embed 11.0.22 javap (`ActionCode`, `SocketWrapperBase`, `NioChannel.getIOChannel`)  
- Local SO_LINGER probe on Windows → RST vs EOF [VERIFIED 2026-07-19]

### External

- [WireMock — Simulating Faults](https://wiremock.org/docs/simulating-faults/) — `CONNECTION_RESET_BY_PEER` via `SO_LINGER` 0; malformed chunk concepts [CITED]  
- [Tomcat 11 `ErrorState` / connector `Response`](https://tomcat.apache.org/tomcat-11.0-doc/api/org/apache/coyote/ErrorState.html) — connection close semantics (context only; prefer explicit socket linger for RST) [CITED]

---

*Research complete: 2026-07-19*  
*Ready for `/gsd-plan-phase 10`*
