# Phase 3: 多维匹配引擎与优先级 - Pattern Map

**Generated:** 2026-06-24
**Phase:** 03-multidimensional-matching
**Source documents:** 03-CONTEXT.md, 03-RESEARCH.md
**Codebase scan:** Phase 2 final state

---

## File Classification Table

| # | File (to create / modify) | Action | Category | Analog File |
|---|--------------------------|--------|----------|-------------|
| 1 | `engine/routing/RoutingTable.java` | MODIFY | Engine Core | self |
| 2 | `engine/routing/Route.java` | MODIFY | Engine Core | self |
| 3 | `engine/routing/RouteRegistry.java` | MODIFY | Engine Core | self |
| 4 | `engine/routing/PathNormalizer.java` | MODIFY | Engine Core | self |
| 5 | `engine/matching/MatchRequest.java` | CREATE | Engine Core – Value Object | `admin/dto/CreateMockEndpointRequest.java` (record DTO) |
| 6 | `engine/matching/MatchResult.java` | CREATE | Engine Core – Value Object | `engine/routing/Route.java` (record result) |
| 7 | `engine/matching/PathPatternClassifier.java` | CREATE | Engine Core – Matcher | `engine/routing/PathNormalizer.java` (static utility) |
| 8 | `engine/matching/PathMatcher.java` | CREATE | Engine Core – Matcher | `engine/routing/PathNormalizer.java` (static utility) |
| 9 | `engine/matching/QueryMatcher.java` | CREATE | Engine Core – Matcher | *(no close analog — see No Analog section)* |
| 10 | `engine/matching/HeaderMatcher.java` | CREATE | Engine Core – Matcher | *(no close analog — see No Analog section)* |
| 11 | `engine/matching/BodyMatcher.java` | CREATE | Engine Core – Matcher | *(no close analog — see No Analog section)* |
| 12 | `engine/matching/MatchScorer.java` | CREATE | Engine Core – Comparator | *(no close analog — see No Analog section)* |
| 13 | `dispatch/RequestBodyReader.java` | CREATE | Dispatch | `dispatch/MockDispatchFilter.java` (dispatch plane pattern) |
| 14 | `dispatch/MockDispatchFilter.java` | MODIFY | Dispatch | self |
| 15 | `dispatch/MockDispatchFilterConfig.java` | NO CHANGE | Dispatch | self |
| 16 | `domain/MockConfig.java` | MODIFY | Domain | self |
| 17 | `domain/GlobalSettings.java` | CREATE | Domain | `domain/MockEndpoint.java` (JPA entity) |
| 18 | `admin/GlobalSettingsController.java` | CREATE | Admin API | `admin/MockEndpointController.java` |
| 19 | `admin/GlobalSettingsService.java` | CREATE | Admin API | `admin/MockEndpointService.java` |
| 20 | `admin/dto/UpdateGlobalSettingsRequest.java` | CREATE | Admin DTO | `admin/dto/CreateMockEndpointRequest.java` |
| 21 | `admin/dto/GlobalSettingsResponse.java` | CREATE | Admin DTO | `admin/dto/MockEndpointResponse.java` |
| 22 | `admin/GlobalExceptionHandler.java` | MODIFY | Admin API | self |
| 23 | `admin/MockEndpointController.java` | MODIFY | Admin API | self |
| 24 | `admin/MockEndpointService.java` | MODIFY | Admin API | self |
| 25 | `admin/dto/CreateMockEndpointRequest.java` | MODIFY | Admin DTO | self |
| 26 | `admin/dto/MockEndpointResponse.java` | MODIFY | Admin DTO | self |
| 27 | `repository/MockEndpointRepository.java` | MODIFY | Repository | self |
| 28 | `repository/GlobalSettingsRepository.java` | CREATE | Repository | `repository/MockEndpointRepository.java` |
| 29 | `db/migration/V2__drop_method_path_unique.sql` | CREATE | Database Migration | `db/migration/V1__init.sql` |
| 30 | `resources/application.yml` | MODIFY | Config | self |
| 31 | `mock-board-ui/src/components/CreateEndpointDrawer.tsx` | CREATE | UI Component | `components/CreateEndpointModal.tsx` |
| 32 | `mock-board-ui/src/components/EndpointTable.tsx` | MODIFY | UI Component | self |
| 33 | `mock-board-ui/src/components/GlobalFallbackSettings.tsx` | CREATE | UI Component | `components/EndpointTable.tsx` (AntD composition) |
| 34 | `mock-board-ui/src/App.tsx` | MODIFY | UI Entry | self |
| 35 | `test/.../engine/matching/MatchScorerTest.java` | CREATE | Unit Test | `engine/routing/RoutingTableTest.java` |
| 36 | `test/.../engine/matching/PathMatcherTest.java` | CREATE | Unit Test | `engine/routing/RoutingTableTest.java` |
| 37 | `test/.../engine/routing/PathNormalizerTest.java` | MODIFY | Unit Test | self |
| 38 | `test/.../engine/matching/QueryMatcherTest.java` | CREATE | Unit Test | `engine/routing/RoutingTableTest.java` |
| 39 | `test/.../engine/matching/HeaderMatcherTest.java` | CREATE | Unit Test | `engine/routing/RoutingTableTest.java` |
| 40 | `test/.../engine/matching/BodyMatcherTest.java` | CREATE | Unit Test | `engine/routing/RoutingTableTest.java` |
| 41 | `test/.../dispatch/FallbackDispatchIT.java` | CREATE | Integration Test | `dispatch/MockDispatchIT.java` |
| 42 | `test/.../dispatch/LiveReloadConcurrencyIT.java` | CREATE | Integration Test | `dispatch/LiveReloadIT.java` |
| 43 | `test/.../admin/MockEndpointApiTest.java` | MODIFY | Integration Test | self |
| 44 | `mock-board-ui/src/components/CreateEndpointDrawer.test.tsx` | CREATE | Frontend Test | `components/CreateEndpointModal.test.tsx` |
| 45 | `mock-board-ui/src/components/EndpointTable.test.tsx` | MODIFY | Frontend Test | self |
| 46 | `pom.xml` | MODIFY | Build | self |

**Total: 46 files (21 CREATE, 25 MODIFY)**

---

## Pattern Assignments

### 1. `engine/routing/RoutingTable.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Replace `Map<String, Route>` + `match(String method, String normalizedPath)` with a `List<IndexedRoute>` carrying compiled matchers; `match(MatchRequest)` returns `Optional<MatchResult>`. Fold `FallbackConfig` inside `RoutingTable` for single-snapshot LIVE-02 compliance.

**Existing pattern to keep:**
```java
// src/main/java/com/mockboard/engine/routing/RoutingTable.java  lines 11-22
public final class RoutingTable {
    private final Map<String, Route> routes;
    public RoutingTable(Map<String, Route> routes) {
        this.routes = Map.copyOf(routes);  // immutable — preserve this invariant
    }
    public Route match(String method, String normalizedPath) {
        return routes.get(method + " " + normalizedPath);
    }
}
```

**New signature (extends pattern, does not break it):**
```java
public final class RoutingTable {
    private final List<IndexedRoute> routes;     // sorted by WINNER_ORDER at rebuild time
    private final FallbackConfig fallback;       // folded in, not a second AtomicReference

    public RoutingTable(List<IndexedRoute> routes, FallbackConfig fallback) {
        this.routes = List.copyOf(routes);       // same Map.copyOf immutability pattern
        this.fallback = fallback;
    }

    public Optional<MatchResult> match(MatchRequest request) { ... }
    public FallbackConfig fallback() { return fallback; }
}
```

---

### 2. `engine/routing/Route.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Extend from a 2-field response record to an `IndexedRoute` that also carries matching metadata (endpointId, method, path, pathType, compiledPattern, priority, queryRules, headerRules, bodyRule). Response fields (body, contentType) stay.

**Existing pattern:**
```java
// src/main/java/com/mockboard/engine/routing/Route.java  lines 9-10
public record Route(String body, String contentType) {}
```

**Extension (additive — no breaking change to fields):**
```java
public record IndexedRoute(
    UUID endpointId,
    String method,           // "ANY" or concrete method
    String path,             // stored normalized
    PathType pathType,       // EXACT | PARAM | WILDCARD | REGEX
    Object compiledMatcher,  // PathPattern or java.util.regex.Pattern
    int methodScore,         // 0=exact, 1=ANY
    int pathSpecificityScore,
    int priority,
    String id,               // UUID string for lex tie-break
    List<QueryRule> queryRules,
    List<HeaderRule> headerRules,
    BodyRule bodyRule,
    String body,
    String contentType
) {}
```

---

### 3. `engine/routing/RouteRegistry.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** `rebuild()` now (a) classifies path type, (b) compiles `PathPattern` or `java.util.regex.Pattern`, (c) scores specificity, (d) builds `IndexedRoute` list sorted by `WINNER_ORDER`, (e) loads `GlobalSettings` fallback from DB, (f) calls `routingRef.set(new RoutingTable(...))`.

**Existing pattern to keep:**
```java
// src/main/java/com/mockboard/engine/routing/RouteRegistry.java  lines 22-61
@Component
public class RouteRegistry {
    private final AtomicReference<RoutingTable> routingRef =
            new AtomicReference<>(new RoutingTable(Map.of()));  // atomic swap pattern

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() { rebuild(); }

    public void rebuild() {
        // ... stream enabled endpoints ... compute index ... routingRef.set(table);
    }
}
```

**New `rebuild()` skeleton (same structure, richer body):**
```java
public void rebuild() {
    List<IndexedRoute> routes = repository.findByEnabledTrue().stream()
            .map(this::toIndexedRoute)          // classify + compile + score
            .sorted(MatchScorer.WINNER_ORDER)   // sort once at rebuild, not per request
            .toList();
    FallbackConfig fallback = loadFallback();   // from GlobalSettingsRepository
    routingRef.set(new RoutingTable(routes, fallback));
}
```

---

### 4. `engine/routing/PathNormalizer.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Extend `normalize(String)` (or add `normalizeDecode(String)`) to also URL-decode percent-encoded segments and collapse duplicate slashes. The existing three-rule body (leading slash, strip trailing slash, root/blank) is preserved as-is.

**Existing pattern:**
```java
// src/main/java/com/mockboard/engine/routing/PathNormalizer.java  lines 15-25
public static String normalize(String raw) {
    String p = (raw == null || raw.isBlank()) ? "/" : raw;
    if (!p.startsWith("/")) { p = "/" + p; }
    if (p.length() > 1 && p.endsWith("/")) { p = p.substring(0, p.length() - 1); }
    return p;
}
```

**Extended (additive overload):**
```java
// D-05 extension: decode percent-encoded chars, collapse //
public static String normalizeDecode(String raw) {
    String p = normalize(raw);
    try {
        p = URLDecoder.decode(p, StandardCharsets.UTF_8);
    } catch (IllegalArgumentException ignored) { /* malformed %xx — leave as-is */ }
    // collapse // (but not :// which never appears in path-only input)
    p = p.replaceAll("//+", "/");
    if (p.length() > 1 && p.endsWith("/")) { p = p.substring(0, p.length() - 1); }
    return p;
}
```

---

### 5. `engine/matching/MatchRequest.java` — CREATE

**Analog:** `admin/dto/CreateMockEndpointRequest.java` — a plain record DTO  
**Why:** Both are immutable value objects assembled at a boundary (HTTP request arrival vs. admin form submit). `MatchRequest` is framework-agnostic (no Jakarta annotations — it lives in the engine).

**Analog excerpt:**
```java
// src/main/java/com/mockboard/admin/dto/CreateMockEndpointRequest.java  lines 15-25
public record CreateMockEndpointRequest(
        @NotBlank
        @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS)$")
        String method,
        @NotBlank @Size(max = 512) String path,
        @Valid MockConfig config,
        Integer priority,
        Boolean enabled) {}
```

**New file pattern (record, no annotations):**
```java
public record MatchRequest(
    String method,                              // from HttpServletRequest.getMethod()
    String normalizedPath,                      // PathNormalizer.normalizeDecode(requestURI)
    Map<String, List<String>> queryParams,      // request.getParameterMap()
    Map<String, String> headers,                // normalised header name→value map
    byte[] bodyBytes,                           // read by RequestBodyReader (may be null)
    String bodyText,                            // decoded from bodyBytes (may be null)
    String contentType                          // Content-Type header value
) {}
```

---

### 6. `engine/matching/MatchResult.java` — CREATE

**Analog:** `engine/routing/Route.java` — a record used as match output  
**Why:** Same role: result carrier consumed by `MockDispatchFilter`. Extends with `endpointId` for Phase 7 LOG-02 pre-wiring.

**Analog excerpt:**
```java
// src/main/java/com/mockboard/engine/routing/Route.java  lines 9-10
public record Route(String body, String contentType) {}
```

**New file pattern:**
```java
public record MatchResult(
    UUID endpointId,        // stashed as request attribute for Phase 7 LOG-02
    String body,
    String contentType
) {
    public static MatchResult from(IndexedRoute route) {
        return new MatchResult(route.endpointId(), route.body(), route.contentType());
    }
}
```

---

### 7. `engine/matching/PathPatternClassifier.java` — CREATE

**Analog:** `engine/routing/PathNormalizer.java` — a `final` class of `static` utility methods  
**Why:** Same structural pattern: pure static methods, no Spring injection, `private` constructor, unit-testable in isolation.

**Analog pattern:**
```java
// src/main/java/com/mockboard/engine/routing/PathNormalizer.java  lines 10-25
public final class PathNormalizer {
    private PathNormalizer() {}
    public static String normalize(String raw) { ... }
}
```

**New file pattern:**
```java
public final class PathPatternClassifier {
    private PathPatternClassifier() {}

    // Returns EXACT | PARAM | WILDCARD | REGEX
    public static PathType classify(String normalizedPath) { ... }

    // Throws IllegalArgumentException with user-facing message on invalid pattern (D-09 save validation)
    public static void validate(String normalizedPath) { ... }

    // Compile to PathPattern or java.util.regex.Pattern at rebuild time
    public static Object compile(String normalizedPath, PathType type) { ... }

    // Compute path specificity score (D-04 scoring table)
    public static int specificityScore(String normalizedPath, PathType type) { ... }
}
```

---

### 8. `engine/matching/PathMatcher.java` — CREATE

**Analog:** `engine/routing/PathNormalizer.java` (static utility class)  
**Pattern:** `static boolean matches(IndexedRoute route, String normalizedRequestPath)`

```java
public final class PathMatcher {
    private PathMatcher() {}

    public static boolean matches(IndexedRoute route, String normalizedPath) {
        return switch (route.pathType()) {
            case EXACT    -> route.path().equals(normalizedPath);
            case PARAM, WILDCARD -> {
                PathPattern pp = (PathPattern) route.compiledMatcher();
                yield pp.matches(PathContainer.parsePath(normalizedPath));
            }
            case REGEX -> {
                Pattern p = (Pattern) route.compiledMatcher();
                yield p.matcher(normalizedPath).matches();
            }
        };
    }
}
```

---

### 9–11. `engine/matching/{Query,Header,Body}Matcher.java` — CREATE

**Analog:** No close Phase 2 analog. Closest structural reference is `PathNormalizer.java` (static utility with single responsibility). See "No Analog Found" section for fuller guidance.

---

### 12. `engine/matching/MatchScorer.java` — CREATE

**Analog:** No close Phase 2 analog. Implements `Comparator<IndexedRoute>`. See "No Analog Found" section.

---

### 13. `dispatch/RequestBodyReader.java` — CREATE

**Analog:** `dispatch/MockDispatchFilter.java` — the dispatch plane entry point where body handling lives  
**Why:** Same dispatch plane, same `OncePerRequestFilter` lifecycle. `RequestBodyReader` is factored out of the filter to keep the body-buffering logic (charset, gzip, size cap) separately testable.

**Analog excerpt (dispatch plane pattern):**
```java
// src/main/java/com/mockboard/dispatch/MockDispatchFilter.java  lines 24-63
public class MockDispatchFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (request.getLocalPort() != mockPort) {
            filterChain.doFilter(request, response);   // plane isolation pattern — keep
            return;
        }
        String method = request.getMethod();
        String path = PathNormalizer.normalize(request.getRequestURI());
        // ...
    }
}
```

**New file pattern:**
```java
// Bounded, single-pass body reader for the mock plane (Pattern 3, D-24/D-25)
public final class RequestBodyReader {

    private final int maxBytes;   // from application.yml mock.matching.request-body-max-bytes

    public RequestBodyReader(int maxBytes) { this.maxBytes = maxBytes; }

    // Returns null if request has no body / maxBytes exceeded (caller treats as body dim failure)
    public @Nullable BodySnapshot read(HttpServletRequest request) throws IOException { ... }

    public record BodySnapshot(byte[] rawBytes, String decodedText, String contentType) {}
}
```

---

### 14. `dispatch/MockDispatchFilter.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Replace `Route route = registry.current().match(method, path)` with full `MatchRequest` construction + `Optional<MatchResult> result = registry.current().match(matchRequest)`, apply fallback chain (Pattern 4), and stash `winnerEndpointId` on request attribute.

**Existing pattern to preserve:**
```java
// src/main/java/com/mockboard/dispatch/MockDispatchFilter.java  lines 40-63
if (request.getLocalPort() != mockPort) {   // plane isolation — never remove
    filterChain.doFilter(request, response);
    return;
}
// ...
if (route != null) {
    response.setStatus(HttpServletResponse.SC_OK);
    // ... write body
    return;
}
// miss path — fixed 404 JSON (upgrade to fallback chain)
response.setStatus(HttpServletResponse.SC_NOT_FOUND);
response.setContentType("application/json");
objectMapper.writeValue(response.getOutputStream(),
    Map.of("error", "no mock matched", "method", method, "path", path));
```

**New fallback chain (extends miss path):**
```java
// After match returns empty:
RoutingTable table = registry.current();
Optional<MatchResult> hit = table.match(matchRequest);
if (hit.isPresent()) {
    MatchResult r = hit.get();
    request.setAttribute("mockboard.matchedEndpointId", r.endpointId()); // Phase 7 LOG-02
    writeResponse(response, r.body(), r.contentType());
    return;
}
FallbackConfig fb = table.fallback();
if (fb != null && fb.configured()) {
    writeResponse(response, fb.body(), fb.contentType(), fb.status());
    return;
}
// Phase 2 fixed 404 JSON — unchanged (D-28)
response.setStatus(HttpServletResponse.SC_NOT_FOUND);
response.setContentType("application/json");
objectMapper.writeValue(response.getOutputStream(),
    Map.of("error", "no mock matched", "method", method, "path", path));
```

---

### 16. `domain/MockConfig.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Append `queryRules`, `headerRules`, `bodyRule` fields. Keep `@JsonIgnoreProperties(ignoreUnknown = true)` (already present — forward-compat is established).

**Existing pattern:**
```java
// src/main/java/com/mockboard/domain/MockConfig.java  lines 19-30
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
        String description,
        @Size(max = 1_048_576) String body,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String contentType) {

    public MockConfig(String description) {
        this(description, null, null);
    }
}
```

**Extended record (same annotations, additive fields per D-01/D-02):**
```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
        String description,
        @Size(max = 1_048_576) String body,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String contentType,
        List<QueryRule> queryRules,      // null / empty = ignore dimension (D-18)
        List<HeaderRule> headerRules,
        BodyRule bodyRule) {

    public MockConfig(String description) {
        this(description, null, null, null, null, null);
    }

    // Nested rule records (sealed enums per RESEARCH Pattern 5)
    public record QueryRule(String name, QueryMatchType type, @Size(max=512) String value) {}
    public record HeaderRule(String name, HeaderMatchType type, @Size(max=512) String value) {}
    public record BodyRule(BodyMatchType type, @Size(max=512) String value,
                           JsonSemanticMode semanticMode) {}
}
```

---

### 17. `domain/GlobalSettings.java` — CREATE

**Analog:** `domain/MockEndpoint.java` — a JPA entity with audit fields  
**Why:** Same persistence layer, same `@EntityListeners(AuditingEntityListener.class)` pattern, same `@JdbcTypeCode(SqlTypes.JSON)` approach OR a simple entity with individual columns.

**Analog excerpt:**
```java
// src/main/java/com/mockboard/domain/MockEndpoint.java  lines 27-61
@Entity
@Table(name = "mock_endpoint")
@EntityListeners(AuditingEntityListener.class)
public class MockEndpoint {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false) private String method;
    @Version private long version;
    @CreatedDate @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @LastModifiedDate @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    // getters / setters...
}
```

**New entity pattern (singleton row — one settings row per deployment):**
```java
@Entity
@Table(name = "global_settings")
@EntityListeners(AuditingEntityListener.class)
public class GlobalSettings {
    // Fixed singleton id (1L) — only one row ever exists
    @Id private Long id = 1L;

    @Column(name = "fallback_status")
    private Integer fallbackStatus;          // e.g. 404, 200

    @Column(name = "fallback_body", columnDefinition = "TEXT")
    private String fallbackBody;

    @Column(name = "fallback_content_type")
    private String fallbackContentType;

    @Version private long version;
    @LastModifiedDate @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    // getters / setters...
}
```

---

### 18. `admin/GlobalSettingsController.java` — CREATE

**Analog:** `admin/MockEndpointController.java` — REST controller with `@RequestMapping("/api/...")`, constructor injection, `@RestController`

**Analog excerpt:**
```java
// src/main/java/com/mockboard/admin/MockEndpointController.java  lines 28-57
@RestController
@RequestMapping("/api/endpoints")
public class MockEndpointController {
    private final MockEndpointRepository repository;
    private final MockEndpointService service;

    public MockEndpointController(...) { ... }

    @GetMapping
    public List<MockEndpointResponse> list() { ... }

    @PostMapping
    public ResponseEntity<MockEndpointResponse> create(@Valid @RequestBody ..., UriComponentsBuilder) { ... }
}
```

**New controller pattern:**
```java
@RestController
@RequestMapping("/api/settings")
public class GlobalSettingsController {
    private final GlobalSettingsService service;

    @GetMapping
    public GlobalSettingsResponse get() { ... }

    @PutMapping                              // PUT (idempotent singleton upsert)
    public GlobalSettingsResponse update(@Valid @RequestBody UpdateGlobalSettingsRequest request) { ... }
}
```

---

### 19. `admin/GlobalSettingsService.java` — CREATE

**Analog:** `admin/MockEndpointService.java` — `@Service`, constructor injection, `repository.save()` + `registry.rebuild()`

**Analog excerpt:**
```java
// src/main/java/com/mockboard/admin/MockEndpointService.java  lines 16-39
@Service
public class MockEndpointService {
    private final MockEndpointRepository repository;
    private final RouteRegistry registry;

    public MockEndpoint create(CreateMockEndpointRequest request) {
        MockEndpoint endpoint = new MockEndpoint();
        // ... map fields ...
        MockEndpoint saved = repository.save(endpoint);
        registry.rebuild();                 // LIVE-01/LIVE-02: synchronous rebuild after persist
        return saved;
    }
}
```

**New service pattern (same lifecycle):**
```java
@Service
public class GlobalSettingsService {
    private final GlobalSettingsRepository repository;
    private final RouteRegistry registry;

    public GlobalSettings upsert(UpdateGlobalSettingsRequest request) {
        GlobalSettings settings = repository.findById(1L).orElse(new GlobalSettings());
        // ... map fields ...
        GlobalSettings saved = repository.save(settings);
        registry.rebuild();                 // same LIVE-02 synchronous rebuild
        return saved;
    }
}
```

---

### 20. `admin/dto/UpdateGlobalSettingsRequest.java` — CREATE

**Analog:** `admin/dto/CreateMockEndpointRequest.java` — record DTO with Bean Validation

**Analog excerpt:**
```java
// src/main/java/com/mockboard/admin/dto/CreateMockEndpointRequest.java  lines 15-25
public record CreateMockEndpointRequest(
        @NotBlank @Pattern(regexp = "...") String method,
        @NotBlank @Size(max = 512) String path,
        @Valid MockConfig config,
        Integer priority,
        Boolean enabled) {}
```

**New DTO pattern:**
```java
public record UpdateGlobalSettingsRequest(
        @Min(100) @Max(599) Integer fallbackStatus,
        @Size(max = 1_048_576) String fallbackBody,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String fallbackContentType) {}
```

---

### 21. `admin/dto/GlobalSettingsResponse.java` — CREATE

**Analog:** `admin/dto/MockEndpointResponse.java` — read-only record with a static factory

**Analog excerpt:**
```java
// src/main/java/com/mockboard/admin/dto/MockEndpointResponse.java  lines 13-37
public record MockEndpointResponse(UUID id, String method, ...) {
    public static MockEndpointResponse from(MockEndpoint e) {
        return new MockEndpointResponse(e.getId(), e.getMethod(), ...);
    }
}
```

**New DTO pattern:**
```java
public record GlobalSettingsResponse(Integer fallbackStatus, String fallbackBody,
                                     String fallbackContentType, Instant updatedAt) {
    public static GlobalSettingsResponse from(GlobalSettings s) { ... }

    // Null-safe empty response when no settings row exists yet
    public static GlobalSettingsResponse empty() {
        return new GlobalSettingsResponse(null, null, null, null);
    }
}
```

---

### 22. `admin/GlobalExceptionHandler.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Remove (or comment out) the `DataIntegrityViolationException → 409` handler once V2 Flyway drops the unique index (D-07). The existing `EntityNotFoundException → 404` and `MethodArgumentNotValidException → 400` handlers are kept unchanged.

**Existing pattern (the handler to remove):**
```java
// src/main/java/com/mockboard/admin/GlobalExceptionHandler.java  lines 31-38
@ExceptionHandler(DataIntegrityViolationException.class)
public ProblemDetail handleConflict(DataIntegrityViolationException ex) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT, "An endpoint with this method and path already exists.");
    detail.setTitle("Conflict");
    return detail;
}
```

**Existing pattern to keep unchanged:**
```java
// src/main/java/com/mockboard/admin/GlobalExceptionHandler.java  lines 39-52
@Override
protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex, HttpHeaders headers, ...) {
    String fieldSummary = ex.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .reduce((a, b) -> a + "; " + b)
            .orElse("Validation failed");
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, fieldSummary);
    detail.setTitle("Bad Request");
    return handleExceptionInternal(ex, detail, headers, HttpStatus.BAD_REQUEST, request);
}
```

---

### 23–24. `admin/MockEndpointController.java` + `MockEndpointService.java` — MODIFY

**Analog:** self  
**Changes in Controller:** Add `PUT /{id}` endpoint for full update (editing existing mocks); add duplicate-check hint in POST response (D-16). Method regex in `CreateMockEndpointRequest` expanded to include `ANY`.  
**Changes in Service:** `update(UUID, UpdateMockEndpointRequest)` method following same pattern as `create()` (validate → persist → `registry.rebuild()`).

**Existing create pattern to replicate for update:**
```java
// src/main/java/com/mockboard/admin/MockEndpointService.java  lines 26-38
public MockEndpoint create(CreateMockEndpointRequest request) {
    MockEndpoint endpoint = new MockEndpoint();
    endpoint.setMethod(request.method());
    endpoint.setPath(PathNormalizer.normalize(request.path()));
    endpoint.setPriority(request.priority() != null ? request.priority() : 5);
    endpoint.setEnabled(request.enabled() != null ? request.enabled() : true);
    endpoint.setConfig(request.config() != null ? request.config() : new MockConfig(null));
    endpoint.setUpdatedBy("system");
    MockEndpoint saved = repository.save(endpoint);
    registry.rebuild();     // always rebuild after persist
    return saved;
}
```

---

### 25. `admin/dto/CreateMockEndpointRequest.java` — MODIFY (self-analog)

**Change:** Expand `method` regex from `^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS)$` to include `ANY` (D-11). Add `pathType` as optional output hint in response (client-driven via `MockEndpointResponse`).

**Existing pattern:**
```java
// src/main/java/com/mockboard/admin/dto/CreateMockEndpointRequest.java  lines 17-18
@NotBlank
@Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS)$")
String method,
```

**Updated regex:**
```java
@Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|ANY)$")
String method,
```

---

### 26. `admin/dto/MockEndpointResponse.java` — MODIFY (self-analog)

**Change:** Add `pathType` field (enum value returned by `PathPatternClassifier`) so the UI can render path type tags (D-10) without client-side pattern parsing.

**Existing pattern (static factory):**
```java
// src/main/java/com/mockboard/admin/dto/MockEndpointResponse.java  lines 25-37
public static MockEndpointResponse from(MockEndpoint e) {
    return new MockEndpointResponse(e.getId(), e.getMethod(), e.getPath(), ...);
}
```

---

### 28. `repository/GlobalSettingsRepository.java` — CREATE

**Analog:** `repository/MockEndpointRepository.java` — extends `JpaRepository`, storage seam pattern

**Analog excerpt:**
```java
// src/main/java/com/mockboard/repository/MockEndpointRepository.java  lines 14-19
public interface MockEndpointRepository extends JpaRepository<MockEndpoint, UUID> {
    Optional<MockEndpoint> findByMethodAndPath(String method, String path);
    List<MockEndpoint> findByEnabledTrue();
}
```

**New repository pattern (minimal — singleton row only needs `findById(1L)`):**
```java
public interface GlobalSettingsRepository extends JpaRepository<GlobalSettings, Long> {
    // findById(1L) from JpaRepository is sufficient; no custom query methods needed
}
```

---

### 29. `db/migration/V2__drop_method_path_unique.sql` — CREATE

**Analog:** `db/migration/V1__init.sql` — Flyway-managed DDL  
**Pattern:** Keep the `-- V2:` comment header; use `DROP INDEX IF EXISTS` (H2+PG portable per RESEARCH code example).

**Analog header pattern:**
```sql
-- V1: mock_endpoint aggregate root (DATA-01/DATA-03).
-- jsonb document column carries the evolving MockConfig payload (D-02); ...
```

**New migration:**
```sql
-- V2: Drop (method, path) unique index (D-07 Phase 3).
-- Multi-rule endpoints with the same method+path are now allowed; priority + conditions distinguish them.
-- DROP INDEX IF EXISTS is portable across H2 (MODE=PostgreSQL) and PostgreSQL.
DROP INDEX IF EXISTS idx_mock_endpoint_method_path;

-- V3 (global_settings) handled in separate V3__ migration
CREATE TABLE IF NOT EXISTS global_settings (
    id               BIGINT       NOT NULL PRIMARY KEY DEFAULT 1,
    fallback_status  INTEGER,
    fallback_body    TEXT,
    fallback_content_type VARCHAR(128),
    version          BIGINT       NOT NULL DEFAULT 0,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

> **Note:** V2 may be split into `V2__drop_unique.sql` and `V3__global_settings.sql` — keep version numbers contiguous; planner decides split vs. combined.

---

### 30. `resources/application.yml` — MODIFY (self-analog)

**Change:** Add `mock.matching.request-body-max-bytes` property (default `1048576` per D-25). Keep all existing keys untouched.

**Existing config pattern:**
```yaml
# src/main/resources/application.yml  lines 1-4
mock:
  port: ${MOCK_PORT:8081}
```

**Extended section:**
```yaml
mock:
  port: ${MOCK_PORT:8081}
  matching:
    request-body-max-bytes: ${MOCK_BODY_MAX_BYTES:1048576}   # D-25: 1 MiB default
```

---

### 31. `mock-board-ui/src/components/CreateEndpointDrawer.tsx` — CREATE

**Analog:** `components/CreateEndpointModal.tsx` — `useState` open/close, `Form.useForm`, `App.useApp` for toast, `createEndpoint` API call, `onCreated` callback

**Analog excerpt (full component pattern):**
```tsx
// mock-board-ui/src/components/CreateEndpointModal.tsx  lines 17-119
export function CreateEndpointModal({ onCreated }: CreateEndpointModalProps) {
  const { message } = App.useApp()
  const [form] = Form.useForm<FormValues>()
  const [open, setOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  const handleFinish = async (values: FormValues) => {
    if (submitting) { return }
    setSubmitting(true)
    try {
      const result = await createEndpoint(values)
      if (result.ok) {
        setOpen(false)
        form.resetFields()
        message.success('接口已创建，已即时生效')
        onCreated()
        return
      }
      if (result.status === 409) {
        message.error('该「方法 + 路径」已存在，请修改后重试')
        return
      }
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }
  // ...
}
```

**New Drawer component pattern (extends analog):**
```tsx
export function CreateEndpointDrawer({ onCreated }: { onCreated: () => void }) {
  const { message, modal } = App.useApp()        // modal for D-16 duplicate confirm
  const [form] = Form.useForm<DrawerFormValues>()
  const [open, setOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  const handleFinish = async (values: DrawerFormValues) => {
    if (submitting) return
    setSubmitting(true)
    try {
      const result = await createEndpoint(values)
      if (result.ok) {
        setOpen(false)
        form.resetFields()
        message.success('接口已创建，已即时生效')
        onCreated()
        return
      }
      if (result.duplicateWarning) {
        // D-16: confirm dialog (not hard reject)
        modal.confirm({
          title: '检测到相同 method+path',
          content: '已存在相同路径的接口，请确认通过 priority / 条件区分。',
          onOk: () => { /* proceed */ }
        })
        return
      }
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <Button type="primary" icon={<PlusOutlined />} onClick={() => setOpen(true)}>新建接口</Button>
      <Drawer width={720} open={open} title="新建接口" onClose={() => setOpen(false)}>
        <Form form={form} layout="vertical" onFinish={handleFinish}>
          <Tabs items={[
            { key: 'path',   label: '路径',   children: <PathTab /> },
            { key: 'query',  label: 'Query',  children: <QueryRulesTab /> },
            { key: 'header', label: 'Header', children: <HeaderRulesTab /> },
            { key: 'body',   label: 'Body',   children: <BodyRuleTab /> },
          ]} />
          <Button htmlType="submit" type="primary" loading={submitting}>保存</Button>
        </Form>
      </Drawer>
    </>
  )
}
```

---

### 32. `mock-board-ui/src/components/EndpointTable.tsx` — MODIFY (self-analog)

**Change:** Add `priority` column (D-14), add `pathType` Tag column (D-10), add `ANY` to `METHOD_COLORS`. Default sort remains updated-time descending (D-14).

**Existing column pattern:**
```tsx
// mock-board-ui/src/components/EndpointTable.tsx  lines 33-53
const columns = [
  {
    title: '方法',
    dataIndex: 'method',
    key: 'method',
    render: (method: string) => <Tag color={METHOD_COLORS[method] ?? 'default'}>{method}</Tag>,
  },
  {
    title: '路径',
    dataIndex: 'path',
    key: 'path',
    render: (path: string) => <span style={{ fontFamily: 'monospace' }}>{path}</span>,
  },
  // ...
]
```

**New columns to add:**
```tsx
{
  title: '类型',
  dataIndex: 'pathType',
  key: 'pathType',
  render: (t: string) => <Tag>{PATH_TYPE_LABELS[t] ?? t}</Tag>,   // D-10 tag
},
{
  title: '优先级',
  dataIndex: 'priority',
  key: 'priority',
  sorter: (a: Endpoint, b: Endpoint) => a.priority - b.priority,  // D-14
},
```

---

### 33. `mock-board-ui/src/components/GlobalFallbackSettings.tsx` — CREATE

**Analog:** `components/EndpointTable.tsx` — an AntD composition component that calls the API and renders data  
**Pattern:** `useState` + `useEffect` fetch on mount, AntD Form for edit, native `fetch` to `/api/settings`.

**Analog excerpt (AntD composition + fetch pattern):**
```tsx
// mock-board-ui/src/components/EndpointTable.tsx  lines 18-31
export function EndpointTable({ data, loading }: EndpointTableProps) {
  const [query, setQuery] = useState('')
  const filtered = useMemo(() => { ... }, [data, query])
  // ...
}
```

**New component pattern:**
```tsx
export function GlobalFallbackSettings() {
  const { message } = App.useApp()
  const [form] = Form.useForm()
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    fetch('/api/settings').then(r => r.json()).then(data => {
      form.setFieldsValue(data)
      setLoading(false)
    })
  }, [form])

  const handleSave = async (values: SettingsFormValues) => {
    const res = await fetch('/api/settings', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(values),
    })
    if (res.ok) { message.success('全局兜底设置已保存') }
    else { message.error('保存失败') }
  }

  return (
    <Form form={form} layout="vertical" onFinish={handleSave}>
      <Form.Item name="fallbackStatus" label="兜底状态码"><InputNumber /></Form.Item>
      {/* ... */}
    </Form>
  )
}
```

---

### 35–40. Unit Test Files — CREATE

**Analog:** `engine/routing/RoutingTableTest.java` — pure JUnit Jupiter 6 unit test, no Spring context, AssertJ assertions

**Analog excerpt (unit test structure to replicate):**
```java
// src/test/java/com/mockboard/engine/routing/RoutingTableTest.java  lines 10-34
class RoutingTableTest {
    @Test
    void matchesExactMethodAndPath() {
        Route route = new Route("{\"ok\":true}", "application/json");
        RoutingTable table = new RoutingTable(Map.of("GET /orders", route));
        assertThat(table.match("GET", "/orders")).isEqualTo(route);
        assertThat(table.match("POST", "/orders")).isNull();
    }

    @Test
    void isImmutable() {
        Map<String, Route> backing = new HashMap<>();
        // ... mutation test
        assertThat(table.match("GET", "/y")).isNull();
    }
}
```

**Pattern for all new unit tests:**
- No `@SpringBootTest` — instantiate class directly
- `@Test` + `@ParameterizedTest` (scoring table matrix uses `@MethodSource` or `@CsvSource`)
- AssertJ `assertThat(...)` chains
- No Mockito unless testing wiring (prefer construction via test doubles)

---

### 41. `dispatch/FallbackDispatchIT.java` — CREATE

**Analog:** `dispatch/MockDispatchIT.java` — `@SpringBootTest(RANDOM_PORT)`, `@DynamicPropertySource` for `mock.port`, dual `RestClient` (admin + mock plane)

**Analog excerpt (dual-port IT pattern):**
```java
// src/test/java/com/mockboard/dispatch/MockDispatchIT.java  lines 30-83
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MockDispatchIT {
    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    @Test
    void unknownPathReturnsFixed404Json() {
        Probe probe = mockClient().get().uri("/no-such-mock")
                .exchange((req, res) -> new Probe(res.getStatusCode(), res.bodyTo(JSON_MAP)));
        assertThat(probe.status().value()).isEqualTo(404);
        assertThat(probe.body()).containsEntry("error", "no mock matched");
    }
}
```

**New IT pattern (same boilerplate, different assertions):**
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FallbackDispatchIT {
    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }
    // Test: catchall ANY/** mock wins over global settings
    // Test: global settings return when no catchall configured
    // Test: Phase 2 fixed 404 JSON when neither configured (D-28)
}
```

---

### 42. `dispatch/LiveReloadConcurrencyIT.java` — CREATE

**Analog:** `dispatch/LiveReloadIT.java` — `@SpringBootTest(RANDOM_PORT)`, admin POST then mock GET, dual `RestClient`

**Analog excerpt:**
```java
// src/test/java/com/mockboard/dispatch/LiveReloadIT.java  lines 49-73
@Test
void createdEndpointIsImmediatelyCallableOnMockPort() {
    String path = "/live-" + UUID.randomUUID();
    // POST to admin plane
    HttpStatusCode createStatus = adminClient().post().uri("/api/endpoints")
            .contentType(MediaType.APPLICATION_JSON)
            .body(createJson)
            .exchange((req, res) -> res.getStatusCode());
    assertThat(createStatus.value()).isEqualTo(201);
    // GET on mock plane — immediately
    Hit hit = mockClient().get().uri(path)
            .exchange((req, res) -> new Hit(...));
    assertThat(hit.status().value()).isEqualTo(200);
}
```

**New IT pattern (adds concurrency dimension):**
```java
// Sustained mock GETs while POST saves — no exceptions; winner flips only after save completes
@Test
void noTornReadDuringSave() throws Exception {
    // 1. Start background thread: continuous GET /concurrent-test every 5ms
    // 2. POST a new endpoint on admin plane
    // 3. Assert: all responses before save are either 404 or 200 (never partial match)
    // 4. After save: GET returns 200
}
```

---

### 44. `mock-board-ui/src/components/CreateEndpointDrawer.test.tsx` — CREATE

**Analog:** `components/CreateEndpointModal.test.tsx` — Vitest + RTL, `ConfigProvider`+`AntApp` wrapper, `vi.spyOn` on API module

**Analog excerpt (test setup pattern):**
```tsx
// mock-board-ui/src/components/CreateEndpointModal.test.tsx  lines 8-19
function renderModal(onCreated = vi.fn()) {
  return {
    onCreated,
    ...render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <AntApp>
          <CreateEndpointModal onCreated={onCreated} />
        </AntApp>
      </ConfigProvider>,
    ),
  }
}
```

**New test pattern:**
```tsx
function renderDrawer(onCreated = vi.fn()) {
  return {
    onCreated,
    ...render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <AntApp>
          <CreateEndpointDrawer onCreated={onCreated} />
        </AntApp>
      </ConfigProvider>,
    ),
  }
}
// Tests: opens Drawer, tabs navigate, query row add/remove, duplicate confirm modal, save success toast
```

---

### 46. `pom.xml` — MODIFY (self-analog)

**Change:** Add `com.jayway.jsonpath:json-path:3.0.0` explicit version (not in Spring Boot BOM).

**Pattern:** Follow existing explicit-version dependency block pattern.

```xml
<!-- RESEARCH: json-path 3.0.0 requires explicit version — not in Boot 4.1 BOM -->
<dependency>
    <groupId>com.jayway.jsonpath</groupId>
    <artifactId>json-path</artifactId>
    <version>3.0.0</version>
</dependency>
```

---

## Shared Patterns

The following patterns recur across multiple files. Implementors should apply them consistently:

### SP-1: Immutable Constructor + `List.copyOf` / `Map.copyOf`
**Used in:** `RoutingTable`, `MatchRequest`, all rule records  
**Source analog:** `RoutingTable` constructor (`Map.copyOf(routes)`)  
**Rule:** Any class read from `AtomicReference` must be fully immutable — defensive copy in constructor.

### SP-2: `@JsonIgnoreProperties(ignoreUnknown = true)` on JSON-mapped records
**Used in:** `MockConfig`, rule sub-records  
**Source analog:** `MockConfig` line 19  
**Rule:** All records persisted in the `jsonb` column must carry this annotation for forward-compat evolution without Flyway column changes.

### SP-3: `ProblemDetail` for admin plane errors, plain JSON for mock plane
**Used in:** `GlobalExceptionHandler`, `MockDispatchFilter` miss path  
**Source analog:** `GlobalExceptionHandler` lines 23–52; `MockDispatchFilter` lines 58–63  
**Rule:** Mock plane never returns `ProblemDetail` — only `{"error": "...", ...}` maps (D-03/D-28).

### SP-4: `registry.rebuild()` synchronously after every admin persist
**Used in:** `MockEndpointService.create()`, `GlobalSettingsService.upsert()`, future `update()` / `delete()` methods  
**Source analog:** `MockEndpointService` line 36  
**Rule:** Rebuild before returning 201/200 so the caller's next request immediately sees the new config (LIVE-01/LIVE-02).

### SP-5: Dual-port `@DynamicPropertySource` in integration tests
**Used in:** All `*IT.java` tests that touch the mock plane  
**Source analog:** `MockDispatchIT.java` lines 39–43 + `LiveReloadIT.java` same pattern  
**Rule:** Always call `findFreePort()` and register `mock.port` dynamically to avoid port conflicts in CI.

### SP-6: AntD `App.useApp()` for `message` + `modal`
**Used in:** `CreateEndpointDrawer.tsx`, `GlobalFallbackSettings.tsx`  
**Source analog:** `CreateEndpointModal.tsx` line 18 (`const { message } = App.useApp()`)  
**Rule:** Never call `message.success/error` from outside `App.useApp()` — requires `<AntApp>` wrapper (already in `main.tsx` and test helpers).

### SP-7: `@Valid @RequestBody` + Bean Validation at controller boundary
**Used in:** `GlobalSettingsController`, extended `MockEndpointController`  
**Source analog:** `MockEndpointController.java` line 52  
**Rule:** All admin plane POSTs/PUTs carry `@Valid` so invalid payloads get 400 from `GlobalExceptionHandler.handleMethodArgumentNotValid()` without reaching the service layer.

### SP-8: Static utility class pattern for engine helpers
**Used in:** `PathPatternClassifier`, `PathMatcher`, `RequestBodyReader` (builder variant)  
**Source analog:** `PathNormalizer.java` — `final`, `private` constructor, all-static methods  
**Rule:** Engine helper classes that hold no state should be `final` with a `private` no-arg constructor, enabling direct static invocation and easy unit testing.

### SP-9: `record` type for DTO / value objects
**Used in:** `MatchRequest`, `MatchResult`, rule records in `MockConfig`, all `dto/` classes  
**Source analog:** `MockEndpointResponse`, `CreateMockEndpointRequest`, `Route`, `MockConfig`  
**Rule:** All data carriers that cross layer boundaries or are returned from `@RestController` should be `record` types.

---

## No Analog Found

These files have **no close Phase 2 structural analog**. Implementors must rely on RESEARCH.md patterns and the notes below.

### `engine/matching/QueryMatcher.java`
**Why no analog:** Phase 2 has no request-dimension matchers — the exact `Map<key, Route>` lookup is the entire match logic.  
**Guidance from RESEARCH.md:**
- Static `boolean matches(List<QueryRule> rules, Map<String, List<String>> queryParams)` method.
- For each `QueryRule`, apply per D-19: `EXACT` = `equalsTo(rule.value)` (case-sensitive, A1); `REGEX` = compiled `Pattern.matches`; `PRESENT` = key exists with ≥1 non-null value; `ABSENT` = key not present.
- Multi-value OR per name (D-23): any value in the list satisfies an `EXACT` or `REGEX` rule.
- Return `true` when the rules list is null/empty (ignore dimension — D-18).
- All `Pattern` objects for regex rules are compiled at `RouteRegistry.rebuild()` (SP-1 + Pattern 1 from RESEARCH).

### `engine/matching/HeaderMatcher.java`
**Why no analog:** Same as `QueryMatcher`.  
**Guidance from RESEARCH.md:**
- Same tri-type match as `QueryMatcher` (EXACT / REGEX / PRESENT / ABSENT).
- **Header name lookup is case-insensitive** (D-19): normalize header names to lower-case before matching.
- `HttpServletRequest.getHeader(String)` is already case-insensitive in Servlet spec; still normalize stored header-rule names at `rebuild()`.
- Return `true` when rules list is null/empty (D-18).

### `engine/matching/BodyMatcher.java`
**Why no analog:** Phase 2 never reads the request body.  
**Guidance from RESEARCH.md (Pattern 3, D-20/D-21):**
- Entry point: `boolean matches(BodyRule rule, RequestBodyReader.BodySnapshot snapshot)`.
- `JSON_EQUAL`: `objectMapper.readTree(snapshot.decodedText()).equals(objectMapper.readTree(rule.value()))` — Jackson 3 `JsonNode.equals`.
- `JSON_SUBSET`: `JsonSubset.contains(actual, expected)` recursive walker (custom, ~20 lines).
- `JSON_PATH`: Jayway `JsonPath.read(snapshot.decodedText(), rule.value())` — non-null / non-empty result = match.
- `CONTAINS`: `snapshot.decodedText().contains(rule.value())`.
- `REGEX`: compiled `Pattern.matches(snapshot.decodedText())`.
- If snapshot is null (no body) or `Content-Type` starts with `multipart/`: JSON_EQUAL/JSON_SUBSET/JSON_PATH return `false`; CONTAINS/REGEX match against empty string (A3).
- Non-JSON `Content-Type` with JSON_EQUAL/JSON_SUBSET: `JsonProcessingException` → `false` (do not propagate).
- Return `true` when `bodyRule` is null (D-18).
- Startup: configure Jayway `Configuration.setDefaults(...)` with `Jackson3JsonProvider` (RESEARCH code example).

### `engine/matching/MatchScorer.java`
**Why no analog:** Phase 2 uses a flat map lookup with no scoring.  
**Guidance from RESEARCH.md (Pattern 2, Scoring Table):**
- `Comparator<IndexedRoute> WINNER_ORDER` (static constant): `.comparingInt(methodScore).thenComparingInt(pathSpecificityScore).thenComparingInt(priority).thenComparing(id)`.
- All scores are **lower-is-better** (D-04/D-13).
- `methodScore`: 0 = exact method match, 1 = ANY.
- `pathSpecificityScore`: computed by `PathPatternClassifier.specificityScore()` at `rebuild()` time; per-segment weights from RESEARCH Scoring Table (exact=0, `*`=10, `{param}`=20, `**`=50) + length bonus.
- `priority`: `IndexedRoute.priority()` as-is (1–99, default 5).
- `id`: `IndexedRoute.id()` as `String` for UUID lex tie-break (D-15).
- **Unit test matrix is mandatory** (`MatchScorerTest`) — RESEARCH §Ordering Examples must all pass.

---

## Source File Quick-Reference

For pattern extraction by exact line range:

| Source File | Key Lines | What It Shows |
|-------------|-----------|---------------|
| `engine/routing/RoutingTable.java` | 11–22 | Immutable constructor + `Map.copyOf` |
| `engine/routing/RouteRegistry.java` | 22–61 | `AtomicReference`, `rebuild()`, `@EventListener` |
| `engine/routing/PathNormalizer.java` | 10–25 | Static utility final class pattern |
| `dispatch/MockDispatchFilter.java` | 37–63 | Port isolation, mock-plane response writing, 404 JSON |
| `domain/MockConfig.java` | 19–30 | `@JsonIgnoreProperties`, record with `@Size`/`@Pattern` |
| `domain/MockEndpoint.java` | 27–61 | JPA entity: `@Entity`, audit fields, `@JdbcTypeCode` |
| `admin/MockEndpointController.java` | 28–57 | `@RestController`, `@RequestMapping`, `@Valid @RequestBody` |
| `admin/MockEndpointService.java` | 16–39 | Service: save → rebuild pattern |
| `admin/GlobalExceptionHandler.java` | 22–52 | `ProblemDetail`, `@RestControllerAdvice`, validation error mapping |
| `admin/dto/CreateMockEndpointRequest.java` | 15–25 | Record DTO with Bean Validation |
| `admin/dto/MockEndpointResponse.java` | 13–37 | Read-only record with static factory |
| `db/migration/V1__init.sql` | 1–32 | Flyway DDL comment header, seed row, index naming |
| `resources/application.yml` | 1–45 | YAML structure, placeholder pattern, ASVS comments |
| `components/CreateEndpointModal.tsx` | 17–119 | `useState`, `Form.useForm`, `App.useApp`, submit guard |
| `components/EndpointTable.tsx` | 18–82 | `useMemo` filter, AntD Table columns, `Tag` colors |
| `test/.../MockDispatchIT.java` | 30–83 | `@SpringBootTest`, `@DynamicPropertySource`, dual RestClient |
| `test/.../LiveReloadIT.java` | 27–85 | Admin-then-mock-immediately pattern |
| `test/.../RoutingTableTest.java` | 10–34 | Pure unit test, AssertJ, no Spring context |
| `test/.../PathNormalizerTest.java` | 7–27 | Extend with new decode + `//` collapse cases |
| `test/.../CreateEndpointModal.test.tsx` | 8–116 | RTL, `vi.spyOn`, `ConfigProvider`+`AntApp` wrapper |

---

*Phase: 3-multidimensional-matching*
*Patterns mapped: 2026-06-24*
