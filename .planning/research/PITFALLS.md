# Pitfalls Research

**Domain:** Self-hosted API mocking & dynamic response service (custom REST/HTTP mock engine; JDK 21 + Spring Boot 4.x + H2; embedded scripting)
**Researched:** 2026-06-19
**Confidence:** HIGH (core engine, scripting security, virtual-thread, H2/PG, Spring routing grounded in official docs + post-mortems; future-feature items MEDIUM)

> Scope note: phases below are proposed names for the as-yet-undefined roadmap. v1 = REST/HTTP only. The "config → live, no-restart" REST chain is the spine; every pitfall is mapped to the phase that owns its prevention.
>
> Proposed phases: **P1 Dispatch & Matching Engine** · **P2 Dynamic Responses (template + script)** · **P3 Fault Injection** · **P4 Persistence + Live Reload + Team Sharing** · **P5 Request Logging / Observability** · **Future: F-State (stateful mocks), F-Proto (WS/MQ/SOAP), F-Auth (auth/crypto), F-PG (PostgreSQL switch)**

## Critical Pitfalls

### Pitfall 1: Mock dispatch catch-all swallows the admin/UI API (path collision)

**What goes wrong:**
The mock engine must serve *arbitrary* user-defined paths (`/anything/the/user/wants`), which forces a catch-all handler (e.g. `/**` or a servlet `Filter`/`DispatcherServlet` at `/`). That catch-all then intercepts the product's own admin REST API (`/api/mocks`, `/actuator`, `/ui`, swagger, websocket for live reload), so the management surface becomes unreachable or — worse — a user creates a mock at `/api/mocks/**` and hijacks the control plane.

**Why it happens:**
Developers register mock dispatch on the same servlet/port and same context root as the admin API, relying on Spring's "most specific wins" ordering. Spring MVC's `PathPattern` always sorts the default `/**` last and prefix patterns (`/admin/**`) as less specific (HIGH — Spring docs), so naive ordering *seems* to work in dev — until a user defines a broad mock pattern, or admin paths share a prefix with a legitimate mock path.

**How to avoid:**
- **Separate the planes physically.** Run the mock dispatch plane on a **different port** (Spring Boot `server.port` for admin + a second embedded connector / `WebServerFactoryCustomizer`, or a dedicated `ServletRegistrationBean`) so mock traffic and admin traffic never share a router. This is what WireMock-style tools do.
- If single-port is mandatory, reserve a **non-overridable admin prefix** that mocks are validation-rejected from claiming (e.g. mocks cannot match `/__admin/**`), and route the catch-all through a single custom dispatcher rather than `@RequestMapping("/**")` so you control precedence explicitly instead of relying on `AntPatternComparator` heuristics.
- Do dispatch via one controller/filter that does *engine* matching internally, not many `@RequestMapping` patterns competing in Spring's resolver.

**Warning signs:**
Admin endpoints intermittently 404; a saved mock makes the UI stop loading; `BeanDefinition`/ambiguous-mapping warnings at startup; security scan finds admin API reachable via a mock path.

**Phase to address:** **P1** (architectural — port/plane separation is hard to retrofit). Re-verify at **F-Proto** (WS shares port concerns).

---

### Pitfall 2: Unsandboxed embedded scripting = remote code execution on the mock server

**What goes wrong:**
User-authored response scripts (Groovy/JS per PROJECT.md) run with full JVM privileges: `Runtime.exec`, file system, network, reading DB credentials/secrets, `System.exit`, classloading. Because teams *share* one server, any user who can save a mock owns the host. This is the single highest-severity risk in the product.

**Why it happens:**
The path of least resistance — plain `GroovyShell`, JSR-223 `ScriptEngineManager`, or GraalJS with `allowAllAccess(true)` — executes guest code with host trust by default (Groovy) or becomes trivially escapable once any host access is opened. Developers treat "internal tool" as "trusted users," which is false in a shared dev/QA deployment.

**How to avoid:**
- **JS:** Use GraalVM polyglot `Context` (not the legacy JSR-223 `ScriptEngine`) with **deny-by-default** host access: `allowHostAccess(HostAccess.NONE)` or an explicit allow-list (`HostAccess.newBuilder()`), `allowHostClassLookup(c -> false)`, `allowIO(false)`, `allowCreateThread(false)`, `allowNativeAccess(false)`. GraalJS is **secure-by-default** (HIGH — Oracle/GraalVM docs): guest code cannot reach Java classes or the FS unless the embedder permits it. Never enable `js.nashorn-compat` blanket (lifts the secure defaults — HIGH).
- **Groovy:** plain Groovy is *not* sandboxed. Use a `CompilerConfiguration` with `SecureASTCustomizer` + a compile-time `AST`/whitelist (e.g. Kohsuke `groovy-sandbox` / Jenkins script-security model) to block imports, `System`, `Runtime`, reflection, metaclass tricks. Treat AST whitelisting as the floor, not the ceiling. Strongly consider **JS-only** for v1 to avoid Groovy's much larger sandbox-escape surface (metaprogramming, GString-to-method dispatch).
- Expose only a small, audited binding object (request data + helper functions), not raw host objects (raw lists/maps are implicit entry points — HIGH, GraalVM CONSTRAINED policy disallows them).
- Run scripts on a **dedicated platform-thread pool** (see Pitfall 4 + 5) so resource abuse is contained.

**Warning signs:**
Code review shows `allowAllAccess`, `GroovyShell().evaluate(userInput)`, or `ScriptEngineManager().getEngineByName(...)` fed user text; scripts can `import` arbitrary packages; a test script reading `/etc/passwd` or env vars succeeds; no allow-list on bindings.

**Phase to address:** **P2** (must ship with scripting, never "later"). This is a *gate*, not a follow-up — scripting must not merge without the sandbox.

---

### Pitfall 3: Script resource exhaustion — infinite loops, CPU/memory DoS, no timeout

**What goes wrong:**
A user script does `while(true){}`, allocates unbounded memory, or spawns threads. One bad mock hangs a request thread forever; enough of them exhaust the pool and take the whole shared server down for the team. Even non-malicious scripts (accidental loops) cause this.

**Why it happens:**
Sandboxing host *access* (Pitfall 2) does **not** limit *computation*. The Java Security Manager (removed/deprecated anyway) never could cap CPU/memory (HIGH — GraalVM security guide). Developers assume host-access denial is enough.

**How to avoid:**
- **Wall-clock timeout via cancellation:** run each script in its own GraalVM `Context` and cancel from a watchdog: `context.close(true)` (interrupt) on timeout, or use the polyglot cancel API. Execute on a bounded **platform-thread** executor with `Future.get(timeout)` + interrupt; do *not* run scripts on the request's virtual thread (see Pitfall 4).
- **Hard resource limits:** GraalVM's `sandbox.MaxCPUTime` / `engine.MaxIsolateMemory` (ISOLATED/UNTRUSTED policies) enforce CPU and memory caps and throw `PolyglotException.isResourceExhausted()==true` (HIGH). **CAVEAT (HIGH):** these isolate-based hard limits historically require **Oracle GraalVM**, not stock GraalVM CE / a standard HotSpot JDK 21. On a plain JDK 21, plan for: separate-thread timeout + interrupt + per-context single-use + a JVM-level memory ceiling, and document that strong CPU/mem isolation needs Oracle GraalVM if/when required.
- Disallow thread/process creation in the context. Cap output size (a script printing GBs is also a DoS).
- One `Context` per execution (or pooled-and-reset) so a cancelled context is discarded, not reused (after resource-exhaustion the context is permanently dead — HIGH).

**Warning signs:**
No timeout around `eval`; scripts run on `Thread.ofVirtual`/the request thread; load test with a `while(true)` mock hangs the server; heap climbs and never recovers; thread dump shows request threads stuck in guest code.

**Phase to address:** **P2** (ships with scripting). Load/abuse test is a P2 exit criterion.

---

### Pitfall 4: Fault-injection delays + virtual-thread pinning → carrier starvation

**What goes wrong:**
Fault injection deliberately blocks (`Thread.sleep(delayMs)`, large delays, simulated timeouts). On Spring Boot with virtual threads enabled (`spring.threads.virtual.enabled=true`, attractive on JDK 21), a delay executed inside a `synchronized` block — or any blocking call while pinned — **pins the carrier**. The carrier pool is hard-capped (~256 / #cores); enough concurrent delayed mocks pin all carriers and the Loom scheduler halts: new requests can't be mounted, the server hangs with no `jstack` "blocked" report (HIGH — Netflix/JEP 491/Spring migration post-mortems).

**Why it happens:**
JDK 21 pins virtual threads that block inside `synchronized` (JEP 491 fixes this only in **JDK 24+** — HIGH). Mock engines naturally use `synchronized`/`ConcurrentHashMap` internal locks around the stub registry, and blocking-while-locked is exactly the delay path. Developers also assume "virtual threads make blocking free" — true for clean I/O, false under pinning, and a deliberate `sleep` is the worst case.

**How to avoid:**
- **Never `Thread.sleep` on the serving thread for fault delay.** Schedule the delayed response asynchronously (`ScheduledExecutorService` / non-blocking timer / async servlet `DispatcherType.ASYNC`) so no thread is parked for the delay.
- If you do block for delays, run them on a **dedicated bounded platform-thread "bulkhead" pool** (`setVirtualThreads(false)`), isolating delay/script work from the global carrier pool (HIGH — bulkhead pattern post-mortem). This caps blast radius to that pool.
- Replace every `synchronized` guarding a blocking op with `ReentrantLock` (does not pin — HIGH). Audit the hot registry/cache path specifically.
- Enable pinning telemetry: `-Djdk.tracePinnedThreads=full` in dev and the `jdk.VirtualThreadPinned` JFR event in staging.

**Warning signs:**
`server.tomcat.threads.max` / carrier pool maxes out under modest concurrency; P99 latency cliffs at ~256 concurrent delayed requests; app stops accepting connections with sockets stuck in `CLOSE_WAIT`; `jdk.VirtualThreadPinned` events; `jstack` shows nothing blocked yet throughput is zero.

**Phase to address:** **P3** (fault injection). Decide the threading model in **P1** (it constrains the whole dispatch design).

---

### Pitfall 5: Live (no-restart) reload race conditions & stale matching cache

**What goes wrong:**
"Save → instantly effective" means the matching index/compiled-template/compiled-script cache is mutated while requests read it concurrently. Symptoms: a request matches a half-updated rule set, sees a deleted mock, gets a NPE mid-swap, or — most insidious — keeps serving the **old** response because a cache wasn't invalidated. In a multi-instance team deployment, instance A saves to DB but instance B never learns and serves stale config forever.

**Why it happens:**
Naive in-place mutation of shared maps/lists under read traffic; cache keyed by mock id without versioning; no cross-instance invalidation (DB is the source of truth but instances cache independently); compiled artifacts (scripts/templates) cached but not evicted on edit.

**How to avoid:**
- **Immutable snapshot swap:** build a new immutable routing table off the request path, then atomically publish via a single `volatile`/`AtomicReference<RoutingTable>`. Readers always see a consistent whole; writers never mutate live state. Avoids torn reads without locking the read path.
- **Version the config** (monotonic version or `updatedAt`); cache keys include version so edits naturally miss the old entry; evict compiled scripts/templates on version bump.
- **Cross-instance freshness (team deploy):** poll DB version on an interval, or push invalidation (DB `LISTEN/NOTIFY` later on PG, or a lightweight broadcast). For v1 H2 single-file, a short-interval version poll is acceptable; document the staleness window.
- Concurrency-test: save under sustained read load and assert no exceptions + correct post-save responses.

**Warning signs:**
`ConcurrentModificationException` under load during edits; "I saved but it still returns the old body"; works on one instance, stale on another; cache size grows forever (compiled scripts never evicted = leak).

**Phase to address:** **P4** (persistence + live reload). Multi-instance invalidation revisited at team-scale; design the snapshot model in **P1**.

---

### Pitfall 6: Request-matching ambiguity & specificity bugs (wrong mock wins)

**What goes wrong:**
Two stubs both match a request (e.g. `/users/{id}` vs `/users/me`, or path-only vs path+query). The engine picks the wrong/least-specific one, or picks nondeterministically based on insertion order. Users see "my mock isn't being hit" — the #1 confusion in WireMock-style tools (HIGH — multiple WireMock Q&A / docs).

**Why it happens:**
No explicit priority model; relying on "most recently added" or list order (WireMock's default — HIGH); treating each matcher dimension as equal when path-specificity should dominate; query/header matchers silently order-dependent. Spring's own `AntPatternComparator` ordering rules are subtle (URI-var vs wildcard counts, length tiebreak — HIGH) and **must not** be reused as the *mock* matching semantics — the engine needs its own deterministic, documented model.

**How to avoid:**
- Define an **explicit, documented specificity ranking** + a user-settable **priority** field (lower = wins), defaulting like WireMock (default 5, 1 highest). Make ties deterministic (e.g. by id) and surface them.
- Provide a **"why did this match?" / dry-run** endpoint in the UI: given a sample request, show all candidate stubs, their scores, and the winner. This converts the #1 support problem into self-service.
- Order-invariant query/header matching (match by name→value set, not positional).
- Define behavior for **zero matches** explicitly (configurable default 404/passthrough), not an accidental stack trace.

**Warning signs:**
"It worked yesterday" after adding a new mock; reordering mocks changes responses; users add hacks like leading/trailing slashes to force matches; flaky matching across restarts (load order changed).

**Phase to address:** **P1** (matching engine core). Dry-run UI in **P1/P5**.

---

### Pitfall 7: Body matching done naively (content-type, charset, large/streaming bodies)

**What goes wrong:**
Body matchers break on: JSON compared as raw strings (whitespace/key-order false-negatives), wrong charset (UTF-8 vs declared charset → mojibake match failures), multipart/binary bodies, gzip/deflate `Content-Encoding`, and **large bodies fully buffered into memory** (a 100MB upload × N concurrent = OOM). Streaming/chunked bodies get consumed once and can't be both matched and logged.

**Why it happens:**
`request.getInputStream()` read eagerly into a `String` with platform default charset; JSON matched via `String.equals`; no size cap; the body is read for matching then unavailable for logging (single-pass stream).

**How to avoid:**
- **Semantic JSON/XML matching** (Jackson tree compare / JSONPath / XPath), not string equality; respect `Content-Type` charset, default to UTF-8 explicitly.
- **Cap buffered body size** (configurable, e.g. reject/stream beyond N MB) to bound memory; reject or special-case binary/multipart instead of string-matching it.
- If body is needed for both matching and logging, wrap once (`ContentCachingRequestWrapper` or cache the bounded body) — never read the raw stream twice.
- Handle `Content-Encoding` (decode before matching) and large/`chunked` transfer explicitly.

**Warning signs:**
Matching fails only for non-ASCII payloads; OOM under large uploads; "matches in Postman but not from the app" (charset/whitespace); body shows empty in logs after a body matcher ran (stream consumed).

**Phase to address:** **P1** (matching) for correctness; memory caps revisited in **P5** (logging) and performance hardening.

---

### Pitfall 8: H2→PostgreSQL portability traps leak through the "abstraction"

**What goes wrong:**
The storage abstraction goal is silently violated: H2 in PostgreSQL mode is only an *approximation* (HIGH — H2 docs + post-mortems). Tests pass on H2, production on PG fails: JSON/JSONB type mismatch, `TEXT` vs `VARCHAR` semantics, partial indexes silently ignored, FK/constraint enforcement differences, function/`INTERVAL`/`DATEADD` dialect gaps, identity/sequence differences, case-sensitivity of unquoted identifiers, boolean handling.

**Why it happens:**
Trusting `MODE=PostgreSQL` as a real PG. Writing native SQL or relying on H2-specific DDL. Storing mock config (responses, headers, match rules) as JSON columns — exactly where H2 `JSON` and PG `jsonb` diverge most (cast syntax `::json` incompatible — HIGH; Hibernate `SqlTypes.JSON` maps differently per DB — HIGH).

**How to avoid:**
- **Don't hand-write dialect SQL.** Use JPA/Hibernate or a portable query layer; keep schema in a migration tool (Flyway/Liquibase) with DB-agnostic types, and let Hibernate map `@JdbcTypeCode(SqlTypes.JSON)` rather than literal `::json` casts.
- **Test against real PostgreSQL with Testcontainers** in CI from early on — H2 cannot validate PG behavior (HIGH). Do not let H2-green be the portability gate.
- Prefer storing complex config as a single serialized JSON document column (mapped via Hibernate JSON type) over many DB-specific column types, *and* verify that exact mapping on both engines.
- Avoid partial indexes, PG-only functions, and unquoted mixed-case identifiers in v1.

**Warning signs:**
Any raw `::json`, `DATEADD`, `LIMIT`/`OFFSET` quirks, or `MODE=PostgreSQL`-dependent SQL; schema validation errors when pointing at PG; "works on H2" with no PG CI job; JSON column round-trips differently across engines.

**Phase to address:** **P4** (persistence — bake portability discipline + Testcontainers PG job in from the start). Formal switch is **F-PG**, but the trap is created in P4.

---

### Pitfall 9: Stateful mocks (future) concurrency & request-log volume blow-ups

**What goes wrong:**
(a) **Stateful mocks** (scenarios/sequences, counters, "return X on 1st call, Y on 2nd") become a shared-mutable-state concurrency bug farm: lost updates, wrong scenario transitions under concurrent hits, state bleeding across test runs. (b) **Request logging** captures every request+body for the UI; at real traffic this becomes unbounded write amplification + storage growth, slow writes on the request path, and a UI that tries to render 1M rows.

**Why it happens:**
Scenario state held in plain mutable fields/maps without atomic transitions; logging done **synchronously** in the request path with full body capture and no retention/cap; querying logs without indexing/pagination.

**How to avoid:**
- Stateful transitions via atomic CAS / per-scenario lock (`ReentrantLock`, not `synchronized` — pinning, Pitfall 4) or a single-writer model; make state explicitly scoped and resettable per scenario.
- **Async, bounded, sampled logging:** write logs off the request path (ring buffer / async appender / bounded queue with drop policy), cap captured body size, apply **retention** (time/row cap, rolling delete), and index + paginate the query side. Treat logging as best-effort observability, never blocking the mock response.
- Make logging level/body-capture configurable per mock so high-traffic mocks can disable body capture.

**Warning signs:**
Scenario tests flaky under concurrency; log table is the biggest table within a week; request latency tracks log-table size; UI log view times out; disk fills.

**Phase to address:** Logging basics **P5** (bounded + retention from day one); stateful concurrency at **F-State**. Choose the locking primitive consistently with P3/P4 threading decisions.

---

### Pitfall 10: Spring Boot 4.x / JDK 21 scripting & framework gotchas

**What goes wrong:**
Reaching for `javax.script` Nashorn (gone), or stale Spring 5 assumptions. Specifically: Nashorn was **removed in JDK 15** (HIGH); GraalVM's JSR-223 `ScriptEngine` is **no longer bundled as of GraalVM JDK 21** — you must add `org.graalvm.js:js-scriptengine` explicitly (HIGH). GraalJS on a **stock HotSpot JDK 21** (no Graal compiler) runs in interpreter/fallback mode → much slower script execution, surprising under load. Plus Boot 4 baseline/path-matching defaults (`PathPattern` is default since Spring 6, `AntPathMatcher` deprecated — HIGH).

**Why it happens:**
Tutorials predate Nashorn removal; assuming "JVM has a JS engine"; not realizing GraalJS peak performance needs the Graal JIT; Boot 4 changing defaults from older guides.

**How to avoid:**
- Choose the script runtime deliberately: GraalVM **polyglot `Context`** (preferred — finer security control) over JSR-223. If you must use JSR-223, add the `js-scriptengine` dependency explicitly.
- Pin exact **Spring Boot 4.x** and **JDK 21** versions from official sources (PROJECT notes "确切小版本在研究阶段以官方源核对"); confirm Boot 4's GA + its GraalVM/Truffle dependency expectations.
- Decide deployment runtime: run on **GraalVM (JDK 21)** if script performance matters, or budget for interpreter-mode slowness on HotSpot; benchmark early.
- Don't rely on `AntPathMatcher` behaviors; design for `PathPattern` semantics (also relevant to Pitfall 1).

**Warning signs:**
`getEngineByName("nashorn")` returns null; `ClassNotFound`/no engine for JS; scripts 10–50× slower than expected on HotSpot; path-matching behavior differs from old Spring docs.

**Phase to address:** **P2** (script runtime choice) + cross-cutting environment decision made in **P1**.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Run scripts with `allowAllAccess` / plain `GroovyShell` | Scripting "just works" fast | RCE on shared server; full rewrite + incident | **Never** |
| `Thread.sleep` on the serving thread for fault delay | Trivial to implement | Carrier/thread-pool starvation, server hang under load | Never in shared deploy; only a throwaway spike |
| Mock dispatch + admin API on one port/context | One server, simpler config | Admin hijack/collision; painful retro-split | Single-user local dev only; not for team deploy |
| In-place mutation of live routing map on save | Easiest "live reload" | Torn reads, races, stale cache | Never under concurrent read traffic |
| Trust H2 `MODE=PostgreSQL` as the portability gate | No PG infra in CI | Prod-only failures, JSON/type surprises | Only with a parallel Testcontainers-PG CI job |
| Synchronous full-body request logging | Simple, complete logs | Latency tied to log size; disk blowup | Tiny scale / demo only; cap+async before P5 ship |
| String-equality JSON body matching | Quick to code | False non-matches (whitespace/order/charset) | Throwaway prototype only |
| `synchronized` around registry/cache hot path | Familiar | VT pinning on JDK 21 → starvation | Only if VT disabled there and documented |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| GraalVM JS engine | Using bundled JSR-223 `ScriptEngine` (removed from GraalVM JDK 21 default) | Add `org.graalvm.js:js-scriptengine` explicitly, or use polyglot `Context` |
| GraalVM sandbox CPU/mem limits | Assuming `sandbox.MaxCPUTime`/`MaxIsolateMemory` work on stock CE/HotSpot | Those isolate hard-limits need Oracle GraalVM; on plain JDK 21 use thread timeout + interrupt + `context.close(true)` |
| H2 ↔ PostgreSQL | `::json` casts, `DATEADD`, partial indexes, `TEXT`=`VARCHAR` assumptions | Hibernate `@JdbcTypeCode(SqlTypes.JSON)`, Flyway/Liquibase portable DDL, Testcontainers-PG CI |
| Hibernate JSON mapping | Letting default DDL type drift across H2/PG/Oracle | Pin column definition; verify round-trip on both engines |
| Spring MVC routing | Relying on `AntPathMatcher` ordering for mock precedence | Implement own deterministic priority model; keep admin plane separate |
| Servlet request body | Reading input stream twice (match + log) | Cache body once via wrapper with size cap |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Blocking fault-delay on serving/virtual thread | P99 cliff, hangs, no `jstack` block report | Async scheduled response; bulkhead platform pool; `ReentrantLock` | ~256 concurrent delayed requests (carrier cap) |
| Full body buffered for matching/logging | Heap spikes, OOM | Cap body size; stream; sample logging | Large uploads × moderate concurrency |
| Unbounded request log table | Slow writes, UI timeouts, disk full | Async + retention + pagination + indexes | Days of real traffic / ~1M rows |
| GraalJS on HotSpot (no Graal JIT) | Scripts 10–50× slower than expected | Run on GraalVM, or budget interpreter cost; cache compiled `Source` | Under script-heavy concurrency |
| Re-compiling script/template every request | High CPU, GC churn | Cache compiled `Source`/template keyed by config version | Moderate traffic on scripted mocks |
| Linear scan over all stubs per request | Latency grows with mock count | Index by method+path prefix before fine matching | Hundreds–thousands of stubs |

## Security Mistakes

| Mistake | Risk | Prevention |
|---------|------|------------|
| Script engine with host/FS/exec access | RCE, secret theft, host takeover on shared server | Deny-by-default host access; tiny audited binding; JS over Groovy for v1 |
| No script CPU/mem/timeout limit | DoS — one mock hangs the team's server | Watchdog timeout + interrupt + `context.close(true)`; bounded pool; output cap |
| Admin/control API reachable via mock catch-all | Privilege escalation, config tampering | Physically separate plane/port; reserve non-claimable admin prefix |
| SSRF via templates/scripts fetching URLs | Internal network pivot from mock server | Disallow outbound IO in scripts (`allowIO(false)`); no URL-fetch helpers in v1 |
| Template injection (`${...}` evaluating arbitrary expressions) | Code exec via template engine (e.g. SpEL/EL) | Use a logic-less/escaped template engine; never feed user template into SpEL |
| Storing/echoing secrets in mock responses or logs | Leakage to shared team UI | Don't capture auth headers by default; redaction in logs |
| Stack traces / engine internals in mock 404/500 | Info disclosure of internal paths | Custom safe default responses (Pitfall 6) |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| Silent wrong-mock-wins matching | "My mock isn't hit," hours lost | Dry-run/"explain match" view; visible priority + tie warnings |
| No feedback when save didn't take effect (stale cache) | Distrust of "live reload"; restarts | Show config version/"active since"; confirm propagation |
| Cryptic script errors surfaced as 500 | Can't debug their own script | Capture script error → friendly message + line + test-run sandbox in UI |
| Editing a mock another teammate is using, no awareness | Surprise breakage in shared config | Show last-editor/updatedAt; optimistic-lock conflict warning |
| Body matcher fails with no diff shown | Guesswork on why no match | Show expected-vs-actual body diff in dry-run |

## "Looks Done But Isn't" Checklist

- [ ] **Catch-all dispatch:** Often missing admin-plane isolation — verify admin API + UI reachable while a `/**`-ish mock exists, and that a mock *cannot* claim the admin prefix.
- [ ] **Scripting sandbox:** Often missing resource limits — verify a `while(true)` and an OOM script are killed by timeout and don't take down other requests.
- [ ] **Scripting sandbox:** Often missing host-access denial — verify a script attempting `exec`/file read/class lookup fails.
- [ ] **Fault delay:** Often missing async/bulkhead — verify N concurrent max-delay mocks don't starve the pool (run with `-Djdk.tracePinnedThreads=full`).
- [ ] **Live reload:** Often missing cache invalidation — verify edit→save returns NEW response immediately and across a second instance.
- [ ] **Live reload:** Often missing concurrency safety — verify save under read load throws nothing and serves consistent config.
- [ ] **Matching:** Often missing deterministic priority — verify overlapping stubs resolve the same way every restart.
- [ ] **Body matching:** Often missing charset/semantic handling — verify non-ASCII + whitespace/key-order JSON still matches; large body capped not OOM.
- [ ] **Persistence:** Often missing real-PG validation — verify schema + JSON columns on a Testcontainers PostgreSQL, not just H2.
- [ ] **Logging:** Often missing retention/caps — verify body size cap + retention purge + paginated query.

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Unsandboxed scripting shipped | HIGH | Disable scripting feature flag immediately; rotate any reachable secrets; rebuild on deny-by-default Context; security review before re-enable |
| Admin API hijacked by mock path | MEDIUM | Hotfix admin prefix reservation/validation; move admin to separate port; audit existing mocks for collisions |
| Virtual-thread carrier starvation | MEDIUM | Disable VT (`spring.threads.virtual.enabled=false`) or move delays/scripts to platform bulkhead pool; swap `synchronized`→`ReentrantLock` on hot path |
| Stale cache after live reload | LOW–MEDIUM | Add config-version cache keys + atomic snapshot swap; add cross-instance version poll |
| H2-only validated, PG breaks | MEDIUM–HIGH | Stand up Testcontainers-PG CI; fix dialect/JSON/type issues; replace raw SQL with portable mappings |
| Request-log table blowup | LOW–MEDIUM | Add retention purge + index + pagination; switch logging to async/bounded; sample high-traffic mocks |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| 1. Catch-all vs admin collision | P1 | Admin/UI reachable with broad mock present; admin prefix unclaimable |
| 2. Unsandboxed scripting (RCE) | P2 (gate) | exec/FS/class-lookup scripts denied; security review sign-off |
| 3. Script resource exhaustion | P2 (gate) | `while(true)`/OOM script killed by timeout; other requests unaffected |
| 4. VT pinning from fault delays | P3 (model set in P1) | No carrier starvation at high concurrent delay; no `VirtualThreadPinned` events |
| 5. Live-reload races / stale cache | P4 (snapshot model in P1) | Edit reflected immediately + across instances; no exceptions under load |
| 6. Matching ambiguity/specificity | P1 | Deterministic resolution across restarts; dry-run explains winner |
| 7. Body matching (charset/large) | P1 (caps in P5) | Non-ASCII/semantic match works; large body capped, no OOM |
| 8. H2→PG portability | P4 (switch F-PG) | Testcontainers-PG CI green incl. JSON columns |
| 9. Stateful concurrency / log volume | P5 logging; F-State concurrency | Bounded+retained logs; scenario state correct under concurrency |
| 10. Boot 4 / JDK 21 / Nashorn | P2 + P1 env decision | Script engine resolves; versions pinned from official source; perf benchmarked |

## Sources

- GraalVM Security Guide — Sandboxing (CONSTRAINED/ISOLATED/UNTRUSTED, `sandbox.MaxCPUTime`, `MaxIsolateMemory`, resource-exhaustion semantics): https://www.graalvm.org/latest/security-guide/sandboxing/ ; SandboxPolicy API: https://www.graalvm.org/sdk/javadoc/org/graalvm/polyglot/SandboxPolicy.html
- GraalVM JS — Nashorn Migration Guide (secure-by-default, `nashorn-compat` caution): https://www.graalvm.org/latest/reference-manual/js/NashornMigrationGuide/ ; ScriptEngine Implementation (not bundled as of GraalVM JDK 21; add `js-scriptengine`): https://www.graalvm.org/latest/reference-manual/js/ScriptEngine/
- Virtual-thread pinning / carrier starvation: Netflix TechBlog "Java 21 Virtual Threads — Dude, Where's My Lock?" https://netflixtechblog.com/java-21-virtual-threads-dude-wheres-my-lock-3052540e231d ; JEP 491 (fixed in JDK 24): https://openjdk.org/jeps/491 ; "Carrier Pinning Trap" (bulkhead pattern) https://azguards.com/distributed-systems/the-carrier-pinning-trap-diagnosing-virtual-thread-starvation-in-spring-boot-3-migrations/ ; Java 24 pinning revisited https://mikemybytes.com/2025/04/09/java24-thread-pinning-revisited/
- Spring Framework — Mapping Requests / PathPattern precedence (`/**` sorted last, specificity scoring, AntPathMatcher deprecated): https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-requestmapping.html ; SO wildcard precedence discussions
- WireMock — Stubbing & request matching (priority, "most recently added" default, catch-all): https://wiremock.org/2.x/docs/stubbing/ ; Request Matching: https://oleg-nenashev.github.io/wiremock.org/docs/request-matching/
- H2 ↔ PostgreSQL portability: H2 Data Types & Advanced (compatibility limits, JSON `FORMAT JSON`): https://h2database.github.io/html/datatypes.html , https://h2database.github.io/html/advanced.html ; H2 issue #3930 (`::json` cast incompatible) https://github.com/h2database/h2database/issues/3930 ; Hibernate 6.2 migration (SqlTypes.JSON DDL changes) https://github.com/hibernate/hibernate-orm/blob/6.2/migration-guide.adoc ; "H2 tests pass, PostgreSQL fails" https://docs.bswen.com/blog/2026-03-08-h2-postgresql-test-mismatch/
- Project spec: `.planning/PROJECT.md` (stack, scope, H2-abstraction goal, template+script dual response)

---
*Pitfalls research for: self-hosted REST/HTTP API mock & dynamic response service (custom engine, JDK 21 + Spring Boot 4.x + embedded scripting + H2)*
*Researched: 2026-06-19*
