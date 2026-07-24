# Phase 2: 端到端最小骨架 (end-to-end-skeleton) - Research

**Researched:** 2026-06-22
**Domain:** Spring Boot 4.1 embedded-Tomcat dual-plane HTTP dispatch + lock-free in-memory routing snapshot + React 19/AntD admin SPA
**Confidence:** HIGH (catch-all/port-isolation, snapshot pattern, AntD all grounded in Spring docs, prior research, and the existing Phase-1 codebase; one MEDIUM item flagged: per-connector servlet isolation in embedded Tomcat)

## Summary

Phase 2 wires the project's spine: a **catch-all dispatcher** on the reserved second Tomcat connector (`mock.port`, default 8081) that matches inbound `method + path` against an **immutable `RoutingTable` published through an `AtomicReference`**, returning a user-configured static body; plus the admin CRUD (create/list) and a minimal AntD single-page UI so "save → instantly callable, no restart" (LIVE-01) holds within one instance. All four locked architectural pillars already exist in skeleton form from Phase 1: the dual connector (`config.DualConnectorConfig`), the JSON-column aggregate (`MockEndpoint`/`MockConfig`), the storage seam (`MockEndpointRepository` with `findByEnabledTrue`), and the admin controller (`MockEndpointController`). Phase 2 fills them in.

The single highest-risk unknown — how to make a dispatcher reachable **only** on `mock.port` and never let the admin DispatcherServlet/RouterFunction swallow it (Pitfall 1 / Anti-Pattern 1) — resolves cleanly: in embedded Tomcat **all connectors share one ServletContext / DispatcherServlet / filter chain**, so per-port isolation is achieved with a single high-precedence `OncePerRequestFilter` mapped to `/*` that branches on `request.getLocalPort()`. On the mock port it runs the engine and terminates the chain (never forwarding to admin); on the admin port it is a pure pass-through. This is verified by Spring's filter docs plus multiple embedded-Tomcat multi-connector solutions, and it structurally defeats the catch-all-hijack pitfall: a mock created at `/api/endpoints` only ever resolves on `mock.port` and physically cannot reach the real admin API on `server.port`.

The live-reload core is the architecture's Pattern 2: a `RouteRegistry` holding `AtomicReference<RoutingTable>`, rebuilt-then-atomically-published on admin create (synchronous, in the write request, so the next mock request is guaranteed to see it). Dispatch reads `ref.get()` lock-free. Phase 2 deliberately keeps the table a simple `Map<method+normalizedPath, Route>` (D-10/D-11) and defers multi-dimensional matching, priority, configurable fallback, and cross-instance sync (Phase 3).

**Primary recommendation:** Implement the catch-all as one `OncePerRequestFilter` (registered via `FilterRegistrationBean`, highest precedence, `/*`) keyed on `getLocalPort()`; back it with an immutable `RoutingTable` in an `AtomicReference` owned by a `RouteRegistry` that rebuilds synchronously after each admin create; extend `MockConfig` with `body` + `contentType`; add `antd` 6.4.5 to the existing Vite/React-19 UI for a Table + Modal-Form + client-side search single page; use native `fetch` (defer TanStack Query/axios). Test the mock plane with the Phase-1 dual-port `RestClient` harness.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Create endpoint (form submit) | Browser / Client (React SPA) | API / Backend | AntD Form captures input; admin API validates + persists (EP-01) |
| Browse + search endpoint list | Browser / Client (React SPA) | API / Backend | Search is **front-end filtering** over the fetched list (D-06, EP-04); API only supplies `GET /api/endpoints` |
| Persist mock config | API / Backend → Database | — | `MockEndpointService` → `MockEndpointRepository` (JPA seam); JSON column carries body/contentType |
| Catch-all dispatch + static response | API / Backend (mock plane) | — | `OncePerRequestFilter` on `mock.port` → `RouteRegistry` → write body (RESP-04) |
| Live routing snapshot (no-restart reload) | API / Backend (engine core) | — | In-memory `AtomicReference<RoutingTable>`, rebuilt on save (LIVE-01) |
| Control/dispatch plane isolation | API / Backend (servlet/connector layer) | — | `getLocalPort()` branch — admin unreachable on mock port (Success Criterion 3) |
| Uniqueness conflict handling | API / Backend | Database | `UNIQUE(method,path)` + `DataIntegrityViolationException` → 409 ProblemDetail (D-12) |

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**静态响应配置粒度**
- **D-01:** Phase 2 静态响应让用户配置 **响应体 + Content-Type**(以满足 RESP-04 的 JSON/text/XML/HTML 区分);**HTTP 状态码固定 200**。RESP-02(状态码)与 RESP-03(响应 header)留 Phase 4。
- **D-02:** 这些字段进入 `MockConfig`(JSON 列,见 Phase 1 D-01),后续阶段追加状态码/header/多分支字段属无痛演进,无需提前拉入。

**未命中分发响应(Phase 2 占位)**
- **D-03:** Mock 面未命中时返回**固定 404 + 简洁 JSON**(含 `method`、`path` 提示,例如 `{"error":"no mock matched","method":"GET","path":"/foo"}`)。**刻意不复用管理面的 ProblemDetail**——Mock 分发面是数据模拟面,响应应像被模拟的真实接口,不套用管理 API 的 RFC 7807 契约。
- **D-04:** Phase 3 的 MATCH-07 会把此固定 404 替换为**可配置兜底响应**;Phase 2 的固定 404 是临时占位,不写死成对外契约。

**管理 UI 范围与技术取向**
- **D-05:** 引入 **Ant Design** 作为组件库(架构研究已选型)。表单/表格/搜索框开箱即用,后续匹配条件编辑器、多分支管理、日志表格等 UI 阶段持续受益。Phase 1 已是 Vite + React 19 + TS 骨架,本阶段在其上加 AntD。
- **D-06:** **单页**布局:接口列表(AntD Table)+ 新建表单/弹窗(AntD Form/Modal)。**搜索走前端过滤**(EP-04;Phase 2 数据量小,即时筛选体验最佳,无需后端 query 参数)。
- **D-07:** 响应体编辑用**普通 textarea**(AntD `Input.TextArea`)。Monaco 高亮编辑器留 Phase 5(DYN 模板),Phase 2 不引入。

**即时生效实现深度**
- **D-08:** Phase 2 即建**不可变 `RoutingTable` + `AtomicReference<RoutingTable>`** 骨架(架构 Pattern 2 脊柱)。保存(新建)成功后,由管理面**触发重建整张快照**并原子发布;Mock 面 dispatch 走**无锁读** `routingRef.get()`。Phase 3 直接在该快照之上叠加多维匹配/优先级,不返工 dispatch 读路径。
- **D-09:** **跨实例**变更感知(version poll / LISTEN-NOTIFY,LIVE-02)**不在 Phase 2**;本阶段单实例内"写后重建快照"即可满足 LIVE-01。快照重建在写路径同步完成,读路径永不阻塞。

**分发匹配语义(Phase 2)**
- **D-10:** catch-all 仅做**精确 method + 精确 path** 匹配;**忽略 query string**(query 匹配 MATCH-03 在 Phase 3)。
- **D-11:** path **归一化**:强制前导 `/`、**忽略尾部 `/`**、**大小写敏感**。归一化规则同时应用于「存储入库的 path」与「dispatch 入站请求的 path」,确保两端一致。

**唯一约束与冲突**
- **D-12:** **保留 Phase 1 的 `UNIQUE(method, path)`**:Phase 2 一个 method+path 对应一条 mock。重复创建返回明确的 **409 冲突**(管理面,ProblemDetail)。Phase 3 引入多维匹配 + 显式优先级时,再放开为"同 method+path 多候选 + 优先级裁决"。

### Claude's Discretion
- catch-all 的具体落地形态(Servlet `Filter` vs `RouterFunction` vs 专用 `DispatcherServlet`,挂到 `mock.port` 连接器的具体绑定方式)、`RoutingTable` 的内部索引结构(Phase 2 可简单 Map<method+path, branch>)、快照重建的触发线路(Service 事件 / `ApplicationEventPublisher` / 直接调用)、404 JSON 的精确字段集、AntD 主题/版本与按需加载、前端搜索的匹配字段(method/path/描述)等技术细节,由 research/planning 决定,遵循上述决策约束。

### Deferred Ideas (OUT OF SCOPE)
- **可配置兜底响应**(替换 D-03 的固定 404)——Phase 3,MATCH-07。
- **多维匹配 + 路径参数/正则 + 优先级**,以及随之放开 `UNIQUE(method,path)`——Phase 3,MATCH-01..06。
- **响应状态码 / header 配置、多响应分支、接口编辑/删除**——Phase 4,EP-02/03、RESP-01/02/03。
- **Monaco 高亮编辑器、模板/Faker**——Phase 5,DYN-01/02。
- **跨实例配置同步(version poll / LISTEN-NOTIFY)与并发安全切换**——Phase 3,LIVE-02(Phase 2 已用 AtomicReference 打好单实例基础)。
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| EP-01 | 用户可通过 UI 新建 Mock 接口(指定 HTTP method + path) | AntD `Form` in `Modal` (Code Examples §UI); `POST /api/endpoints` already exists in `MockEndpointController` — extend DTO with body/contentType + path normalization (D-11) |
| EP-04 | 用户可在列表中浏览并搜索所有 Mock 接口 | AntD `Table` driven by `GET /api/endpoints`; **client-side** `Input.Search`-filtered dataSource (D-06) — no backend query params |
| RESP-04 | 可配置静态响应体(JSON / text / XML / HTML) | Extend `MockConfig` record with `body`+`contentType`; dispatcher writes body with the configured `Content-Type`, status fixed 200 (D-01) |
| LIVE-01 | 保存配置后立即生效,无需重启 | `RouteRegistry.rebuild()` runs synchronously after `repository.save()`; `AtomicReference.set(newTable)` so the next mock-plane request sees it (Pattern 2, D-08) |
</phase_requirements>

## Project Constraints (from CLAUDE.md)

`./CLAUDE.md` is GSD-generated and largely mirrors PROJECT.md / STACK.md. Actionable directives extracted:

- **Stack is fixed:** JDK 21 + Spring Boot 4.1.0, Spring **MVC (servlet, not WebFlux)** with `spring.threads.virtual.enabled=true`, Spring Data JPA storage seam, **Jackson 3** (`tools.jackson.*` — never assume `com.fasterxml.jackson` defaults), Bean Validation, H2 `MODE=PostgreSQL` → PostgreSQL via Flyway. (Constraints / Technology Stack sections)
- **Self-built engine** — do NOT embed WireMock/MockServer as a library (borrow the matching/priority *model* only).
- **Frontend:** Vite 8 + React 19 + TS; AntD 6.x is the chosen component library; Monaco/TanStack/RHF are listed for *later* UI phases, not mandated for Phase 2.
- **What NOT to use:** Nashorn, JavaFaker, Spring Boot 3.x, Jackson 2.x APIs, JUnit 4, Undertow, H2 default (non-PostgreSQL) mode, GraalJS JSR-223 path, CRA/Webpack.
- **GSD Workflow Enforcement:** repo edits should flow through a GSD command (`/gsd-execute-phase` etc.) — relevant to the executor, not this research.
- No project skills directory exists (`.claude/skills/`, `.agents/skills/` etc. absent — confirmed via glob).

These carry the same authority as locked decisions; no recommendation below contradicts them.

## Standard Stack

### Core (backend — already present from Phase 1, no new Maven deps for Phase 2)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Spring Boot (`spring-boot-starter-web`) | 4.1.0 (pom parent) | Embedded Tomcat, MVC, `FilterRegistrationBean`, `@RestController` | Already the project baseline; servlet filter is the verified port-isolation seam |
| Spring Data JPA (`spring-boot-starter-data-jpa`) | BOM-managed (Hibernate 7.1) | `MockEndpointRepository`; `findByEnabledTrue()` builds the snapshot | Storage seam already in place |
| Bean Validation (`spring-boot-starter-validation`) | BOM-managed | `@Valid` on create DTO (method/path/body/contentType) | Already used by `CreateMockEndpointRequest` |
| Jackson 3 | BOM default | Serialize the 404 JSON + DTOs | Boot 4 default; do not mix Jackson 2 |

**No new backend dependencies are required for Phase 2.** Everything (filter API, AtomicReference, repository) is JDK/Spring core already on the classpath. [VERIFIED: pom.xml + JDK]

### Core (frontend — one new dependency)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Ant Design (`antd`) | 6.4.5 | `Table`, `Form`, `Modal`, `Input.TextArea`, `Select`, `Input.Search`, `App`/`ConfigProvider`, `message` | Locked by D-05; data-dense admin components out-of-the-box [CITED: ant.design; npm `antd@6.4.5`] |
| `@ant-design/icons` | latest (peer of antd 6) | `SearchOutlined` etc. used by AntD search examples | Companion icon package for AntD [ASSUMED — confirm exact version at install] |

### Supporting (optional — recommend DEFERRING for Phase 2 minimal)
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| native `fetch` | built-in | Call `GET`/`POST /api/endpoints` | **Recommended for Phase 2** — zero deps; refetch list after create satisfies LIVE-01 UX |
| TanStack Query (`@tanstack/react-query`) | 5.101.0 | Server-state cache + invalidate-on-save | Defer to Phase 3+ when the form/branch surface grows; native fetch is sufficient now (STACK.md marks axios MEDIUM, fetch an acceptable substitute) |
| axios (`axios`) | 1.x | HTTP client | Defer — native fetch covers Phase 2 |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `OncePerRequestFilter` keyed on `getLocalPort()` | Dedicated Tomcat `Service`/`Engine`/`Context` + own `DispatcherServlet` per connector | True per-port servlet isolation, but Boot's `addAdditionalConnectors` attaches connectors to the *same* Service/Context — a separate Service needs low-level embedding Boot doesn't expose; massive over-engineering for Phase 2. **Not recommended.** |
| `OncePerRequestFilter` | Catch-all `@RequestMapping("/**")` controller or `RouterFunction` | Both run *inside* the shared DispatcherServlet, cannot be port-scoped, and compete with admin mappings via `AntPatternComparator` — this is **Anti-Pattern 1**. Rejected. |
| native `fetch` | TanStack Query + axios | More deps + a legitimacy gate (both flagged SUS-recency) for marginal Phase-2 benefit. Defer. |
| Full-table rebuild on save | Incremental insert into a copy-on-write map | Phase 2 stub counts are tiny; full rebuild from `findByEnabledTrue()` is simpler and negligible cost (Pattern 2 trade-off note). |

**Installation:**
```bash
# Frontend only — backend needs no new deps
cd mock-board-ui
npm install antd @ant-design/icons
```

**Version verification (run 2026-06-22):**
- `npm view antd version` → **6.4.5** (published 2026-06-22; weekly downloads ~3.23M; repo github.com/ant-design/ant-design). [VERIFIED: npm registry]
- `npm view @tanstack/react-query version` → **5.101.0** (only if adopted; deferred). [VERIFIED: npm registry]
- `npm view axios version` → 1.x line (deferred). 
- Existing UI: React **19.2.6**, Vite **8.0.12**, TypeScript **~6.0.2**, Node engine pinned **v22.12.0** in `frontend-maven-plugin` — AntD 6 requires React ≥18, satisfied. [VERIFIED: package.json / pom.xml]

## Package Legitimacy Audit

> Ran `gsd-tools query package-legitimacy check --ecosystem npm antd @tanstack/react-query axios` (2026-06-22).

| Package | Registry | Age (latest publish) | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|----------------------|-----------|-------------|---------|-------------|
| `antd` | npm | latest 2026-06-22 (routine patch) | ~3.23M/wk | github.com/ant-design/ant-design | **SUS** (`too-new`) | **Keep — recency false-positive.** Planner adds `checkpoint:human-verify` before install (D-05 locks AntD). |
| `@tanstack/react-query` | npm | latest 2026-06-02 | ~58.3M/wk | github.com/TanStack/query | **SUS** (`too-new`) | Not installed in Phase 2 (deferred). If adopted later → `checkpoint:human-verify`. |
| `axios` | npm | latest 2026-06-14 | ~125M/wk | github.com/axios/axios | **SUS** (`too-new`) | Not installed in Phase 2 (deferred). |

**Packages removed due to [SLOP]:** none.
**Packages flagged [SUS]:** `antd`, `@tanstack/react-query`, `axios` — **all are `too-new` false positives**: the seam flags the *latest patch release date*, but each has multi-million weekly downloads, an official GitHub repo, no `postinstall`, and is not deprecated. These are canonical, long-lived packages. The planner should still gate the **`antd` install** behind one `checkpoint:human-verify` task per the SUS protocol; the verification is expected to be a quick confirmation given the signals. `@ant-design/icons` was not in the batch — planner should run the same check at planning time.

## Architecture Patterns

### System Architecture Diagram

```
                         ADMIN PLANE (server.port = 8080)            MOCK PLANE (mock.port = 8081)
                         ──────────────────────────────             ──────────────────────────────
[Browser: React 19 + AntD SPA]                                      [Any HTTP client / app under test]
   │  GET /api/endpoints  ┐                                            │  ANY  method + path
   │  POST /api/endpoints │ (same-origin in prod jar; Vite proxy dev)  │
   ▼                      ▼                                            ▼
┌──────────────────────────────────────────────────────────────────────────────────────────────┐
│  Embedded Tomcat — ONE ServletContext, ONE filter chain, ONE DispatcherServlet (shared)        │
│                                                                                                │
│   ┌─────────────────────────────────────────────────────────────────────────────────────┐    │
│   │  MockDispatchFilter  (OncePerRequestFilter, /*, HIGHEST_PRECEDENCE)                    │    │
│   │     if request.getLocalPort() == mockPort:                                            │    │
│   │         path = PathNormalizer.normalize(request.getRequestURI())                      │    │
│   │         Route r = routeRegistry.current().match(method, path)   ← AtomicReference.get │    │
│   │         hit  → 200 + Content-Type + body   |   miss → 404 JSON {error,method,path}    │    │
│   │         RETURN (never chain.doFilter — admin unreachable on mock port)                │    │
│   │     else (admin port):  chain.doFilter(...)  → pass through                           │    │
│   └─────────────────────────────────────────────────────────────────────────────────────┘    │
│        │ admin port falls through to ↓                              ▲ reads snapshot           │
│   ┌───────────────────────────┐        ┌─────────────────────────────────────────────────┐    │
│   │ DispatcherServlet          │        │ RouteRegistry                                    │   │
│   │  MockEndpointController     │        │   AtomicReference<RoutingTable> (immutable)      │   │
│   │  GET list / GET id / POST   │        │   match(method, normalizedPath) → Route|null     │   │
│   │  GlobalExceptionHandler     │        └─────────────────────────────────────────────────┘    │
│   │   (ProblemDetail; 409 dup)  │                         ▲ rebuild() + set(newTable)            │
│   └──────────────┬──────────────┘                         │ (synchronous, on create)            │
│                  ▼ MockEndpointService.create()           │                                     │
│           normalize path → repo.save() ───────────────────┘ (then findByEnabledTrue → new table)│
│                  │                                                                              │
│                  ▼                                                                              │
│            MockEndpointRepository (JPA seam)                                                    │
└──────────────────┼─────────────────────────────────────────────────────────────────────────────┘
                   ▼
        H2 (file, MODE=PostgreSQL)  ──── later ────►  PostgreSQL    (mock_endpoint: method,path,config{body,contentType},…)
```

A reader can trace the core loop: **POST create → normalize → persist → rebuild snapshot → publish** (left), then **inbound request on 8081 → filter → `ref.get()` → match → write body** (right). The two planes meet only at the in-memory snapshot.

### Recommended Project Structure
```
src/main/java/com/mockboard/
├── config/
│   └── DualConnectorConfig.java         # EXISTS (Phase 1) — reserves mock.port connector
├── admin/
│   ├── MockEndpointController.java      # EXISTS — extend POST to call service + normalize
│   ├── MockEndpointService.java         # NEW — create(): normalize→save→registry.rebuild()
│   ├── GlobalExceptionHandler.java      # EXISTS — add DataIntegrityViolation → 409 (D-12)
│   └── dto/                             # EXISTS — extend Create/Response DTOs (body,contentType)
├── domain/
│   ├── MockEndpoint.java                # EXISTS — unchanged (config column carries new fields)
│   └── MockConfig.java                  # EXISTS — extend record: + body + contentType (D-01)
├── repository/
│   └── MockEndpointRepository.java      # EXISTS — findByEnabledTrue() reused for snapshot
├── engine/
│   └── routing/
│       ├── RoutingTable.java            # NEW — immutable Map<RouteKey,Route>; match()
│       ├── Route.java                   # NEW — body, contentType (status fixed 200 Phase 2)
│       ├── RouteRegistry.java           # NEW — AtomicReference<RoutingTable> + rebuild()
│       └── PathNormalizer.java          # NEW — D-11 leading '/', strip trailing '/', case-sensitive
└── dispatch/
    └── MockDispatchFilter.java          # NEW — OncePerRequestFilter on /*, getLocalPort() branch
                                         #        + FilterRegistrationBean (or @Component+order)
mock-board-ui/src/
├── main.tsx                             # EXISTS — wrap <ConfigProvider><App>…</App>
├── api/endpoints.ts                     # NEW — fetch GET/POST /api/endpoints
└── components/
    ├── EndpointTable.tsx                # NEW — AntD Table + client-side search (EP-04)
    └── CreateEndpointModal.tsx          # NEW — AntD Form-in-Modal (EP-01)
```

### Pattern 1: Port-Scoped Catch-All via `OncePerRequestFilter`
**What:** A single servlet filter mapped to `/*`, registered at highest precedence, that inspects `request.getLocalPort()`. Mock-port traffic is handled entirely inside the filter (engine match → write response, **no `chain.doFilter`**); admin-port traffic passes straight through.
**When to use:** This IS the dispatch plane for Phase 2 (D-08/D-10) and the structural fix for Pitfall 1 / Anti-Pattern 1.
**Why a filter (not a controller/RouterFunction/servlet):** In embedded Tomcat, additional connectors share one `Context`/`ServletContext`, so URL→servlet mappings can't be port-scoped. Filters run *before* servlet selection and can conditionally short-circuit, making `getLocalPort()` the only clean discriminator. A `/*` servlet would override the DispatcherServlet on *both* ports; a `/**` controller competes with admin mappings non-deterministically.

**Example:**
```java
// Source: pattern verified against docs.spring.io/.../web/webmvc/filters.html
//         + embedded-Tomcat multi-connector solutions (StackOverflow 60177281 / 32893582 / asimio.net)
public class MockDispatchFilter extends OncePerRequestFilter {
    private final int mockPort;
    private final RouteRegistry registry;
    private final ObjectMapper objectMapper;       // Jackson 3 (tools.jackson)

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (req.getLocalPort() != mockPort) {       // admin plane → untouched
            chain.doFilter(req, res);
            return;
        }
        String method = req.getMethod();
        String path = PathNormalizer.normalize(req.getRequestURI()); // ignores query string (D-10)
        Route route = registry.current().match(method, path);        // lock-free ref.get().match
        if (route != null) {
            res.setStatus(200);                                      // status fixed 200 (D-01)
            res.setContentType(route.contentType());
            res.getOutputStream().write(route.body().getBytes(StandardCharsets.UTF_8));
        } else {
            res.setStatus(404);                                      // D-03 fixed placeholder
            res.setContentType("application/json");
            objectMapper.writeValue(res.getOutputStream(),
                Map.of("error", "no mock matched", "method", method, "path", path));
        }
        // NOTE: no chain.doFilter — the mock plane never reaches the admin DispatcherServlet
    }
}

@Bean
FilterRegistrationBean<MockDispatchFilter> mockDispatch(RouteRegistry reg,
        ObjectMapper om, @Value("${mock.port:8081}") int mockPort) {
    var reg2 = new FilterRegistrationBean<>(new MockDispatchFilter(mockPort, reg, om));
    reg2.addUrlPatterns("/*");
    reg2.setOrder(Ordered.HIGHEST_PRECEDENCE);   // run before any other filter
    // Phase 2 responses are synchronous; REQUEST dispatch is enough. Add ERROR to be safe.
    reg2.setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST, DispatcherType.ERROR));
    return reg2;
}
```

### Pattern 2: Immutable Routing Snapshot via `AtomicReference` (D-08)
**What:** `RouteRegistry` owns `AtomicReference<RoutingTable>`. `RoutingTable` is immutable — an `unmodifiableMap`/`Map.copyOf` keyed by `method + " " + normalizedPath`. Read path is `registry.current()` = `ref.get()` (lock-free). Write path rebuilds a brand-new table from `repository.findByEnabledTrue()` and `ref.set(newTable)`.
**When to use:** The live-reload spine (LIVE-01); Phase 3 layers multi-dimensional matching on the same read path without reworking it.
**Initial population:** Build the first snapshot on `ApplicationReadyEvent` (after Flyway + JPA are up) so the seeded endpoint is routable at startup.
**Rebuild trigger (Claude's discretion — recommendation):** **Direct synchronous call** from `MockEndpointService.create()` after `repository.save()`. This guarantees the snapshot is published *before the POST response returns*, so the very next mock request sees it (deterministic LIVE-01). An `ApplicationEventPublisher` + synchronous `@EventListener` (Spring events are synchronous by default — do **not** annotate `@Async`) is an acceptable decoupled alternative; avoid async here or LIVE-01 becomes racy.

```java
// read path — lock-free, never blocks (Pattern 2; ARCHITECTURE.md)
RoutingTable table = routingRef.get();
Route route = table.match(method, path);     // exact method+path (D-10)

// write path — off the read path, atomic publish
public void rebuild() {
    Map<String, Route> idx = repository.findByEnabledTrue().stream().collect(toUnmodifiableMap(
        e -> e.getMethod() + " " + PathNormalizer.normalize(e.getPath()),
        e -> new Route(e.getConfig().body(), e.getConfig().contentType())));
    routingRef.set(new RoutingTable(idx));   // immutable swap — no torn reads (Anti-Pattern 2)
}
```

### Pattern 3: Consistent Path Normalization (D-11)
**What:** One `PathNormalizer.normalize(String)` applied **identically** on the write side (before persist + before the snapshot key) and the read side (inbound request URI). Rules: ensure single leading `/`; strip a trailing `/` **except** when the whole path is `/`; preserve case (case-sensitive). Query string is excluded (use the path, not the query — D-10).
**Why it matters:** If the two sides normalize differently, `/foo` stored vs `/foo/` requested silently misses. A shared utility removes that class of bug and keeps the `UNIQUE(method,path)` semantics aligned with dispatch.

```java
static String normalize(String raw) {
    String p = (raw == null || raw.isBlank()) ? "/" : raw;
    if (!p.startsWith("/")) p = "/" + p;
    if (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
    return p;                                  // case preserved (D-11)
}
```

### Anti-Patterns to Avoid
- **Competing `@RequestMapping("/**")` / `RouterFunction` for mock dispatch (Anti-Pattern 1):** non-deterministic precedence, collides with admin API, cannot be port-scoped. Use the single port-keyed filter (Pattern 1).
- **In-place mutation of the live routing map (Anti-Pattern 2):** torn reads / `ConcurrentModificationException`. Always build a new immutable table and `set()` it.
- **Reusing the admin ProblemDetail on the mock plane (violates D-03):** the mock miss must be the plain `{error,method,path}` 404, written in the filter — never routed through `GlobalExceptionHandler`.
- **`chain.doFilter` on the mock port:** would let mock requests fall through to the admin DispatcherServlet, re-opening the hijack pitfall. The mock branch must terminate the chain.
- **`Thread.sleep` / blocking inside the filter while virtual threads are enabled:** not needed in Phase 2 (no fault delay), but keep the dispatch path non-blocking — fault injection (Phase 6) must stay async (Anti-Pattern 3).
- **Mutating `V1__init.sql` to add a body to the seed:** Flyway checksum breaks. If the seeded `/hello` needs a body, add a **V2** migration (or just handle null body gracefully — see Open Question 1).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Reach a handler only on one port | Custom Tomcat `Valve` / second `Service` | `OncePerRequestFilter` + `getLocalPort()` | Shared context makes per-port servlets impossible without low-level embedding; `getLocalPort()` is a standard, un-spoofable Servlet API value |
| Lock-free config swap | `synchronized`/`ReentrantLock` around a mutable map | `AtomicReference<RoutingTable>` + immutable table | Eliminates torn reads without locking the read path; avoids VT pinning |
| 404 / DTO JSON | Hand-built JSON strings | Jackson 3 `ObjectMapper` (already on classpath) | Correct escaping, charset, content negotiation |
| Duplicate detection | App-level "select then insert" only | DB `UNIQUE(method,path)` + catch `DataIntegrityViolationException` → 409 | Race-free; the index already exists from Phase 1 |
| Admin form + validation + table | Custom React form/table widgets | AntD `Form`/`Modal`/`Table` (D-05) | Out-of-the-box validation, controlled inputs, sorting/filtering |
| Path-param / regex matching | Building it now | Defer to Phase 3 | Phase 2 is exact match only (D-10); pulling in `PathPattern` early invites Anti-Pattern 1 complexity |

**Key insight:** Phase 2's risk is *plumbing*, not the engine. The custom matching engine (the project's deliberate choice) stays a trivial exact-map for now; the hard parts (port isolation, lock-free reload) are solved with stock Servlet + `java.util.concurrent` primitives — do not invent framework machinery for them.

## Common Pitfalls

### Pitfall 1: Catch-all swallows the admin/UI API (path collision)
**What goes wrong:** A user-defined mock at `/api/endpoints` (or `/**`) hijacks the control plane, or admin routes intermittently 404.
**Why it happens:** Mounting mock dispatch on the same plane/precedence as admin and relying on Spring's "most specific wins".
**How to avoid:** Physical plane separation — the filter only *acts* on `mock.port`, passes through on `server.port`, and never forwards mock traffic to the admin servlet. A mock created at `/api/endpoints` resolves *only* on 8081; the real admin API on 8080 is untouched.
**Warning signs:** Admin 404s after saving a broad mock; admin data returned from `mock.port`; the SPA stops loading.
**Verification (Success Criterion 3):** assert `GET /api/endpoints` on `mock.port` returns the **404 JSON** (not the endpoint list), and that a mock at an admin-shaped path does not change `server.port` behavior.

### Pitfall 2: Live reload races / stale snapshot (LIVE-01)
**What goes wrong:** "I saved but it still 404s / returns old config," or `ConcurrentModificationException` under read load during a save.
**Why it happens:** In-place mutation of a shared map, or rebuilding asynchronously so the POST returns before publish.
**How to avoid:** Immutable table + `AtomicReference.set` (Pattern 2); rebuild **synchronously** in the create flow before the POST returns. Single instance only in Phase 2 (cross-instance is D-09/Phase 3).
**Warning signs:** First request after save misses; flaky behavior under concurrent reads+save.
**Verification:** integration test — `POST` create, then **immediately** request it on `mock.port`, assert hit; run a save under sustained mock-plane reads and assert no exception.

### Pitfall 3: Path normalization drift between store and dispatch (D-11)
**What goes wrong:** `/foo` stored, `/foo/` requested → miss; or case mismatch.
**Why it happens:** Two independent normalization code paths.
**How to avoid:** One shared `PathNormalizer` used by both persist and dispatch; case-sensitive; trailing slash stripped (except root); leading slash forced.
**Warning signs:** Mocks "sometimes" hit depending on trailing slash; users add slash hacks (a documented mock-tool smell, Pitfall 6 in PITFALLS.md).
**Verification:** create `/orders`, dispatch `/orders/` → hit; create `/Orders`, dispatch `/orders` → miss (case-sensitive).

### Pitfall 4: JSON column / Jackson-3 round-trip of new `MockConfig` fields
**What goes wrong:** Adding `body`/`contentType` to the `MockConfig` record breaks deserialization of the existing seed (`{"description":...}`) or double-escapes on H2.
**Why it happens:** Records are positional; old JSON lacks the new keys; H2 needs `FORMAT JSON` for string literals (handled by the Flyway `${jsonFormat}` placeholder already).
**How to avoid:** Keep `@JsonIgnoreProperties(ignoreUnknown=true)` (already present); missing keys deserialize to `null` — handle null `body`/`contentType` at dispatch (Open Question 1). Do not touch `V1__init.sql`. Verify the round-trip on the Testcontainers-PG IT (Pitfall 8 in PITFALLS.md — H2-green is not the portability gate).
**Warning signs:** `GET /api/endpoints` 500s after the record change; the seed row fails to map.

### Pitfall 5: Content-Type header injection from user input (security)
**What goes wrong:** A malicious/garbled `contentType` containing CRLF splits the response headers.
**Why it happens:** Writing the user-configured `contentType` straight into `setContentType` without validation.
**How to avoid:** Validate `contentType` against a small allow-list or a strict `type/subtype` pattern at the DTO boundary (Bean Validation); reject control characters/CRLF. See Security Domain.
**Warning signs:** Newlines accepted in the contentType field; odd extra headers in mock responses.

## Runtime State Inventory

> Not a rename/refactor/migration phase — **SKIPPED**. Phase 2 is additive (new code + one record field). No stored strings are being renamed, no OS/service registrations, no env-var renames. The only persisted-shape change is *adding* `body`/`contentType` keys to the JSON config document, which is forward-compatible (Pitfall 4) and needs no data migration (existing seed deserializes with nulls).

## Code Examples

Verified patterns from official sources / Context7.

### AntD Form inside a Modal for creation (EP-01)
```tsx
// Source: ant.design/components/form.md (Context7 /websites/ant_design)
import { useState } from 'react';
import { Button, Form, Input, Modal, Select } from 'antd';

export function CreateEndpointModal({ onCreated }: { onCreated: () => void }) {
  const [form] = Form.useForm();
  const [open, setOpen] = useState(false);

  const onCreate = async (v: { method: string; path: string; contentType: string; body: string }) => {
    const res = await fetch('/api/endpoints', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ method: v.method, path: v.path,
        config: { contentType: v.contentType, body: v.body } }),
    });
    if (res.status === 201) { setOpen(false); form.resetFields(); onCreated(); }
    // else: 409 (duplicate) / 400 (validation) → surface via antd message
  };

  return (
    <>
      <Button type="primary" onClick={() => setOpen(true)}>New Endpoint</Button>
      <Modal open={open} title="Create endpoint" okText="Create"
        okButtonProps={{ autoFocus: true, htmlType: 'submit' }}
        onCancel={() => setOpen(false)} destroyOnHidden
        modalRender={(dom) => (
          <Form layout="vertical" form={form} onFinish={onCreate}
            initialValues={{ method: 'GET', contentType: 'application/json' }} clearOnDestroy>
            {dom}
          </Form>
        )}>
        <Form.Item name="method" label="Method" rules={[{ required: true }]}>
          <Select options={['GET','POST','PUT','DELETE','PATCH'].map(m => ({ value: m, label: m }))} />
        </Form.Item>
        <Form.Item name="path" label="Path" rules={[{ required: true }]}>
          <Input placeholder="/users" />
        </Form.Item>
        <Form.Item name="contentType" label="Content-Type" rules={[{ required: true }]}>
          <Input placeholder="application/json" />
        </Form.Item>
        <Form.Item name="body" label="Response body" rules={[{ required: true }]}>
          <Input.TextArea rows={6} placeholder='{"ok":true}' />
        </Form.Item>
      </Modal>
    </>
  );
}
```

### AntD Table + client-side search (EP-04, D-06)
```tsx
// Source: ant.design/components/table.md (Context7) — client-side filter over fetched data
import { useMemo, useState } from 'react';
import { Input, Table } from 'antd';

type Endpoint = { id: string; method: string; path: string; config: { contentType?: string } };

export function EndpointTable({ data }: { data: Endpoint[] }) {
  const [q, setQ] = useState('');
  const filtered = useMemo(() => {
    const t = q.trim().toLowerCase();
    return t ? data.filter(e =>
      e.method.toLowerCase().includes(t) || e.path.toLowerCase().includes(t)) : data; // EP-04 fields
  }, [data, q]);

  const columns = [
    { title: 'Method', dataIndex: 'method', key: 'method' },
    { title: 'Path', dataIndex: 'path', key: 'path' },
    { title: 'Content-Type', dataIndex: ['config', 'contentType'], key: 'ct' },
  ];
  return (
    <>
      <Input.Search placeholder="Search method / path" allowClear style={{ marginBottom: 12 }}
        onChange={(e) => setQ(e.target.value)} />
      <Table<Endpoint> rowKey="id" columns={columns} dataSource={filtered} />
    </>
  );
}
```

### App shell — ConfigProvider + App (AntD 6 message context)
```tsx
// Source: ant.design/components/config-provider.md (Context7)
// AntD v6: static message/modal/notification need the <App> context — wrap once at the root.
import { App as AntApp, ConfigProvider } from 'antd';
// main.tsx: createRoot(...).render(<ConfigProvider><AntApp><App/></AntApp></ConfigProvider>)
```

### Duplicate → 409 mapping (D-12)
```java
// admin/GlobalExceptionHandler.java — add to the existing @RestControllerAdvice
@ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
ProblemDetail handleDuplicate(DataIntegrityViolationException ex) {
    ProblemDetail d = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
        "An endpoint with this method and path already exists.");
    d.setTitle("Conflict");
    return d;   // admin plane keeps RFC 7807 (contrast with mock-plane D-03)
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `@RequestMapping("/**")` catch-all + Ant ordering | Port-scoped `OncePerRequestFilter` + own deterministic match | n/a (architecture choice) | Defeats admin-hijack pitfall structurally |
| `AntPathMatcher` precedence | `PathPattern` is Spring 6+/Boot 4 default; **not** reused as mock semantics | Spring 6 | Phase 2 uses an exact map, not Spring's matcher |
| `addAdditionalTomcatConnectors` (Boot 3) | `addAdditionalConnectors` (Boot 4) | Boot 4 | Already handled in `DualConnectorConfig` |
| Jackson 2 (`com.fasterxml.jackson`) | Jackson 3 (`tools.jackson.*`) default | Boot 4 | Use the injected `ObjectMapper`; don't assume 2.x APIs |
| AntD v5 | AntD v6 (React ≥18, `<App>` context for static message) | AntD 6.0 | Wrap root in `<App>`; v6.4.5 current |

**Deprecated/outdated:**
- `addAdditionalTomcatConnectors` → renamed `addAdditionalConnectors` (Boot 4, already used).
- Catch-all as Spring handler mapping → replaced by the port-keyed filter.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `@ant-design/icons` is the correct companion icon package and its version pairs with antd 6.4.x | Standard Stack | LOW — widely-used; if search UI avoids icons it isn't even needed. Planner runs legitimacy check at install. |
| A2 | `request.getRequestURI()` (context path empty, root deploy) yields the right dispatch path and is acceptable un-decoded for Phase-2 exact ASCII paths | Pattern 1/3 | MEDIUM — URL-encoded or context-path deploys could shift the matched path. See Open Question 2. |
| A3 | Spring events are synchronous by default, so an `@EventListener` rebuild (if chosen over direct call) still satisfies LIVE-01 | Pattern 2 | LOW — documented Spring behavior; the recommended direct call avoids the question entirely. |
| A4 | `DataIntegrityViolationException` is the exception Spring Data raises on the `UNIQUE(method,path)` violation under both H2 and PG | Code Examples / D-12 | LOW-MEDIUM — standard translation; confirm on the Testcontainers-PG IT. |
| A5 | TanStack Query/axios are safely deferrable; native `fetch` + refetch-after-create meets LIVE-01 UX | Standard Stack | LOW — fetch is universally available; reversible decision. |

**The `antd@6.4.5` / TanStack / axios `too-new` SUS verdicts are recency false positives** (millions of weekly downloads, official repos) — they are not in the `[ASSUMED]` set above because their legitimacy is corroborated by Context7/official docs + registry signals; they are tracked in the Package Legitimacy Audit instead.

## Open Questions (RESOLVED)

1. **Null `body`/`contentType` on the seeded `/hello` endpoint (and any pre-Phase-2 row).**
   - What we know: the Flyway seed config is `{"description":"walking skeleton seed endpoint"}` — no body/contentType. `V1__init.sql` is immutable (checksum).
   - What's unclear: what the mock plane should return when it matches a row with a null body.
   - Recommendation: at dispatch, treat null `body` as empty string and null `contentType` as a safe default (`application/json` or `text/plain`); optionally add a **V2** migration that gives `/hello` a real body. Do not edit V1. (Planner picks one; both are small.)
   - **RESOLVED:** Plan 02-03 (MockDispatchFilter) null-coalesces a null `body` to empty string and a null `contentType` to `application/json` at dispatch; `V1__init.sql` is left untouched (no V2 migration added). Adopted as the recommendation's first option.

2. **Inbound path source + URL-decoding.**
   - What we know: `getRequestURI()` excludes the query string (good for D-10) and includes the context path (empty here); it is not URL-decoded.
   - What's unclear: whether Phase 2 should decode percent-encoded paths before matching.
   - Recommendation: for Phase 2's exact ASCII paths, match on the raw normalized `getRequestURI()`; document that encoded/non-ASCII path matching is a Phase 3 concern. Verify a plain path round-trips in the dual-port test.
   - **RESOLVED:** Plan 02-03 Task 1 matches on the normalized raw `getRequestURI()` (un-decoded) for Phase-2 ASCII paths; encoded/non-ASCII matching is explicitly deferred to Phase 3. Dual-port round-trip verified by `MockDispatchIT` (02-01).

3. **Allowed HTTP methods + path/body validation envelope.**
   - What we know: D-10 is exact method match; the create DTO validates `@NotBlank` method/path today.
   - Recommendation: constrain `method` to a known verb set and add a `contentType` pattern + a `body` size cap at the DTO (Security V5) — see Security Domain. Final allow-list values are planner discretion.
   - **RESOLVED:** Plan 02-04 Task 2 constrains `method` to a verb allow-list, validates `contentType` against `^[\w.+-]+/[\w.+-]+$` (rejects CRLF/control chars), and adds a `@Size` body cap on `CreateMockEndpointRequest` (Security V5 / T-02 threats).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|-------------|-----------|---------|----------|
| JDK 21 toolchain | Backend build/test | ✓ (Phase 1 pinned via maven-toolchains) | 21 | — |
| Maven (Boot 4.1.0 parent) | Backend build | ✓ | wrapper/3.9+ | — |
| Node.js | Frontend build (`npm install antd`, vite build) | ✓ pinned | v22.12.0 (frontend-maven-plugin) + npm 10.9.2 | — |
| Docker/Podman | `*IT` Testcontainers-PG (`mvn verify`) | ⚠ (Phase 1 noted local Podman image pull flaky) | — | Unit `*Test` on H2 run without Docker; PG IT in CI |
| `antd` 6.4.5 (+ `@ant-design/icons`) | UI (D-05) | ✓ on npm | 6.4.5 | none needed (locked) |

**Missing dependencies with no fallback:** none.
**Missing dependencies with fallback:** Docker/Podman — fast feedback uses H2 `*Test`; the Testcontainers-PG `*IT` validates JSON-column portability (Pitfall 8) and may need a stable Docker host / CI (carry-over from Phase 1 STATE.md deferred item).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Backend framework | JUnit Jupiter 6 via `spring-boot-starter-test` (AssertJ + Mockito); RestClient @ `RANDOM_PORT`; Rest Assured 5.5.7 available |
| Backend config files | `pom.xml` surefire (`**/*Test.java`, H2) + failsafe (`**/*IT.java`, Testcontainers-PG, bound to `verify`) |
| Frontend framework | Vitest 4.1.9 + Testing Library (`vitest.config.ts`, `src/test-setup.ts`) |
| E2E framework | Playwright 1.61 (`playwright.config.ts`) — for "create → call → assert" |
| Quick run (backend) | `mvn -q test` (H2 only, no Docker) |
| Quick run (frontend) | `npm test` (in `mock-board-ui`) |
| Full suite | `mvn verify` (adds Testcontainers-PG `*IT`) + `npm test` + Playwright |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| EP-01 | `POST /api/endpoints` creates with body/contentType + normalized path | integration | `mvn -q -Dtest=MockEndpointApiTest test` (extend) | ⚠ extend existing |
| EP-01 | Create flow in UI | e2e | `npx playwright test` | ❌ Wave 0 |
| EP-04 | `GET /api/endpoints` lists | integration | `mvn -q -Dtest=MockEndpointApiTest test` | ✅ (list test exists) |
| EP-04 | Client-side search filters table | component | `npm test` (EndpointTable.test.tsx) | ❌ Wave 0 |
| RESP-04 | Mock-plane request returns configured body + Content-Type | integration | `mvn -q -Dtest=MockDispatchIT test` (dual-port) | ❌ Wave 0 |
| LIVE-01 | Create then immediately hit on mock.port → hit (no restart) | integration | `mvn -q -Dtest=LiveReloadIT test` | ❌ Wave 0 |
| SC-3 | `/api/endpoints` on mock.port → 404 JSON (not admin data); mock can't hijack admin | integration | `mvn -q -Dtest=PlaneIsolationIT test` | ❌ Wave 0 |
| D-03 | Mock miss → `{error,method,path}` 404 JSON | integration | part of `MockDispatchIT` | ❌ Wave 0 |
| D-11 | `/orders` matches `/orders/`; case-sensitive | unit | `mvn -q -Dtest=PathNormalizerTest test` | ❌ Wave 0 |
| D-12 | Duplicate create → 409 ProblemDetail | integration | part of `MockEndpointApiTest` | ⚠ extend |
| D-08 | `RoutingTable.match` + atomic rebuild | unit | `mvn -q -Dtest=RoutingTableTest test` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `mvn -q test` (backend H2) and/or `npm test` (frontend) — < 30s, no Docker.
- **Per wave merge:** `mvn verify` (adds PG `*IT`) + `npm test`.
- **Phase gate:** full `mvn verify` green + Playwright "create → call → assert" green before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] `MockDispatchIT.java` — dual-port harness (reuse `DualConnectorStartupTest`'s `DynamicPropertySource` free-port pattern; `RestClient` against `mock.port`) — covers RESP-04, D-03.
- [ ] `LiveReloadIT.java` — covers LIVE-01 (create → immediate hit).
- [ ] `PlaneIsolationIT.java` — covers Success Criterion 3.
- [ ] `PathNormalizerTest.java` — covers D-11. `RoutingTableTest.java` — covers D-08.
- [ ] Extend `MockEndpointApiTest` for body/contentType + 409 (D-12).
- [ ] Frontend `EndpointTable.test.tsx` (search filter) + `CreateEndpointModal.test.tsx`; Playwright dual-port spec.
- [ ] Vite dev proxy `/api → http://localhost:8080` for component/dev runs (prod single-jar is same-origin).

## Security Domain

> `security_enforcement: true`, ASVS L1. v1 has **no authentication** (explicitly out of scope in REQUIREMENTS.md / PROJECT.md); the security focus this phase is **plane isolation, input validation, and safe response writing**.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Out of scope for v1 (documented) |
| V3 Session Management | no | Stateless; no sessions |
| V4 Access Control | partial | **Plane isolation** is the access-control story: admin API physically unreachable on `mock.port` via `getLocalPort()` (Success Criterion 3); no user-level authz in v1 |
| V5 Input Validation | yes | Jakarta Bean Validation on `CreateMockEndpointRequest`: method ∈ verb allow-list, `path` non-blank + length ≤ column (512), `contentType` strict `type/subtype` pattern (no CRLF), `body` size cap |
| V6 Cryptography | no | No secrets handled this phase |
| V7/V11 Error Handling | yes | Mock plane: fixed 404 JSON, **no** stack traces/internals (D-03). Admin: ProblemDetail with `include-stacktrace=never`/`include-message=never` (already set, Phase 1) |
| V12/V13 Data/API | yes | JSON columns via Hibernate `@JdbcTypeCode(SqlTypes.JSON)` (no raw SQL); parameterized JPA only |
| V14 Configuration | yes | H2 console disabled, actuator limited to health/info (Phase 1) — unchanged |

### Known Threat Patterns for {Spring Boot dual-plane mock dispatcher}
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| User creates mock at `/api/**` to reach/hijack the admin control plane | Elevation of Privilege / Spoofing | Port-scoped filter on `getLocalPort()` (un-spoofable); mock plane never forwards to admin servlet — admin lives only on `server.port` |
| CRLF in user `contentType` → HTTP response-header splitting | Tampering / Injection | Validate `contentType` against `^[\w.+-]+/[\w.+-]+$` (reject control chars) at the DTO boundary before `setContentType` |
| Oversized response body stored/served → memory pressure / DoS | Denial of Service | Cap `body` length in Bean Validation (`@Size`); column is `JSONB`/text — bound it |
| Stack trace / internal path leakage on mock 404/500 | Information Disclosure | Fixed `{error,method,path}` 404 written in the filter; never route mock errors through the admin handler |
| SQL injection via method/path/body | Tampering | JPA parameterized queries + JSON column mapping only — no string-built SQL (Phase-1 pattern) |

## Sources

### Primary (HIGH confidence)
- Existing Phase-1 codebase (read directly): `DualConnectorConfig`, `MockEndpoint`, `MockConfig`, `MockEndpointController`, `MockEndpointRepository`, `GlobalExceptionHandler`, DTOs, `application.yml`, `V1__init.sql`, `pom.xml`, `mock-board-ui/*`, `DualConnectorStartupTest`, `MockEndpointApiTest` — ground truth for what Phase 2 builds on.
- `.planning/research/ARCHITECTURE.md` — Two-plane separation (Pattern 1), Immutable Snapshot Routing (Pattern 2), Anti-Patterns 1–2.
- `.planning/research/PITFALLS.md` — Pitfall 1 (catch-all hijack), 5 (live-reload races), 8 (H2↔PG JSON portability), 6 (matching/normalization).
- `.planning/research/STACK.md` + `CLAUDE.md` — locked stack/versions (Boot 4.1.0, Jackson 3, AntD 6, React 19, Vite 8).
- Context7 `/websites/ant_design` — Table, Form-in-Modal, ConfigProvider/App, Input.TextArea code examples.
- `docs.spring.io/spring-framework/reference/web/webmvc/filters.html` — `OncePerRequestFilter`, `FilterRegistrationBean`, dispatcher types.

### Secondary (MEDIUM confidence)
- StackOverflow 60177281 / 32893582 / 37966004 + tech.asimio.net (2016) — embedded-Tomcat multi-connector port restriction via `getLocalPort()` + `OncePerRequestFilter` + `setOrder(...)` (corroborated across four independent solutions; mapped onto Boot 4's `addAdditionalConnectors`).
- npm registry — `antd@6.4.5`, `@tanstack/react-query@5.101.0` versions + download/age signals (legitimacy seam).

### Tertiary (LOW confidence)
- None relied upon for decisions.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new backend deps; AntD 6.4.5 verified on npm + Context7; React 19/Vite 8 already in repo.
- Architecture: HIGH — both core patterns are pre-decided in ARCHITECTURE.md and grounded in the existing dual-connector skeleton; port-isolation filter corroborated by Spring docs + multiple solutions (the one MEDIUM nuance — per-connector servlet isolation impossibility — is exactly why the filter approach is correct).
- Pitfalls: HIGH — drawn from the project's own PITFALLS.md and verified against the codebase.

**Research date:** 2026-06-22
**Valid until:** 2026-07-22 (stack is stable/LTS; AntD patch line moves fast — re-confirm `antd` patch version at install)
