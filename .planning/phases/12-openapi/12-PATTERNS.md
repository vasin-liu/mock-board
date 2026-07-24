# Phase 12: OpenAPI 批量导入 - Pattern Map

**Mapped:** 2026-07-24
**Files analyzed:** 26
**Analogs found:** 22 / 26

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `admin/OpenApiImportController.java` *(new)* | controller | request-response | `admin/ImportExportController.java` | exact |
| `admin/OpenApiImportService.java` *(new)* | service | batch / transform | `admin/ImportExportService.java` | exact |
| `admin/OpenApiImportTransactionApplier.java` *(new)* | service | CRUD / batch | `admin/ImportTransactionApplier.java` | exact |
| `admin/openapi/OpenApiDocumentGate.java` *(new)* | utility | transform | partial: `ImportExportService.enforceMaxBytes` + version gate (new sniff) | partial |
| `admin/openapi/OpenApiOperationMapper.java` *(new)* | utility | transform | `ImportExportService.toPackageEndpoint` + `MockConfig.ResponseBranch` ctor | role-match |
| `admin/openapi/SchemaExampleGenerator.java` *(new)* | utility | transform | **none** — RESEARCH rules table | none |
| `admin/openapi/OpenApiUnsupportedScanner.java` *(new)* | utility | transform | **none** — warning collector | none |
| `admin/dto/openapi/*` *(new)* | model | request-response | `admin/dto/imex/*` records | exact |
| `pom.xml` *(modify)* | config | — | same file non-BOM deps (`handlebars`, `graalvm.polyglot`) | exact |
| `config/SpaFallbackConfig.java` *(modify)* | config | request-response | same file `/migration` forward | exact |
| `mock-board-ui/src/api/openapi.ts` *(new)* | model / client | request-response | `api/imex.ts` | exact |
| `mock-board-ui/src/components/OpenApiImportPage.tsx` *(new)* | component | request-response | `ConfigMigrationPage.tsx` | exact |
| `mock-board-ui/src/App.tsx` *(modify)* | component | request-response | same file Menu + Routes for `/migration` | exact |
| `mock-board-ui/src/App.smoke.test.tsx` *(modify)* | test | request-response | same file `vi.mock('./api/imex')` | exact |
| `mock-board-ui/src/components/OpenApiImportPage.test.tsx` *(new)* | test | request-response | `ConfigMigrationPage.test.tsx` | exact |
| `mock-board-ui/e2e/openapi-import.spec.ts` *(new)* | test | request-response | `e2e/imex.spec.ts` | exact |
| `test/.../OpenApiImportApiTest.java` *(new)* | test | request-response | `ImportExportApiTest.java` | exact |
| `test/.../OpenApiImportLiveIT.java` *(new)* | test | request-response | `ImportExportRoundTripIT.java` | exact |
| `test/.../SchemaExampleGeneratorTest.java` *(new)* | test | transform | **none** — unit pure function | none |
| `test/.../OpenApiDocumentGateTest.java` *(new)* | test | transform | partial: ApiTest reject paths | partial |
| `test/.../OpenApiOperationMapperTest.java` *(new)* | test | transform | partial: branch assert in ApiTest | partial |
| `src/test/resources/openapi/*` *(new)* | fixture | transform | `src/test/resources/imex/*.json` | role-match |
| *(reuse)* `ImexProperties` | config | — | same class — inject, do not add `mock.openapi.*` | exact |
| *(reuse)* `ImportValidationException` + `GlobalExceptionHandler` | utility / middleware | request-response | same — add `OAS_VALIDATION` code or reuse `IMEX_VALIDATION` | exact |
| *(reuse)* `BranchConfigValidator` | utility | request-response | same package-private class | exact |
| *(reuse)* `RouteRegistry.rebuild()` | service | transform | same — once after applier returns | exact |

**Do not modify:** `ConfigMigrationPage.tsx`, `EndpointTable.tsx` (UI-SPEC / D-01).

---

## Pattern Assignments

### `OpenApiImportController.java` (controller, request-response)

**Analog:** `src/main/java/com/mockboard/admin/ImportExportController.java` lines 26–62

**Thin controller shell** — `/api` prefix, constructor injection, `@Valid @RequestBody`, springdoc `@Tag`:
```java
@RestController
@RequestMapping("/api/import-export")
@Tag(name = "Import / export", description = "Versioned Mock config package export, preview, and import")
public class ImportExportController {

    private final ImportExportService service;

    public ImportExportController(ImportExportService service) {
        this.service = service;
    }

    @PostMapping("/preview")
    public PreviewResponse preview(@Valid @RequestBody PreviewRequest request) {
        return service.previewPackage(request);
    }

    @PostMapping("/import")
    public ImportResult importPackage(@Valid @RequestBody ImportRequest request) {
        return service.importPackage(request);
    }
}
```

**Adapt for OpenAPI (RESEARCH discretion):**
```java
@RestController
@RequestMapping("/api/openapi")
@Tag(name = "OpenAPI import", description = "Parse OpenAPI 3.x and batch-create Mock endpoint drafts")
public class OpenApiImportController {
    // POST /preview → PreviewResponse (ops + warnings + conflicts; no writes)
    // POST /import  → ImportResult (tx write + rebuild outside tx)
}
```

No Content-Disposition needed (no export in this phase).

---

### `OpenApiImportService.java` (service, batch / transform)

**Analog:** `ImportExportService.java` lines 91–159 (preview read-only + import → applier → rebuild)

**Preview never writes; import rebuilds once after commit:**
```java
public PreviewResponse previewPackage(PreviewRequest request) {
    // enforceMaxBytes → validate schema → detect conflicts → return
    // NEVER endpointRepository.save
}

public ImportResult importPackage(ImportRequest request) {
    ImportResult result = importTransactionApplier.apply(request);
    routeRegistry.rebuild(); // AFTER commit — Pitfall 3
    return result;
}
```

**Max-bytes for raw OAS text (D-20)** — adapt from lines 161–174; measure **UTF-8 bytes of `content` string**, not Jackson-serialized tree:
```java
byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
if (bytes.length > imexProperties.getMaxBytes()) {
    throw new ImportValidationException(
            "…",
            ImportValidationException.CODE_PAYLOAD_TOO_LARGE,
            List.of(new ImportValidationException.ErrorEntry("content", "…")));
}
```

**Inject:** `ImexProperties`, `OpenApiDocumentGate`, mapper/scanner, `MockEndpointRepository` (conflict annotate), `OpenApiImportTransactionApplier`, `RouteRegistry`. Keep service in `com.mockboard.admin` so package-private `BranchConfigValidator` stays reachable from the applier.

**Pass-through (discretion):** both preview and import accept raw `content`; import re-parses — mirror IMEX re-sending `document` (no server session).

---

### `OpenApiImportTransactionApplier.java` (service, CRUD / batch)

**Analog:** `ImportTransactionApplier.java` lines 25–142 (dedicated `@Transactional` bean + OVERWRITE/SKIP)

**Dedicated bean so `@Transactional` is not self-invoked:**
```java
@Component
class OpenApiImportTransactionApplier {

    @Transactional
    ImportResult apply(/* content + selections */) {
        // validate → create / OVERWRITE / SKIP → return counts
        // NO routeRegistry.rebuild() here
    }
}
```

**Conflict overwrite keeps UUID (D-15)** — copy OVERWRITE branch lines 115–120:
```java
case OVERWRITE -> {
    existing.setConfig(generatedConfig);
    existing.setMethod(method);
    existing.setPath(normalizedPath);
    // keep existing.getId()
    endpointRepository.save(existing);
    overwritten++;
}
case SKIP -> skipped++;
```

**Create path** — for non-conflict rows use `UUID.randomUUID()` + persist (OpenAPI does not require assigned package IDs). Prefer simple `new MockEndpoint()` + `setId`/`save`; use `markNewForImport()` only if assigning a known UUID (`MockEndpoint.java` lines 89–92).

**Path + branch validation before save** — copy lines 243–249:
```java
String normalized = PathNormalizer.normalize(path);
PathPatternClassifier.validate(normalized);
MockConfig config = MockConfig.ensureResponses(...);
branchConfigValidator.validate(config.responses());
```

**No MERGE/REPLACE strategy, no settings import, no CREATE-on-conflict** (D-13/D-14 — actions are SKIP | OVERWRITE only).

**Selection key:** `METHOD + " " + normalizedPath` (same shape as `methodPathKey` at lines 274–277).

---

### `openapi/OpenApiDocumentGate.java` (utility, transform)

**Closest analog:** `ImportExportService.enforceSchemaVersion` (lines 177–185) + max-bytes — but OAS gate is **new sniff logic**.

**Reuse exception shape:**
```java
throw new ImportValidationException(
        "Swagger 2.0 is not supported; convert to OpenAPI 3.0/3.1 first",
        "OAS_VALIDATION", // or CODE_IMEX_VALIDATION — planner pick one; handler already maps code
        List.of(new ImportValidationException.ErrorEntry("openapi", "expected openapi: 3.0.x or 3.1.x")));
```

**Handler already exists** — `GlobalExceptionHandler.java` lines 62–72:
```java
@ExceptionHandler(ImportValidationException.class)
public ProblemDetail handleImportValidation(ImportValidationException ex) {
    ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    detail.setTitle("Bad Request");
    detail.setProperty("code", ex.getCode());
    detail.setProperty("errors", ex.getErrors().stream()
            .map(e -> Map.of("path", e.path(), "message", e.message()))
            .toList());
    return detail;
}
```

**Do not** call `OpenAPIParser` before rejecting `swagger: "2.0"` (D-19 / Pitfall 1). Prefer `readContents` only (no `readLocation`) for SSRF (Pitfall 2).

---

### `openapi/OpenApiOperationMapper.java` (utility, transform)

**Analogs:**
1. Branch construction — `MockConfig.ResponseBranch` record (`MockConfig.java` lines 205–249)
2. `BodyMode.STATIC` — lines 53–55
3. Empty fallback — `MockConfig.emptyDefaultBranch()` / `ensureResponses` (lines 95–152) for missing responses

**Build one branch per OAS response status (D-09..D-12):**
```java
branches.add(new ResponseBranch(
        UUID.randomUUID().toString(),
        e.getKey(),           // name
        true,                 // enabled
        operation.getSummary(),
        false,                // isDefault — mark later preferring 200 / first 2xx
        null, null, null,     // no query/header/body match (D-12)
        status,               // "default" → 200
        contentType,
        null,                 // headers
        BodyMode.STATIC,      // D-11
        body,
        null, null, null, null)); // no delay/faults
```

Path: keep `{param}` as-is after `PathNormalizer.normalize` (D-07/D-12). Ignore `servers`.

---

### `openapi/SchemaExampleGenerator.java` (utility, transform)

**Analog:** **none in-repo.** Implement RESEARCH discretionary rules (prefer example → schema; depth 8; cycle→null; compact JSON via Spring `tools.jackson.databind.ObjectMapper`). Do **not** add swagger-inflector.

Keep swagger Jackson-2 types **inside** this class; emit `String` body for `MockConfig`.

---

### `openapi/OpenApiUnsupportedScanner.java` (utility, transform)

**Analog:** **none.** Collect callbacks / webhooks / non-HTTP into warning DTOs for preview Alert (OAS-05). Soft-warn only — still return HTTP ops.

---

### `dto/openapi/*` (model, request-response)

**Analog:** `dto/imex/PreviewRequest.java`, `ImportResult.java`, `ConflictAction.java`

Jakarta records + Bean Validation:
```java
public record PreviewRequest(
        @NotNull @Valid ConfigPackageDocument document, @NotNull ImportStrategy strategy) {
}

public record ImportResult(
        int created, int overwritten, int skipped,
        int createdFromConflict, boolean settingsImported) {
}

public enum ConflictAction { OVERWRITE, SKIP, CREATE }
```

**Suggested OpenAPI DTO set (RESEARCH):**

| Record | Fields (sketch) |
|--------|-----------------|
| `OpenApiPreviewRequest` | `@NotBlank String content` (optional `filename`) |
| `OpenApiPreviewResponse` | `List<OpenApiOperationPreview> operations`, `List<OpenApiWarningItem> warnings` |
| `OpenApiOperationPreview` | `key`, `method`, `path`, `operationId`, `tags`, `statusCodes`, `exists`, `defaultAction` |
| `OpenApiWarningItem` | `kind`, `location`, `message` |
| `OpenApiImportRequest` | `content`, `List<OpenApiSelection> selections` |
| `OpenApiSelection` | `key`, `selected`, `action` (`SKIP`\|`OVERWRITE`) |
| `OpenApiImportResult` | `created`, `overwritten`, `skipped` only |

OpenAPI conflict enum: **SKIP | OVERWRITE** only (no CREATE). Default conflict action = **SKIP** (D-13) — opposite of IMEX default OVERWRITE.

---

### `pom.xml` (modify)

**Analog:** non-BOM explicit deps near `handlebars` / `graalvm.polyglot` (pom.xml ~94–116).

**Add:**
```xml
<dependency>
  <groupId>io.swagger.parser.v3</groupId>
  <artifactId>swagger-parser</artifactId>
  <version>2.1.45</version>
</dependency>
```

After add: `mvn -q dependency:tree -Dincludes=io.swagger*` vs springdoc 3.0.3. App code keeps Boot Jackson 3 (`tools.jackson.*`).

---

### `SpaFallbackConfig.java` (modify)

**Analog:** same file lines 15–18

```java
registry.addViewController("/logs").setViewName("forward:/index.html");
registry.addViewController("/settings").setViewName("forward:/index.html");
registry.addViewController("/migration").setViewName("forward:/index.html");
```

**Add:**
```java
registry.addViewController("/openapi").setViewName("forward:/index.html");
```

---

### `mock-board-ui/src/api/openapi.ts` (client)

**Analog:** `imex.ts` lines 88–170 — Result union + `parseProblemDetail` + POST JSON

```typescript
async function parseProblemDetail(
  res: Response,
): Promise<{ detail?: string; code?: string; errors?: ImexProblemError[] }> {
  try {
    const body = (await res.json()) as ProblemDetail
    return {
      detail: body.detail ?? body.title,
      code: body.code,
      errors: body.errors,
    }
  } catch {
    return {}
  }
}

export async function previewImport(body: PreviewRequest): Promise<PreviewImportResult> {
  const res = await fetch('/api/import-export/preview', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  // …
}
```

**Adapt:**
- `POST /api/openapi/preview` with `{ content }`
- `POST /api/openapi/import` with `{ content, selections }`
- Same discriminated `{ ok: true, … } | { ok: false, status, detail?, code?, errors? }`
- No `downloadJson` needed

---

### `OpenApiImportPage.tsx` (component)

**Analog:** `ConfigMigrationPage.tsx` — page chrome, Tabs upload/paste, Upload.Dragger, Alerts, conflict Select, success stay-on-page

**Page chrome** (Title + subtitle + Card) — same density as migration Import card; UI-SPEC: **one** Card「导入」only.

**Upload.Dragger** (lines 208–218, 534–547) — extend accept to `.json,.yaml,.yml`:
```tsx
beforeUpload: (file) => {
  const name = file.name.toLowerCase()
  if (!name.endsWith('.json')) {
    message.error('仅支持 .json 文件')
    return Upload.LIST_IGNORE
  }
  void file.text().then((text) => {
    setDocumentFromText(text, file.name)
    setPasteText('')
  })
  return false
},
```

**Adapt accept check:** allow `.json` / `.yaml` / `.yml`; toast `仅支持 .json、.yaml 或 .yml 文件`.

**Paste:** `Input.TextArea rows={12}`; no Monaco; no FormData.

**CTAs (UI-SPEC):** `解析预览` / `确认导入` / `重新选择` — mirror migration preview→commit flow without REPLACE Modal / strategy radios / settings checkbox.

**Conflict UI:** Tag「已存在」`color="orange"` + Select default「跳过」→ `SKIP` (D-13); hide Select on non-conflict rows.

**Method Tags:** import `METHOD_COLORS` from `EndpointTable` (do not duplicate).

**Warnings (OAS-05):** `Alert type="warning" showIcon` + expandable list — new vs IMEX (IMEX has no unsupported-features Alert).

**Success (D-04):** `Alert type="success"` with `新增 {n} · 覆盖 {n} · 跳过 {n}`; **stay on `/openapi`**; `Link` to `/`.

**List freshness:** AppShell already refetches when `pathname === '/'` (`App.tsx` lines 92–96) — keep; no OpenAPI-page query cache.

---

### `App.tsx` (modify — nav + route)

**Analog:** same file lines 98–141

```tsx
const selectedKey =
  location.pathname === '/settings'
    ? '/settings'
    : location.pathname === '/logs'
      ? '/logs'
      : location.pathname === '/migration'
        ? '/migration'
        : '/'

items={[
  { key: '/', label: <Link to="/">接口管理</Link> },
  {
    key: '/migration',
    icon: <CloudSyncOutlined />,
    label: <Link to="/migration">配置迁移</Link>,
  },
  {
    key: '/logs',
    icon: <FileTextOutlined />,
    label: <Link to="/logs">调用日志</Link>,
  },
  // …
]}

<Route path="/migration" element={<ConfigMigrationPage />} />
```

**Insert (UI-SPEC order):**
1. `接口管理` `/`
2. `配置迁移` `/migration`
3. **`OpenAPI 导入` `/openapi` + `ApiOutlined`** ← NEW (immediately after migration)
4. `调用日志` `/logs`
5. `全局设置` `/settings`

Extend `selectedKey` for `/openapi`. Add `<Route path="/openapi" element={<OpenApiImportPage />} />`.

---

### `OpenApiImportApiTest.java` (test)

**Analog:** `ImportExportApiTest.java` lines 44–84 — `@SpringBootTest(RANDOM_PORT)`, `@DynamicPropertySource` mock.port, `RestClient`, classpath fixtures

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ImportExportApiTest {
    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    private String imexBase() {
        return "http://localhost:" + port + "/api/import-export";
    }
}
```

**Must cover (D-22 / RESEARCH Validation Architecture):**
| Case | Assert |
|------|--------|
| Preview OAS 3.0 JSON + 3.1 YAML fixtures | ops list |
| Reject malformed / non-OpenAPI | 400 ProblemDetail |
| Reject Swagger 2.0 | actionable detail |
| Import subset selections | only selected keys written |
| Conflict SKIP leaves old body; OVERWRITE keeps UUID | GET admin + mock |
| Mid-batch validation failure | full rollback |
| Unsupported warnings in preview | warnings[] present; HTTP ops still listed |
| Payload > maxBytes | `PAYLOAD_TOO_LARGE` |

Load fixtures via `ClassPathResource("openapi/…")` like IMEX `imex/*.json`.

---

### `OpenApiImportLiveIT.java` (test)

**Analog:** `ImportExportRoundTripIT.java` lines 27–60 — failsafe `*IT`, admin import → `mockClient().get(path)` LIVE body

Journey: sample OAS → `/api/openapi/import` → hit mock plane path (OAS-04 / LIVE-01). Keep `*IT` suffix for failsafe.

---

### `OpenApiImportPage.test.tsx` (test)

**Analog:** `ConfigMigrationPage.test.tsx` lines 32–42

```tsx
function renderPage() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <MemoryRouter initialEntries={['/migration']}>
          <ConfigMigrationPage />
        </MemoryRouter>
      </AntApp>
    </ConfigProvider>,
  )
}
```

**Adapt:** `initialEntries={['/openapi']}`; `vi.mock('../api/openapi')`.

**Behavior required:** Tabs 上传/粘贴; yaml accept hint; preview columns; default all selected;「未分组」;「已存在」+ default「跳过」; success three counts stay on page; ProblemDetail error Alert; unsupported Alert expandable. **Not** color/spacing.

---

### `App.smoke.test.tsx` (modify)

**Analog:** same file — already mocks `./api/imex`. Add `vi.mock('./api/openapi', …)` if App imports the page module chain; optionally assert Menu「OpenAPI 导入」.

---

### `e2e/openapi-import.spec.ts` (test)

**Analog:** `e2e/imex.spec.ts` lines 1–35 — `MOCK_PLANE_BASE_URL`, paste path, success text, mock-plane GET

```typescript
const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'
const adminBase = process.env.PLAYWRIGHT_BASE_URL ?? 'http://127.0.0.1:18080'
```

**OpenAPI journey:** navigate `/openapi` → paste (or upload) mini OAS → `解析预览` → `确认导入` → `request.get(mockPlaneBase + path)` proves LIVE. Prefer paste for CI stability (IMEX lesson).

---

### Fixtures `src/test/resources/openapi/`

**Analog:** `src/test/resources/imex/*.json` (golden packages).

| Fixture | Purpose |
|---------|---------|
| `petstore-mini.json` | OAS 3.0 — 2 ops + schema/example |
| `petstore-mini.yaml` | same as YAML |
| `swagger2-petstore.json` | D-19 reject |
| `with-callbacks-webhooks.yaml` | OAS-05 warnings |

---

## Shared Patterns

### Two-phase preview / commit + rebuild after tx
**Source:** `ImportExportService` lines 155–158 + `ImportTransactionApplier`
**Apply to:** `OpenApiImportService` / `OpenApiImportTransactionApplier`
```java
ImportResult result = importTransactionApplier.apply(request);
routeRegistry.rebuild();
return result;
```

### ProblemDetail + ImportValidationException
**Source:** `ImportValidationException.java` + `GlobalExceptionHandler` lines 62–72
**Apply to:** document gate, max-bytes, malformed parse — no new exception type required
```java
public static final String CODE_IMEX_VALIDATION = "IMEX_VALIDATION";
public static final String CODE_PAYLOAD_TOO_LARGE = "PAYLOAD_TOO_LARGE";
// Optional: CODE_OAS_VALIDATION = "OAS_VALIDATION" — handler already forwards ex.getCode()
```

### Max bytes via ImexProperties
**Source:** `ImexProperties.java` lines 9–21
**Apply to:** OpenAPI preview/import entry (D-20) — inject same bean; raw UTF-8 of `content`

### Path normalize + `{param}` PathPattern
**Source:** `PathNormalizer` + `PathPatternClassifier.validate`
**Apply to:** mapper + applier — OpenAPI `{id}` stays as-is (D-12)

### Branch validation before persist
**Source:** `BranchConfigValidator.validate` lines 23–30
**Apply to:** applier after generating `responses[]` (exactly one `isDefault=true`)

### LIVE registry
**Source:** `RouteRegistry.rebuild` lines 77–91
**Apply to:** once after successful import commit (D-21)

### UI client Result union
**Source:** `imex.ts` `parseProblemDetail` + ok/false unions
**Apply to:** `openapi.ts`

### SPA deep-link forward
**Source:** `SpaFallbackConfig` `/migration`
**Apply to:** `/openapi`

### Admin Menu + Route insert
**Source:** `App.tsx` `/migration` block
**Apply to:** `/openapi` after migration, before logs

---

## Reuse Checklist (do not reimplement)

| Concern | Copy from | Lines / note |
|---------|-----------|--------------|
| Thin admin POST controller | `ImportExportController` | 26–62 |
| Preview RO + import applier + rebuild | `ImportExportService` | 91–159 |
| `@Transactional` applier bean | `ImportTransactionApplier` | 25–142 |
| OVERWRITE keep UUID | `ImportTransactionApplier` | 115–120 |
| maxBytes property | `ImexProperties` | 9–21 — reuse key `mock.imex.max-bytes` |
| ProblemDetail handler | `GlobalExceptionHandler` | 62–72 |
| Validation exception | `ImportValidationException` | whole file |
| ResponseBranch / STATIC | `MockConfig` | 53–55, 205–249 |
| Branch gate | `BranchConfigValidator` | 23–55 |
| LIVE rebuild | `RouteRegistry.rebuild` | 77–99 |
| SpaFallback | `SpaFallbackConfig` | 15–18 + add `/openapi` |
| API client union | `imex.ts` | 88–170 |
| Upload/paste Tabs page | `ConfigMigrationPage` | 208–218, 533–560 |
| Menu + Route | `App.tsx` | 98–141 |
| ApiTest RestClient | `ImportExportApiTest` | 44–84 |
| Live IT | `ImportExportRoundTripIT` | 27–60 |
| Vitest wrapper | `ConfigMigrationPage.test.tsx` | 32–42 |
| Playwright ports | `e2e/imex.spec.ts` | 1–8 |

---

## Anti-Patterns (from RESEARCH + codebase)

| Avoid | Why | Do instead |
|-------|-----|------------|
| `rebuild()` inside `@Transactional` loop | Partial LIVE / rebuild-on-rollback | Applier bean; rebuild after return |
| OpenAPIParser Swagger2 auto-upgrade | Violates D-19 | Version gate before parse |
| `readLocation(http…)` / remote `$ref` fetch | SSRF | `readContents` only; fail unresolved external refs |
| New `mock.openapi.max-bytes` | D-20 locked | Inject `ImexProperties` |
| swagger-inflector ExampleBuilder | Jersey/Jackson2 weight | In-repo `SchemaExampleGenerator` |
| Apply `servers` path prefix | D-07 | Path as written in `paths` |
| Auto query/header match rules | D-12 | null match fields; STATIC body only |
| Nest under ConfigMigration Tabs / EndpointTable toolbar | D-01 / UI-SPEC | Dedicated `/openapi` page |
| Preview session / temp store | Multi-instance sticky | Pass-through `content` on both calls |
| CREATE conflict action | Same method+path cannot coexist | SKIP \| OVERWRITE only |
| App code on `com.fasterxml.jackson` | Boot 4 Jackson 3 | `tools.jackson` for app; isolate parser Jackson 2 |

---

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `openapi/SchemaExampleGenerator.java` | utility | transform | First schema→JSON placeholder; rules in RESEARCH |
| `openapi/OpenApiUnsupportedScanner.java` | utility | transform | First OAS-05 warning collector |
| `SchemaExampleGeneratorTest.java` | test | transform | Pure unit coverage of generator rules |
| `OpenApiDocumentGate` sniff internals | utility | transform | JSON/YAML top-level key gate before swagger-parser — only partial analog to schemaVersion check |

Planner should use RESEARCH.md Code Examples + discretionary rules tables for these four.

---

## Testing Contract Reminder

Per `.cursor/rules/automated-testing.mdc` and CONTEXT D-22 — same change must ship:

| Layer | Files | Focus |
|-------|-------|-------|
| JUnit `*Test` | `OpenApiImportApiTest`, `SchemaExampleGeneratorTest`, `OpenApiDocumentGateTest`, `OpenApiOperationMapperTest` | parse, reject, map, conflict, warnings, maxBytes |
| Failsafe `*IT` | `OpenApiImportLiveIT` | import → mock HTTP hit |
| Vitest + RTL | `OpenApiImportPage.test.tsx` (+ App smoke) | select defaults, tags, Alerts, stay on page |
| Playwright | `e2e/openapi-import.spec.ts` | paste/upload → import → LIVE |

Visual Card/Tag styling = human UI-SPEC sign-off only.

---

## Metadata

**Analog search scope:** `src/main/java/com/mockboard/admin/**`, `engine/routing`, `domain/MockConfig`, `config/SpaFallbackConfig`, `mock-board-ui/src/{api,components,App*}`, `e2e/imex.spec.ts`, `src/test/java/com/mockboard/admin/ImportExport*`, `pom.xml`
**Files scanned:** ~30 primary touchpoints (IMEX stack + App shell + MockConfig)
**Pattern extraction date:** 2026-07-24

---

*Phase: 12-openapi*
*Consumers: `/gsd-plan-phase` planner*
*Sources: 12-CONTEXT.md, 12-RESEARCH.md, 12-UI-SPEC.md, 11-PATTERNS.md, codebase analogs listed above*
