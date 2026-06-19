# Architecture Research

**Domain:** Self-hosted REST/HTTP API mock & dynamic response service (custom engine; JDK 21 + Spring Boot 4.1 + SPA admin UI + H2→PostgreSQL)
**Researched:** 2026-06-19
**Confidence:** HIGH (core dispatch/matching/reload/script-sandbox patterns grounded in Spring docs, WireMock model, GraalVM security guide, and the sibling STACK/FEATURES/PITFALLS research; scaling figures MEDIUM)

> Synthesized by the orchestrator from STACK.md / FEATURES.md / PITFALLS.md (the parallel architecture researcher did not land its file). Decisions here are consistent with those three documents and the project Core Value: *open UI → create endpoint with matching + multiple responses + delay/error → instantly callable.*

## Standard Architecture

### System Overview

```
┌──────────────────────────────────────────────────────────────────────┐
│  Browser — Admin SPA (React 19 + TS, Vite, AntD, Monaco, TanStack Q)   │
└───────────────┬──────────────────────────────────────────────────────┘
                │ HTTPS  /api/**   (admin/control plane)
                ▼
┌──────────────────────────────────────────────────────────────────────┐
│                 Spring Boot 4.1 app (JDK 21, embedded Tomcat)          │
│                                                                        │
│  ┌────────────────── CONTROL PLANE (server.port, e.g. 8080) ───────┐  │
│  │  Admin REST API  (/api/mocks, /api/responses, /api/logs)         │  │
│  │  Static SPA hosting (/, /ui)   ·   Actuator (/actuator)          │  │
│  │  Validation (Jakarta)  →  Services  →  Repositories (JPA)        │  │
│  └──────────────┬──────────────────────────────────────────────────┘  │
│                 │ writes config / reads logs                           │
│                 ▼                                                       │
│  ┌──────────── DOMAIN / ENGINE CORE ───────────────────────────────┐  │
│  │  RoutingTable (immutable snapshot)  ← AtomicReference            │  │
│  │  Matcher chain: method · path(PathPattern) · query · header ·   │  │
│  │                 body(JSONPath/semantic) + priority/specificity   │  │
│  │  Response pipeline: STATIC | TEMPLATE(Handlebars) | SCRIPT(JS)   │  │
│  │  Fault injector (async delay, error, malformed)                 │  │
│  │  Compiled-artifact cache (templates/scripts) keyed by version    │  │
│  └──────────────▲───────────────────────────────┬─────────────────┘  │
│                 │ snapshot rebuild on version    │ async log events     │
│  ┌────── MOCK DISPATCH PLANE (second connector, e.g. 8081) ────────┐   │
│  │  Single catch-all dispatcher (Filter / RouterFunction at /**)    │   │
│  │  → engine.match(request) → render → (delay) → write response     │   │
│  └─────────────────────────────────────────────────────────────────┘  │
│                 │                               │                       │
│                 ▼                               ▼                       │
│        ┌──────────────┐                ┌──────────────────┐            │
│        │  Config store │                │ Request-log store │           │
│        │ (JPA/Flyway)  │                │ (async, bounded)  │           │
│        └──────┬────────┘                └─────────┬────────┘           │
└───────────────┼───────────────────────────────────┼───────────────────┘
                ▼                                     ▼
        H2 (file, MODE=PostgreSQL)  ──── later ────►  PostgreSQL
```

### Component Responsibilities

| Component | Responsibility | Typical Implementation |
|-----------|----------------|------------------------|
| Admin REST API | CRUD of mock endpoints, response branches, fault config; query logs; import/export | Spring MVC `@RestController` under fixed `/api` prefix |
| SPA host | Serve the built React admin app | Spring static resources / `classpath:/static` |
| Mock Dispatch | Receive arbitrary method+path, hand to engine, write rendered response | One catch-all `Filter`/`RouterFunction`; **separate connector/port** |
| Matching Engine | Pick the winning response branch deterministically | Matcher chain over an immutable `RoutingTable`; explicit priority |
| RoutingTable | Immutable in-memory index of active stubs | Built off-path, published via `AtomicReference` |
| Response Pipeline | Produce body/status/headers (static, templated, or scripted) | Handlebars.java; GraalVM polyglot `Context` (sandboxed) |
| Fault Injector | Apply delay/timeout/error/malformed | Async scheduling (no serving-thread sleep); bulkhead pool |
| Config Store | Persist & version config | Spring Data JPA + Flyway; JSON columns via Hibernate |
| Log Store | Capture request + matched-branch attribution | Async bounded writer; retention/rotation |
| Reload Coordinator | Detect config changes, rebuild snapshot | Version counter + interval poll (cross-instance) |

## Recommended Project Structure

```
mock-board/
├── pom.xml
├── src/main/java/com/mockboard/
│   ├── MockBoardApplication.java
│   ├── config/            # connectors (dual port), virtual-thread/bulkhead pools, Flyway
│   ├── admin/             # control plane: controllers, DTOs, validation, mappers
│   ├── domain/            # entities: MockEndpoint, ResponseBranch, MatchRule, FaultConfig
│   ├── repository/        # Spring Data JPA repositories (storage abstraction seam)
│   ├── engine/
│   │   ├── routing/       # RoutingTable, snapshot publisher (AtomicReference)
│   │   ├── matching/      # Matcher interface + method/path/query/header/body matchers, priority
│   │   ├── render/        # ResponseRenderer: static | TemplateRenderer | ScriptRenderer
│   │   ├── script/        # GraalJS Context factory, sandbox policy, watchdog/timeout
│   │   ├── template/      # Handlebars config + helpers (request vars, Faker)
│   │   └── fault/         # delay/error/malformed injectors (async)
│   ├── dispatch/          # catch-all Filter/RouterFunction (mock plane)
│   ├── reload/            # version poll + cache invalidation
│   └── logging/           # async request-log writer, retention, query
├── src/main/resources/
│   ├── application.yml    # H2 file MODE=PostgreSQL; spring.threads.virtual; ports
│   ├── db/migration/      # Flyway V1__*.sql (DB-agnostic DDL)
│   └── static/            # built SPA
└── mock-board-ui/         # React + TS + Vite (built into static/ at package time)
```

### Structure Rationale

- **`engine/` is framework-agnostic:** pure matching/rendering logic, unit-testable without Spring — keeps the core portable and the dispatch plane thin.
- **`repository/` is the storage seam:** all DB access funnels through JPA repositories so H2→PostgreSQL is a config/dialect change, not a code change.
- **`dispatch/` separated from `admin/`:** physically distinct planes prevent the catch-all from swallowing the control API (Pitfall 1).

## Architectural Patterns

### Pattern 1: Two-Plane (Control vs Dispatch) Separation

**What:** Admin API + SPA on the primary connector (`server.port`); mock catch-all on a second embedded connector/port via `WebServerFactoryCustomizer`/`ServletRegistrationBean`.
**When to use:** Always for a team-shared deployment.
**Trade-offs:** Slightly more server config; in exchange the control plane can never be hijacked by a user-defined mock path, and security/CORS policies differ cleanly per plane. If single-port is mandated, reserve a non-claimable `/__admin/**` prefix that mock validation rejects.

### Pattern 2: Immutable Snapshot Routing Table

**What:** On any config change, build a brand-new immutable `RoutingTable` off the request path and atomically publish via `AtomicReference<RoutingTable>`. Readers always see a consistent whole; writers never mutate live state.
**When to use:** The live-reload core.
**Trade-offs:** Rebuild cost on each save (negligible at expected stub counts); eliminates torn reads / `ConcurrentModificationException` without locking the read path.

```java
// read path is lock-free
RoutingTable table = routingRef.get();
MatchResult result = table.match(request); // deterministic
```

### Pattern 3: Sandboxed Script Execution with Watchdog

**What:** Each script runs in a GraalVM polyglot `Context` with deny-by-default host access (`HostAccess.NONE`/explicit allow-list, `allowIO(false)`, `allowCreateThread(false)`, no host class lookup), executed on a **bounded platform-thread bulkhead pool** with `Future.get(timeout)` + `context.close(true)` on timeout.
**When to use:** Script-based responses (P2). The sandbox is a ship gate, not polish.
**Trade-offs:** One Context per execution (discarded after cancel); modest overhead for strong isolation. Hard CPU/mem isolate limits need Oracle GraalVM — on stock JDK 21 rely on timeout+interrupt+output cap.

### Pattern 4: Async Fault Delay (never block the serving thread)

**What:** Model delay as a scheduled async dispatch (`ScheduledExecutorService` / async servlet), so no thread is parked for the latency window.
**When to use:** All delay/timeout fault injection (P3).
**Trade-offs:** Async plumbing vs. a one-line `Thread.sleep` — but sleeping pins virtual-thread carriers (JDK 21) and starves the pool under concurrency.

## Data Flow

### Mock Request Flow

```
[Incoming arbitrary request]  (mock plane, port 8081)
    ↓
[Catch-all Dispatcher] → [RoutingTable.match: method→path→query→header→body + priority]
    ↓ winning ResponseBranch
[Response Pipeline]  STATIC ─┐
                     TEMPLATE(Handlebars + Faker) ─┤→ body/status/headers
                     SCRIPT(GraalJS sandbox+timeout) ─┘
    ↓
[Fault Injector] (async delay / error / malformed)
    ↓                              ↘ (async, off-path)
[HTTP Response to caller]      [Request-Log writer: request + matched-branch attribution]
```

### Config Change Flow (Live Reload)

```
[UI save] → [Admin API validate] → [Repository persist + bump version]
    ↓                                          ↓ (other instances)
[Rebuild immutable RoutingTable] ← [version poll detects change]
    ↓
[AtomicReference.set(newTable)]  → next request sees new config (no restart)
```

### Key Data Flows

1. **Matching attribution:** the engine records *which* branch won and *why* (scores) so the log/inspector can answer "why did this match?" — converts the #1 support problem (Pitfall 6) into self-service.
2. **Compiled-artifact cache:** templates/scripts compiled once, cached keyed by config version; evicted on version bump to avoid stale-compiled leaks (Pitfall 5).

## Scaling Considerations

| Scale | Architecture Adjustments |
|-------|--------------------------|
| 0–1k req/s, single instance | H2 file + in-memory snapshot is fine; virtual threads for I/O, bulkhead pool for delay/script |
| 1k–10k req/s, few instances | Switch to PostgreSQL (storage seam already there); cross-instance version poll or LISTEN/NOTIFY; bound + sample request logging |
| 10k+ req/s | Index stubs by method+path prefix before fine matching; consider read-replica for logs; cap/disable body capture on hot mocks |

### Scaling Priorities

1. **First bottleneck:** request-log table growth → async + retention + pagination from day one.
2. **Second bottleneck:** linear stub scan → method+path-prefix index in the RoutingTable.
3. **Third bottleneck:** script throughput on HotSpot → run on GraalVM JDK 21 or cache compiled `Source`.

## Anti-Patterns

### Anti-Pattern 1: Many competing `@RequestMapping("/**")` for mocks

**What people do:** Register each mock as a Spring mapping and rely on `AntPatternComparator` ordering.
**Why it's wrong:** Non-deterministic precedence, collides with admin API, can't live-reload cleanly.
**Do this instead:** One catch-all dispatcher that delegates to the engine's own deterministic matcher.

### Anti-Pattern 2: In-place mutation of the live routing map

**What people do:** Edit shared maps/lists on save.
**Why it's wrong:** Torn reads, races, stale cache under concurrent traffic.
**Do this instead:** Immutable snapshot swap via `AtomicReference` (Pattern 2).

### Anti-Pattern 3: `Thread.sleep` on the serving/virtual thread for delays

**What people do:** Sleep inline to simulate latency.
**Why it's wrong:** Pins virtual-thread carriers on JDK 21 → pool starvation, silent hang.
**Do this instead:** Async scheduled response + platform-thread bulkhead (Pattern 4).

## Integration Points

### External Services

| Service | Integration Pattern | Notes |
|---------|---------------------|-------|
| PostgreSQL (future) | JPA + Flyway + Testcontainers in CI | Validate JSON columns/dialect on real PG now, not just H2 |
| GraalVM runtime | Deploy on GraalVM JDK 21 for script perf | Optional; stock JDK 21 works in interpreter (slower) |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| Admin ↔ Engine | Service call → snapshot rebuild | Admin writes DB + triggers reload; never touches live table directly |
| Dispatch ↔ Engine | Direct in-process call | Lock-free read of `AtomicReference<RoutingTable>` |
| Engine ↔ Log store | Async event/queue | Off the request path; best-effort, bounded |

## Suggested Build Order (informs roadmap phases)

1. **Foundation + Persistence seam** — Spring Boot 4.1 skeleton, JPA/Flyway, domain entities, H2 MODE=PostgreSQL, repositories. (everything depends on this)
2. **Dispatch + Matching Engine** — catch-all dispatcher on separate plane, RoutingTable, matcher chain + priority, static responses, snapshot model. (the spine)
3. **Live Reload + Admin API + UI CRUD** — version-based snapshot swap, admin REST, SPA to create/edit endpoints & branches → "config is live."
4. **Dynamic Responses** — template (Handlebars + Faker) then sandboxed scripting (GraalJS + watchdog) [sandbox is a gate].
5. **Fault Injection** — async delay/error/malformed, bulkhead threading.
6. **Request Logging / Inspection** — async bounded log, retention, matched-branch attribution, UI viewer.

(Later/Future: stateful mocks, import/export, OpenAPI, proxy/record, multi-protocol, auth/crypto, webhook, formal PostgreSQL switch.)

## Sources

- `.planning/research/STACK.md`, `FEATURES.md`, `PITFALLS.md` (this project) — [HIGH]
- Spring Framework — Mapping Requests / `PathPattern` precedence; embedded server customization — docs.spring.io [HIGH]
- WireMock — request matching & priority model (borrowed concept) — wiremock.org/docs [HIGH]
- GraalVM Security Guide — sandboxing policies, resource limits, deny-by-default host access — graalvm.org/security-guide [HIGH]
- JDK 21 virtual-thread pinning (JEP 491; Netflix/Spring migration post-mortems) — [HIGH]

---
*Architecture research for: self-hosted REST/HTTP API mock & response service*
*Researched: 2026-06-19*
