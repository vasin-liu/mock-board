# Phase 22: Confirmed Live Send - Research

**Researched:** 2026-08-05
**Domain:** Admin-mediated confirmed live send to dual-port mock plane (Try Match / Matching Studio)
**Confidence:** HIGH (locked CONTEXT D-01..D-13 + verified in-repo try-match/dispatch/log seams + Spring RestClient timeout docs)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Confirm gate & API boundary (LIVE-01, LIVE-02, LIVE-04)
- **D-01:** Keep **`POST /api/endpoints/try-match`** evaluate-only forever for this milestone. Add a **separate** **`POST /api/endpoints/try-match/live`**. Do **not** overload evaluate with a boolean/defaultable live flag (Pitfall 1).
- **D-02:** Live request **requires** `confirm: true` (JSON boolean). Missing/false → **`400` ProblemDetail**. UI Modal alone is insufficient — server gate is mandatory.
- **D-03:** Evaluate path must continue to: never enter `MockDispatchFilter`, never schedule faults/delays/timeouts, never render template/script, **never write `request_log`**. Regression IT: evaluate → zero new call-log rows / no DelayScheduler interaction (LIVE-04 / Phase 18 D-02).

#### Saved-only scope & dirty gate (LIVE-02)
- **D-04:** Live send uses **saved live registry only**. Reject `scope=draft` / draft payload on the live endpoint. Create-mode without `endpointId` / unsaved endpoint → live CTA **disabled**.
- **D-05:** When EndpointDrawer Form is **dirty**, disable live CTA (or force「先保存」). Show Chinese warning that 真发 hits **已保存配置**, not unsaved draft. Evaluate remains **draft-first** (Phase 18 D-04).
- **D-06:** Do **not** hot-patch `RouteRegistry` for panel experiments. Do **not** default drawer live to multi-route sibling overlay. Label live outcomes **已保存配置 · mock 面**.

#### Loopback transport & response (LIVE-03)
- **D-07:** Implement **`TryMatchLiveSender`**: after confirm validation, send sample via Spring **`RestClient`** (or equivalent Boot 4 client) to **`127.0.0.1:{mock.port}`** only — host fixed to loopback (SSRF-safe). Reuses full `MockDispatchFilter` path (match → render/script → delay/fault → `RequestLogWriter`). **No** SPA browser `fetch` to mock port (Pitfall 9).
- **D-08:** Bound wait with `timeoutMs` (client optional; server-enforced cap, research ≤ **30s**). On timeout/fault beyond wait: return partial diagnostic + warning; log row may still appear asynchronously.
- **D-09:** Live response includes: HTTP status, content-type, **body preview (truncated)**, duration, optional soft `requestLogId` / log hint if synchronously discoverable — not a hard dependency on sync log id. Live-created logs use the **same** snapshot/writer policy as external mock traffic (no special-case full-body persist when snapshot off — Pitfall 10).
- **D-10:** Parity / correlation: after save, evaluate `branchId` ≡ live-send log `branchId` ≡ direct mock-port hit for the same sample (LIVE-03). Panel shows live result beside prior evaluate outcome for operator parity check.

#### Panel Modal / CTA hierarchy (LIVE-01)
- **D-11:** Preserve locked evaluate chrome: title lineage **试匹配（不发真实请求）** and primary CTA **运行试匹配**. Live is a **secondary** destructive-styled control (e.g.「真发到 Mock 面」) that opens an Ant Design **Modal** listing side effects before calling live API: 写调用日志、可能触发延迟/超时/RST/畸形故障、执行模板或脚本. Show resolved mock target (loopback host + `mock.port`) and method/path in the Modal.
- **D-12:** Disable live CTA while request in-flight; Modal OK must not double-submit (Pitfall 7). Client: `postTryMatchLive` in `tryMatch.ts`; Vitest covers confirm gate before API call + dirty disable. Zero new npm/Maven deps.

#### Testing
- **D-13:** Required: MockMvc/failsafe — `confirm` missing → 400; confirmed live → call log written + optional fault; evaluate still zero logs; loopback host not open to arbitrary URLs. Frontend Vitest — Modal side-effect copy, dirty disables live, in-flight guard, evaluate CTA unchanged. Prefer JDK 21 + scoped failsafe (skip frontend package) patterns from Phase 20/21. Playwright optional if already cheap.

### Claude's Discretion
- Exact Chinese Modal title/body strings and secondary button label (must list the three side-effect classes).
- Exact ProblemDetail `type`/`title` for missing confirm / draft rejected / timeout.
- Whether soft log deep-link (`requestLogId` / “打开调用日志”) ships in v2.3 or is P2 stretch after parity IT.
- Body-preview truncate size for live response echo.
- Exact `timeoutMs` default (e.g. 5s) within the ≤30s cap.

### Deferred Ideas (OUT OF SCOPE)
- Live→call-log deep-link polish as P2 stretch if soft `requestLogId` proves flaky
- Browser-direct mock-port send + CORS (rejected for v2.3)
- Draft-mutating live / temporary registry swap (rejected — Pitfall 2)
- MATCH-F08-LOG near-miss on call-log detail / NEAR-F01 mock 404 near-miss
- Admin Settings UI for live timeout / enablement
- Multi-endpoint sibling live scoring as drawer default
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| LIVE-01 | Try Match remains evaluate-only by default; live send requires an explicit secondary confirmation that lists side effects (logs, faults/delays, scripts) | Separate `/try-match/live`; primary CTA unchanged; Ant Design Modal lists three side-effect classes before `postTryMatchLive` [CITED: .planning/REQUIREMENTS.md] [VERIFIED: TryMatchPanel.tsx title/CTA] |
| LIVE-02 | Live send rejected unless server receives explicit confirm; unsaved/dirty draft forms disable live (saved registry only; evaluate stays draft-first) | `confirm:true` → 400 via `GlobalExceptionHandler`; reject draft payload; EndpointDrawer must pass dirty + `endpointId` into panel [VERIFIED: GlobalExceptionHandler, EndpointDrawer TryMatchPanel props] |
| LIVE-03 | Confirmed live send hits local mock plane (loopback), writes call logs, can trigger faults; correlate with evaluate `branchId` | `TryMatchLiveSender` → `127.0.0.1:{mock.port}` through `MockDispatchFilter`; parity IT extends `dryRunBranchId_matchesMockPlaneHit` [VERIFIED: MockDispatchFilter port gate, DualConnectorConfig, TryMatchApiTest] |
| LIVE-04 | Evaluate-only path continues to produce zero mock-plane traffic and zero new call-log writes | Keep `TryMatchService.evaluate` free of dispatch/writer; regression asserting `requestLogRepository.count()` unchanged [VERIFIED: TryMatchApiTest.tryMatch_doesNotWriteRequestLog] |
</phase_requirements>

## Summary

Phase 22 adds an intentional side-effect path beside the already-shipped evaluate-only try-match. The planner must **not** reopen evaluate semantics: keep `POST /api/endpoints/try-match` dry forever, and implement a **new** admin route `POST /api/endpoints/try-match/live` that hard-requires `confirm: true`, then loopbacks via Spring `RestClient` to `127.0.0.1:{mock.port}` so the real `MockDispatchFilter` path (match → template/script → delay/fault → async `RequestLogWriter`) runs exactly as external clients do. [VERIFIED: TryMatchController, MockDispatchFilter, ARCHITECTURE Pattern 3]

UI work is additive and hierarchy-preserving: locked title **试匹配（不发真实请求）** and primary **运行试匹配** stay; a secondary destructive CTA opens an Ant Design Modal listing side effects, then calls `postTryMatchLive`. Live is disabled for create-mode (no `endpointId`) and when the EndpointDrawer form is dirty — evaluate remains draft-first. Zero new Maven/npm dependencies. [VERIFIED: TryMatchPanel.tsx, tryMatch.ts, STACK.md, CONTEXT D-11/D-12]

**Primary recommendation:** Add `TryMatchLiveRequest`/`TryMatchLiveResponse` + `TryMatchLiveSender` + controller route; wire Modal/dirty props in `TryMatchPanel`/`EndpointDrawer`; extend `TryMatchApiTest` (RestClient RANDOM_PORT) + Vitest — do not invent in-process dispatch or browser→mock fetch.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Confirm gate (`confirm:true` → 400) | API / Backend | Browser / Client | Server gate is mandatory; Modal is UX only (Pitfall 1/7) |
| Saved-only / dirty disable | Browser / Client | API / Backend | Dirty is Form state; server still rejects draft/scope misuse |
| Loopback HTTP to mock plane | API / Backend | — | Admin-mediated RestClient; SPA stays on `/api` origin |
| Match / delay / fault / render / log write | API / Backend (mock.port filter) | Database / Storage | Existing `MockDispatchFilter` + async `RequestLogWriter` |
| Live result preview + parity display | Browser / Client | API / Backend | Panel shows live echo beside evaluate `branchId` |
| Snapshot policy on live-created logs | API / Backend | Database / Storage | Same writer path; no panel special-case (Pitfall 10) |
| Automated tests (contract + Vitest) | API / Backend + Browser | — | D-13 + `.cursor/rules/automated-testing.mdc` |

## Project Constraints (from .cursor/rules/)

| Directive | Source | Planner implication |
|-----------|--------|---------------------|
| All new features and UI behavior need automated tests in the same change | `.cursor/rules/automated-testing.mdc` | Live API + Modal/dirty/in-flight behavior must ship with tests |
| Backend: JUnit `*Test.java`; integration `*IT.java` via failsafe | same | Prefer RestClient `@SpringBootTest(RANDOM_PORT)` pattern already used by `TryMatchApiTest` (surefire); add `*IT` only if failsafe-specific coverage is needed |
| Frontend: Vitest + RTL for components; Playwright for journeys | same | Extend `TryMatchPanel.test.tsx`; Playwright optional (D-13) |
| Pure visual style/layout not required | same | Do not plan color/spacing Vitest; do plan interactive confirm/disable/submit |
| Interactive behavior required (submit, validation, API errors, list refresh) | same | Cover confirm→API, 400 surfaces, dirty disable, in-flight guard |
| Do not mark complete without passing tests; bugs need regression tests | same | Phase gate = green scoped surefire + Vitest |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Existing `TryMatchController` / `TryMatchService.evaluate` | in-app | Keep dry path unchanged | LIVE-04 / Phase 18 contract [VERIFIED: codebase] |
| New `TryMatchLiveSender` | in-app | Confirm + loopback RestClient | ARCHITECTURE Pattern 3; STACK MATCH-F06 [CITED: .planning/research/ARCHITECTURE.md] |
| Spring `RestClient` | Boot 4.1 / Spring 7 BOM | Admin → `http://127.0.0.1:{mock.port}` | Already used in `TryMatchApiTest` / `RequestLogIT`; no new HTTP client [VERIFIED: TryMatchApiTest] |
| `MockDispatchFilter` + `RouteRegistry` | in-app | Real side-effect path | Port-gated on `mock.port`; writes logs / faults [VERIFIED: MockDispatchFilter] |
| Ant Design `Modal` + `Button` danger | `antd@6.4.5` | Confirm UX + secondary CTA | Already installed; zero new deps [VERIFIED: npm ls antd@6.4.5] |
| Plain `fetch` in `tryMatch.ts` | in-app | `postTryMatchLive` | Match `postTryMatch`; no axios/TanStack Query [VERIFIED: tryMatch.ts] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `GlobalExceptionHandler` → RFC 7807 `ProblemDetail` | in-app | Map `IllegalArgumentException` / validation to 400 | Missing confirm, draft rejected, bad sample [VERIFIED: GlobalExceptionHandler] |
| `SimpleClientHttpRequestFactory` (or Boot `ClientHttpRequestFactoryBuilder`) | Spring Framework 7 | Connect/read timeout for loopback wait | Enforce `timeoutMs` cap ≤30s [CITED: docs.spring.io SimpleClientHttpRequestFactory] |
| `RequestLogRepository` / async `RequestLogWriter` | in-app | Prove live wrote a log; soft id optional | ITs poll like `waitForLog` (flush ≤~500ms default) [VERIFIED: RequestLogWriter, application.yml] |
| `mock.port` / `DualConnectorConfig` | in-app | Loopback target port | Default 8081; tests bind free port via `@DynamicPropertySource` [VERIFIED: DualConnectorConfig, application.yml] |
| Config `mock.try-match.live-timeout-ms` (new key) | suggested 5000 | Default client/server wait | Cap separately at 30000 [CITED: ARCHITECTURE config knobs] |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Admin RestClient loopback | Browser fetch to mock port | Rejected — CORS / wrong host (Pitfall 9, D-07) |
| Loopback HTTP | In-process “fake dispatch” | Rejected — parity drift (Anti-Pattern 2) |
| Separate `/try-match/live` | `live=true` on evaluate | Rejected — Pitfall 1 / D-01 |
| Ant Design Modal | New confirm npm lib | Forbidden — zero new deps |

**Installation:**

```bash
# NO new Maven or npm packages (D-12 / STACK)
# Backend: first-party TryMatchLiveSender + DTOs + controller mapping
# Frontend: Modal + postTryMatchLive + dirty props
```

**Version verification:** `antd@6.4.5`, `vitest@^4.1.9`, `react@^19.2.6`, JDK 21.0.9, Maven 3.9.3 — confirmed in environment / package.json this session. [VERIFIED: npm ls / java -version / package.json]

## Package Legitimacy Audit

> Phase installs **zero** external packages (D-12).

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| *(none)* | — | — | — | — | — | N/A |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
TryMatchPanel
  │
  ├─[primary] 运行试匹配 ──► POST /api/endpoints/try-match
  │                            TryMatchService.evaluate
  │                            matchContext only
  │                            ✗ MockDispatchFilter ✗ RequestLogWriter
  │
  └─[secondary] 真发到 Mock 面
       │ Modal lists: 写日志 / 延迟·故障 / 模板·脚本
       │ + shows 127.0.0.1:{mock.port} + method/path
       ▼
  POST /api/endpoints/try-match/live { confirm:true, sample, timeoutMs? }
       │
       ├─ confirm !== true ──► 400 ProblemDetail
       ├─ draft/scope=draft ──► 400 ProblemDetail
       ▼
  TryMatchLiveSender
       │ RestClient (read timeout = min(timeoutMs, 30s))
       │ host FIXED 127.0.0.1  (never client-supplied host)
       ▼
  http://127.0.0.1:{mock.port}{path}?{query}
       ▼
  MockDispatchFilter (localPort == mockPort)
       match → render/script → delay/fault → RequestLogWriter.enqueue
       ▼
  TryMatchLiveResponse { status, contentType, bodyPreview, durationMs, warnings[], requestLogId? }
       ▼
  Panel: live result beside evaluate branchId (parity)
```

### Recommended Project Structure

```
src/main/java/com/mockboard/admin/
├── TryMatchController.java          # MOD — + POST /try-match/live
├── TryMatchService.java             # UNCHANGED evaluate (LIVE-04)
├── TryMatchLiveSender.java          # NEW — confirm + loopback
└── dto/
    ├── TryMatchRequest.java         # leave evaluate-only
    ├── TryMatchResponse.java        # leave evaluate-only
    ├── TryMatchLiveRequest.java     # NEW
    └── TryMatchLiveResponse.java    # NEW

mock-board-ui/src/
├── api/tryMatch.ts                  # MOD — postTryMatchLive + types
├── components/TryMatchPanel.tsx     # MOD — Modal + secondary CTA + live result
└── components/EndpointDrawer.tsx    # MOD — pass formDirty (+ endpointId already)
```

### Pattern 1: Separate live endpoint + server confirm (LIVE-01/02/04)

**What:** Never overload evaluate with a defaultable boolean. Live is a distinct route requiring `confirm: true`.  
**When to use:** Always for Phase 22.  
**Example:**

```http
POST /api/endpoints/try-match/live
Content-Type: application/json

{
  "confirm": true,
  "sample": {
    "method": "GET",
    "path": "/api/pay",
    "query": { "tier": ["vip"] },
    "headers": { "X-Debug": "1" },
    "body": null
  },
  "timeoutMs": 5000
}
```

[CITED: .planning/research/ARCHITECTURE.md Pattern 3]

Reject with 400 when `confirm` is missing/false — prefer explicit check throwing `IllegalArgumentException` (maps via `GlobalExceptionHandler` to ProblemDetail title `Bad Request`) or Bean Validation `@AssertTrue`. Do **not** rely on `@NotNull Boolean` alone (null fails validation but `false` would otherwise pass). [VERIFIED: GlobalExceptionHandler]

### Pattern 2: Loopback RestClient with fixed host + per-call timeout (LIVE-03)

**What:** Build URL only as `http://127.0.0.1:{mockPort}` + sample path/query; set RestClient read timeout from capped `timeoutMs`.  
**When to use:** Every confirmed live send.  
**Example:**

```java
// Source: Spring Framework 7 SimpleClientHttpRequestFactory Javadoc
SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
factory.setConnectTimeout(Duration.ofSeconds(2));
factory.setReadTimeout(Duration.ofMillis(effectiveTimeoutMs)); // ≤ 30_000
RestClient client = RestClient.builder()
        .baseUrl("http://127.0.0.1:" + mockPort)
        .requestFactory(factory)
        .build();
```

[CITED: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/http/client/SimpleClientHttpRequestFactory.html]

On timeout / connection reset (fault modes): catch `ResourceAccessException` (or equivalent), return HTTP 200 admin response with `warnings` + partial fields — do not leave operator with opaque 500. Log row may still flush later (D-08). [ASSUMED: admin response stays 200 with warnings rather than 504 — discretion aligns with ARCHITECTURE “partial diagnostic”]

### Pattern 3: Dirty/create disable without registry hot-patch (LIVE-02)

**What:** Live CTA enabled only when `endpointId` present **and** drawer form not dirty. Evaluate keeps draft-first.  
**When to use:** EndpointDrawer 试匹配 tab.  
**Gap to close:** `EndpointDrawer` already tracks `formDirtyRef` / `setFormDirty(true)` on `onValuesChange`, but **does not pass dirty into `TryMatchPanel` today**. Create-mode already omits `endpointId`. Planner must add a prop (e.g. `formDirty: boolean`) and wire it. [VERIFIED: EndpointDrawer.tsx lines ~394–825, ~1465–1471; TryMatchPanelProps]

### Anti-Patterns to Avoid

- **Live flag on evaluate:** Violates D-01 / Pitfall 1.
- **Browser `fetch('http://localhost:8081/...')`:** Pitfall 9 / D-07.
- **Hot-patch `RouteRegistry` for draft live:** Pitfall 2 / D-06.
- **Special-case snapshot-on for panel live:** Pitfall 10 / D-09.
- **Replace primary CTA / title:** Pitfall 11 / D-11.
- **Hard-require sync `requestLogId`:** Writer is async (`flush-interval-ms` default 500); soft only (D-09). [VERIFIED: RequestLogWriter]

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| HTTP client | OkHttp / Apache HC5 explicit dep | Spring `RestClient` | On classpath via starter-web; ITs already use it |
| Confirm dialog | Custom overlay / new npm | Ant Design `Modal` | Stack lock; antd 6.4.5 present |
| Mock dispatch for live | Parallel `MockDispatchCore` | Loopback → `MockDispatchFilter` | Parity for delay/fault/script/log |
| ProblemDetail mapping | Ad-hoc Map errors | `GlobalExceptionHandler` | Existing RFC 7807 path |
| Log wait in ITs | Sleep-once assert | Poll helper like `RequestLogIT.waitForLog` | Async writer race |
| SSRF host allowlist engine | Open redirect parser | Hardcode `127.0.0.1` | Host never from client |

**Key insight:** Live send is an **orchestration** problem (confirm + loopback + UX gate), not a new matching engine.

## Common Pitfalls

### Pitfall 1: Shared evaluate API / CTA for live
**What goes wrong:** Accidental live from scripts; shared-server chaos.  
**Why it happens:** Fastest reuse of `POST /try-match`.  
**How to avoid:** Separate route + server `confirm:true`; primary CTA unchanged.  
**Warning signs:** `execute`/`live` boolean on `TryMatchRequest`.  
[CITED: .planning/research/PITFALLS.md Pitfall 1]

### Pitfall 2: Draft live / registry swap
**What goes wrong:** Team sees unsaved rules; or live ≠ panel preview without warning.  
**How to avoid:** Disable dirty/create; reject draft on live API; label **已保存配置 · mock 面**.  
[CITED: PITFALLS.md Pitfall 2]

### Pitfall 7: Confirm theater / double submit
**What goes wrong:** Two log rows / double fault.  
**How to avoid:** In-flight disable on CTA + Modal OK; server still requires confirm.  
[CITED: PITFALLS.md Pitfall 7]

### Pitfall 9: Browser CORS to mock port
**What goes wrong:** Broken 真发 on shared deploys.  
**How to avoid:** Admin RestClient only; Modal shows resolved loopback target.  
[CITED: PITFALLS.md Pitfall 9]

### Pitfall 10: Snapshot bypass on live
**What goes wrong:** Every 真发 stores bodies when snapshot off.  
**How to avoid:** No second writer; ephemeral body only in live API response preview.  
[CITED: PITFALLS.md Pitfall 10]

### Pitfall A: Async log id race
**What goes wrong:** Live response promises `requestLogId` immediately; flaky UI deep-link.  
**How to avoid:** Treat `requestLogId` as soft/optional (discretion: **P2 stretch** — ship without hard deep-link). ITs poll repository. [VERIFIED: RequestLogWriter async]

### Pitfall B: Timeout shorter than configured delay
**What goes wrong:** Operator sees timeout warning while delay still completes and writes log.  
**How to avoid:** Document in Modal/warnings; D-08 partial diagnostic; IT with short delay under timeout + one over-timeout case. [CITED: ARCHITECTURE Pattern 3 rule 4]

## Code Examples

### Confirm gate (server)

```java
// Recommended shape — align with TryMatchService IllegalArgumentException style
public TryMatchLiveResponse liveSend(TryMatchLiveRequest request) {
    if (!Boolean.TRUE.equals(request.confirm())) {
        throw new IllegalArgumentException("真发需要 confirm=true 确认副作用");
    }
    if (request.draft() != null || "draft".equalsIgnoreCase(nullToEmpty(request.scope()))) {
        throw new IllegalArgumentException("真发仅支持已保存配置，不能使用草稿");
    }
    // … TryMatchLiveSender.send(request.sample(), request.timeoutMs())
}
```

[ASSUMED: exact Chinese detail strings — discretion] [VERIFIED: GlobalExceptionHandler maps IAE → 400]

### Live DTO sketch (do not pollute evaluate DTOs)

```java
public record TryMatchLiveRequest(
        @NotNull Boolean confirm,
        @Valid @NotNull TryMatchRequest.Sample sample,
        Integer timeoutMs
        // intentionally no draft / no scope=draft
) {}

public record TryMatchLiveResponse(
        int status,
        String contentType,
        String bodyPreview,
        long durationMs,
        UUID requestLogId,          // nullable / soft
        String branchIdHint,        // optional if discoverable from response headers/attrs — else from polled log in IT
        List<String> warnings
) {}
```

[CITED: ARCHITECTURE Pattern 3 contract] [ASSUMED: `branchIdHint` field name — may omit and rely on panel comparing evaluate `branchId` to Call Logs]

### Frontend client

```typescript
// Mirror postTryMatch — path locked
export async function postTryMatchLive(body: TryMatchLiveRequestBody): Promise<TryMatchLiveResponse> {
  const res = await fetch('/api/endpoints/try-match/live', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  // reuse TryMatchApiError / ProblemDetail parse
  ...
}
```

[VERIFIED: tryMatch.ts postTryMatch pattern]

### Modal side-effect copy (discretion recommendation)

| UI element | Recommended Chinese (discretion) |
|------------|----------------------------------|
| Secondary button | `真发到 Mock 面` |
| Modal title | `确认真发到 Mock 面` |
| Modal body bullets | `将写入调用日志` · `可能触发延迟 / 超时 / RST / 畸形故障` · `将执行模板或脚本` |
| Target line | `目标：127.0.0.1:{mockPort} · {METHOD} {path}` |
| Dirty tooltip | `表单有未保存更改；真发只会打到已保存配置，请先保存` |
| Live result label | `已保存配置 · mock 面` |

### Discretion defaults (planner may adopt)

| Item | Recommendation | Confidence |
|------|----------------|------------|
| `timeoutMs` default | **5000** | [CITED: ARCHITECTURE `mock.try-match.live-timeout-ms`] |
| Server hard cap | **30000** | [VERIFIED: CONTEXT D-08] |
| Body preview truncate | **8192** UTF-8 chars (response echo only) | [ASSUMED] |
| Soft `requestLogId` deep-link | **Defer to P2** (return null/`warnings` only in v2.3) | [ASSUMED: aligns Deferred Ideas] |
| ProblemDetail title | Keep `Bad Request`; distinctive `detail` strings | [VERIFIED: GlobalExceptionHandler pattern] |
| Expose mock port to UI | Optional tiny admin config endpoint **or** hardcode display from known default + document; simplest: include `mockTarget` string in live Modal from a new lightweight field on an existing admin bootstrap **or** pass `mockPort` from a `GET` already available — **prefer**: show `127.0.0.1` + port returned in live API error/ready metadata; for Modal **before** call, either (a) add `mockPort` to an existing settings/health payload if present, or (b) show `127.0.0.1` + “服务 mock.port（默认 8081）” without fetching | [ASSUMED: no existing SPA mock.port API found in this research — planner should grep `mock.port` exposure; if none, static copy “本服务 mock 面（loopback）” + method/path is acceptable for Modal] |

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Phase 18 evaluate-only only | Evaluate + confirmed live secondary | v2.3 Phase 22 | Intentional side effects under gate |
| Honest incomplete log seed | Snapshot opt-in (Phase 20) | 2026-08 | Live logs may carry snapshot when enabled — same policy |
| Near-miss panel (Phase 21) | Unchanged by live | 2026-08 | Live does not compute nearMisses |

**Deprecated/outdated:**
- Overloading evaluate with `live`/`execute` flags — rejected for this milestone.
- Browser-direct mock-port send — rejected.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Admin live API returns 200 with `warnings` on loopback timeout rather than 504 | Pattern 2 | Planner may choose 504 ProblemDetail — either OK if documented |
| A2 | Body preview truncate = 8192 chars | Discretion | Too small/large preview UX |
| A3 | Soft `requestLogId` deep-link deferred (P2) | Discretion | If product wants link in v2.3, add post-response poll |
| A4 | Modal can ship without live-fetched `mock.port` if copy states loopback mock plane | Discretion | Operators on non-8081 need clearer port — prefer returning `mockTarget` from a tiny config or from live response for next open |
| A5 | `branchId` correlation in panel uses evaluate result + Call Logs / live warnings rather than a mandatory live response `branchId` field | LIVE-03 | If filter does not echo branch id in HTTP headers, IT should assert via polled `RequestLog.branchId` |

**If wrong:** Discuss-phase already locked transport/confirm; only discretion rows need human confirm if planner disagrees.

## Open Questions (RESOLVED)

1. **How does the Modal show exact `mock.port` before the first live call?** — **RESOLVED**
   - **Answer (UI-SPEC / D-11):** Modal uses **static copy** — `目标：本服务 mock 面（127.0.0.1 / mock.port，默认 8081）· {METHOD} {path}`. No SPA fetch to discover port; no new admin config endpoint required for v2.3.
   - What we knew: `mock.port` is server config (default 8081); SPA has no verified public config endpoint.
   - Optional later: `mockTarget` on live **response** for subsequent display — not required to unblock Modal.

2. **Should live response include `branchId` directly?** — **RESOLVED**
   - **Answer (plans 22-02 / D-10):** Parity via **polled `RequestLog.branchId`** after confirmed live — do **not** invent mock-plane response headers for branch id. Panel shows live result beside evaluate `branchId` for operator check; IT asserts evaluate `branchId` ≡ live-polled log `branchId` ≡ mock-port hit.
   - What we knew: `RequestLog.branchId` is set in finalizeLog; evaluate returns `branchId`; filter attrs are request-scoped today.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Maven compile/test | ✓ | 21.0.9 (Zulu) | Set `JAVA_HOME=E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9` |
| Maven | Backend tests | ✓ | 3.9.3 | — |
| Node / npm | Vitest | ✓ | Node v24.5.0 | Use frontend-maven Node 22.12 for package builds |
| antd | Modal UI | ✓ | 6.4.5 | — |
| Docker/Testcontainers | Not required for live H2 RANDOM_PORT tests | — | — | Prefer surefire `TryMatchApiTest` style |
| External mock host | — | N/A | — | Loopback only |

**Missing dependencies with no fallback:** none for this phase.

**Missing dependencies with fallback:** none.

Step 2.6 note: phase is code/config-only against existing dual-connector; no new external services.

## Validation Architecture

> `workflow.nyquist_validation` is **true** in `.planning/config.json` — section required. [VERIFIED: .planning/config.json]

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter via `spring-boot-starter-test` (surefire `*Test`); failsafe `*IT`; Vitest ^4.1.9 + RTL |
| Config file | `pom.xml` (surefire/failsafe); `mock-board-ui/package.json` `"test": "vitest run"` |
| Quick run command | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q "-Dtest=TryMatchApiTest,TryMatchServiceTest,TryMatchLiveSenderTest" test` && `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` |
| Full suite command | `$env:JAVA_HOME=...; mvn -q test` && `cd mock-board-ui && npm test` (Playwright optional) |

Note: Existing try-match HTTP contracts live in **`TryMatchApiTest`** (surefire + `@SpringBootTest(RANDOM_PORT)` + RestClient), not MockMvc and not failsafe. Prefer extending that pattern for live (D-13 “MockMvc/failsafe” = spirit of HTTP IT; RestClient RANDOM_PORT is the project’s Boot 4 idiom). [VERIFIED: TryMatchApiTest javadoc]

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| LIVE-01 | Secondary Modal lists side effects; evaluate primary CTA unchanged | Vitest | `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` | ⚠️ extend `TryMatchPanel.test.tsx` |
| LIVE-01 | Modal OK calls live API only after confirm | Vitest | same | ❌ Wave 0 |
| LIVE-02 | `confirm` missing/false → 400 ProblemDetail | HTTP IT (surefire) | `mvn -q -Dtest=TryMatchApiTest#… test` or new `TryMatchLiveApiTest` | ❌ Wave 0 |
| LIVE-02 | Dirty / missing `endpointId` disables live CTA | Vitest | TryMatchPanel + **required** EndpointDrawer.test.tsx formDirty wiring | ❌ Wave 0 / enable 22-04 |
| LIVE-02 | Live API rejects draft payload / scope=draft → 400 ProblemDetail | HTTP IT | scoped surefire `TryMatchApiTest` (stub 22-00; enable 22-02) | ❌ Wave 0 |
| LIVE-03 | Confirmed live → `request_log` row (+ cheap delay/fault IT) | HTTP IT | RestClient admin live + poll repository | ❌ Wave 0 |
| LIVE-03 | After save: evaluate `branchId` ≡ live log `branchId` ≡ mock-port hit | HTTP IT | extend parity pattern in `TryMatchApiTest.dryRunBranchId_matchesMockPlaneHit` | ⚠️ pattern exists for evaluate↔mock only |
| LIVE-03 | Loopback host fixed — no client URL open | Unit | `TryMatchLiveSenderTest` asserts base URL host | ❌ Wave 0 |
| LIVE-04 | Evaluate still zero new logs | HTTP IT regression | existing `tryMatch_doesNotWriteRequestLog` must remain green | ✅ `TryMatchApiTest` |
| LIVE-04 | Evaluate never touches DelayScheduler / filter | Unit/IT | `TryMatchServiceTest` + count assert | ✅ mostly; keep untouched |

### Sampling Rate

- **Per task commit:** scoped surefire for touched `*Test` + Vitest `TryMatchPanel.test.tsx` if UI touched (`--maxWorkers=1 --pool=threads`)
- **Per wave merge:** quick run command above
- **Phase gate:** Full backend `mvn test` green for try-match/live classes + Vitest panel file; optional Playwright only if cheap

### Wave 0 Gaps

- [ ] `TryMatchLiveApiTest` or new methods on `TryMatchApiTest` — confirm 400, draft/scope 400, live log write, cheap delay/fault, evaluate dry regression, parity branchId
- [ ] `TryMatchLiveSenderTest` — confirm, mandatory draft/scope reject, timeout cap, loopback host fixed, preview truncate
- [ ] `TryMatchPanel.test.tsx` cases — Modal copy, dirty disable, in-flight guard, evaluate CTA/title unchanged, no live fetch until Modal OK
- [ ] `EndpointDrawer.test.tsx` formDirty prop / live disable wiring (D-05) — required, not panel-only escape
- [ ] Optional stub `@Disabled` / `describe.skip` skeleton if plans use Wave 0 TDD like Phase 21 — not mandatory if first plan implements tests with feature

*(Framework install: none — reuse existing)*

## Security Domain

> `security_enforcement` enabled; ASVS level 1 in `.planning/config.json`. [VERIFIED: config.json]

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no (v1 LAN admin assumption unchanged) | — |
| V3 Session Management | no | — |
| V4 Access Control | partial | Live is admin-plane only; still no auth layer in v1 — document shared-server risk of confirmed side effects |
| V5 Input Validation | yes | `confirm` boolean gate; reject draft; sample method/path validation; `timeoutMs` clamp; never accept client host/URL |
| V6 Cryptography | no | — |
| V7 Error Handling | yes | ProblemDetail via `GlobalExceptionHandler`; `server.error.include-stacktrace=never` [VERIFIED: application.yml] |

### Known Threat Patterns for live send

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Accidental/scripted live without confirm | Elevation / Tampering | Separate endpoint + `confirm:true` required |
| SSRF via client-supplied URL/host | Information Disclosure / Spoofing | Hardcode `127.0.0.1`; port from server config only |
| Draft registry poisoning | Tampering | Reject draft; no RouteRegistry hot-patch |
| Secret persistence via live | Information Disclosure | Same snapshot opt-in as external traffic (Pitfall 10) |
| Double-submit fault DoS | Denial of Service | UI in-flight guard; timeout cap ≤30s; existing delay pool limits |
| Stack trace leak on timeout | Information Disclosure | ProblemDetail / warnings without stack |

## Sources

### Primary (HIGH confidence)

- In-repo: `TryMatchController`, `TryMatchService`, `TryMatchRequest`/`Response`, `TryMatchApiTest`, `MockDispatchFilter`, `MockDispatchFilterConfig`, `DualConnectorConfig`, `GlobalExceptionHandler`, `RequestLogWriter`, `application.yml`, `TryMatchPanel.tsx`, `tryMatch.ts`, `EndpointDrawer.tsx`
- `.planning/phases/22-confirmed-live-send/22-CONTEXT.md` (D-01..D-13)
- `.planning/REQUIREMENTS.md` LIVE-01..04; `.planning/ROADMAP.md` Phase 22
- `.planning/research/ARCHITECTURE.md` Pattern 3; `.planning/research/PITFALLS.md` 1/2/7/9/10/11; `.planning/research/STACK.md`
- `.planning/milestones/v2.2-phases/18-try-match-dry-run/18-CONTEXT.md` evaluate contract
- `.cursor/rules/automated-testing.mdc`
- Spring Framework 7 `SimpleClientHttpRequestFactory` Javadoc (timeouts)

### Secondary (MEDIUM confidence)

- Milestone STACK / ARCHITECTURE opinionated contract sketches (already locked by Phase 22 CONTEXT)
- WireMock “Test mapping” UX precedent cited in STACK (inspiration only — not embedded)

### Tertiary (LOW confidence)

- Exact Modal Chinese microcopy (discretion)
- Whether soft log deep-link ships in-phase (deferred preference)

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — zero new deps; RestClient + antd Modal verified in-repo
- Architecture: **HIGH** — Pattern 3 locked; seams read; dirty prop gap identified
- Pitfalls: **HIGH** — mapped 1:1 from PITFALLS + async log race

**Research date:** 2026-08-05  
**Valid until:** 2026-09-04 (30 days — stable in-app feature; no fast-moving deps)
