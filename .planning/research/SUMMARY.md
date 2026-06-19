# Project Research Summary

**Project:** mock-board
**Domain:** Self-hosted REST/HTTP API mock & dynamic response service (team-shared, UI-driven)
**Researched:** 2026-06-19
**Confidence:** HIGH

## Executive Summary

mock-board is a self-hosted, team-shared service that lets developers and QA configure mock REST endpoints through a visual UI: match on request shape (method/path/query/header/body), return one of several response branches, generate dynamic bodies via templates and (later) sandboxed scripts, inject faults (delay/error), and have saves take effect instantly without a restart — all persisted to a shared database. Experts build this as a custom matching/response engine (borrowing WireMock's priority-based matching model and Mockoon's Handlebars+Faker templating) rather than embedding an existing engine, because the engine's data model would otherwise dictate the UI/DB/scripting/protocol design.

The recommended approach is a single Spring Boot 4.1 application (JDK 21 LTS, verified compatible) split into two planes: a **control plane** (admin REST API + the React SPA) and a physically separate **mock dispatch plane** (a catch-all that delegates to the engine). The engine reads a lock-free **immutable routing snapshot** (`AtomicReference`) that is rebuilt and atomically swapped on every config change — this is how "save = instantly live" is achieved safely under concurrent traffic. Storage uses Spring Data JPA + Flyway with H2 (file, `MODE=PostgreSQL`) for v1 behind a repository abstraction, with Testcontainers-PostgreSQL in CI so the later database swap is de-risked.

The dominant risks are security and concurrency, not features: user-authored scripts on a shared host are a remote-code-execution vector (must use GraalVM polyglot `Context`, deny-by-default, with a watchdog timeout — the sandbox is a ship gate, not a follow-up), fault-injection delays must never block the serving thread (JDK 21 virtual-thread pinning causes silent carrier starvation), and matching must be deterministic with explicit priority or users hit the classic "my mock isn't being hit" confusion.

## Key Findings

### Recommended Stack

Spring Boot **4.1.0** (GA 2026-06-10, Spring Framework 7, Jakarta EE 11, Jackson 3, JUnit Jupiter 6) on **JDK 21 LTS** — verified compatible. Use **Spring MVC + virtual threads**, not WebFlux (mock matching/templating/scripting are blocking and synchronous).

**Core technologies:**
- Spring Boot 4.1 (MVC, Data JPA, Validation, Actuator) — framework, persistence, HTTP — current GA, JDK 21-ready
- GraalVM polyglot **JS** (`org.graalvm.polyglot:polyglot`+`:js` 25.0.x) — script responses — Nashorn is removed; GraalJS is secure-by-default (critical for shared host)
- **Handlebars.java 4.5.1** — template responses — faithful to Mockoon's templating model; logic-light = safer
- Supporting: JsonPath 3.0.0 (Jackson 3 provider), Datafaker 2.5.4, Flyway 11, H2 2.3 (`MODE=PostgreSQL`), Testcontainers
- Frontend: **React 19 + TypeScript + Vite 8**, Ant Design 6, TanStack Query v5, React Hook Form + Zod, **Monaco editor** (decisive for script/JSON editing); **Maven** build

**Avoid:** Nashorn, JavaFaker (abandoned → Datafaker), Spring Boot 3.x for greenfield, JUnit 4, Undertow (dropped in Boot 4), embedding WireMock/MockServer, H2 default mode.

### Expected Features

**Must have (table stakes):** endpoint CRUD via UI; path(+params/regex)/method/query/header/body matching with **explicit priority**; multiple response branches; status/headers/body; configurable delay + error codes; default/fallback response; CORS; request/call log viewer.

**Should have (differentiators, reachable in v1):** multiple response branches by request shape (signature feature); template responses with request vars + Faker; live reload (save = instantly callable); DB-persisted config shared by team (the positioning wedge vs file/desktop-local OSS tools).

**Defer (v1.x / v2+):** sandboxed scripting engine (v1.x — only after sandbox is solid), extended fault injection (timeout/reset/malformed), matched-rule attribution inspector, import/export JSON, stateful mocks, PostgreSQL backend; then OpenAPI import, proxy/record, multi-protocol, auth/crypto, webhook.

### Architecture Approach

Single Spring Boot app, two planes. Control plane serves admin REST + SPA; dispatch plane is a catch-all that delegates to a framework-agnostic engine. Engine = matcher chain over an immutable `RoutingTable` published via `AtomicReference`; response pipeline (static | Handlebars template | sandboxed GraalJS script); async fault injector. Storage behind a JPA repository seam (H2 now, PostgreSQL later).

**Major components:**
1. Control plane (Admin API + SPA host) — config CRUD, log query
2. Mock dispatch plane (catch-all on a separate connector/port) — runtime request handling
3. Engine core (routing snapshot + matching + render + fault) — the portable heart
4. Persistence (JPA/Flyway) + async request-log store

### Critical Pitfalls

1. **Catch-all swallows the admin API** — separate planes/ports; reserve a non-claimable admin prefix.
2. **Unsandboxed scripting = RCE on a shared host** — GraalVM `Context`, deny-by-default; sandbox is a ship gate.
3. **Script resource exhaustion (infinite loop/OOM)** — watchdog timeout + interrupt + `context.close(true)` on a bounded platform-thread pool.
4. **Fault delays pin virtual-thread carriers (JDK 21)** — never `Thread.sleep` on the serving thread; async schedule + bulkhead pool; `ReentrantLock` not `synchronized` on hot paths.
5. **Live-reload races / stale cache** — immutable snapshot swap; version-keyed compiled caches; cross-instance version poll.
6. **Matching ambiguity (wrong mock wins)** — explicit priority + documented specificity + a "why did this match?" dry-run.

## Implications for Roadmap

Based on research and the build-order dependency chain, suggested phase structure (fine granularity):

### Phase 1: Foundation & Persistence Seam
**Rationale:** Everything depends on the data model + storage abstraction.
**Delivers:** Spring Boot 4.1 skeleton, JDK 21, domain entities (endpoint/branch/match-rule/fault), JPA repositories, Flyway, H2 `MODE=PostgreSQL`, Testcontainers-PG CI.
**Avoids:** H2→PG portability traps (Pitfall 8).

### Phase 2: Dispatch & Matching Engine
**Rationale:** The spine; the hardest, most architecture-defining part.
**Delivers:** catch-all dispatcher on a separate plane/port, immutable `RoutingTable` snapshot model, matcher chain (method/path/query/header/body) with explicit priority + deterministic ties, static responses, body-matching done semantically with size caps.
**Avoids:** Pitfalls 1, 6, 7; sets the threading model used by 3/4/5.

### Phase 3: Live Reload + Admin API + UI Endpoint Management
**Rationale:** Turns the engine into a usable product — delivers the Core Value loop.
**Delivers:** version-based atomic snapshot swap (no restart), admin REST API, React SPA to create/edit endpoints, response branches, status/headers/body, delay/error; DB-shared config visible to the team.
**Avoids:** Pitfall 5 (live-reload races).

### Phase 4: Template-Based Dynamic Responses
**Rationale:** High-value, low-barrier dynamic data; reachable in v1.
**Delivers:** Handlebars templating with request-var helpers + Datafaker; compiled-template cache keyed by version; UI template editor.

### Phase 5: Fault Injection (beyond delay/error)
**Rationale:** Resilience testing; depends on the threading model from Phase 2.
**Delivers:** async delay (no serving-thread block), timeout/malformed/empty/reset, bulkhead platform-thread pool.
**Avoids:** Pitfall 4 (carrier starvation).

### Phase 6: Request Logging & Inspection
**Rationale:** Debugging is part of the core loop.
**Delivers:** async bounded request log with retention + pagination, matched-branch attribution ("why this matched"), UI log/inspector view.
**Avoids:** Pitfall 9 (log volume blow-up).

(Sandboxed scripting, import/export, stateful mocks, and the formal PostgreSQL switch follow as v1.x; multi-protocol / auth-crypto / webhook are explicit v2+ per PROJECT.md.)

### Phase Ordering Rationale

- Data model + storage seam must exist before the engine can match over stored stubs.
- The matching engine + snapshot model is the spine and dictates the threading model reused by reload, fault injection, and logging — so it comes before those.
- Template responses precede scripting (lower barrier, no sandbox gate); scripting deferred to v1.x because its sandbox is a hard prerequisite.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 2 (engine):** dual-connector/port setup in Spring Boot 4.1 and deterministic matcher specificity — needs design spike.
- **Sandboxed scripting (v1.x):** GraalVM `Context` security config + resource limits on stock vs Oracle GraalVM — needs focused security research.

Phases with standard patterns (skip phase research):
- **Phase 1 (foundation):** well-trodden Spring Boot + JPA + Flyway.
- **Phase 4 (templating):** Handlebars.java is well-documented.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Versions verified against official sources (Boot 4.1.0 GA, JDK 21 compatible) |
| Features | HIGH | Grounded in WireMock/Mockoon/MockServer feature sets |
| Architecture | HIGH | Synthesized from grounded stack/features/pitfalls; standard Spring patterns |
| Pitfalls | HIGH | Security/concurrency items grounded in GraalVM/JEP/Spring docs + post-mortems |

**Overall confidence:** HIGH

### Gaps to Address

- Single-port vs dual-port dispatch: confirm the exact Spring Boot 4.1 second-connector configuration during Phase 2 planning.
- Strong CPU/memory script isolation requires Oracle GraalVM; on stock JDK 21 rely on timeout+interrupt — revisit before enabling scripting in v1.x.

## Sources

### Primary (HIGH confidence)
- spring.io / GitHub spring-projects — Spring Boot 4.0/4.1 release notes & migration guide
- graalvm.org — Security Guide (sandboxing), JS Nashorn migration & ScriptEngine docs
- wiremock.org/docs, mockoon.com/docs — matching/priority & templating models
- `.planning/research/STACK.md`, `FEATURES.md`, `PITFALLS.md`, `ARCHITECTURE.md`

### Secondary (MEDIUM confidence)
- MockServer/Hoverfly/Prism/Microcks/Beeceptor comparison analyses
- Netflix/JEP 491 virtual-thread pinning post-mortems; H2↔PostgreSQL portability reports

---
*Research completed: 2026-06-19*
*Ready for roadmap: yes*
