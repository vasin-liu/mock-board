# Phase 2: 端到端最小骨架 (end-to-end-skeleton) - Pattern Map

**Mapped:** 2026-06-22
**Files analyzed:** 20 (10 production backend, 5 frontend, 5 representative tests)
**Analogs found:** 14 / 20 (6 are net-new patterns with no in-repo analog — see "No Analog Found")

> Stack reminders for the planner (from CLAUDE.md / RESEARCH): Spring Boot 4.1 servlet MVC,
> **Jackson 3** (`tools.jackson.*` — inject the `ObjectMapper`, do not assume `com.fasterxml.jackson`
> defaults), Spring Data JPA seam, Bean Validation, JUnit Jupiter 6 (`RestClient` @ RANDOM_PORT).
> Frontend: Vite 8 + React 19 + TS + **AntD 6.4.5** (new dep). All excerpts below are real
> Phase-1 code with file paths + line numbers; copy the *shape*, not verbatim.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `engine/routing/Route.java` (NEW) | model (record) | data-holder | `domain/MockConfig.java` | role-match |
| `engine/routing/RoutingTable.java` (NEW) | model / lookup | transform | `domain/MockConfig.java` + `RouteRegistry.rebuild` stream | partial |
| `engine/routing/PathNormalizer.java` (NEW) | utility | transform | RESEARCH Pattern 3 (no in-repo util) | no-analog |
| `engine/routing/RouteRegistry.java` (NEW) | store / service | event-driven | `repository.findByEnabledTrue()` usage (no stateful registry yet) | partial |
| `dispatch/MockDispatchFilter.java` (NEW) | middleware (servlet filter) | request-response | RESEARCH Pattern 1 (no filter yet); plumbing analog `config/DualConnectorConfig.java` | partial |
| `dispatch/` filter `@Bean` registration (NEW) | config | — | `config/DualConnectorConfig.java` | exact |
| `admin/MockEndpointService.java` (NEW) | service | CRUD | `admin/MockEndpointController.create()` (inline logic to extract) | role-match |
| `admin/MockEndpointController.java` (MOD) | controller | CRUD | itself (existing `create`/`list`) | exact (self) |
| `admin/GlobalExceptionHandler.java` (MOD) | middleware (advice) | request-response | itself (existing `@ExceptionHandler`) | exact (self) |
| `domain/MockConfig.java` (MOD) | model (record) | data-holder | itself | exact (self) |
| `admin/dto/CreateMockEndpointRequest.java` (MOD) | model (DTO) | request-response | itself | exact (self) |
| `admin/dto/MockEndpointResponse.java` (likely UNCHANGED) | model (DTO) | request-response | itself (`config` already carries new fields) | exact (self) |
| `mock-board-ui/src/api/endpoints.ts` (NEW) | utility (api client) | request-response | RESEARCH Code Examples (no api layer yet) | no-analog |
| `mock-board-ui/src/components/EndpointTable.tsx` (NEW) | component | CRUD (read+filter) | `src/App.tsx` (shell) + RESEARCH AntD Table example | partial |
| `mock-board-ui/src/components/CreateEndpointModal.tsx` (NEW) | component | CRUD (create) | `src/App.tsx` + RESEARCH AntD Form-in-Modal example | partial |
| `mock-board-ui/src/main.tsx` (MOD) | provider | — | itself (`createRoot().render`) | exact (self) |
| `mock-board-ui/src/App.tsx` (MOD) | component | — | itself | exact (self) |
| `test/.../PathNormalizerTest.java` + `RoutingTableTest.java` (NEW) | test (pure unit) | — | (none — all existing tests are `@SpringBootTest`) | no-analog |
| `test/.../MockDispatchIT.java` / `PlaneIsolationIT.java` / `LiveReloadIT.java` (NEW) | test (integration, dual-port) | request-response | `config/DualConnectorStartupTest.java` | exact |
| `test/.../MockEndpointApiTest.java` (MOD, +body/contentType +409) + frontend `*.test.tsx` (NEW) | test | CRUD | `MockEndpointApiTest` / `App.smoke.test.tsx` | exact (self) / role-match |

---

## Pattern Assignments

### `engine/routing/Route.java` (NEW — model, record)

**Analog:** `domain/MockConfig.java` (the project's record-with-Javadoc convention)

**Record + Javadoc pattern** (`domain/MockConfig.java` lines 16-18):

```16:18:src/main/java/com/mockboard/domain/MockConfig.java
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(String description) {
}
```

**Apply:** `Route` is an immutable carrier of `(String body, String contentType)` — status fixed 200
in Phase 2 (D-01), so do **not** add a status field. No Jackson annotation needed (it is never
serialized — it is the in-memory match result, written to the response by the filter). Handle a
null `body`/`contentType` gracefully at the dispatch boundary (RESEARCH Open Question 1): treat null
body as empty string, null contentType as a safe default.

---

### `engine/routing/RoutingTable.java` (NEW — immutable lookup)

**Analog:** record convention from `MockConfig`; the index-build shape comes from RESEARCH Pattern 2.

**Repository read used to build the snapshot** (`repository/MockEndpointRepository.java` lines 14-19):

```14:19:src/main/java/com/mockboard/repository/MockEndpointRepository.java
public interface MockEndpointRepository extends JpaRepository<MockEndpoint, UUID> {

    Optional<MockEndpoint> findByMethodAndPath(String method, String path);

    List<MockEndpoint> findByEnabledTrue();
}
```

**Core pattern (from RESEARCH Pattern 2 — no in-repo analog):** hold an `unmodifiableMap` / `Map.copyOf`
keyed `method + " " + normalizedPath`; expose `match(method, path) → Route|null`. Keep it a plain
`Map` for Phase 2 (D-10); Phase 3 layers multi-dimensional matching on this same read shape.
Build the index from `findByEnabledTrue()` (reuse — do not add a new query). Never mutate in place
(Anti-Pattern 2) — always construct a fresh table.

---

### `engine/routing/PathNormalizer.java` (NEW — utility)

**Analog:** none in repo (first pure static util). Use RESEARCH Pattern 3 verbatim shape:

```java
// RESEARCH 02-RESEARCH.md Pattern 3 (D-11): leading '/', strip trailing '/' except root, case-sensitive
static String normalize(String raw) {
    String p = (raw == null || raw.isBlank()) ? "/" : raw;
    if (!p.startsWith("/")) p = "/" + p;
    if (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
    return p;
}
```

**Critical (Pitfall 3):** the SAME method must be called on the write side (in `MockEndpointService`
before persist + before the snapshot key) and the read side (in `MockDispatchFilter` on
`getRequestURI()`). One shared utility, two call sites.

---

### `engine/routing/RouteRegistry.java` (NEW — store / registry)

**Analog:** no stateful in-memory bean exists yet; the repository-stream shape is from RESEARCH Pattern 2.

**Write path (from RESEARCH Pattern 2):**

```java
private final AtomicReference<RoutingTable> routingRef = new AtomicReference<>(/* empty table */);
public RoutingTable current() { return routingRef.get(); }          // lock-free read (dispatch)
public void rebuild() {                                              // synchronous, on create
    Map<String, Route> idx = repository.findByEnabledTrue().stream().collect(toUnmodifiableMap(
        e -> e.getMethod() + " " + PathNormalizer.normalize(e.getPath()),
        e -> new Route(e.getConfig().body(), e.getConfig().contentType())));
    routingRef.set(new RoutingTable(idx));                           // atomic swap, no torn reads
}
```

**Constructor-injection convention** (copy from `admin/MockEndpointController.java` lines 32-36 —
single `final` field, constructor injection, no `@Autowired`):

```32:36:src/main/java/com/mockboard/admin/MockEndpointController.java
    private final MockEndpointRepository repository;

    public MockEndpointController(MockEndpointRepository repository) {
        this.repository = repository;
    }
```

**Initial population:** build the first snapshot on `ApplicationReadyEvent` (after Flyway + JPA up) so
the seeded `/hello` row is routable at startup. Rebuild trigger = **direct synchronous call** from
`MockEndpointService.create()` (deterministic LIVE-01; do NOT use `@Async`).

---

### `dispatch/MockDispatchFilter.java` (NEW — servlet filter middleware)

**Analog:** no filter exists; servlet/connector plumbing convention from `config/DualConnectorConfig.java`.
Core logic from RESEARCH Pattern 1.

**Filter + `@Bean` registration convention** — mirror `DualConnectorConfig`'s
`@Configuration(proxyBeanMethods=false)` + `@Bean` + `@Value("${mock.port:8081}")` exactly
(`config/DualConnectorConfig.java` lines 22-34):

```22:34:src/main/java/com/mockboard/config/DualConnectorConfig.java
@Configuration(proxyBeanMethods = false)
public class DualConnectorConfig {

    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> mockPortConnectorCustomizer(
            @Value("${mock.port:8081}") int mockPort) {
        return factory -> {
            Connector connector = new Connector("org.apache.coyote.http11.Http11NioProtocol");
            connector.setPort(mockPort);
            factory.addAdditionalConnectors(connector);
        };
    }
}
```

**Core dispatch pattern (RESEARCH Pattern 1):** `extends OncePerRequestFilter`; branch on
`req.getLocalPort() != mockPort → chain.doFilter(); return;` (admin pass-through). On the mock port:
normalize path → `registry.current().match(method, path)` → hit writes `200 + contentType + body`,
miss writes the **fixed 404 JSON** `{error,method,path}` via the injected Jackson-3 `ObjectMapper`.
**Never call `chain.doFilter` on the mock branch** (Anti-Pattern: re-opens the admin-hijack pitfall).
Register via `FilterRegistrationBean` with `addUrlPatterns("/*")`, `setOrder(HIGHEST_PRECEDENCE)`,
`setDispatcherTypes(REQUEST, ERROR)`.

**Do NOT** reuse `GlobalExceptionHandler` / ProblemDetail for the mock 404 (D-03) — the mock plane is
deliberately a plain JSON contract, separate from the admin RFC-7807 contract.

---

### `admin/MockEndpointService.java` (NEW — service, CRUD)

**Analog:** the inline create logic currently in `admin/MockEndpointController.create()` — extract it
into a service and add `PathNormalizer.normalize(path)` before save + `registry.rebuild()` after save.

**Logic to lift** (`admin/MockEndpointController.java` lines 50-64):

```50:64:src/main/java/com/mockboard/admin/MockEndpointController.java
    @PostMapping
    public ResponseEntity<MockEndpointResponse> create(@Valid @RequestBody CreateMockEndpointRequest request,
                                                       UriComponentsBuilder uriBuilder) {
        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setMethod(request.method());
        endpoint.setPath(request.path());
        endpoint.setPriority(request.priority() != null ? request.priority() : 5);
        endpoint.setEnabled(request.enabled() != null ? request.enabled() : true);
        endpoint.setConfig(request.config() != null ? request.config() : new MockConfig(null));
        endpoint.setUpdatedBy("system");

        MockEndpoint saved = repository.save(endpoint);
        URI location = uriBuilder.path("/api/endpoints/{id}").buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(MockEndpointResponse.from(saved));
    }
```

**Service shape:** `create(...)` → set fields → `endpoint.setPath(PathNormalizer.normalize(request.path()))`
→ `repository.save(endpoint)` → `registry.rebuild()` → return saved entity. Note `new MockConfig(null)`
becomes `new MockConfig(null, null, null)` after the record gains fields — update this call site.
Keep `UNIQUE(method,path)` reliance (D-12); the `DataIntegrityViolationException` propagates to the
advice. Constructor-inject `MockEndpointRepository` + `RouteRegistry` (same single-`final`-field
convention shown above).

---

### `admin/MockEndpointController.java` (MOD — controller, CRUD)

**Analog:** itself. Thin the `create` handler to delegate to `MockEndpointService` (keep `@Valid`,
`@PostMapping`, `ResponseEntity.created(location)`, `MockEndpointResponse.from`). `list()`
(lines 38-41) is reused as-is by EP-04 (frontend filters client-side; no backend query param — D-06).

```38:41:src/main/java/com/mockboard/admin/MockEndpointController.java
    @GetMapping
    public List<MockEndpointResponse> list() {
        return repository.findAll().stream().map(MockEndpointResponse::from).toList();
    }
```

---

### `admin/GlobalExceptionHandler.java` (MOD — advice, +409)

**Analog:** itself. Add one `@ExceptionHandler` following the exact `ProblemDetail.forStatusAndDetail`
+ `setTitle` shape already used for 404 (lines 23-28):

```23:28:src/main/java/com/mockboard/admin/GlobalExceptionHandler.java
    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail handleNotFound(EntityNotFoundException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        detail.setTitle("Resource Not Found");
        return detail;
    }
```

**Add (D-12, from RESEARCH Code Examples):**

```java
@ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
ProblemDetail handleDuplicate(DataIntegrityViolationException ex) {
    ProblemDetail d = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
        "An endpoint with this method and path already exists.");
    d.setTitle("Conflict");
    return d;
}
```

---

### `domain/MockConfig.java` (MOD — record, +fields)

**Analog:** itself. Extend the positional record with `body` + `contentType` (D-01), keeping the
`@JsonIgnoreProperties(ignoreUnknown = true)` (already present — see lines 16-18 above). Records are
positional, so the existing seed JSON `{"description":...}` deserializes the new keys to `null`
(forward-compatible — Pitfall 4; do NOT touch `V1__init.sql`). Update every constructor call site:
`MockEndpointController` line 58 (`new MockConfig(null)`) and tests in `MockEndpointApiTest`
(line 54) / `MockEndpointRepositoryH2Test` (lines 33/40/48).

---

### `admin/dto/CreateMockEndpointRequest.java` (MOD — DTO, +validation)

**Analog:** itself. The Bean-Validation-on-a-record pattern is already in place (lines 12-17):

```12:17:src/main/java/com/mockboard/admin/dto/CreateMockEndpointRequest.java
public record CreateMockEndpointRequest(
        @NotBlank String method,
        @NotBlank String path,
        MockConfig config,
        Integer priority,
        Boolean enabled) {
```

**Extend (Security V5, RESEARCH §Security):** constrain `method` to a verb allow-list, add a
`contentType` strict pattern `^[\w.+-]+/[\w.+-]+$` (reject CRLF → header-injection, Pitfall 5),
and a `@Size` cap on `body`. Body/contentType travel inside the nested `config` object (the UI posts
`{ method, path, config: { contentType, body } }` — RESEARCH UI example), so place the new
constraints on the `MockConfig` fields or validate `config` with `@Valid`.

`MockEndpointResponse.java` needs **no change** — it already returns the whole `config` record
(lines 25-37), so new fields surface automatically.

---

### `mock-board-ui/src/main.tsx` (MOD) + `App.tsx` (MOD) — provider + host

**Analog:** itself. Current root (lines 6-10):

```6:10:mock-board-ui/src/main.tsx
createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
```

**Change (RESEARCH §App shell — AntD 6 requires the `<App>` context for static `message`):** wrap with
`<ConfigProvider><AntApp><App/></AntApp></ConfigProvider>` (import `{ App as AntApp, ConfigProvider } from 'antd'`).
`App.tsx` (currently the static shell, lines 7-14) becomes the single-page host rendering
`<CreateEndpointModal>` + `<EndpointTable>` and owning the fetched list state (refetch after create → LIVE-01 UX).

---

### `mock-board-ui/src/api/endpoints.ts` (NEW) + `EndpointTable.tsx` (NEW) + `CreateEndpointModal.tsx` (NEW)

**Analog:** no api/component layer exists beyond the `App.tsx` shell — use the **RESEARCH Code Examples**
verbatim as the starting shape (they are Context7-verified AntD 6 snippets):
- `api/endpoints.ts`: native `fetch` GET/POST `/api/endpoints` (defer TanStack/axios). POST body shape
  `{ method, path, config: { contentType, body } }`; 201 → success, 409 → duplicate, 400 → validation.
- `EndpointTable.tsx`: AntD `Table` + `Input.Search` client-side `useMemo` filter on method/path (EP-04, D-06)
  — RESEARCH "AntD Table + client-side search" example.
- `CreateEndpointModal.tsx`: AntD `Form`-in-`Modal` with `Select` (method), `Input` (path/contentType),
  `Input.TextArea` (body) — RESEARCH "AntD Form inside a Modal" example. Monaco is OUT (D-07).

**Install gate:** AntD `6.4.5` flagged SUS (`too-new` false positive) — planner adds one
`checkpoint:human-verify` before `npm install antd @ant-design/icons` (RESEARCH §Package Legitimacy).

---

### Tests

#### Integration (dual-port) — `MockDispatchIT` / `PlaneIsolationIT` / `LiveReloadIT` (NEW)

**Analog:** `config/DualConnectorStartupTest.java` — copy the free-port `@DynamicPropertySource` +
`RestClient`-against-`mock.port` harness exactly (lines 28-34, 51-66):

```28:34:src/test/java/com/mockboard/config/DualConnectorStartupTest.java
    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }
```

```60:66:src/test/java/com/mockboard/config/DualConnectorStartupTest.java
    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
```

- `MockDispatchIT`: hit a configured path on `mock.port` → assert `200` + body + Content-Type (RESP-04);
  hit unknown → `404` `{error,method,path}` (D-03).
- `PlaneIsolationIT`: `GET /api/endpoints` on `mock.port` → 404 JSON (not admin list) — Success Criterion 3.
- `LiveReloadIT`: POST create on `server.port`, then **immediately** GET on `mock.port` → hit (LIVE-01).

Use the `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `@Value("${local.server.port}")` setup from
this analog; add a parallel `@Value("${mock.port}")` for the dispatch-plane `RestClient`.

#### Admin API integration — `MockEndpointApiTest` (MOD)

**Analog:** itself. Add a 409-duplicate test and body/contentType assertions, following the existing
`RestClient` + `exchange((req,res) -> res.getStatusCode())` style (lines 47-75 cover create / 400; mirror for 409).
Note the existing "unique path per run" guard (lines 51-54) — keep it.

#### Pure unit — `PathNormalizerTest` / `RoutingTableTest` (NEW)

**Analog:** **none** — every existing backend test is `@SpringBootTest`. These should be plain
JUnit Jupiter (no Spring context) — just `@Test` + AssertJ `assertThat`. Cover D-11
(`/orders` matches `/orders/`; case-sensitive miss) and D-08 (`match` + atomic rebuild).

#### Frontend component — `EndpointTable.test.tsx` / `CreateEndpointModal.test.tsx` (NEW)

**Analog:** `App.smoke.test.tsx` — copy the `render` + `screen.getByRole` + Vitest `describe/it/expect`
shape (lines 1-10):

```1:10:mock-board-ui/src/App.smoke.test.tsx
import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import App from './App'

describe('App smoke', () => {
  it('renders the mock-board shell heading', () => {
    render(<App />)
    expect(screen.getByRole('heading', { name: 'mock-board' })).toBeInTheDocument()
  })
})
```

Wrap AntD components under test in `<AntApp>` so static `message` has its context. Add the Vite dev
proxy `/api → http://localhost:8080` for component/dev runs (RESEARCH Wave-0 gap).

---

## Shared Patterns

### Constructor injection (no `@Autowired`)
**Source:** `admin/MockEndpointController.java` lines 32-36
**Apply to:** `MockEndpointService`, `RouteRegistry`, `MockDispatchFilter` (single `final` field(s),
one constructor).

### Record + Javadoc + `@JsonIgnoreProperties` for persisted JSON
**Source:** `domain/MockConfig.java` lines 16-18
**Apply to:** `MockConfig` (extension), `Route` (record but NOT serialized → no Jackson annotation).

### Bean registration via `@Configuration(proxyBeanMethods=false)` + `@Value("${mock.port:8081}")`
**Source:** `config/DualConnectorConfig.java` lines 22-34
**Apply to:** the `FilterRegistrationBean<MockDispatchFilter>` bean — read the same `mock.port`
property to key the filter's port branch.

### Admin error contract = ProblemDetail (RFC 7807) — mock plane deliberately separate (D-03)
**Source:** `admin/GlobalExceptionHandler.java` lines 20-43
**Apply to:** admin 409 (D-12) uses ProblemDetail; the mock-plane 404 is hand-written JSON in the
filter via Jackson 3 `ObjectMapper` — never routed through the advice.

### Dual-port test harness (free port + `RestClient`)
**Source:** `config/DualConnectorStartupTest.java` lines 25-66
**Apply to:** `MockDispatchIT`, `PlaneIsolationIT`, `LiveReloadIT`.

### Storage seam — all DB access through the JPA repository
**Source:** `repository/MockEndpointRepository.java` lines 14-19
**Apply to:** `RouteRegistry.rebuild()` (`findByEnabledTrue()`), `MockEndpointService` (`save`,
`findByMethodAndPath` for any pre-check). Never bypass the repository.

---

## No Analog Found

Planner should use RESEARCH.md patterns (cited per row) for these — they introduce capabilities the
Phase-1 codebase does not yet contain:

| File | Role | Data Flow | Reason | Use Instead |
|------|------|-----------|--------|-------------|
| `engine/routing/PathNormalizer.java` | utility | transform | No pure static util exists | RESEARCH Pattern 3 |
| `engine/routing/RouteRegistry.java` | store | event-driven | No stateful in-memory `AtomicReference` bean exists | RESEARCH Pattern 2 |
| `engine/routing/RoutingTable.java` | model/lookup | transform | No immutable in-memory index exists | RESEARCH Pattern 2 |
| `dispatch/MockDispatchFilter.java` | middleware | request-response | No servlet `Filter` exists (only a connector reservation) | RESEARCH Pattern 1 |
| `mock-board-ui/src/api/endpoints.ts` | utility | request-response | No frontend api/data layer exists | RESEARCH Code Examples (native fetch) |
| `PathNormalizerTest` / `RoutingTableTest` | test (pure unit) | — | All existing tests are `@SpringBootTest` | plain JUnit Jupiter + AssertJ |

> AntD components (`EndpointTable`, `CreateEndpointModal`) are classed *partial* rather than no-analog:
> the only existing component (`App.tsx`) is a static shell, but RESEARCH ships Context7-verified AntD 6
> snippets that serve as their concrete starting shape.

## Metadata

**Analog search scope:** `src/main/java/com/mockboard/**` (config, admin, admin/dto, domain, repository),
`src/test/java/com/mockboard/**`, `mock-board-ui/src/**`.
**Files scanned:** 18 Java sources/tests + 5 frontend files + `package.json` = 24 read.
**Pattern extraction date:** 2026-06-22
