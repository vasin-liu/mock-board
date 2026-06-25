# Phase 4: 多响应分支与接口编辑 - Pattern Map

**Generated:** 2026-06-25
**Phase:** 04-multi-response-branches
**Source documents:** 04-CONTEXT.md, 04-RESEARCH.md
**Codebase scan:** Phase 3 final state

---

## File Classification Table

| # | File (to create / modify) | Action | Category | Analog File |
|---|--------------------------|--------|----------|-------------|
| 1 | `domain/MockConfig.java` | MODIFY | Domain | self |
| 2 | `domain/MockEndpoint.java` | NO CHANGE | Domain | self |
| 3 | `engine/matching/IndexedEndpoint.java` | CREATE | Engine Core – Value Object | `engine/matching/IndexedRoute.java` |
| 4 | `engine/matching/IndexedBranch.java` | CREATE | Engine Core – Value Object | `engine/matching/IndexedRoute.java` (response fields) |
| 5 | `engine/matching/IndexedRoute.java` | REMOVE | Engine Core | self (replaced by IndexedEndpoint) |
| 6 | `engine/matching/BranchSelector.java` | CREATE | Engine Core – Matcher | `engine/matching/QueryMatcher.java` (static utility) |
| 7 | `engine/matching/BranchScorer.java` | CREATE | Engine Core – Comparator | `engine/matching/MatchScorer.java` |
| 8 | `engine/matching/MatchResult.java` | MODIFY | Engine Core – Value Object | self |
| 9 | `engine/matching/MatchScorer.java` | MODIFY | Engine Core – Comparator | self |
| 10 | `engine/routing/RoutingTable.java` | MODIFY | Engine Core | self |
| 11 | `engine/routing/RouteRegistry.java` | MODIFY | Engine Core | self |
| 12 | `admin/EndpointMigrationRunner.java` | CREATE | Admin – Startup Job | `engine/routing/RouteRegistry.java` (`@EventListener`) |
| 13 | `admin/MockEndpointService.java` | MODIFY | Admin API | self |
| 14 | `admin/MockEndpointController.java` | MODIFY | Admin API | self |
| 15 | `admin/GlobalExceptionHandler.java` | MODIFY | Admin API | self |
| 16 | `admin/dto/UpdateMockEndpointRequest.java` | CREATE | Admin DTO | `admin/dto/CreateMockEndpointRequest.java` |
| 17 | `admin/dto/PatchEndpointEnabledRequest.java` | CREATE | Admin DTO | `admin/dto/UpdateGlobalSettingsRequest.java` |
| 18 | `admin/validation/AssertNoDuplicateHeaderLines.java` | CREATE | Admin Validation | *(no close analog — see No Analog section)* |
| 19 | `admin/dto/CreateMockEndpointRequest.java` | MODIFY | Admin DTO | self |
| 20 | `admin/dto/MockEndpointResponse.java` | MODIFY | Admin DTO | self |
| 21 | `dispatch/MockDispatchFilter.java` | MODIFY | Dispatch | self |
| 22 | `dispatch/MockDispatchFilterConfig.java` | NO CHANGE | Dispatch | self |
| 23 | `repository/MockEndpointRepository.java` | MODIFY | Repository | self |
| 24 | `mock-board-ui/src/components/EndpointDrawer.tsx` | CREATE | UI Component | `components/CreateEndpointDrawer.tsx` |
| 25 | `mock-board-ui/src/components/CreateEndpointDrawer.tsx` | REMOVE | UI Component | self (renamed → EndpointDrawer) |
| 26 | `mock-board-ui/src/components/EndpointTable.tsx` | MODIFY | UI Component | self |
| 27 | `mock-board-ui/src/api/endpoints.ts` | MODIFY | Frontend API | self |
| 28 | `mock-board-ui/src/App.tsx` | MODIFY | UI Entry | self |
| 29 | `test/.../engine/matching/BranchScorerTest.java` | CREATE | Unit Test | `engine/matching/MatchScorerTest.java` |
| 30 | `test/.../engine/matching/BranchSelectorTest.java` | CREATE | Unit Test | `engine/matching/QueryMatcherTest.java` |
| 31 | `test/.../admin/validation/ResponseHeaderValidatorTest.java` | CREATE | Unit Test | `admin/MockEndpointApiTest.java` |
| 32 | `test/.../dispatch/BranchDispatchIT.java` | CREATE | Integration Test | `dispatch/FallbackDispatchIT.java` |
| 33 | `test/.../admin/EndpointMigrationIT.java` | CREATE | Integration Test | `admin/MockEndpointApiTest.java` |
| 34 | `test/.../admin/MockEndpointApiTest.java` | MODIFY | Integration Test | self |
| 35 | `test/.../engine/routing/RoutingTableTest.java` | MODIFY | Unit Test | self |
| 36 | `test/.../engine/matching/MatchScorerTest.java` | MODIFY | Unit Test | self |
| 37 | `test/.../dispatch/LiveReloadConcurrencyIT.java` | MODIFY | Integration Test | self |
| 38 | `mock-board-ui/src/components/EndpointDrawer.test.tsx` | CREATE | Frontend Test | `components/CreateEndpointDrawer.test.tsx` |
| 39 | `mock-board-ui/src/components/CreateEndpointDrawer.test.tsx` | REMOVE | Frontend Test | self (renamed → EndpointDrawer.test) |
| 40 | `mock-board-ui/src/components/EndpointTable.test.tsx` | MODIFY | Frontend Test | self |
| 41 | `mock-board-ui/e2e/branches.spec.ts` | CREATE | E2E Test | `e2e/matching.spec.ts` |
| 42 | `mock-board-ui/e2e/matching.spec.ts` | MODIFY | E2E Test | self |

**Total: 42 files (12 CREATE, 24 MODIFY, 3 REMOVE, 3 NO CHANGE)**

---

## Pattern Assignments

### 1. `domain/MockConfig.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Add embedded `responses[]` with nested `ResponseBranch` and `ResponseHeader` records. Keep legacy top-level `body`/`contentType`/`queryRules`/`headerRules`/`bodyRule` for migration read-only; engine ignores them after migration normalizes (D-01/D-11).

**Existing pattern to keep:**
```java
// src/main/java/com/mockboard/domain/MockConfig.java  lines 25-34
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
        String description,
        @Size(max = 1_048_576)
        String body,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$")
        String contentType,
        List<QueryRule> queryRules,
        List<HeaderRule> headerRules,
        BodyRule bodyRule) {
```

**Extended record (additive — forward-compat via `@JsonIgnoreProperties`):**
```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
        String description,
        @Valid @Size(min = 1) List<ResponseBranch> responses,
        // Legacy — migration reads only; cleared after normalize (D-11)
        String body,
        String contentType,
        List<QueryRule> queryRules,
        List<HeaderRule> headerRules,
        BodyRule bodyRule) {

    public record ResponseBranch(
            @NotBlank String id,
            @Size(max = 128) String name,
            boolean enabled,
            String description,
            boolean isDefault,
            List<QueryRule> queryRules,
            List<HeaderRule> headerRules,
            BodyRule bodyRule,
            @Min(100) @Max(599) Integer statusCode,
            @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String contentType,
            @Valid @AssertNoDuplicateHeaderLines List<ResponseHeader> headers,
            @Size(max = 1_048_576) String body) {}

    public record ResponseHeader(
            @NotBlank String name,
            @Size(max = 4096) String value) {}
}
```

---

### 2. `engine/matching/IndexedEndpoint.java` — CREATE

**Analog:** `engine/matching/IndexedRoute.java` — endpoint shell + compiled path matcher  
**Why:** Phase 3 flattened conditions + response into one `IndexedRoute`. Phase 4 splits shell (method/path/priority) from branch list.

**Analog excerpt:**
```java
// src/main/java/com/mockboard/engine/matching/IndexedRoute.java  lines 12-26
public record IndexedRoute(
        UUID endpointId,
        String method,
        String path,
        PathType pathType,
        Object compiledPathMatcher,
        int pathSpecificityScore,
        int priority,
        String sortId,
        List<QueryMatcher.CompiledQueryRule> queryRules,
        List<HeaderMatcher.CompiledHeaderRule> headerRules,
        MockConfig.BodyRule bodyRule,
        Pattern bodyRegexPattern,
        String responseBody,
        String responseContentType) {}
```

**New file pattern (shell only — conditions move to branches):**
```java
public record IndexedEndpoint(
        UUID endpointId,
        String method,
        String path,
        PathType pathType,
        Object compiledPathMatcher,
        int pathSpecificityScore,
        int priority,
        String sortId,
        List<IndexedBranch> branches) {}
```

---

### 3. `engine/matching/IndexedBranch.java` — CREATE

**Analog:** `IndexedRoute` response + matcher fields (lines 21–26)  
**Why:** Each branch carries its own compiled matchers and response payload.

**New file pattern:**
```java
public record IndexedBranch(
        String branchId,
        int listIndex,           // responses[] order for D-14 tie-break
        boolean enabled,
        boolean isDefault,
        List<QueryMatcher.CompiledQueryRule> queryRules,
        List<HeaderMatcher.CompiledHeaderRule> headerRules,
        MockConfig.BodyRule bodyRule,
        Pattern bodyRegexPattern,
        int statusCode,          // default 200 at compile if null (D-20)
        String contentType,
        List<MockConfig.ResponseHeader> headers,
        String body) {}
```

---

### 4. `engine/matching/BranchSelector.java` — CREATE

**Analog:** `engine/matching/QueryMatcher.java` — `final` static utility class  
**Why:** Stage-2 branch selection is pure logic with no Spring state, same as dimension matchers.

**Analog pattern:**
```java
// src/main/java/com/mockboard/engine/matching/QueryMatcher.java  lines 12-15, 31-41
public final class QueryMatcher {
    private QueryMatcher() {}
    public static boolean matches(List<CompiledQueryRule> rules, Map<String, List<String>> queryParams) {
        if (rules == null || rules.isEmpty()) { return true; }
        // ...
    }
}
```

**New file pattern:**
```java
public final class BranchSelector {
    private BranchSelector() {}

    public static Optional<IndexedBranch> select(
            IndexedEndpoint endpoint,
            MatchRequest request,
            ObjectMapper objectMapper) {
        List<IndexedBranch> enabled = endpoint.branches().stream()
                .filter(IndexedBranch::enabled).toList();
        // 1. Filter non-default branches that match query/header/body
        // 2. min by BranchScorer.BRANCH_ORDER (specificity → listIndex → branchId)
        // 3. If no winner, return the single isDefault branch (ignore its conditions — D-07)
        // 4. If no enabled branches, return empty → global fallback chain (D-16)
    }
}
```

---

### 5. `engine/matching/BranchScorer.java` — CREATE

**Analog:** `engine/matching/MatchScorer.java` — static comparator for deterministic winner  
**Why:** Endpoint tie-break stays in `MatchScorer`; branch tie-break is a separate dimension (D-14).

**Analog excerpt:**
```java
// src/main/java/com/mockboard/engine/matching/MatchScorer.java  lines 20-25
public static Comparator<IndexedRoute> winnerOrder(String requestMethod) {
    return Comparator.comparingInt((IndexedRoute route) -> methodScore(route.method(), requestMethod))
            .thenComparingInt(IndexedRoute::pathSpecificityScore)
            .thenComparingInt(IndexedRoute::priority)
            .thenComparing(IndexedRoute::sortId);
}
```

**New file pattern (higher specificity wins first):**
```java
public final class BranchScorer {
    private BranchScorer() {}

    public static int specificityScore(IndexedBranch branch) {
        int score = 0;
        if (branch.bodyRule() != null) score += 100;
        if (branch.headerRules() != null) score += branch.headerRules().size() * 10;
        if (branch.queryRules() != null) score += branch.queryRules().size() * 5;
        return score;
    }

    public static final Comparator<IndexedBranch> BRANCH_ORDER =
            Comparator.comparingInt(BranchScorer::specificityScore).reversed()
                    .thenComparingInt(IndexedBranch::listIndex)
                    .thenComparing(IndexedBranch::branchId);
}
```

---

### 6. `engine/matching/MatchResult.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Extend from `(endpointId, body, contentType)` to include `branchId`, `statusCode`, `headers[]` for dispatch and Phase 7 attribution (D-18/D-20/D-21).

**Existing pattern:**
```java
// src/main/java/com/mockboard/engine/matching/MatchResult.java  lines 10-18
public record MatchResult(UUID endpointId, String body, String contentType) {
    public static MatchResult from(IndexedRoute route) {
        return new MatchResult(route.endpointId(), route.responseBody(), route.responseContentType());
    }
    public Route toRoute() { return new Route(body, contentType); }
}
```

**Extended pattern:**
```java
public record MatchResult(
        UUID endpointId,
        String branchId,
        int statusCode,
        String body,
        String contentType,
        List<MockConfig.ResponseHeader> headers) {

    public static MatchResult from(IndexedEndpoint endpoint, IndexedBranch branch) {
        return new MatchResult(
                endpoint.endpointId(),
                branch.branchId(),
                branch.statusCode(),
                branch.body(),
                branch.contentType(),
                branch.headers() != null ? branch.headers() : List.of());
    }
}
```

---

### 7. `engine/routing/RoutingTable.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Replace `List<IndexedRoute>` with `List<IndexedEndpoint>`. Stage 1: method + path only (Phase 3 endpoint rules). Stage 2: delegate to `BranchSelector.select()`.

**Existing single-stage match (to split):**
```java
// src/main/java/com/mockboard/engine/routing/RoutingTable.java  lines 38-51
public Optional<MatchResult> match(MatchRequest request) {
    Comparator<IndexedRoute> order = MatchScorer.winnerOrder(request.method());
    return routes.stream()
            .filter(route -> MatchScorer.methodScore(route.method(), request.method()) != Integer.MAX_VALUE)
            .filter(route -> PathMatcher.matches(...))
            .filter(route -> QueryMatcher.matches(route.queryRules(), request.queryParams()))
            .filter(route -> HeaderMatcher.matches(route.headerRules(), request.headers()))
            .filter(route -> matchesBody(route, request.bodySnapshot()))
            .min(order)
            .map(MatchResult::from);
}
```

**Two-stage match skeleton:**
```java
public final class RoutingTable {
    private final List<IndexedEndpoint> endpoints;  // was routes
    // ...

    public Optional<MatchResult> match(MatchRequest request) {
        Comparator<IndexedEndpoint> order = MatchScorer.winnerOrder(request.method());
        return endpoints.stream()
                .filter(ep -> MatchScorer.methodScore(ep.method(), request.method()) != Integer.MAX_VALUE)
                .filter(ep -> PathMatcher.matches(ep.pathType(), ep.compiledPathMatcher(), ep.path(), request.normalizedPath()))
                .min(order)
                .flatMap(ep -> BranchSelector.select(ep, request, objectMapper)
                        .map(branch -> MatchResult.from(ep, branch)));
    }
}
```

---

### 8. `engine/routing/RouteRegistry.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** `toIndexedRoute()` → `toIndexedEndpoint()`; compile matchers per branch in `responses[]`; migration runner must complete **before** first `rebuild()` (D-11).

**Existing pattern to keep:**
```java
// src/main/java/com/mockboard/engine/routing/RouteRegistry.java  lines 40-41, 56-58, 78
private final AtomicReference<RoutingTable> routingRef = new AtomicReference<>(...);

@EventListener(ApplicationReadyEvent.class)
public void onApplicationReady() { rebuild(); }

routingRef.set(new RoutingTable(routes, fallback, objectMapper));
```

**Existing compilation (per-endpoint — moves to per-branch):**
```java
// src/main/java/com/mockboard/engine/routing/RouteRegistry.java  lines 81-107
private IndexedRoute toIndexedRoute(MockEndpoint endpoint) {
    // ... path classify + compile ...
    return new IndexedRoute(
            endpoint.getId(), endpoint.getMethod(), normalizedPath, pathType, compiled, pathScore,
            endpoint.getPriority(), endpoint.getId().toString(),
            config.queryRules() == null ? List.of() : config.queryRules().stream().map(QueryMatcher.CompiledQueryRule::from).toList(),
            config.headerRules() == null ? List.of() : config.headerRules().stream().map(HeaderMatcher.CompiledHeaderRule::from).toList(),
            config.bodyRule(), compileBodyRegex(config.bodyRule()),
            config.body(), config.contentType());
}
```

**New `toIndexedEndpoint()` skeleton:**
```java
private IndexedEndpoint toIndexedEndpoint(MockEndpoint endpoint) {
    MockConfig config = endpoint.getConfig() != null ? endpoint.getConfig() : new MockConfig(null, List.of());
    List<IndexedBranch> branches = new ArrayList<>();
    List<MockConfig.ResponseBranch> responses = config.responses() != null ? config.responses() : List.of();
    for (int i = 0; i < responses.size(); i++) {
        MockConfig.ResponseBranch rb = responses.get(i);
        branches.add(new IndexedBranch(
                rb.id(), i, rb.enabled(), rb.isDefault(),
                compileQueryRules(rb.queryRules()),
                compileHeaderRules(rb.headerRules()),
                rb.bodyRule(), compileBodyRegex(rb.bodyRule()),
                rb.statusCode() != null ? rb.statusCode() : 200,
                rb.contentType(), rb.headers(), rb.body()));
    }
    return new IndexedEndpoint(endpoint.getId(), endpoint.getMethod(), normalizedPath,
            pathType, compiled, pathScore, endpoint.getPriority(), endpoint.getId().toString(), branches);
}
```

---

### 9. `admin/EndpointMigrationRunner.java` — CREATE

**Analog:** `engine/routing/RouteRegistry.java` — `@Component` + `@EventListener(ApplicationReadyEvent.class)`  
**Why:** Same startup hook pattern; runs **before** `RouteRegistry.rebuild()` (order via `@Order` or inject runner into registry init).

**Analog excerpt:**
```java
// src/main/java/com/mockboard/engine/routing/RouteRegistry.java  lines 32-33, 56-58
@Component
public class RouteRegistry {
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() { rebuild(); }
}
```

**New migration runner pattern:**
```java
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)  // before RouteRegistry.rebuild
public class EndpointMigrationRunner {
    private static final Logger log = LoggerFactory.getLogger(EndpointMigrationRunner.class);
    private final MockEndpointRepository repository;

    @EventListener(ApplicationReadyEvent.class)
    public void migrateLegacyRows() {
        // Idempotent: skip rows where config.responses() != null && !responses.isEmpty()
        // Group by (method, normalizedPath); merge duplicates → one endpoint, multiple branches (D-11)
        // Default branch = fewest conditions; survivor priority = min(group); description = longest non-empty
        // Clear legacy top-level fields; delete merged rows
        log.info("Migrated {} groups, merged {} rows into {} endpoints, created {} branches", ...);
    }
}
```

---

### 10. `admin/MockEndpointService.java` — MODIFY (self-analog)

**Analog:** self + `admin/GlobalSettingsService.java` (upsert + rebuild)  
**Change:** Add `update()`, `delete()`, `patchEnabled()`; `create()` accepts `responses[]` and auto-wraps legacy shape into single default branch for transitional clients (RESEARCH Open Q6).

**Existing create pattern to replicate:**
```java
// src/main/java/com/mockboard/admin/MockEndpointService.java  lines 27-44
public CreateResult create(CreateMockEndpointRequest request) {
    String normalizedPath = PathNormalizer.normalize(request.path());
    PathPatternClassifier.validate(normalizedPath);
    MockEndpoint endpoint = new MockEndpoint();
    // ... map fields ...
    MockEndpoint saved = repository.save(endpoint);
    registry.rebuild();
    boolean duplicateWarning = repository.findAllByMethodAndPath(...).size() > 1;
    return new CreateResult(saved, duplicateWarning);
}
```

**New methods (same persist → rebuild spine):**
```java
public MockEndpoint update(UUID id, UpdateMockEndpointRequest request) {
    MockEndpoint endpoint = repository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Mock endpoint not found: " + id));
    if (endpoint.getVersion() != request.version()) {
        throw new OptimisticLockException("Version conflict");
    }
    // map shell + config.responses[]; validate exactly one isDefault (D-06)
    MockEndpoint saved = repository.save(endpoint);
    registry.rebuild();
    return saved;
}

public void delete(UUID id) {
    if (!repository.existsById(id)) {
        throw new EntityNotFoundException("Mock endpoint not found: " + id);
    }
    repository.deleteById(id);
    registry.rebuild();
}

public MockEndpoint patchEnabled(UUID id, boolean enabled) {
    MockEndpoint endpoint = repository.findById(id).orElseThrow(...);
    endpoint.setEnabled(enabled);
    MockEndpoint saved = repository.save(endpoint);
    registry.rebuild();
    return saved;
}
```

---

### 11. `admin/MockEndpointController.java` — MODIFY (self-analog)

**Analog:** self + `admin/GlobalSettingsController.java` (PUT upsert)  
**Change:** Add `PUT /{id}`, `PATCH /{id}`, `DELETE /{id}` (D-28/D-30/D-31).

**Existing pattern:**
```java
// src/main/java/com/mockboard/admin/MockEndpointController.java  lines 40-62
@GetMapping
public List<MockEndpointResponse> list() { ... }

@PostMapping
public ResponseEntity<MockEndpointCreateResponse> create(@Valid @RequestBody CreateMockEndpointRequest request, ...) { ... }
```

**New endpoints:**
```java
@PutMapping("/{id}")
public MockEndpointResponse update(@PathVariable UUID id,
        @Valid @RequestBody UpdateMockEndpointRequest request) {
    return MockEndpointResponse.from(service.update(id, request));
}

@PatchMapping("/{id}")
public MockEndpointResponse patchEnabled(@PathVariable UUID id,
        @Valid @RequestBody PatchEndpointEnabledRequest request) {
    return MockEndpointResponse.from(service.patchEnabled(id, request.enabled()));
}

@DeleteMapping("/{id}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void delete(@PathVariable UUID id) {
    service.delete(id);
}
```

---

### 12. `admin/GlobalExceptionHandler.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Add `OptimisticLockException → 409` with `code: VERSION_CONFLICT` (D-32).

**Existing pattern to keep:**
```java
// src/main/java/com/mockboard/admin/GlobalExceptionHandler.java  lines 30-35
@ExceptionHandler(EntityNotFoundException.class)
public ProblemDetail handleNotFound(EntityNotFoundException ex) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    detail.setTitle("Resource Not Found");
    return detail;
}
```

**New handler:**
```java
@ExceptionHandler(OptimisticLockException.class)
public ProblemDetail handleConflict(OptimisticLockException ex) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT, "Configuration was modified by another user");
    detail.setTitle("Conflict");
    detail.setProperty("code", "VERSION_CONFLICT");
    return detail;
}
```

---

### 13. `admin/dto/UpdateMockEndpointRequest.java` — CREATE

**Analog:** `admin/dto/CreateMockEndpointRequest.java` — record DTO with Bean Validation

**Analog excerpt:**
```java
// src/main/java/com/mockboard/admin/dto/CreateMockEndpointRequest.java  lines 15-25
public record CreateMockEndpointRequest(
        @NotBlank @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|ANY)$") String method,
        @NotBlank @Size(max = 512) String path,
        @Valid MockConfig config,
        Integer priority,
        Boolean enabled) {}
```

**New DTO pattern:**
```java
public record UpdateMockEndpointRequest(
        @NotBlank @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|ANY)$") String method,
        @NotBlank @Size(max = 512) String path,
        @Valid MockConfig config,
        Integer priority,
        Boolean enabled,
        @NotNull Long version) {}   // optimistic lock (D-30/D-32)
```

---

### 14. `admin/dto/PatchEndpointEnabledRequest.java` — CREATE

**Analog:** `admin/dto/UpdateGlobalSettingsRequest.java` — minimal partial-update record

**Analog excerpt:**
```java
// src/main/java/com/mockboard/admin/dto/UpdateGlobalSettingsRequest.java
public record UpdateGlobalSettingsRequest(
        @Min(100) @Max(599) Integer fallbackStatus,
        @Size(max = 1_048_576) String fallbackBody,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String fallbackContentType) {}
```

**New DTO pattern (locked shape — RESEARCH Open Q3):**
```java
public record PatchEndpointEnabledRequest(@NotNull Boolean enabled) {}
```

---

### 15. `dispatch/MockDispatchFilter.java` — MODIFY (self-analog)

**Analog:** self  
**Change:** Write branch `statusCode` + extra `headers[]`; stash `branchId` on request attribute (D-18/D-20/D-21).

**Existing pattern to preserve:**
```java
// src/main/java/com/mockboard/dispatch/MockDispatchFilter.java  lines 54-57, 66-71
if (request.getLocalPort() != mockPort) {
    filterChain.doFilter(request, response);
    return;
}
// ...
Optional<MatchResult> hit = table.match(matchRequest);
if (hit.isPresent()) {
    MatchResult result = hit.get();
    request.setAttribute(MATCHED_ENDPOINT_ID_ATTR, result.endpointId());
    writeResponse(response, HttpServletResponse.SC_OK, result.body(), result.contentType());
```

**Extended dispatch:**
```java
static final String MATCHED_BRANCH_ID_ATTR = "mockboard.matchedBranchId";

if (hit.isPresent()) {
    MatchResult result = hit.get();
    request.setAttribute(MATCHED_ENDPOINT_ID_ATTR, result.endpointId());
    request.setAttribute(MATCHED_BRANCH_ID_ATTR, result.branchId());
    writeResponse(response, result.statusCode(), result.body(), result.contentType(), result.headers());
    return;
}

private static void writeResponse(HttpServletResponse response, int status, String body,
        String contentType, List<MockConfig.ResponseHeader> headers) throws IOException {
    response.setStatus(status);
    response.setContentType(contentType != null ? contentType : "application/json");
    if (headers != null) {
        for (MockConfig.ResponseHeader h : headers) {
            response.addHeader(h.name(), h.value());  // duplicate names allowed (D-23)
        }
    }
    byte[] bytes = body != null ? body.getBytes(StandardCharsets.UTF_8) : new byte[0];
    response.getOutputStream().write(bytes);
}
```

---

### 16. `mock-board-ui/src/components/EndpointDrawer.tsx` — CREATE

**Analog:** `components/CreateEndpointDrawer.tsx` — Drawer + Form + Tabs + `Form.List`  
**Change:** Rename export to `EndpointDrawer`; `mode: 'create' | 'edit'`; width **960px**; top shell + left branch sidebar (240px) + right branch detail (D-36..D-41).

**Analog excerpt (Drawer shell):**
```tsx
// mock-board-ui/src/components/CreateEndpointDrawer.tsx  lines 471-500
return (
  <>
    <Button type="primary" icon={<PlusOutlined />} onClick={() => setOpen(true)}>新建接口</Button>
    <Drawer open={open} title="新建接口" size={720} destroyOnHidden onClose={() => setOpen(false)}
      footer={<Flex justify="flex-end" gap={12}>...</Flex>}>
      <Form form={form} layout="vertical" onFinish={handleFinish}>
        <Tabs items={tabItems} />
      </Form>
    </Drawer>
  </>
)
```

**Analog excerpt (Form.List for dynamic rows — reuse for branch headers):**
```tsx
// mock-board-ui/src/components/CreateEndpointDrawer.tsx  lines 162-231
<Form.List name={listName}>
  {(fields, { add, remove }) => (
  <>
    {fields.map((field) => (
      <Flex key={field.key} gap={12} align="start">
        <Form.Item {...field} name={[field.name, 'name']} rules={[{ required: true }]}>...</Form.Item>
        <Button type="text" danger icon={<DeleteOutlined />} onClick={() => remove(field.name)} />
      </Flex>
    ))}
    <Button type="dashed" block icon={<PlusOutlined />} onClick={() => add()}>添加条件</Button>
  </>
  )}
</Form.List>
```

**New layout skeleton:**
```tsx
export function EndpointDrawer({ mode, endpointId, initialData, onSaved, onClose }: Props) {
  const title = mode === 'create' ? '新建接口' : '编辑接口'
  const [selectedBranchId, setSelectedBranchId] = useState<string>(() => initialDefaultBranchId())

  return (
    <Drawer open width={960} title={title} onClose={handleCloseWithUnsavedCheck}>
      {/* Top: method | path | priority | description | enabled Switch */}
      <Flex gap={16}>
        <aside style={{ width: 240, maxHeight: 'calc(100vh - 200px)', overflow: 'auto' }}>
          {/* Branch list: name + status Tag + 默认 Tag; drag reorder; + 添加分支; 复制分支 */}
        </aside>
        <main style={{ flex: 1 }}>
          {/* Branch detail: name, enabled Switch, 设为默认 Radio */}
          {/* Tabs: Query | Header | Body (reuse RuleListFields) */}
          {/* Response: status presets, Content-Type, Header Form.List, body TextArea */}
        </main>
      </Flex>
    </Drawer>
  )
}
```

**Branch ID generation (D-04):** `crypto.randomUUID()` on add/copy; copy suffix `{name} 副本` (RESEARCH Open Q4).

---

### 17. `mock-board-ui/src/components/EndpointTable.tsx` — MODIFY (self-analog)

**Analog:** self  
**Change:** Add actions column (edit/delete), branch count column (D-26), enabled `Switch` with `patchEndpointEnabled` (D-31); extend search to description + branch names (D-42).

**Existing column pattern:**
```tsx
// mock-board-ui/src/components/EndpointTable.tsx  lines 53-97
const columns: ColumnsType<Endpoint> = [
  { title: '方法', dataIndex: 'method', key: 'method', render: (method) => <Tag>...</Tag> },
  { title: '路径', dataIndex: 'path', key: 'path', render: (path, row) => ... },
  { title: '优先级', dataIndex: 'priority', key: 'priority', width: 88 },
  // ...
]
```

**New columns:**
```tsx
{
  title: '分支数',
  key: 'branchCount',
  width: 72,
  render: (_: unknown, row: Endpoint) => row.config?.responses?.length ?? 0,
},
{
  title: '启用',
  key: 'enabled',
  width: 72,
  render: (_: unknown, row: Endpoint) => (
    <Switch checked={row.enabled} onChange={(checked) => onToggleEnabled(row.id, checked)} />
  ),
},
{
  title: '操作',
  key: 'actions',
  width: 96,
  render: (_: unknown, row: Endpoint) => (
    <Space>
      <Button type="text" icon={<EditOutlined />} onClick={() => onEdit(row)} />
      <Button type="text" danger icon={<DeleteOutlined />} onClick={() => confirmDelete(row)} />
    </Space>
  ),
},
```

**Extended search filter (D-42):**
```tsx
return data.filter((row) =>
  row.method.toLowerCase().includes(term) ||
  row.path.toLowerCase().includes(term) ||
  (row.config?.description ?? '').toLowerCase().includes(term) ||
  (row.config?.responses ?? []).some((b) => (b.name ?? '').toLowerCase().includes(term)),
)
```

---

### 18. `mock-board-ui/src/api/endpoints.ts` — MODIFY (self-analog)

**Analog:** self  
**Change:** Add `ResponseBranch`, `ResponseHeader` types; extend `EndpointConfig`; add `updateEndpoint`, `deleteEndpoint`, `patchEndpointEnabled`, `getEndpoint`.

**Existing pattern:**
```typescript
// mock-board-ui/src/api/endpoints.ts  lines 25-43, 73-106
export type EndpointConfig = {
  contentType?: string
  body?: string
  description?: string
  queryRules?: QueryRule[] | null
  // ...
}

export async function createEndpoint(input: CreateEndpointInput): Promise<CreateEndpointResult> {
  const res = await fetch('/api/endpoints', { method: 'POST', ... })
  if (res.status === 201) { ... }
}
```

**Extended types + API:**
```typescript
export type ResponseHeader = { name: string; value: string }

export type ResponseBranch = {
  id: string
  name?: string
  enabled: boolean
  description?: string
  isDefault: boolean
  queryRules?: QueryRule[]
  headerRules?: HeaderRule[]
  bodyRule?: BodyRule
  statusCode?: number
  contentType?: string
  headers?: ResponseHeader[]
  body?: string
}

export type EndpointConfig = {
  description?: string
  responses: ResponseBranch[]
}

export async function updateEndpoint(id: string, payload: Endpoint & { version: number }) {
  const res = await fetch(`/api/endpoints/${id}`, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload) })
  if (res.status === 409) return { ok: false, conflict: true }
  return { ok: res.ok, endpoint: res.ok ? await res.json() : undefined }
}

export async function patchEndpointEnabled(id: string, enabled: boolean) { ... }
export async function deleteEndpoint(id: string) { ... }  // expect 204
```

---

### 19. `mock-board-ui/src/App.tsx` — MODIFY (self-analog)

**Analog:** self  
**Change:** Replace `CreateEndpointDrawer` with `EndpointDrawer`; wire edit mode from `EndpointTable` callbacks; pass `onSaved` for list refresh.

**Existing pattern:**
```tsx
// mock-board-ui/src/App.tsx  lines 24-30
<Flex justify="space-between" align="center">
  <Typography.Title level={4}>Mock 接口管理</Typography.Title>
  <CreateEndpointDrawer onCreated={refetch} existingEndpoints={data} />
</Flex>
<EndpointTable data={data} loading={loading} />
```

**Extended pattern:**
```tsx
const [editing, setEditing] = useState<Endpoint | null>(null)

<EndpointDrawer mode="create" onSaved={refetch} existingEndpoints={data} />
<EndpointTable
  data={data}
  loading={loading}
  onEdit={(ep) => setEditing(ep)}
  onToggleEnabled={async (id, enabled) => { await patchEndpointEnabled(id, enabled); refetch() }}
  onDeleted={refetch}
/>
{editing ? (
  <EndpointDrawer mode="edit" endpointId={editing.id} initialData={editing}
    onSaved={() => { setEditing(null); refetch() }} onClose={() => setEditing(null)} />
) : null}
```

---

### 20–21. Unit / Integration Test Files — CREATE / MODIFY

**Analog:** `engine/matching/MatchScorerTest.java`, `engine/routing/RoutingTableTest.java`, `admin/MockEndpointApiTest.java`, `dispatch/FallbackDispatchIT.java`

**Unit test structure to replicate:**
```java
// src/test/java/com/mockboard/engine/routing/RoutingTableTest.java  lines 17-36
class RoutingTableTest {
    @Test
    void selectsMostSpecificOverlappingRoute() {
        IndexedRoute exact = indexed("GET", exactPath, PathType.EXACT, null, 0, 5);
        RoutingTable table = table(List.of(param, exact), null);
        assertThat(table.match("GET", "/orders").body()).isEqualTo("exact");
    }
}
```

**BranchScorerTest matrix (mandatory — D-14):**

| Branch A | Branch B | Request | Winner |
|----------|----------|---------|--------|
| query `a=1` (5) | query + header (15) | both match | B |
| header only (10) | body JSON (100) | both match | body |
| no conditions, index 0 | no conditions, index 1 | any | A |
| non-default matches | default | non-default match | non-default |
| all non-default disabled | default enabled | any | default |

**MockEndpointApiTest extensions (EP-02/03, D-31):**
```java
// src/test/java/com/mockboard/admin/MockEndpointApiTest.java  lines 25-35, 48-65
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MockEndpointApiTest {
    @Value("${local.server.port}") int port;
    private final RestClient client = RestClient.create();
    // Add: putUpdatesEndpoint, putConflictReturns409, deleteEndpoint, patchEnabled, rejectsDuplicateHeaderLines
}
```

---

### 22. `mock-board-ui/e2e/branches.spec.ts` — CREATE

**Analog:** `e2e/matching.spec.ts` — Playwright drawer interaction + mock plane verification

**Analog excerpt:**
```typescript
// mock-board-ui/e2e/matching.spec.ts  lines 6-34
test('query condition matching', async ({ page, request }) => {
  await page.goto('/')
  await page.getByRole('button', { name: /新建接口/ }).click()
  const drawer = page.locator('.ant-drawer').filter({ hasText: '新建接口' })
  await drawer.getByLabel('路径').fill(path)
  const createResponse = page.waitForResponse(
    (res) => res.url().includes('/api/endpoints') && res.request().method() === 'POST',
  )
  await drawer.getByRole('button', { name: /^保存$/ }).click()
  expect((await createResponse).status()).toBe(201)
  const match = await request.get(`${mockPlaneBase}${path}?key=abc`)
  expect(match.status()).toBe(200)
})
```

**D-43 journeys to add:**
1. Create multi-branch → mock plane hits different responses per condition
2. Edit branch response → immediate mock verification
3. Delete endpoint → mock plane no longer matches
4. List Switch disable → mock plane no longer matches

---

## Shared Patterns

The following patterns recur across multiple Phase 4 files. Implementors should apply them consistently:

### SP-1: Immutable Constructor + `List.copyOf`
**Used in:** `RoutingTable`, `IndexedEndpoint`, `IndexedBranch`, `MatchResult`  
**Source analog:** `RoutingTable` constructor (`List.copyOf(routes)`)  
**Rule:** Snapshot read from `AtomicReference` must be fully immutable — defensive copy in constructor.

### SP-2: `@JsonIgnoreProperties(ignoreUnknown = true)` on JSON-mapped records
**Used in:** `MockConfig`, `ResponseBranch`, `ResponseHeader`  
**Source analog:** `MockConfig` line 25  
**Rule:** All records in the `jsonb` column carry this annotation; branch evolution stays JSON-only (no Flyway column split — D-01).

### SP-3: `ProblemDetail` for admin plane; plain JSON for mock plane
**Used in:** `GlobalExceptionHandler` (409 version conflict), `MockDispatchFilter` miss path  
**Source analog:** `GlobalExceptionHandler` lines 30–49; `MockDispatchFilter` lines 81–85  
**Rule:** Mock plane never returns `ProblemDetail`.

### SP-4: `registry.rebuild()` synchronously after every admin persist
**Used in:** `MockEndpointService` create/update/delete/patchEnabled  
**Source analog:** `MockEndpointService` line 40; `GlobalSettingsService` line 34  
**Rule:** Rebuild before returning so next mock request sees new config (LIVE-01/LIVE-02).

### SP-5: Two-stage match separation
**Used in:** `RoutingTable`, `BranchSelector`, `MatchScorer`, `BranchScorer`  
**Source analog:** Phase 3 single-stage `RoutingTable.match` lines 38–51  
**Rule:** Stage 1 = endpoint shell (method + path + Phase 3 tie-break). Stage 2 = branch matchers + default fallback (D-12/D-07). Never mix endpoint priority with branch specificity.

### SP-6: Per-branch matcher compilation at `rebuild()` only
**Used in:** `RouteRegistry.toIndexedEndpoint()`  
**Source analog:** `RouteRegistry.toIndexedRoute()` lines 98–105; `QueryMatcher.CompiledQueryRule.from`  
**Rule:** `Pattern` / `CompiledQueryRule` built once per branch at snapshot build — no per-request compile.

### SP-7: AntD `Form.List` for dynamic key-value rows
**Used in:** `EndpointDrawer` (query/header conditions + response headers)  
**Source analog:** `CreateEndpointDrawer` `RuleListFields` lines 162–231  
**Rule:** Same add/remove/dashed-button UX for branch response header rows (D-21/D-23).

### SP-8: `App.useApp()` for `message` + `modal`
**Used in:** `EndpointDrawer`, `EndpointTable` delete confirm  
**Source analog:** `CreateEndpointDrawer` line 242; duplicate confirm lines 295–301  
**Rule:** Unsaved-close confirm (D-33) and delete `Modal.confirm` (D-28) use `modal.confirm`.

### SP-9: Client-generated branch UUIDs
**Used in:** `EndpointDrawer` add/copy branch  
**Source analog:** N/A (new)  
**Rule:** `crypto.randomUUID()` on create/copy (D-04); server validates `@NotBlank id`.

### SP-10: `@Valid @RequestBody` + Bean Validation at controller boundary
**Used in:** `MockEndpointController` PUT/PATCH  
**Source analog:** `MockEndpointController` line 53  
**Rule:** Branch `statusCode` 100–599, header name non-blank, duplicate key+value rejected via `@AssertNoDuplicateHeaderLines` (D-20/D-23).

### SP-11: Startup ordering — migration before rebuild
**Used in:** `EndpointMigrationRunner`, `RouteRegistry`  
**Source analog:** `RouteRegistry.onApplicationReady` line 56  
**Rule:** `EndpointMigrationRunner` `@Order(HIGHEST_PRECEDENCE)`; idempotent skip when `responses[]` already populated (D-11).

### SP-12: Dual-port `@DynamicPropertySource` in integration tests
**Used in:** `BranchDispatchIT`, `EndpointMigrationIT`  
**Source analog:** `MockDispatchIT`, `FallbackDispatchIT`  
**Rule:** Register `mock.port` dynamically for mock-plane assertions.

---

## No Analog Found

These files have **no close Phase 3 structural analog**. Implementors must rely on RESEARCH.md patterns and the notes below.

### `admin/validation/AssertNoDuplicateHeaderLines.java`
**Why no analog:** Phase 3 has no custom class-level Bean Validation constraint.  
**Guidance from RESEARCH.md (Pattern 6, D-23):**
- Class-level or field-level `@Constraint` on `List<ResponseHeader>`.
- Reject identical `(name, value)` pairs (case-sensitive value compare).
- **Allow** duplicate names with different values (e.g. multiple `Set-Cookie`).
- Empty header name rejected via `@NotBlank` on `ResponseHeader.name`.

### `admin/EndpointMigrationRunner.java` (algorithm detail)
**Why no analog:** Phase 3 has no data migration component — only Flyway DDL.  
**Guidance from RESEARCH.md (Migration Strategy D-11):**
1. Load all rows; group by `(method, PathNormalizer.normalize(path))`.
2. Per legacy row → branch with `id = row.id.toString()` (stable).
3. Default branch = fewest conditions (`query + header + body` count); tie → first in group.
4. Survivor = min `priority`, then earliest `createdAt`; `description` = longest non-empty in group.
5. Set `config = new MockConfig(desc, responses, null, null, null, null, null)`; delete other rows.
6. Single-row legacy without `responses[]`: wrap into one `isDefault: true` branch.
7. Log summary counts at INFO.

### `engine/matching/BranchSelector.java` (default branch semantics)
**Why no analog:** Phase 3 has no second selection stage.  
**Guidance from RESEARCH.md (Pattern 2, D-06/D-07/D-15/D-16):**
- Exclude `isDefault` branches from Stage 2 competition.
- Non-default with empty conditions: `QueryMatcher.matches(empty)` → `true`, specificity 0.
- Default branch runs only when no enabled non-default branch matches; **ignore** its conditions at runtime.
- Zero enabled branches → treat as endpoint miss → global fallback chain.

### Branch sidebar drag-and-drop (UI)
**Why no analog:** Phase 3 Drawer has no reorderable lists.  
**Guidance from RESEARCH.md (Open Q5):**
- Prefer zero new dependency: HTML5 DnD + `arrayMove` helper.
- Fallback: `@dnd-kit/core` if UX insufficient.
- Reorder updates `responses[]` array order (D-19); persist on save via PUT whole-document.

### `<768px` responsive sidebar (UI)
**Why no analog:** Phase 3 Drawer is single-column 720px.  
**Guidance from 04-UI-SPEC / RESEARCH:**
- Sidebar stacks above detail; `max-height: 200px` scroll on branch list.
- Drawer width locked at 960px on desktop (D-37).

---

## Source File Quick-Reference

For pattern extraction by exact line range:

| Source File | Key Lines | What It Shows |
|-------------|-----------|---------------|
| `domain/MockConfig.java` | 25–51 | `@JsonIgnoreProperties`, nested rule records |
| `domain/MockEndpoint.java` | 27–53 | JPA shell + `@Version` + `@JdbcTypeCode(JSON)` |
| `engine/matching/IndexedRoute.java` | 12–26 | Flat 1:1 route (refactor source) |
| `engine/matching/MatchResult.java` | 10–18 | Result carrier for dispatch |
| `engine/matching/MatchScorer.java` | 13–25 | Endpoint winner comparator |
| `engine/matching/QueryMatcher.java` | 17–41 | `CompiledQueryRule` + `matches()` |
| `engine/routing/RoutingTable.java` | 28–51 | Immutable list + single-stage match |
| `engine/routing/RouteRegistry.java` | 40–41, 56–58, 81–107 | `AtomicReference`, rebuild, compile |
| `dispatch/MockDispatchFilter.java` | 35, 54–71, 113–118 | Port isolation, match, `writeResponse` |
| `admin/MockEndpointService.java` | 27–44 | create → save → rebuild |
| `admin/MockEndpointController.java` | 40–62 | GET/POST admin API |
| `admin/GlobalExceptionHandler.java` | 23–49 | `ProblemDetail` handlers |
| `admin/GlobalSettingsService.java` | 27–35 | upsert → rebuild pattern |
| `admin/dto/CreateMockEndpointRequest.java` | 15–25 | Record DTO + `@Valid MockConfig` |
| `admin/dto/MockEndpointResponse.java` | 15–42 | Static factory `from(entity)` |
| `repository/MockEndpointRepository.java` | 14–20 | `findByEnabledTrue`, `findAllByMethodAndPath` |
| `components/CreateEndpointDrawer.tsx` | 146–236, 471–500 | `Form.List`, Drawer 720px, Tabs |
| `components/EndpointTable.tsx` | 37–50, 53–97 | `useMemo` filter, column render |
| `api/endpoints.ts` | 25–106 | Types + `fetch` POST pattern |
| `App.tsx` | 24–30 | Page composition + refetch |
| `test/.../RoutingTableTest.java` | 17–76 | `IndexedRoute` test fixture |
| `test/.../MockEndpointApiTest.java` | 25–65 | `RestClient` RANDOM_PORT IT |
| `e2e/matching.spec.ts` | 6–34 | Drawer + mock plane E2E |
| `components/CreateEndpointDrawer.test.tsx` | 20–30 | RTL + `ConfigProvider`+`AntApp` wrapper |

---

## Plan Slice → File Map

| Plan | Primary Files |
|------|---------------|
| **04-01** | `MockConfig`, `IndexedEndpoint`, `IndexedBranch`, `BranchSelector`, `BranchScorer`, `MatchResult`, `RoutingTable`, `RouteRegistry`, `EndpointMigrationRunner`, `BranchScorerTest`, `BranchSelectorTest`, `RoutingTableTest` |
| **04-02** | `MockEndpointService`, `MockEndpointController`, `GlobalExceptionHandler`, DTOs, `AssertNoDuplicateHeaderLines`, `MockDispatchFilter`, `BranchDispatchIT`, `EndpointMigrationIT`, `MockEndpointApiTest` |
| **04-03** | `EndpointDrawer`, `EndpointTable`, `endpoints.ts`, `App.tsx`, `EndpointDrawer.test`, `EndpointTable.test`, `e2e/branches.spec.ts`, update `e2e/matching.spec.ts` |

---

*Phase: 4-multi-response-branches*
*Patterns mapped: 2026-06-25*

## PATTERN MAPPING COMPLETE
