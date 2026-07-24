# Phase 4: 多响应分支与接口编辑 - Research

**Researched:** 2026-06-25
**Domain:** Multi-branch response model + two-stage dispatch + endpoint CRUD on Spring Boot 4.1 immutable snapshot + React/AntD 960px branch-sidebar Drawer
**Confidence:** HIGH (Phase 3 spine, DTO/entity patterns, and matcher reuse are codebase-verified; branch specificity weights and migration merge heuristics are MEDIUM — locked by unit-test matrix)

<user_constraints>
## User Constraints (from 04-CONTEXT.md)

43 locked decisions D-01..D-43 covering: `MockConfig.responses[]` embedded branches (D-01..10), two-stage dispatch + branch tie-break (D-12..19), per-branch status/headers/body (D-20..26), PUT/DELETE/PATCH admin API + optimistic lock (D-27..35), 960px Drawer shell+sidebar UI (D-36..41), search + branch count column (D-42), Playwright D-43 journeys.

### Claude's Discretion (research must resolve or document recommendation)
- Branch specificity scoring weights (body > header > query)
- Drawer <768px responsive sidebar stack
- Migration description merge (longest non-empty at endpoint level)
- `IndexedRoute` / `RoutingTable` refactor shape
- Copy-branch UUID + name suffix
- PATCH enabled request body shape
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| EP-02 | 用户可通过 UI 编辑已有 Mock 接口 | `PUT /api/endpoints/{id}` whole-document update; `EndpointDrawer` edit mode with version; 409 reload UX (D-30/32) |
| EP-03 | 用户可删除 Mock 接口 | `DELETE /api/endpoints/{id}` → 204; list row delete + `Modal.confirm` (D-28) |
| RESP-01 | 一个接口下可配置多个响应分支，按匹配命中返回对应分支 | Two-stage `RoutingTable.match`: endpoint shell → branch within `responses[]` (D-12); default branch fallback-only (D-06/07) |
| RESP-02 | 可配置响应状态码 | Per-branch `statusCode` 100–599, default 200; engine sets `HttpServletResponse.setStatus` (D-20) |
| RESP-03 | 可配置响应 header | Per-branch `headers[]` key-value rows; duplicate keys allowed; duplicate key+value rejected on save (D-21/23) |
</phase_requirements>

## Summary

Phase 4 evolves the Phase 3 model from **one DB row = one full mock (conditions + single static response)** to **one DB row = one logical endpoint shell (method/path/priority/enabled) + embedded `responses[]` branches**, each branch carrying its own query/header/body matchers and status/headers/body. The read path stays lock-free: `routingRef.get().match(request)` — but matching becomes **two-stage**: (1) pick the winning **endpoint** among all enabled endpoints using Phase 3 rules on **method + path only**; (2) within that endpoint, pick the winning **branch** using branch-level matchers, default-branch semantics, and D-14 tie-break (specificity → list order → branch UUID).

The highest-risk work is **correctly splitting endpoint-level vs branch-level matching** without breaking Phase 3 endpoint tie-break semantics (Pitfall 6) and **startup migration** that merges legacy same-method+path rows into one endpoint with multiple branches (D-11). The engine must stop reading top-level `MockConfig.body` / `queryRules` / etc. after migration; `RouteRegistry.rebuild()` compiles **per-branch** `QueryMatcher` / `HeaderMatcher` / body regex instead of per-endpoint.

Admin API gains **PUT** (full replace + optimistic lock via `@Version`), **PATCH** (`{ "enabled": boolean }`), and **DELETE** (204). `MockDispatchFilter` must write **branch status + extra headers** (Content-Type remains the dedicated field). UI refactors `CreateEndpointDrawer` → **`EndpointDrawer`** at **960px**: top endpoint shell, left branch list (drag reorder, copy, default radio), right branch detail (matching Tabs reused from Phase 3 + response sub-area).

**Primary recommendation:** Introduce `MockConfig.ResponseBranch` nested record + `responses[]`; replace flat `IndexedRoute` with `IndexedEndpoint` containing `List<IndexedBranch>`; add `BranchMatcher` + `BranchScorer`; extend `MatchResult` with `branchId`, `statusCode`, `headers`; add `EndpointMigrationRunner` on `ApplicationReadyEvent` before first `rebuild()`; extend `MockEndpointService` with `update` / `delete` / `patchEnabled`; add `GlobalExceptionHandler` handler for `OptimisticLockException` → 409; frontend `EndpointDrawer` + `EndpointTable` actions/Switch/branchCount; Playwright `e2e/branches.spec.ts` for D-43.

## Standard Stack

### Reuse from Phase 3 (no new Maven/npm deps required)

| Layer | Asset | Phase 4 use |
|-------|-------|-------------|
| Backend engine | `QueryMatcher`, `HeaderMatcher`, `BodyMatcher`, `PathMatcher`, `MatchScorer` | Branch-level condition evaluation unchanged; compile rules in `RouteRegistry` per branch |
| Backend routing | `RouteRegistry` + `AtomicReference<RoutingTable>` + `PathNormalizer` | Snapshot rebuild after PUT/DELETE/PATCH; endpoint path compiled once per shell |
| Backend dispatch | `MockDispatchFilter` + `RequestBodyReader` | Two-stage match; write status/headers/body from `MatchResult` |
| Backend admin | `MockEndpointController`, `GlobalExceptionHandler`, `ProblemDetail` | Add PUT/DELETE/PATCH; 409 on version conflict |
| Backend domain | `MockEndpoint` entity (`@Version`, JSON `MockConfig` column) | Shell fields unchanged; `responses[]` inside `MockConfig` |
| Backend validation | Jakarta Bean Validation on DTOs | Branch `statusCode` range, header key non-blank, duplicate key+value custom validator |
| Frontend | Ant Design 6.4.5, React 19, Vite 8, native `fetch` | 960px Drawer, `Form.List` for headers, `Switch`, drag (`@dnd-kit` optional — AntD sortable or HTML5 DnD) |
| Tests | JUnit Jupiter + AssertJ, `RestClient` IT, Playwright 1.61 | Branch matcher unit tests; `BranchDispatchIT`; extend `e2e/matching.spec.ts` |

### Deliberately NOT introduced in Phase 4

| Item | Deferred to |
|------|-------------|
| Handlebars / Monaco / Faker | Phase 5 |
| Fault delay | Phase 6 |
| Match attribution UI / dry-run | Phase 7 |
| Flyway column split for branches | Never v1 — JSON document evolution (Phase 1/2 pattern) |
| TanStack Query | Optional polish — Phase 3 uses direct `fetch` + parent refresh callback |

## Architecture Patterns

### Pattern 1: Endpoint shell vs branch payload (D-01..D-03)

**What:** Top-level `MockEndpoint` + `MockConfig` shell fields hold **interface identity**; all matching dimensions except method/path/priority move into each `ResponseBranch`.

| Field location | Fields |
|----------------|--------|
| Entity shell (`mock_endpoint` columns) | `method`, `path`, `priority`, `enabled` |
| `MockConfig` endpoint-level | `description` (interface) |
| `MockConfig.responses[]` each branch | `id`, `name`, `enabled`, `description`, `isDefault`, `queryRules`, `headerRules`, `bodyRule`, `statusCode`, `contentType`, `headers[]`, `body` |

**Why:** One logical API surface per method+path; Phase 3 duplicate rows become branches after migration (D-11).

### Pattern 2: Two-stage dispatch (D-12..D-16)

```
[MatchRequest]
    ↓
Stage 1 — Endpoint selection (all enabled endpoints)
    filter: method compatible (concrete > ANY)
    filter: path matches (PathMatcher)
    min by: pathSpecificity → priority → endpointId (Phase 3 order)
    ↓ winning IndexedEndpoint
Stage 2 — Branch selection (enabled branches only)
    if non-default branches exist:
        filter: branch matchers (query AND header AND body)
        exclude: isDefault branches from competition
        min by: branchSpecificityScore → listIndex → branchId
    if no non-default winner:
        use the single isDefault branch (ignore its conditions — D-07)
    if no enabled branches at all:
        treat as endpoint miss → global fallback chain
    ↓
MatchResult(endpointId, branchId, status, headers, body, contentType)
```

**Default branch (D-06/07):** Exactly one `isDefault: true` per endpoint (validated on save). It only runs when no **enabled non-default** branch matches. Its query/header/body fields are **ignored** at runtime (UI may hide/disable them).

**Empty conditions on non-default branch (D-15):** `QueryMatcher.matches(empty)` returns `true` — branch matches any request but scores **specificity 0**, losing to more specific branches.

### Pattern 3: Indexed snapshot refactor (D-18, Claude's discretion)

Replace the current 1:1 `IndexedRoute` (endpoint + response flattened) with:

```java
// engine/matching/IndexedEndpoint.java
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

// engine/matching/IndexedBranch.java
public record IndexedBranch(
    String branchId,
    int listIndex,
    boolean enabled,
    boolean isDefault,
    List<QueryMatcher.CompiledQueryRule> queryRules,
    List<HeaderMatcher.CompiledHeaderRule> headerRules,
    MockConfig.BodyRule bodyRule,
    Pattern bodyRegexPattern,
    int statusCode,
    String contentType,
    List<MockConfig.ResponseHeader> headers,
    String body) {}
```

`RoutingTable.match(MatchRequest)`:
1. Stream all `IndexedEndpoint`, apply Stage 1 filters + `MatchScorer.winnerOrder(method)` → `Optional<IndexedEndpoint>`.
2. Delegate to `BranchSelector.select(endpoint, request)` → `Optional<IndexedBranch>`.
3. Map to `MatchResult`.

`RouteRegistry.rebuild()` iterates `repository.findByEnabledTrue()`, builds one `IndexedEndpoint` per row (skipping endpoints with zero enabled branches — treat as disabled for matching).

### Pattern 4: Branch specificity scoring (D-14 — recommended weights)

Score = sum of dimension weights (higher = more specific = wins tie-break **first**):

| Dimension | Weight per rule | Notes |
|-----------|-----------------|-------|
| Body rule configured | **+100** | Single `bodyRule` counts once (+100) |
| Header rule | **+10** each | `headerRules.size() * 10` |
| Query rule | **+5** each | `queryRules.size() * 5` |
| No conditions | **0** | Matches anything; loses to any scored branch |

**Comparator (branch winner among candidates that already matched):**

```java
Comparator<IndexedBranch> BRANCH_ORDER = Comparator
    .comparingInt(BranchScorer::specificityScore).reversed()  // higher score wins
    .thenComparingInt(IndexedBranch::listIndex)                 // earlier in responses[] wins
    .thenComparing(IndexedBranch::branchId);                    // UUID lex
```

Unit-test matrix must lock: body-only beats header-only at same index; more query rules beat fewer; list order breaks equal scores; UUID breaks equal score + index.

### Pattern 5: Admin write path + live reload (unchanged spine)

```
PUT/POST/PATCH/DELETE → MockEndpointService → repository.save/delete
    → RouteRegistry.rebuild() → routingRef.set(new RoutingTable)
```

Optimistic lock: `MockEndpoint.@Version`; PUT body includes `version` from last GET; on `OptimisticLockException` → 409 ProblemDetail (D-32). PATCH enabled does not require full `responses[]` — load entity, set `enabled`, save (version still bumps).

### Pattern 6: Response header validation (D-21/23)

- **Content-Type:** dedicated `contentType` field on branch (Phase 2/3 pattern); dispatch sets it via `response.setContentType(...)`.
- **Extra headers:** `List<ResponseHeader>` with `name` + `value`.
- **Validation on save:** `@NotBlank` on name; custom `@AssertNoDuplicateHeaderLines` rejects identical `(name, value)` pairs (case-sensitive value compare); **allow** duplicate names with different values.
- **Dispatch:** `response.addHeader(name, value)` for each row after `setStatus`, before body stream.

### Pattern 7: 960px Drawer shell + sidebar (D-36..41, 04-UI-SPEC.md)

```
┌──────────────────────────────────────────────────────────── 960px ─┐
│ 编辑接口 — GET /users                                    [取消][保存] │
├─────────────────────────────────────────────────────────────────────┤
│ 接口信息: method | path | priority | description | enabled Switch    │
├──────────────┬──────────────────────────────────────────────────────┤
│ 响应分支 240px│ 分支详情                                               │
│ [默认] 200   │ 名称 · enabled · 设为默认 Radio                         │
│  分支 2 404  │ Tabs: Query | Header | Body                            │
│  + 添加分支   │ 响应: status presets | Content-Type | Header rows | body│
└──────────────┴──────────────────────────────────────────────────────┘
```

Rename component file to `EndpointDrawer.tsx` (export `EndpointDrawer`); props: `mode: 'create' | 'edit'`, `endpointId?`, `initialData?`, `onSaved`, `onClose`. **<768px:** sidebar stacks above detail, `max-height: 200px` scroll (04-UI-SPEC).

## Code Examples

### Current Phase 3 flat model (to be migrated)

```26:34:src/main/java/com/mockboard/domain/MockConfig.java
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

### Proposed `MockConfig` extension (forward-compatible)

```java
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
        String description,
        @Valid @Size(min = 1) List<ResponseBranch> responses,
        // Legacy — read only for migration; engine ignores after migration normalizes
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
            @Valid List<ResponseHeader> headers,
            @Size(max = 1_048_576) String body) {}

    public record ResponseHeader(
            @NotBlank String name,
            @Size(max = 4096) String value) {}
}
```

`statusCode` null → default 200 at compile time in `RouteRegistry`. `@JsonIgnoreProperties` allows old rows without `responses[]` until migration runs.

### Current `IndexedRoute` 1:1 response (refactor target)

```12:26:src/main/java/com/mockboard/engine/matching/IndexedRoute.java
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

### Current single-stage `RoutingTable.match` (endpoint + conditions together)

```38:51:src/main/java/com/mockboard/engine/routing/RoutingTable.java
    public Optional<MatchResult> match(MatchRequest request) {
        Comparator<IndexedRoute> order = MatchScorer.winnerOrder(request.method());
        return routes.stream()
                .filter(route -> MatchScorer.methodScore(route.method(), request.method()) != Integer.MAX_VALUE)
                .filter(route -> PathMatcher.matches(
                        route.pathType(),
                        route.compiledPathMatcher(),
                        route.path(),
                        request.normalizedPath()))
                .filter(route -> QueryMatcher.matches(route.queryRules(), request.queryParams()))
                .filter(route -> HeaderMatcher.matches(route.headerRules(), request.headers()))
                .filter(route -> matchesBody(route, request.bodySnapshot()))
                .min(order)
                .map(MatchResult::from);
    }
```

**Phase 4 change:** Stage 1 filters stop at path; query/header/body filters move to `BranchSelector` inside the winning endpoint.

### Current dispatch always returns 200

```66:71:src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
        Optional<MatchResult> hit = table.match(matchRequest);
        if (hit.isPresent()) {
            MatchResult result = hit.get();
            request.setAttribute(MATCHED_ENDPOINT_ID_ATTR, result.endpointId());
            writeResponse(response, HttpServletResponse.SC_OK, result.body(), result.contentType());
```

**Phase 4:** `writeResponse(response, result.statusCode(), result.body(), result.contentType(), result.headers())`; add `MATCHED_BRANCH_ID_ATTR = "mockboard.matchedBranchId"`.

### `RouteRegistry.toIndexedRoute` — branch compilation moves here

```81:107:src/main/java/com/mockboard/engine/routing/RouteRegistry.java
    private IndexedRoute toIndexedRoute(MockEndpoint endpoint) {
        // ...
        return new IndexedRoute(
                endpoint.getId(),
                endpoint.getMethod(),
                // ...
                config.queryRules() == null ? List.of() : ...,
                config.headerRules() == null ? List.of() : ...,
                config.bodyRule(),
                compileBodyRegex(config.bodyRule()),
                config.body(),
                config.contentType());
    }
```

**Phase 4:** `toIndexedEndpoint(endpoint)` maps `config.responses()` → `List<IndexedBranch>` with per-branch compile; skip disabled branches for matching but keep index for UI order.

### Admin API — current create-only controller

```40:62:src/main/java/com/mockboard/admin/MockEndpointController.java
    @GetMapping
    public List<MockEndpointResponse> list() { ... }

    @PostMapping
    public ResponseEntity<MockEndpointCreateResponse> create(...) { ... }
```

**Add:**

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

`UpdateMockEndpointRequest` mirrors create + `@NotNull Long version`. `PatchEndpointEnabledRequest` record: `Boolean enabled` (Claude's discretion — recommend this shape for OpenAPI clarity).

### Optimistic lock handler (add to `GlobalExceptionHandler`)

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

### Frontend API extension (`mock-board-ui/src/api/endpoints.ts`)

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

export async function updateEndpoint(id: string, payload: Endpoint & { version: number }) { ... }
export async function deleteEndpoint(id: string) { ... }
export async function patchEndpointEnabled(id: string, enabled: boolean) { ... }
```

Client generates branch IDs: `crypto.randomUUID()` on add/copy (D-04).

## Migration Strategy (D-11)

### When

`ApplicationReadyEvent`, **before** `RouteRegistry.rebuild()`, via `EndpointMigrationRunner` (new `@Component`). Idempotent: skip rows where `config.responses != null && !responses.isEmpty()`.

### Algorithm

1. Load **all** `MockEndpoint` rows (including disabled).
2. Group by `(method, normalizedPath)`.
3. For each group, build `List<ResponseBranch>`:
   - **Source rows:** every row in group (Phase 3 may have duplicates per method+path).
   - **Per legacy row → branch:** `id = row.id.toString()` (stable) or new UUID; copy `queryRules`, `headerRules`, `bodyRule`, `body`, `contentType`; `statusCode = 200`; `enabled = true`; branch `description` = legacy `config.description`.
   - **Default branch:** branch with **fewest** condition count (`queryRules.size + headerRules.size + (bodyRule!=null?1:0)`); tie → first in group iteration order.
4. **Survivor endpoint:** keep row with **minimum `priority`** (then earliest `createdAt`); set `priority = min(group)`; `config.description` = **longest non-empty** description in group (Claude's discretion locked).
5. Set survivor `config = new MockConfig(endpointDescription, responses, null, null, null, null, null)` — clear legacy top-level fields.
6. `delete` other rows in group.
7. Log: `Migrated N groups, merged M rows into K endpoints, created B branches`.

### Single-row legacy (no duplicates)

If `responses` empty but top-level `body`/`queryRules`/etc. present: wrap into **one** branch (`isDefault: true`), clear top-level fields.

### Rollback safety

No Flyway DDL change required — JSON-only. Migration mutates data once; backup H2 file before first deploy in production.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Backend unit | JUnit Jupiter — `BranchScorerTest`, `BranchSelectorTest`, `ResponseHeaderValidatorTest` |
| Backend integration | `BranchDispatchIT`, extend `MockEndpointApiTest`, `EndpointMigrationIT` |
| Frontend unit | Vitest + RTL — `EndpointDrawer.test.tsx`, `EndpointTable.test.tsx` |
| E2E | Playwright — `e2e/branches.spec.ts` (D-43) |
| Quick backend | `mvn -q test` |
| Quick frontend | `cd mock-board-ui && npm test` |
| Phase gate | `mvn verify` + `npm test` + `npx playwright test` |

### Phase Requirements → Test Map

| Req / Decision | Behavior | Test Type | Command | File |
|----------------|----------|-----------|---------|------|
| RESP-01 | Two branches same endpoint; query hits branch A, else default B | integration | `mvn -q -Dtest=BranchDispatchIT test` | ❌ new |
| RESP-01 | Non-default empty conditions competes; default only when none match | unit | `mvn -q -Dtest=BranchSelectorTest test` | ❌ new |
| RESP-02 | Branch status 404 returned on mock plane | integration | `BranchDispatchIT#statusCodeFromBranch` | ❌ new |
| RESP-03 | Extra headers on response; duplicate Set-Cookie allowed | integration | `BranchDispatchIT#responseHeaders` | ❌ new |
| RESP-03 | Duplicate key+value rejected on PUT | integration | `MockEndpointApiTest#rejectsDuplicateHeaderLines` | ❌ extend |
| EP-02 | PUT updates branch body; mock plane reflects immediately | integration | `MockEndpointApiTest#putUpdatesEndpoint` | ❌ extend |
| EP-02 | 409 on stale version | integration | `MockEndpointApiTest#putConflictReturns409` | ❌ extend |
| EP-03 | DELETE removes endpoint; mock 404/fallback | integration | `MockEndpointApiTest#deleteEndpoint` | ❌ extend |
| D-08 | Branch `enabled=false` skipped | unit | `BranchSelectorTest#skipsDisabled` | ❌ new |
| D-11 | Two legacy rows same method+path → one endpoint two branches | integration | `mvn -q -Dtest=EndpointMigrationIT test` | ❌ new |
| D-14 | Specificity: body beats header beats query | unit | `mvn -q -Dtest=BranchScorerTest test` | ❌ new |
| D-31 | PATCH enabled toggles without full body | integration | `MockEndpointApiTest#patchEnabled` | ❌ extend |
| D-43 (1) | Create multi-branch → different mock responses | e2e | `npx playwright test e2e/branches.spec.ts -g "multi-branch"` | ❌ new |
| D-43 (2) | Edit branch → verify mock | e2e | `e2e/branches.spec.ts -g "edit branch"` | ❌ new |
| D-43 (3) | Delete endpoint | e2e | `e2e/branches.spec.ts -g "delete endpoint"` | ❌ new |
| D-43 (4) | List Switch disable | e2e | `e2e/branches.spec.ts -g "disable endpoint"` | ❌ new |
| LIVE-01/02 | PUT under concurrent mock traffic | integration | extend `LiveReloadConcurrencyIT` | ⚠ extend |
| UI | Drawer edit mode, unsaved close confirm | component | `npm test -- EndpointDrawer` | ❌ new |

### BranchScorer unit matrix (minimum cases)

| Branch A | Branch B | Request | Winner |
|----------|----------|---------|--------|
| query `a=1` (score 5) | query `a=1` + header `X:1` (15) | both match | B |
| header only (10) | body JSON (100) | both match | body |
| no conditions (0), index 0 | no conditions (0), index 1 | any | A (list order) |
| non-default matches | default | non-default match | non-default |
| non-default miss | default | any | default |
| all non-default disabled | default enabled | any | default |

### Sampling Rate

- **Per task:** `mvn -q -Dtest=BranchScorerTest,BranchSelectorTest test` (< 10s).
- **Per plan wave:** `mvn verify` + `npm test`.
- **Phase gate:** full suite + Playwright D-43 four journeys green.

## Risks & Pitfalls

### Pitfall 6 (matching ambiguity) — now two layers

**Risk:** Users confuse **endpoint** priority with **branch** order; overlapping non-default branches with no conditions always match.

**Mitigation:** Document in UI helper text; branch list order visible + drag reorder (D-19); specificity scoring; engine records `endpointId` + `branchId` on request attributes for Phase 7.

### Pitfall 5 (live reload) — larger snapshots

**Risk:** More branches per endpoint increases rebuild CPU (still O(endpoints × branches) compile).

**Mitigation:** Keep compile at `rebuild()` only; no per-request compile; concurrency IT on PUT under load.

### Migration data loss

**Risk:** Merging duplicate method+path rows drops endpoint IDs referenced externally.

**Mitigation:** Log mapping oldId → survivorId; use survivor row with min priority; branch IDs from legacy row UUIDs; test with seeded duplicate fixtures.

### Default branch invariant

**Risk:** Zero or multiple `isDefault` breaks fallback.

**Mitigation:** Server-side validation on POST/PUT: exactly one `isDefault: true`; UI radio enforces on save; migration normalizes.

### Header / status edge cases

**Risk:** 204 with body (D-22 soft warning only); invalid status on save.

**Mitigation:** Bean Validation 100–599; UI warning toast for 204+body; engine does not block.

### Phase 3 E2E breakage

**Risk:** `matching.spec.ts` creates endpoints via old single-response Drawer fields.

**Mitigation:** Update E2E helpers to use branch sidebar (one default branch minimum); keep backward compat in POST handler until migration completes.

### `IndexedRoute` test helpers

**Risk:** `MatchScorerTest`, `RoutingTableTest` use old `IndexedRoute` constructor.

**Mitigation:** Wave 0 — introduce `IndexedEndpoint` test fixtures; deprecate flat route factory.

## Open Questions

| # | Topic | Resolution for planning |
|---|-------|-------------------------|
| 1 | Branch specificity weights | **body +100, header +10/rule, query +5/rule** — lock in `BranchScorerTest` |
| 2 | Migration endpoint description | **Longest non-empty** `config.description` in merge group |
| 3 | PATCH body shape | **`{ "enabled": boolean }`** |
| 4 | Copy branch naming | **`{name} 副本`** or `分支 N 副本` if unnamed |
| 5 | Drag-and-drop library | **@dnd-kit/core** (lightweight) or Ant Design `sortable` pattern — prefer zero new dep: HTML5 DnD + `arrayMove` helper unless UX insufficient |
| 6 | POST create without `responses[]` | Service layer **auto-wrap** legacy shape into single default branch for transitional clients |

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier |
|------------|-------------|----------------|
| `responses[]` schema + validation | API / Backend | Browser (form) |
| Startup migration D-11 | API / Backend | — |
| Two-stage match | Engine (`RoutingTable`, `BranchSelector`) | — |
| Status + headers on mock plane | Dispatch (`MockDispatchFilter`) | — |
| PUT/DELETE/PATCH | Admin API + Service | — |
| Optimistic lock 409 | API / Backend | Browser reload toast |
| 960px branch Drawer | Browser | API |
| List Switch / edit / delete | Browser | PATCH/DELETE API |
| D-43 E2E | Playwright | — |

## Suggested Plan Slices (maps to ROADMAP 04-01..03)

| Plan | Scope |
|------|-------|
| **04-01** | `MockConfig.ResponseBranch`, migration runner, `IndexedEndpoint`/`IndexedBranch`, `BranchSelector`, `MatchResult` extension, `RoutingTable` two-stage match, unit tests |
| **04-02** | PUT/DELETE/PATCH service+controller, header validation, `MockDispatchFilter` status/headers, `MockEndpointApiTest` + `BranchDispatchIT` |
| **04-03** | `EndpointDrawer` 960px UI, `EndpointTable` actions/Switch/branchCount, `endpoints.ts` API, Vitest + Playwright D-43 |

## Sources

### Primary (HIGH)
- `.planning/phases/04-multi-response-branches/04-CONTEXT.md` — D-01..D-43
- `.planning/phases/04-multi-response-branches/04-UI-SPEC.md` — layout/copy contract
- `.planning/research/ARCHITECTURE.md` — immutable snapshot, two-plane
- `.planning/research/PITFALLS.md` — Pitfall 5, 6
- Codebase: `MockConfig`, `MockEndpoint`, `RouteRegistry`, `RoutingTable`, `IndexedRoute`, `MatchScorer`, `MockDispatchFilter`, `CreateEndpointDrawer`, `EndpointTable`

### Secondary (MEDIUM)
- Phase 3 `03-RESEARCH.md` — matcher patterns, validation architecture template
- WireMock multi-stub / priority model (conceptual parity for branch ordering)

**Research date:** 2026-06-25
**Valid until:** 2026-07-25

## RESEARCH COMPLETE
