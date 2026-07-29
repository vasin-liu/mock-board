# Phase 11: Config Import/Export - Pattern Map

**Mapped:** 2026-07-23
**Files analyzed:** 24
**Analogs found:** 22 / 24

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `admin/ImportExportController.java` *(new)* | api | request-response | `admin/MockEndpointController.java` + `GlobalSettingsController.java` | role-match |
| `admin/ImportExportService.java` *(new)* | service | batch / CRUD | `MockEndpointService` + `GlobalSettingsService` + `RequestLogService.@Transactional` | role-match |
| `admin/dto/imex/ConfigPackageDocument.java` *(new)* | model | transform | `dto/MockEndpointResponse` + `dto/GlobalSettingsResponse` + RESEARCH package shape | partial |
| `admin/dto/imex/ExportRequest.java` *(new)* | model | request-response | `dto/CreateMockEndpointRequest` (Jakarta record) | role-match |
| `admin/dto/imex/PreviewRequest.java` *(new)* | model | request-response | same DTO record style | role-match |
| `admin/dto/imex/PreviewResponse.java` *(new)* | model | request-response | `dto/MockEndpointCreateResponse` (nested result record) | role-match |
| `admin/dto/imex/ImportRequest.java` *(new)* | model | request-response | same DTO record style | role-match |
| `admin/dto/imex/ImportResult.java` *(new)* | model | request-response | `MockEndpointCreateResponse` / service `CreateResult` | role-match |
| `admin/dto/imex/ConflictItem.java` *(new)* | model | transform | none exact — RESEARCH conflict row shape | partial |
| `admin/ImportValidationException.java` *(new, optional)* | utility | request-response | `OptimisticLockException` + `GlobalExceptionHandler` `code` property | role-match |
| `admin/GlobalExceptionHandler.java` *(modify)* | middleware | request-response | same file (`setProperty("code", …)`) | exact |
| `src/main/resources/application.yml` *(modify)* | config | — | same file `mock.matching.request-body-max-bytes` | exact |
| `mock-board-ui/src/api/imex.ts` *(new)* | model / client | request-response | `api/endpoints.ts` (`parseProblemDetail` + POST JSON) | role-match |
| `mock-board-ui/src/components/ConfigMigrationPage.tsx` *(new)* | component | request-response | `GlobalFallbackSettings.tsx` (page chrome) + `EndpointTable` (method Tag) + `CallLogsPage` (Modal danger) | role-match |
| `mock-board-ui/src/App.tsx` *(modify)* | component | request-response | same file (Menu + Routes for `/logs` `/settings`) | exact |
| `mock-board-ui/src/components/ConfigMigrationPage.test.tsx` *(new)* | test | request-response | `GlobalFallbackSettings.test.tsx` + `CallLogsPage.test.tsx` | role-match |
| `mock-board-ui/src/App.smoke.test.tsx` *(modify)* | test | request-response | same file (mock `listEndpoints` + heading assert) | exact |
| `test/.../ImportExportApiTest.java` *(new)* | test | CRUD | `admin/MockEndpointApiTest.java` | exact |
| `test/.../ImportExportRoundTripIT.java` *(new)* | test | request-response | `dispatch/LiveReloadIT.java` + `admin/RequestLogIT` (in-mem H2) | role-match |
| `mock-board-ui/e2e/imex.spec.ts` *(new)* | test | request-response | `e2e/create-call.spec.ts` (`MOCK_PLANE_BASE_URL`) | exact |
| `src/test/resources/imex/*.json` *(new)* | fixture | transform | none — first golden JSON package fixtures | none |
| `downloadJson` helper (in `imex.ts` or `utils/download.ts`) *(new)* | utility | transform | **none in-repo** — RESEARCH Blob snippet | none |
| *(reuse)* `BranchConfigValidator` | utility | request-response | same class — call from import path | exact |
| *(reuse)* `RouteRegistry.rebuild()` | service | transform | same method after commit | exact |

**EndpointTable.tsx:** Do **not** modify (UI-SPEC / D-13). Migration page owns multi-select via `listEndpoints()`.

## Pattern Assignments

### `ImportExportController.java` (api, request-response)

**Analog:** `src/main/java/com/mockboard/admin/MockEndpointController.java` lines 36–71 + `GlobalSettingsController.java` lines 179–197

**Controller shell** — copy `/api` prefix, constructor injection, `@Valid @RequestBody`, OpenAPI `@Tag`:
```java
@RestController
@RequestMapping("/api/endpoints")
@Tag(name = "Mock endpoints", description = "Configure mock HTTP endpoints and response branches")
public class MockEndpointController {

    private final MockEndpointRepository repository;
    private final MockEndpointService service;

    public MockEndpointController(MockEndpointRepository repository, MockEndpointService service) {
        this.repository = repository;
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<MockEndpointCreateResponse> create(@Valid @RequestBody CreateMockEndpointRequest request,
                                                             UriComponentsBuilder uriBuilder) {
```

**Adapt for IMEX:**
```java
@RestController
@RequestMapping("/api/import-export")
@Tag(name = "Import / export", description = "Versioned Mock config package export, preview, and import")
public class ImportExportController {
    // POST /export  → ConfigPackageDocument (+ optional Content-Disposition)
    // POST /preview → PreviewResponse (read-only)
    // POST /import  → ImportResult (writes + rebuild outside tx)
}
```

**Thin controller:** same as `GlobalSettingsController` — delegate all logic to service; no repository calls in controller except if export needs a pure read (prefer service).

**Content-Disposition (no in-repo analog):** use Spring builder from RESEARCH — not string concat:
```java
ContentDisposition disposition = ContentDisposition.attachment()
        .filename("mock-board-export-20260723-090000.json")
        .build();
return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .contentType(MediaType.APPLICATION_JSON)
        .body(document);
```
UI may ignore header and still Blob-download; either path is fine.

---

### `ImportExportService.java` (service, batch)

**Analogs:**
1. Persist + LIVE rebuild — `MockEndpointService.java` lines 37–54, 82–84
2. Settings upsert — `GlobalSettingsService.java` lines 23–36
3. Batch `@Transactional` — `RequestLogService.java` lines 57–60
4. Path/config validation — `MockEndpointService` lines 38–49 + `BranchConfigValidator` lines 23–30

**Persist-then-rebuild (single-row today)** — copy the *order* but **do not** call `rebuild()` inside the batch loop:
```java
MockEndpoint saved = repository.save(endpoint);
registry.rebuild();
```

**IMEX composition (D-10 + D-17)** — facade outside transaction, apply inside:
```java
public ImportResult importPackage(ImportRequest request) {
    ImportResult result = applyInTransaction(request); // @Transactional
    registry.rebuild(); // AFTER commit — Pitfall 2 in RESEARCH
    return result;
}

@Transactional
protected ImportResult applyInTransaction(ImportRequest request) {
    // validate all → MERGE or REPLACE → save endpoints → optional settings
    // throw → full rollback
}
```

**Transactional delete-all pattern** — copy from `RequestLogService`:
```java
@Transactional
public void deleteAll() {
    repository.deleteAllInBatch();
}
```
For REPLACE: delete **only** `mock_endpoint` rows (never `request_log` — Pitfall 6). Prefer `deleteAllInBatch()` or scoped delete on `MockEndpointRepository`, then insert.

**Create-path validation to reuse on each imported endpoint:**
```java
String normalizedPath = PathNormalizer.normalize(request.path());
PathPatternClassifier.validate(normalizedPath);
MockConfig config = MockConfig.ensureResponses(...);
branchConfigValidator.validate(config.responses());
```
`BranchConfigValidator` is package-private in `com.mockboard.admin` — keep `ImportExportService` in the same package (no public widen needed).

**Preserve-ID write** — entity already exposes setter (`MockEndpoint.java` lines 70–72):
```java
public void setId(UUID id) {
    this.id = id;
}
```
For OVERWRITE/preserve: `endpoint.setId(uuid)` before `save`. Integration-test round-trip (Pitfall 1).

**Settings write** — mirror `GlobalSettingsService.upsert` fields only (`fallbackStatus` / `fallbackBody` / `fallbackContentType`); gate with `importSettings` (D-08/D-11). Call settings upsert **inside** the same transaction as endpoint writes, then **one** `rebuild()` after commit.

**Conflict detection (D-06)** — no in-repo analog; implement per RESEARCH:
```java
// ID first, then method+path
if (in.id() != null && existingById.containsKey(in.id())) {
    conflicts.add(ID_CONFLICT);
} else if (existingByMethodPath.containsKey(key(in.method(), in.path()))) {
    conflicts.add(PATH_METHOD_CONFLICT);
}
```

**Anonymize on export:** new UUID per endpoint + regenerate every `responses[].id`; keep method/path/config.

**Omit from package:** `pathType`, `version`, `createdAt`, `updatedAt`, `updatedBy` (RESEARCH A2).

---

### `dto/imex/*` records (model)

**Analog:** `CreateMockEndpointRequest.java` lines 15–25 + `MockEndpointResponse.java` lines 15–26 + `GlobalSettingsResponse.java` lines 10–21

**Jakarta record + Bean Validation:**
```java
public record CreateMockEndpointRequest(
        @NotBlank
        @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|ANY)$")
        String method,
        @NotBlank
        @Size(max = 512)
        String path,
        @Valid
        MockConfig config,
        Integer priority,
        Boolean enabled) {
}
```

**Package document (RESEARCH locked shape):**
```json
{
  "schemaVersion": 1,
  "exportedAt": "2026-07-23T09:00:00Z",
  "endpoints": [ { "id", "method", "path", "priority", "enabled", "config" } ],
  "settings": { "fallbackStatus", "fallbackBody", "fallbackContentType" }
}
```

**Nested config:** reuse `com.mockboard.domain.MockConfig` with existing `@JsonIgnoreProperties(ignoreUnknown = true)` (`MockConfig.java` lines 29–33) — do **not** invent a second config model.

**Settings subset:** align field names with `GlobalSettingsResponse` / `UpdateGlobalSettingsRequest` (omit `updatedAt` in package).

**Suggested records (discretion):**
| Record | Fields |
|--------|--------|
| `ConfigPackageDocument` | `int schemaVersion`, `Instant exportedAt`, `List<PackageEndpoint> endpoints`, `PackageSettings settings` |
| `PackageEndpoint` | `UUID id`, `String method`, `String path`, `Integer priority`, `Boolean enabled`, `@Valid MockConfig config` |
| `ExportRequest` | `List<UUID> endpointIds`, `Boolean includeSettings`, `Boolean anonymize` |
| `PreviewRequest` | `ConfigPackageDocument document`, `ImportStrategy strategy` |
| `PreviewResponse` | `List<ConflictItem> conflicts`, counts / `localEndpointCount` for replace |
| `ConflictItem` | conflict type, method, path, ids, default `OVERWRITE` |
| `ImportRequest` | document, strategy, `boolean importSettings`, `List<Resolution> resolutions` |
| `ImportResult` | `created`, `overwritten`, `skipped`, `createdFromConflict`, settingsImported flag |

Enums: `ImportStrategy { MERGE, REPLACE }`, `ConflictAction { OVERWRITE, SKIP, CREATE }`, `ConflictType { ID, PATH_METHOD }`.

**schemaVersion gate:** reject missing / `!= 1` with ProblemDetail `code=IMEX_VALIDATION` (or dedicated code). Reject unknown **top-level** keys (RESEARCH Pitfall 5).

---

### `GlobalExceptionHandler.java` (modify)

**Analog:** same file lines 52–58 (`code` property) + lines 61–74 (validation summary)

```java
@ExceptionHandler(OptimisticLockException.class)
public ProblemDetail handleOptimisticLock(OptimisticLockException ex) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT, "Configuration was modified by another user");
    detail.setTitle("Conflict");
    detail.setProperty("code", "VERSION_CONFLICT");
    return detail;
}
```

**Extend:** add `@ExceptionHandler(ImportValidationException.class)` (or reuse `IllegalArgumentException` with structured payload) that sets:
- `detail` = human summary
- `code` = `IMEX_VALIDATION` or `PAYLOAD_TOO_LARGE`
- `errors` = `List<{path, message}>` via `detail.setProperty("errors", …)`

UI maps this in `imex.ts` the same way `endpoints.ts` reads `detail` / `code` / `branchId`.

---

### `application.yml` (modify)

**Analog:** `src/main/resources/application.yml` lines 5–7

```yaml
mock:
  matching:
    request-body-max-bytes: ${MOCK_REQUEST_BODY_MAX_BYTES:1048576}
```

**Add sibling:**
```yaml
  imex:
    max-bytes: ${MOCK_IMEX_MAX_BYTES:10485760}  # 10 MiB — RESEARCH A5
```

Enforce in service before apply; return 400 ProblemDetail (IMEX-05).

---

### `mock-board-ui/src/api/imex.ts` (client)

**Analog:** `mock-board-ui/src/api/endpoints.ts` lines 100–153 + `settings.ts` lines 14–34

**ProblemDetail parse + POST JSON:**
```typescript
type ProblemDetail = {
  detail?: string
  title?: string
  code?: string
  branchId?: string
}

async function parseProblemDetail(
  res: Response,
): Promise<{ detail?: string; branchId?: string }> {
  try {
    const body = (await res.json()) as ProblemDetail
    return { detail: body.detail ?? body.title, branchId: body.branchId }
  } catch {
    return {}
  }
}

export async function createEndpoint(input: SaveEndpointInput): Promise<CreateEndpointResult> {
  const res = await fetch('/api/endpoints', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ /* ... */ }),
  })
```

**Adapt:**
- Extend `ProblemDetail` with `errors?: { path?: string; message?: string }[]`
- Export `exportConfig(body)`, `previewImport(body)`, `commitImport(body)` → `POST /api/import-export/{export,preview,import}`
- Reuse `Endpoint` / `EndpointConfig` types from `endpoints.ts` for package endpoint shapes where possible; settings fields from `settings.ts`
- Return discriminated `{ ok: true, … } | { ok: false, status, detail?, code?, errors? }` like create/update results

**Download helper (no analog)** — RESEARCH:
```typescript
export function downloadJson(filename: string, data: unknown) {
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}
```
Filenames: `mock-board-export-YYYYMMDD-HHmmss.json` / `mock-board-backup-YYYYMMDD-HHmmss.json` (UI-SPEC).

---

### `ConfigMigrationPage.tsx` (component)

**Page chrome analog:** `GlobalFallbackSettings.tsx` lines 52–60

```tsx
<Typography.Title level={4} style={{ marginTop: 0, marginBottom: 8 }}>
  全局设置
</Typography.Title>
<Typography.Paragraph type="secondary" style={{ marginBottom: 24 }}>
  当没有任何 Mock 规则命中时使用的兜底响应。…
</Typography.Paragraph>
<Card loading={loading}>
```

**Adapt:** Title `配置迁移`; subtitle from UI-SPEC; **two** stacked `Card`s (`导出` / `导入`) with `gap: 24` (UI-SPEC lg).

**Toast / App hook:** same file lines 8, 40–48 — `App.useApp()` → `message.success` / `message.error`.

**Method Tag colors:** import `METHOD_COLORS` from `EndpointTable.tsx` lines 8–15 — do not duplicate.

**Danger confirm Modal analog:** `CallLogsPage.tsx` lines 434–446 (nested confirm + `okType: 'danger'`). For replace, use controlled `Modal` with Input confirm word `替换` (D-09) — closer to custom Modal than `modal.confirm`, but copy danger/cancel copy patterns:
```tsx
modal.confirm({
  title: '清空全部调用日志？',
  okText: '继续',
  cancelText: '取消',
  // ...
  okType: 'danger',
})
```

**Endpoint multi-select:** Ant Design `Table` `rowSelection={{ type: 'checkbox' }}`; fetch via `listEndpoints()` on mount (like CallLogsPage loads endpoints). **Do not** change `EndpointTable`.

**Import Tabs / Upload / TextArea:** no Upload analog in repo — follow UI-SPEC Component Inventory (`Upload.Dragger`, `beforeUpload` return `false`, `file.text()`; paste `Input.TextArea rows={12}`). JSON body only — no FormData.

**Conflict table:** slim 4 columns per D-15; action `Select` default `覆盖` → `OVERWRITE`.

**Success:** in-page `Alert type="success" showIcon` with counts; **stay on `/migration`** (D-16). Link/hint to `/`.

**List freshness (D-16):** `App.tsx` loads endpoints in `AppShell` once (`useEffect` on `refetch`, lines 75–88). EndpointsPage does **not** remount-refetch on every visit if state lives in shell. After import, either:
- call a lifted `refetch` via custom event / context, **or**
- refetch when `location.pathname === '/'` in `AppShell` (`useEffect` depending on pathname)

Planner should pick one; simplest fix: `useEffect(() => { if (location.pathname === '/') void refetch() }, [location.pathname, refetch])`.

---

### `App.tsx` (modify — nav + route)

**Analog:** same file lines 90–126

```tsx
const selectedKey =
  location.pathname === '/settings'
    ? '/settings'
    : location.pathname === '/logs'
      ? '/logs'
      : '/'

items={[
  { key: '/', label: <Link to="/">接口管理</Link> },
  {
    key: '/logs',
    icon: <FileTextOutlined />,
    label: <Link to="/logs">调用日志</Link>,
  },
  {
    key: '/settings',
    icon: <SettingOutlined />,
    label: <Link to="/settings">全局设置</Link>,
  },
]}

<Routes>
  <Route path="/" element={<EndpointsPage … />} />
  <Route path="/logs" element={<CallLogsPage />} />
  <Route path="/settings" element={<GlobalFallbackSettings />} />
</Routes>
```

**Insert (UI-SPEC order):**
1. `接口管理` `/`
2. `配置迁移` `/migration` + `CloudSyncOutlined` **NEW**
3. `调用日志` `/logs`
4. `全局设置` `/settings`

Extend `selectedKey` ternary to include `/migration`. Add `<Route path="/migration" element={<ConfigMigrationPage />} />`.

---

### `ImportExportApiTest.java` (test)

**Analog:** `src/test/java/com/mockboard/admin/MockEndpointApiTest.java` lines 43–118

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MockEndpointApiTest {

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int port;

    private final RestClient client = RestClient.create();

    private String base() {
        return "http://localhost:" + port + "/api/endpoints";
    }

    @Test
    void postWithBlankMethodIsRejected() {
        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());
        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
```

**Must cover (D-18 / RESEARCH Validation Architecture):**
| Case | Assert |
|------|--------|
| Export includes `schemaVersion: 1` + settings when requested | JSON body |
| Anonymize regenerates endpoint + branch IDs | IDs differ |
| Preview ID vs path+method conflicts; **no DB write** | count unchanged |
| Merge default OVERWRITE | subsequent GET matches imported config |
| REPLACE + forced mid-batch failure | DB unchanged (rollback) |
| Unsupported `schemaVersion` | 400 + ProblemDetail `code` / `errors` |
| Preserve-ID round-trip | same UUID after import |

Prefer unique paths / in-mem H2 like `RequestLogIT` if file-DB pollution skews counts.

---

### `ImportExportRoundTripIT.java` (test)

**Analog:** `LiveReloadIT.java` lines 26–72 + `RequestLogIT` in-mem datasource lines 42–51

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LiveReloadIT {
    // admin POST → immediate mock.port GET
    HttpStatusCode createStatus = adminClient().post().uri("/api/endpoints")
            .contentType(MediaType.APPLICATION_JSON)
            .body(createJson)
            .exchange((req, res) -> res.getStatusCode());
    Hit hit = mockClient().get().uri(path)…
}
```

**IMEX journey:** export package → wipe endpoints (REPLACE empty or repository delete) → import → `mockClient().get(path)` asserts LIVE body (SC-6 / D-17). Never delete `request_log` in wipe.

Failsafe already runs `*IT.java` — keep `*IT` suffix.

---

### `ConfigMigrationPage.test.tsx` (test)

**Analog:** `GlobalFallbackSettings.test.tsx` lines 7–37 + `CallLogsPage.test.tsx` lines 41–51 (`MemoryRouter` + `vi.mock` API)

```tsx
function renderSettings() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <GlobalFallbackSettings />
      </AntApp>
    </ConfigProvider>,
  )
}
```

**Wrap migration page similarly;** use `MemoryRouter` if testing `Link` to `/`.

**Behavior required (automated-testing.mdc + UI-SPEC):** Tabs 上传/粘贴; strategy radios; preview slim columns; default action 覆盖; replace Modal disabled until「替换»; success summary stays on page; ProblemDetail → error Alert; export selected disabled when none selected. **Not** color/spacing.

---

### `App.smoke.test.tsx` (modify)

**Analog:** same file — mock new `imex` module if imported by App; optionally assert Menu link `配置迁移` exists when navigating. Keep existing heading assert for `/`.

---

### `e2e/imex.spec.ts` (test)

**Analog:** `mock-board-ui/e2e/create-call.spec.ts` lines 1–36

```typescript
const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

test('UI-created endpoint is immediately callable on mock.port', async ({ page, request }) => {
  // … create via UI …
  const mockResponse = await request.get(`${mockPlaneBase}${path}`)
  expect(mockResponse.status()).toBe(200)
})
```

**IMEX journey:** navigate `/migration` → export (or API seed) → clear via REPLACE/import empty → import package → `request.get(mockPlaneBase + path)` proves LIVE. Use Playwright `baseURL` admin plane (18080) from `playwright.config.ts`; never hardcode 8080.

---

### Fixtures `src/test/resources/imex/`

**Analog:** none. Add golden `schemaVersion: 1` packages:
- `valid-minimal.json`
- `conflict-id.json` / `conflict-path-method.json`
- `unsupported-schema.json` (`schemaVersion: 99`)

Load via classpath in ApiTest.

---

## Reuse Checklist (do not reimplement)

| Concern | Copy from | Lines / note |
|---------|-----------|--------------|
| Admin `/api` REST shell | `MockEndpointController` | 36–71 |
| Settings field names | `GlobalSettingsResponse` / `UpdateGlobalSettingsRequest` | 10–14 / 11–14 |
| Path normalize + validate | `MockEndpointService` | 38–39, 69–70 |
| Branch template/script/fault gate | `BranchConfigValidator.validate` | 23–55 |
| LIVE rebuild | `RouteRegistry.rebuild` | 77–99 — **once after commit** |
| Settings upsert semantics | `GlobalSettingsService.upsert` | 27–36 |
| ProblemDetail + `code` | `GlobalExceptionHandler` | 52–58 |
| Batch transaction | `RequestLogService.deleteAll` | 57–60 |
| Wire `MockConfig` | domain record + ignoreUnknown | 32–42 |
| Preserve UUID setter | `MockEndpoint.setId` | 70–72 |
| UI page Title/Card | `GlobalFallbackSettings` | 52–60 |
| Method Tag colors | `EndpointTable.METHOD_COLORS` | 8–15 |
| fetch + ProblemDetail | `endpoints.ts` | 100–153 |
| Menu + Route | `App.tsx` | 90–126 |
| ApiTest RestClient RANDOM_PORT | `MockEndpointApiTest` | 43–118 |
| Live mock-plane assert | `LiveReloadIT` / `create-call.spec.ts` | 49–72 / 4–35 |
| Vitest AntApp wrapper | `GlobalFallbackSettings.test.tsx` | 7–15 |

## Anti-Patterns (from RESEARCH + codebase)

| Avoid | Why | Do instead |
|-------|-----|------------|
| Second config DTO parallel to `MockConfig` | Drift from admin API | Embed `MockConfig` in package endpoints |
| `rebuild()` per imported row | Partial snapshot + cost | One rebuild after `@Transactional` returns |
| Server-side confirm word「替换」 | D-09 is UI-only | Trust `strategy=REPLACE` |
| Multipart upload | Paste path needs JSON body anyway | JSON POST + client FileReader |
| Export `@Version` / audit fields | False conflicts on re-import | Omit; reset version on write |
| Delete `request_log` on REPLACE | Pitfall 6 | Endpoints (+ optional settings) only |
| Toolbar export on EndpointTable | D-13 / UI-SPEC | Dedicated `/migration` page |
| WireMock/Mockoon parsers | Out of scope | Native `schemaVersion: 1` only |

## Testing Contract Reminder

Per `.cursor/rules/automated-testing.mdc` and CONTEXT D-18 — same change must ship:

| Layer | Files | Focus |
|-------|-------|-------|
| JUnit `*Test` | `ImportExportApiTest` | schema, preview, merge, replace rollback, ProblemDetail |
| Failsafe `*IT` | `ImportExportRoundTripIT` | export → wipe → import → mock call |
| Vitest + RTL | `ConfigMigrationPage.test.tsx` | confirm word, preview actions, error/success Alerts |
| Playwright | `e2e/imex.spec.ts` | full UI journey LIVE |

Visual Card/Tag styling = human UI-SPEC sign-off only.

---

## Gaps (no in-repo analog)

1. **Browser Blob download helper** — implement per RESEARCH; no existing util.
2. **Ant Design `Upload.Dragger`** — first use; follow antd 6 docs + UI-SPEC (`beforeUpload` false).
3. **Golden IMEX JSON fixtures** — create under `src/test/resources/imex/`.
4. **`ContentDisposition` on export** — Spring API only; optional if UI always Blobs.

---

*Phase: 11-config-import-export*
*Consumers: `/gsd-plan-phase` planner*
*Sources: 11-CONTEXT.md, 11-RESEARCH.md, 11-UI-SPEC.md, codebase analogs listed above*
