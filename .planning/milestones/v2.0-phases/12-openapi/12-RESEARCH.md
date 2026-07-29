# Phase 12: OpenAPI 批量导入 - Research

**Researched:** 2026-07-24
**Domain:** OpenAPI 3.x parse → selective Mock endpoint draft generation → transactional write + LIVE registry rebuild
**Confidence:** HIGH (parser + IMEX analogs verified in-repo / Maven Central metadata); MEDIUM (schema-example edge rules — discretionary but specified below for testability)

## Summary

Phase 12 mirrors Phase 11’s two-stage **preview → commit** admin flow, but the input is an OpenAPI 3.0.x / 3.1.x document (JSON or YAML) instead of a mock-board IMEX package. Locked decisions already fix UI entry, conflict skip/overwrite, `bodyMode=static`, `{param}` paths, ignore `servers`, tags grouping, max-bytes reuse, and `registry.rebuild()` after commit. Research therefore focuses on **how** to parse OAS safely on Spring Boot 4 / JDK 21, map operations to the existing `MockEndpoint` + `MockConfig.ResponseBranch` model, generate stable placeholder bodies, and test end-to-end.

**Primary recommendation:** Add `io.swagger.parser.v3:swagger-parser:2.1.45` for OAS 3.0/3.1 JSON/YAML parsing; reject Swagger 2.0 **before** the facade that auto-converts; implement `/api/openapi/preview` + `/api/openapi/import` as **document pass-through** (no server session); generate drafts with a thin in-repo `SchemaExampleGenerator` (do **not** pull `swagger-inflector`); reuse `ImexProperties.maxBytes`, `ImportTransactionApplier`-style `@Transactional` applier + post-commit `RouteRegistry.rebuild()`; ship `/openapi` UI page modeled on `ConfigMigrationPage`.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### UI 入口与导入流程
- **D-01:** 独立侧栏页 **「OpenAPI 导入」**，与「配置迁移」并列（非整页塞进端点列表，不作为迁移页 Tab）。
- **D-02:** **两阶段 API**：解析预览 → 勾选提交（对齐 IMEX preview/commit）。
- **D-03:** 输入支持 **上传文件 + 粘贴**，Tab 切换；接受 `.json` / `.yaml` / `.yml`。
- **D-04:** 导入成功后 **留在 OpenAPI 页**，展示页内成功摘要（新增/覆盖/跳过等计数）；不自动跳转端点列表；须使端点列表缓存可刷新。
- **D-05:** 预览中 operations **默认全选**。
- **D-06:** 预览列表按 OpenAPI **`tags` 分组**；无 tag 归「未分组」；支持整组勾选。
- **D-07:** **忽略 `servers`**，path 原样写入 Mock（不拼绝对 URL / server path 前缀）。
- **D-08:** 预览表列：**method、path、operationId（可空）、将生成的状态码摘要**。

#### 草稿生成策略
- **D-09:** 每个 response **status 对应一个响应分支**；**2xx 优先 200** 标为 `default` 分支。
- **D-10:** 示例 body：**`example` / `examples` 优先**；否则从 schema 生成占位 JSON。
- **D-11:** 生成 body 的 `bodyMode` **一律 `static`**（用户后续可在编辑页切模板/脚本）。
- **D-12:** OpenAPI path 参数 **原样保留 `{param}`**（对齐现有 Spring PathPattern）；**不**自动生成 query/header 匹配规则。

#### 与已有端点冲突
- **D-13:** method+path 已存在时 **默认跳过**；预览中可改为覆盖。
- **D-14:** 冲突在同行呈现：标「已存在」+ 动作下拉 **跳过 / 覆盖**（不做「新建」——同 method+path 不能并存）。
- **D-15:** 「覆盖」= **整包替换该端点 config，保留原 UUID**。
- **D-16:** 提交写库失败时 **整批事务回滚**（对齐 IMEX D-10）。

#### 跳过提示与解析失败
- **D-17:** 不支持特性：预览页顶部 **汇总 Alert + 可展开逐条列表**（OAS-05）。
- **D-18:** 非法 JSON/YAML 或非 OpenAPI 文档：**整份拒收**，ProblemDetail 说明原因，**不进入预览**。
- **D-19:** 仅支持 **OpenAPI 3.0.x / 3.1.x**；**Swagger 2.0 明确拒收并提示**。
- **D-20:** 上传体积上限 **复用** `mock.imex.max-bytes`（默认 10 MiB）。

#### 即时生效与测试门槛
- **D-21:** 导入提交成功后调用既有 **`registry.rebuild()`**（或等价）路径，mock 平面立即生效（LIVE-01）。
- **D-22:** 遵循 `.cursor/rules/automated-testing.mdc`：同变更交付测试。至少覆盖——解析 3.x JSON/YAML；勾选生成；冲突跳过/覆盖；不支持特性提示；样例 OpenAPI → 生成 → HTTP 命中。Playwright 覆盖至少一条「上传/粘贴 → 勾选 → 导入 → 调用验证」旅程。

### Claude's Discretion
- admin API 路径形状（如 `/api/openapi/preview|import`）与 preview 会话/临时文档是否落盘。
- schema→占位 JSON 的精确生成规则（`$ref` 展开深度、循环引用、`additionalProperties` 等）——须稳定可测。
- 无 responses / 仅 default response 时的分支兜底（status/body）。
- 侧栏 Menu 图标与相对「配置迁移」的排序；路由 path（如 `/openapi`）。
- 成功摘要字段粒度；YAML 解析库选型（研究阶段定）。

### Deferred Ideas (OUT OF SCOPE)
- OpenAPI **导出** — 已在 REQUIREMENTS Out of Scope；可用 IMEX JSON 覆盖
- Swagger 2.0 兼容导入 — 明确不做
- 应用 `servers` path 前缀 — 用户选择忽略；若未来需要可单独立项
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| OAS-01 | Upload/paste OpenAPI 3.x JSON/YAML → parse → batch Mock drafts | swagger-parser `readContents`; UI upload+paste Tabs; `/api/openapi/preview` |
| OAS-02 | Generated method/path + example status + schema-based example body | Operation→endpoint mapper; `example`/`examples` prefer; `SchemaExampleGenerator`; `bodyMode=STATIC` |
| OAS-03 | User selects path/operations before import | Preview ops default-selected; tag-grouped checkbox table; import sends selection keys |
| OAS-04 | Persist to DB → immediately live; editable like manual endpoints | `OpenApiImportTransactionApplier` + `routeRegistry.rebuild()`; same `MockConfig` shape as CRUD |
| OAS-05 | Skip + tip unsupported (callbacks, webhooks, non-HTTP) | Warning collector in preview Alert; skip those constructs; still import selected HTTP ops |
</phase_requirements>

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| File upload / paste / selection UX | Browser / Client | — | Ant Design Tabs/Upload/Table; no server session needed |
| OAS parse, version gate, unsupported detection | API / Backend | — | Deterministic; D-18/D-19 reject whole doc; SSRF risk if remote $ref |
| Schema → placeholder JSON | API / Backend | — | Must be stable/testable; never client-authored drafts as source of truth |
| Conflict detection (method+path) | API / Backend | Browser (display) | Server owns uniqueness truth; UI shows「已存在」+ SKIP/OVERWRITE |
| Batch write + transaction rollback | API / Backend | Database / Storage | D-16; dedicated `@Transactional` applier bean (IMEX pattern) |
| LIVE mock plane refresh | API / Backend | — | `RouteRegistry.rebuild()` after commit (D-21) |
| Endpoint list refresh after import | Browser / Client | — | AppShell refetch when pathname === `/` (extend parity with `/migration`) |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `io.swagger.parser.v3:swagger-parser` | **2.1.45** | Parse OpenAPI 3.0.x / 3.1.x JSON **and** YAML into `io.swagger.v3.oas.models.OpenAPI` | Official Swagger Parser; OAS 3.1 since 2.1.0; YAML via bundled SnakeYAML — no hand-roll [VERIFIED: repo1.maven.org metadata `latest=2.1.45`; CITED: github.com/swagger-api/swagger-parser README v2.1.45] |
| Spring Boot Web MVC | 4.1.0 (BOM) | Admin REST `/api/openapi/*` | Existing admin plane [VERIFIED: pom.xml / ImportExportController] |
| Spring Data JPA + `@Transactional` | BOM | Atomic batch insert/overwrite | Mirror `ImportTransactionApplier` [VERIFIED: ImportTransactionApplier.java] |
| Jackson 3 (`tools.jackson`) | BOM (Boot 4 default) | Serialize generated body strings / size checks | Existing IMEX uses Boot `ObjectMapper` [VERIFIED: ImportExportService.java] |
| Ant Design + React Router | existing UI | `/openapi` page, Tabs, Table, Alert, Checkbox | Mirror `ConfigMigrationPage` [VERIFIED: App.tsx, ConfigMigrationPage] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `ImexProperties` (`mock.imex.max-bytes`) | existing | Payload size cap (D-20) | Inject same bean; do **not** add `mock.openapi.max-bytes` |
| `ImportValidationException` + `GlobalExceptionHandler` | existing | ProblemDetail + `errors[]` / `PAYLOAD_TOO_LARGE` | Extend codes with `OAS_VALIDATION` (or reuse IMEX codes) for reject paths |
| `PathNormalizer` + `PathPatternClassifier` | existing | Normalize path; `{param}` → PARAM type | Write paths unchanged (D-12) [VERIFIED: PathPatternClassifier.java] |
| `BranchConfigValidator` | existing | Validate generated `responses[]` before save | Call from import applier |
| springdoc-openapi | 3.0.3 (already) | Documents new admin API in Swagger UI | Annotate controller `@Tag`; no second OpenAPI stack [VERIFIED: pom.xml] |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| swagger-parser 2.1.45 | Hand-roll Jackson + SnakeYAML + custom model | Reject — OAS 3.1 JSON Schema differences, `$ref`, combinators are non-trivial |
| swagger-parser | openapi4j | **Rejected** — project archived (2021), no OAS 3.1 [CITED: github.com/openapi4j/openapi4j] |
| In-repo `SchemaExampleGenerator` | `io.swagger:swagger-inflector` `ExampleBuilder` | Inflector pulls Jersey/Jetty/fileupload/Jackson 2 stack (~heavy); ExampleBuilder is fine logically but wrong dependency weight for mock-board [VERIFIED: swagger-inflector 3.0.0 POM deps] |
| Pass-through document | Server-side preview session / temp store | Extra state, multi-instance sticky session, cleanup — unnecessary at 10 MiB cap |

**Installation (Maven):**
```xml
<dependency>
  <groupId>io.swagger.parser.v3</groupId>
  <artifactId>swagger-parser</artifactId>
  <version>2.1.45</version>
</dependency>
```

**Version verification notes:**
- Maven Central **metadata** reports `latest`/`release` **2.1.45** [VERIFIED: https://repo1.maven.org/maven2/io/swagger/parser/v3/swagger-parser/maven-metadata.xml].
- Maven Central **Solr search API** still listed `2.1.27` in this session — treat Solr as stale; pin **2.1.45** from metadata [VERIFIED: search.maven.org vs repo1 divergence observed 2026-07-24].
- swagger-parser currently depends on **Jackson 2.x** (`com.fasterxml.jackson`); Boot 4 defaults to Jackson 3. Spring Boot 4 supports both on the classpath; keep parser’s Jackson 2 **isolated to parser internals** — do not migrate app code to Jackson 2 APIs [CITED: github.com/swagger-api/swagger-parser#2261 open Jackson 3 request; CITED: springdoc/swagger-core discussions that Boot 4 tolerates Jackson 2+3 coexistence].
- No separate SnakeYAML dependency required for YAML specs — parser bundles it [CITED: swagger-parser README — JSON or YAML].

## Package Legitimacy Audit

> gsd-tools `package-legitimacy check` supports only `npm|pypi|crates` — **not Maven**. Legitimacy established via Maven Central coordinates + official GitHub org `swagger-api`.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| `io.swagger.parser.v3:swagger-parser` | Maven Central | ~years (2.x line); 2.1.45 released 2026-06-23 | High (ecosystem standard) | github.com/swagger-api/swagger-parser | OK | Approved — pin 2.1.45 |
| `io.swagger:swagger-inflector` | Maven Central | Active (3.0.0) | Medium | github.com/swagger-api/swagger-inflector | OK but heavy | **REMOVED from recommendation** — use in-repo example generator |
| `org.openapitools:openapi-parser` / openapi4j | — | Archived / wrong fit | — | — | SLOP/unfit for OAS 3.1 need | **REMOVED** |

**Packages removed due to [SLOP]/unfit:** openapi4j; any hallucinated “openapi-parser-java” coords not verified on Central.
**Packages flagged [SUS]:** none for the recommended stack.
**Maven note:** Planner should run `mvn -q dependency:tree -Dincludes=io.swagger*` after adding the dep to confirm no clash with springdoc 3.0.3’s swagger-core line; if conflict, align via dependencyManagement on swagger-core/models versions brought by parser 2.1.45.

## Architecture Patterns

### System Architecture Diagram

```mermaid
flowchart TD
  UI["OpenApiImportPage\nupload / paste Tabs"] -->|POST content| Preview["/api/openapi/preview"]
  Preview --> Gate{"Valid OAS 3.0/3.1?\nmax-bytes?"}
  Gate -->|no| PD["ProblemDetail\nOAS_VALIDATION / PAYLOAD_TOO_LARGE"]
  Gate -->|yes| Parse["OpenAPIParser.readContents\nParseOptions resolve=true\nno remote fetch"]
  Parse --> Warn["Collect warnings\ncallbacks / webhooks / non-HTTP"]
  Parse --> Map["Map HTTP operations\n→ draft branches + status summary"]
  Map --> Conflict["Annotate method+path exists\ndefault SKIP"]
  Warn --> PreviewResp["PreviewResponse\nops + warnings"]
  Conflict --> PreviewResp
  PreviewResp --> UI
  UI -->|POST content + selections| Import["/api/openapi/import"]
  Import --> Tx["OpenApiImportTransactionApplier\n@Transactional"]
  Tx -->|success| Rebuild["RouteRegistry.rebuild()"]
  Rebuild --> Result["ImportResult counts"]
  Result --> UI
  UI -.->|user returns to /| Refetch["AppShell listEndpoints refetch"]
```

### Recommended Project Structure

```
src/main/java/com/mockboard/admin/
├── OpenApiImportController.java      # POST /api/openapi/preview|import
├── OpenApiImportService.java         # parse gate, preview, import orchestration
├── OpenApiImportTransactionApplier.java  # @Transactional writes (no rebuild)
├── openapi/
│   ├── OpenApiDocumentGate.java      # max-bytes, YAML/JSON sniff, swagger:2.0 reject, openapi:3.x accept
│   ├── OpenApiOperationMapper.java   # Operation → MockEndpoint draft (branches)
│   ├── SchemaExampleGenerator.java   # example/examples → else schema placeholder JSON
│   └── OpenApiUnsupportedScanner.java# callbacks / webhooks / non-HTTP warnings
├── dto/openapi/                      # PreviewRequest/Response, ImportRequest/Result, WarningItem, …
└── (reuse) ImexProperties, ImportValidationException, GlobalExceptionHandler, BranchConfigValidator

mock-board-ui/src/
├── api/openapi.ts                    # Result union + ProblemDetail (clone imex.ts)
├── components/OpenApiImportPage.tsx  # Tabs upload/paste, tag Table, Alert, success summary
└── App.tsx + SpaFallbackConfig       # Menu「OpenAPI 导入」, Route /openapi, forward:/index.html

src/test/java/com/mockboard/admin/
├── OpenApiImportApiTest.java
├── SchemaExampleGeneratorTest.java
└── OpenApiImportLiveIT.java          # sample OAS → import → HTTP hit mock plane

mock-board-ui/
├── src/components/OpenApiImportPage.test.tsx
└── e2e/openapi-import.spec.ts

src/test/resources/openapi/           # golden petstore-mini.json/.yaml + unsupported fixtures
```

### Pattern 1: Document pass-through (no preview session)
**What:** Both preview and import accept the raw `content` string (and optional `filename` for diagnostics). Import re-parses and applies `selections[]`. No Redis/DB/temp file for the OAS document.
**When to use:** Always (discretion resolution).
**Why:** Matches IMEX (client re-sends `document`); avoids sticky sessions; 10 MiB bound already exists [VERIFIED: ImexProperties default 10_485_760].

### Pattern 2: Two-phase preview / commit
**What:** Preview is read-only (parse + warnings + conflict annotations). Import applies selected ops inside one transaction; `rebuild()` **after** commit returns.
**When to use:** All OpenAPI imports (D-02, D-16, D-21).
**Analog:** `ImportExportService.previewPackage` / `importPackage` + `ImportTransactionApplier` [VERIFIED: ImportExportService.java:91–158].

### Pattern 3: Dedicated transactional applier bean
**What:** Facade service calls `OpenApiImportTransactionApplier.apply(...)` then `routeRegistry.rebuild()` so Spring AOP `@Transactional` is not defeated by self-invocation.
**When to use:** Batch write path (same lesson as Phase 11 STATE decision).

### Pattern 4: Version gate before OpenAPIParser facade
**What:** Sniff top-level keys on a JsonNode / Map **before** `new OpenAPIParser().readContents(...)`.
- If `swagger` is `"2.0"` → reject with clear ProblemDetail suggesting conversion to OpenAPI 3 (D-19). **Do not** rely on OpenAPIParser’s Swagger2→OAS3 conversion.
- If `openapi` matches `3\.0(\.\d+)?` or `3\.1(\.\d+)?` → accept.
- Else → reject as non-OpenAPI (D-18).
**When to use:** Every preview/import entry.

### Pattern 5: ParseOptions — resolve internal refs, block remote
**What:**
```java
ParseOptions options = new ParseOptions();
options.setResolve(true);
options.setResolveFully(true);
options.setValidateExternalRefs(false); // prefer fail closed on remote
// Prefer readContents(string) over readLocation(http...) to avoid SSRF
```
**When to use:** Always for uploaded/pasted content [ASSUMED: exact option names verified against javadoc ParseOptions; planner should confirm against 2.1.45 sources in Wave 0 spike].

### Anti-Patterns to Avoid
- **Letting OpenAPIParser silently convert Swagger 2.0** — violates D-19.
- **Calling `registry.rebuild()` inside the transactional loop** — partial visibility / rebuild-on-rollback risk (Phase 11 pitfall).
- **Pulling swagger-inflector for ExampleBuilder** — Jersey servlet stack into a Spring Boot app.
- **Applying `servers.url` path prefixes** — violates D-07.
- **Auto-generating query/header match rules from parameters** — violates D-12.
- **Storing preview drafts as client-editable MockConfig without re-validation** — import must re-run BranchConfigValidator / size checks.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| OAS 3.0/3.1 YAML+JSON parse + `$ref` | Custom SnakeYAML + Jackson tree walker | `swagger-parser` 2.1.45 | Spec edge cases (3.1 JSON Schema, combinators) |
| Path pattern matching for `{id}` | New regex path language | Existing `PathPatternClassifier` PARAM | Already Spring PathPattern [VERIFIED] |
| LIVE reload | Custom cache bust | `RouteRegistry.rebuild()` | Established LIVE-01 path |
| Size limit config | New `mock.openapi.*` property | `ImexProperties.maxBytes` | D-20 locked |
| ProblemDetail errors | Ad-hoc JSON error maps | `ImportValidationException` + handler | IMEX-05 pattern |
| Example from MediaType | Copy entire swagger-inflector | Thin `SchemaExampleGenerator` | Controllable rules + tests |

**Key insight:** Parsing is a library problem; **draft mapping + example policy** is a product problem — keep the latter in-repo and unit-tested.

## Common Pitfalls

### Pitfall 1: Swagger 2.0 auto-upgrade
**What goes wrong:** Users upload `swagger: "2.0"`; parser converts; product appears to “support” Swagger 2 contrary to D-19.
**Why it happens:** `OpenAPIParser` documents Swagger 2→3 conversion [CITED: swagger-parser README].
**How to avoid:** Explicit version gate on raw document before parse.
**Warning signs:** Integration test with Swagger 2 fixture returns 200 preview.

### Pitfall 2: Remote `$ref` / SSRF
**What goes wrong:** Spec references `https://evil/...`; server fetches it.
**Why it happens:** `setResolve(true)` + location-based resolution.
**How to avoid:** Only `readContents` on the uploaded string; do not enable remote auth/fetch; treat unresolved external refs as warning or hard fail (recommend **hard fail preview** with clear message for unresolved external `$ref` in v1 of this phase).
**Warning signs:** Network calls during unit tests without WireMock.

### Pitfall 3: Rebuild inside transaction
**What goes wrong:** LIVE table sees half-applied batch or rolled-back rows.
**How to avoid:** Applier bean + rebuild after commit (IMEX pattern) [VERIFIED: ImportExportService.importPackage].

### Pitfall 4: Jackson 2 vs 3 classpath confusion
**What goes wrong:** Accidental use of `com.fasterxml.jackson` ObjectMapper in app code for size checks; mixed serialization.
**How to avoid:** App code continues using Spring-injected `tools.jackson.databind.ObjectMapper`; treat swagger models as opaque; convert example objects via swagger’s Json helpers **only inside** `SchemaExampleGenerator`, then emit a `String` body for `MockConfig`.
**Warning signs:** ClassNotFound / method missing on ObjectMapper after dep add.

### Pitfall 5: `default` response key vs `isDefault` branch
**What goes wrong:** OAS `responses.default` mapped incorrectly to HTTP 200 or skipped.
**How to avoid:** See Discretion rules below — map OAS `default` → status **200** with name `"default"`; still apply D-09 2xx preference for which branch is `isDefault=true`.
**Warning signs:** Branches with null `statusCode` failing `@Min(100)`.

### Pitfall 6: SPA deep-link 404
**What goes wrong:** Playwright opens `/openapi` → Tomcat static 404.
**How to avoid:** Add `SpaFallbackConfig` forward for `/openapi` like `/migration` [VERIFIED: SpaFallbackConfig.java].

### Pitfall 7: Endpoint list stale after import
**What goes wrong:** User navigates to 接口管理; list missing new endpoints (D-04).
**How to avoid:** Keep AppShell refetch on `pathname === '/'` (already present); no special cache in OpenAPI page required [VERIFIED: App.tsx:93–96].

## Code Examples / Integration Points

### Admin API shape (discretion — recommended)

| Method | Path | Body | Response |
|--------|------|------|----------|
| POST | `/api/openapi/preview` | `{ "content": "<raw OAS text>" }` | ops + warnings + conflict hints (no writes) |
| POST | `/api/openapi/import` | `{ "content": "...", "selections": [ { "key": "GET /pets", "selected": true, "action": "SKIP"\|"OVERWRITE" } ] }` | `{ created, overwritten, skipped }` |

Selection `key` = `METHOD + " " + normalizedPath` (stable). Unselected ops are ignored. For non-conflict rows, `action` is ignored (always create). For conflict rows, missing action defaults to **SKIP** (D-13).

Optional later: `multipart/form-data` file field — not required if UI always reads File as text client-side (IMEX style). Prefer JSON `{content}` for testability [ASSUMED — matches imex paste path].

### Version gate + parse (sketch)

```java
// Source pattern: swagger-parser README readContents + project ImportValidationException
JsonNode root = sniffJsonOrYaml(content); // via parser internals or lightweight YAML load once
if (root.has("swagger")) {
  throw new ImportValidationException(
      "Swagger 2.0 is not supported; convert to OpenAPI 3.0/3.1 first",
      "OAS_VALIDATION",
      List.of(new ErrorEntry("openapi", "expected openapi: 3.0.x or 3.1.x")));
}
String ver = textOrNull(root.get("openapi"));
if (ver == null || !(ver.startsWith("3.0") || ver.startsWith("3.1"))) {
  throw new ImportValidationException(...);
}
ParseOptions options = new ParseOptions();
options.setResolve(true);
options.setResolveFully(true);
SwaggerParseResult result = new OpenAPIParser().readContents(content, null, options);
if (result.getOpenAPI() == null) {
  throw new ImportValidationException(joinMessages(result.getMessages()), ...);
}
```

### Operation → MockConfig branches (D-09..D-12)

```java
// Pseudocode aligned with MockConfig.ResponseBranch record [VERIFIED: MockConfig.java:205-249]
List<ResponseBranch> branches = new ArrayList<>();
for (Map.Entry<String, ApiResponse> e : operation.getResponses().entrySet()) {
  int status = "default".equals(e.getKey()) ? 200 : Integer.parseInt(e.getKey());
  String body = ExampleBodies.fromResponse(e.getValue(), components); // D-10
  String ct = preferredJsonContentType(e.getValue()); // application/json if present else first
  branches.add(new ResponseBranch(
      UUID.randomUUID().toString(),
      e.getKey(),
      true,
      operation.getSummary(),
      false, // set default later
      null, null, null, // no query/header/body match rules (D-12)
      status,
      ct,
      null,
      BodyMode.STATIC, // D-11
      body,
      null, null, null, null)); // no delay/faults
}
markDefaultPreferring200ThenFirst2xx(branches); // D-09
```

### Fallback when no / only default responses (discretion)

| OAS responses | Generated branches |
|---------------|-------------------|
| Missing / empty | One branch: status **200**, `isDefault=true`, body `"{}"`, `contentType=application/json` |
| Only `default` | One branch: status **200**, name `"default"`, body from default response examples/schema |
| Mix of codes + `default` | One branch per code + one for `default`→200; `isDefault` prefers literal **200** if present, else first 2xx, else first branch |

### Schema → placeholder JSON rules (discretion — lock for tests)

Implement `SchemaExampleGenerator` with these **stable** rules (unit-test each):

1. **Prefer examples (D-10):** MediaType.`example` → MediaType.`examples` (first entry’s `.value`) → Schema.`example` → Schema.`examples` (first) → generate.
2. **`$ref`:** Resolve via components map; **max depth = 8**; deeper → `null`.
3. **Cycles:** Track ref stack; on re-entry emit `null` (not infinite object).
4. **type / types (3.1):** Prefer `type`; if 3.1 `types` array, use first of `object|array|string|number|integer|boolean|null`.
5. **Primitives:** string→`""` (or schema `format` hint: `uuid`→fixed UUID, `date-time`→`"2020-01-01T00:00:00Z"`, `email`→`"user@example.com"`); integer→`0`; number→`0.0`; boolean→`false`; null→`null`.
6. **enum:** first enum value.
7. **object:** all `properties` keys (required first order optional); missing type treated as object if properties present.
8. **array:** single-element array from `items` schema (or `[]` if items absent).
9. **additionalProperties:** if schema, include one key `"additionalProp1"` with generated value; if `true`, omit extras; if `false`, omit.
10. **allOf:** shallow merge generated objects (later wins); **oneOf/anyOf:** generate from **first** subschema only.
11. **Output:** pretty or compact JSON string via Jackson 3 `ObjectMapper.writeValueAsString` — pick **compact** for size predictability; document in tests.

Do **not** use Datafaker here (D-11 static placeholders; deterministic tests).

### Conflict overwrite (D-13..D-15)

Reuse IMEX overwrite semantics without CREATE:

```java
// Analog: ImportTransactionApplier OVERWRITE branch [VERIFIED: lines 115-120]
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

New endpoints: `UUID.randomUUID()` + normal persist (or `markNewForImport` only if assigning IDs — not required for OpenAPI create).

### Max bytes (D-20)

```java
byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
if (bytes.length > imexProperties.getMaxBytes()) {
  throw new ImportValidationException(..., CODE_PAYLOAD_TOO_LARGE, ...);
}
```

Measure **raw content UTF-8 bytes**, not re-serialized tree (YAML size ≠ JSON size).

### Frontend integration points

| File | Change |
|------|--------|
| `mock-board-ui/src/App.tsx` | Menu item after 配置迁移: key `/openapi`, label「OpenAPI 导入」; Route element `OpenApiImportPage`; selectedKeys include `/openapi` |
| `SpaFallbackConfig.java` | `registry.addViewController("/openapi").setViewName("forward:/index.html");` |
| `api/openapi.ts` | Clone `imex.ts` Result union + `parseProblemDetail` |
| `OpenApiImportPage.tsx` | Tabs 上传/粘贴; preview Alert warnings; Table grouped by tags (Ant Design `Table` + nested or multiple Tables); default select all; success Alert counts |

**Menu icon (discretion):** `ApiOutlined` for OpenAPI; keep `CloudUploadOutlined` (or current) for migration; order: 接口管理 → 配置迁移 → **OpenAPI 导入** → 调用日志 → 全局设置.

### Success summary fields (discretion)

Return and display: `created`, `overwritten`, `skipped` (same as IMEX minus settings / createdFromConflict). Optional: `warningCount` echoed from last preview — not required if UI already showed warnings.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Swagger 1.x parser / Swagger 2 only | swagger-parser 2.1.x OAS 3.0+3.1 | Parser 2.1.0+ | One artifact for 3.0 and 3.1 [CITED: swagger-core wiki OpenAPI 3.1] |
| openapi4j | Archived | 2021 | Do not use |
| Jackson 2-only stacks | Boot 4 Jackson 3 + allow Jackson 2 transitive | Boot 4 GA | Coexistence required for swagger-parser |

**Deprecated/outdated:**
- Relying on Swagger 2 conversion as a feature
- Embedding WireMock/MockServer as the import engine (project constraint)

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `ParseOptions.setValidateExternalRefs(false)` + `readContents` is sufficient to block remote fetch | Pattern 5 | Need extra resolver config; Wave 0 spike must prove no network |
| A2 | Measuring UTF-8 byte length of raw `content` is the correct max-bytes metric for YAML and JSON | Max bytes | Operators may expect JSON-serialized size; document in UI help |
| A3 | Mapping OAS `default` response → HTTP 200 is acceptable for `@Min(100)` statusCode | Fallback table | Product may prefer 404/500; change is localized |
| A4 | Compact JSON for generated bodies is preferred over pretty | Schema rules | UI readability only — editable later |
| A5 | Solr “latest 2.1.27” is stale vs metadata 2.1.45 | Standard Stack | If 2.1.45 yanked, fall back to metadata `release` at plan time |

**If this table is empty:** N/A — assumptions listed above need Wave 0 confirmation for A1.

## Open Questions

1. **Unresolved external `$ref` — fail preview vs skip schema body?**
   - What we know: Security prefers fail closed; UX prefers soft warnings.
   - Recommendation: **Fail preview** with ProblemDetail listing unresolved refs (treat as invalid document for import purposes). Soft-warn only for callbacks/webhooks/non-HTTP (OAS-05).

2. **Non-JSON response content types (XML, plain text)?**
   - Recommendation: Prefer `application/json` media type when present; else first media type — if schema-based and non-JSON, body may be `""` with that contentType; still `bodyMode=static`.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Build/runtime | ✓ | 21.0.11 (GraalVM) | — |
| Maven | Backend build | ✓ | 3.9.3 | — |
| Node.js | UI Vitest/Playwright | ✓ | v24.5.0 | — |
| Maven Central / swagger-parser 2.1.45 | New dep | ✓ (metadata) | 2.1.45 | Pin exact version in pom |
| Knowledge graph `.planning/graphs/` | Optional research | ✗ | — | Grep/codebase only |

**Missing dependencies with no fallback:** none for this phase.

**Missing dependencies with fallback:** knowledge graph absent — research used codebase + Maven Central + official docs.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 via `spring-boot-starter-test`; Failsafe `*IT`; Vitest 4.x + RTL; Playwright 1.61 |
| Config file | `pom.xml` surefire/failsafe; `mock-board-ui/vite` / vitest config; Playwright config under `mock-board-ui` |
| Quick run command | `mvn -Dtest=SchemaExampleGeneratorTest,OpenApiDocumentGateTest test` && `cd mock-board-ui && npm test -- --run OpenApiImportPage` |
| Full suite command | `mvn verify` && `cd mock-board-ui && npm test && npm run test:e2e -- openapi-import.spec.ts` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| OAS-01 | Parse OAS 3.0 JSON + 3.1 YAML fixtures into ops list | unit + API | `mvn -Dtest=OpenApiImportApiTest#previewPetstoreJson,previewOas31Yaml test` | ❌ Wave 0 |
| OAS-01 | Reject illegal YAML / missing openapi field with ProblemDetail | API | `mvn -Dtest=OpenApiImportApiTest#rejectMalformed test` | ❌ Wave 0 |
| OAS-01 | Reject Swagger 2.0 with actionable message | API | `mvn -Dtest=OpenApiImportApiTest#rejectSwagger2 test` | ❌ Wave 0 |
| OAS-02 | Prefer `example` over schema placeholder | unit | `mvn -Dtest=SchemaExampleGeneratorTest#prefersExample test` | ❌ Wave 0 |
| OAS-02 | Schema object/array/$ref/cycle/additionalProperties deterministic | unit | `mvn -Dtest=SchemaExampleGeneratorTest test` | ❌ Wave 0 |
| OAS-02 | Branches: one per status; 200 default; bodyMode STATIC | unit | `mvn -Dtest=OpenApiOperationMapperTest test` | ❌ Wave 0 |
| OAS-03 | Import only selected keys; default all selected in UI | API + Vitest | `mvn -Dtest=OpenApiImportApiTest#importSubset test`; `npm test -- OpenApiImportPage` | ❌ Wave 0 |
| OAS-04 | After import, GET mock path returns generated body; UUID overwrite keeps id | IT | `mvn -Dit.test=OpenApiImportLiveIT verify` | ❌ Wave 0 |
| OAS-04 | Conflict SKIP leaves old body; OVERWRITE replaces config keeps UUID | API | `mvn -Dtest=OpenApiImportApiTest#conflictSkipOverwrite test` | ❌ Wave 0 |
| OAS-04 | Transaction rollback on mid-batch validation failure | API | `mvn -Dtest=OpenApiImportApiTest#rollbackOnFailure test` | ❌ Wave 0 |
| OAS-05 | Preview warnings list callbacks/webhooks/non-HTTP skips | API + Vitest | `mvn -Dtest=OpenApiImportApiTest#unsupportedWarnings test`; RTL Alert | ❌ Wave 0 |
| OAS-01..05 | Playwright: paste → select → import → call mock plane | e2e | `npm run test:e2e -- openapi-import.spec.ts` | ❌ Wave 0 |
| D-20 | Payload > maxBytes → PAYLOAD_TOO_LARGE | API | `mvn -Dtest=OpenApiImportApiTest#payloadTooLarge test` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** targeted surefire/Vitest for touched class
- **Per wave merge:** `OpenApiImportApiTest` + `SchemaExampleGeneratorTest` + OpenApiImportPage Vitest
- **Phase gate:** `mvn verify` + UI unit + Playwright openapi journey green before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `src/test/resources/openapi/petstore-mini.json` — small OAS 3.0 with 2 ops + schema example
- [ ] `src/test/resources/openapi/petstore-mini.yaml` — same as YAML
- [ ] `src/test/resources/openapi/swagger2-petstore.json` — reject fixture
- [ ] `src/test/resources/openapi/with-callbacks-webhooks.yaml` — OAS-05 warnings
- [ ] `SchemaExampleGeneratorTest.java` — example preference + cycle + depth
- [ ] `OpenApiImportApiTest.java` — RED stubs then implement (mirror ImportExportApiTest)
- [ ] `OpenApiImportLiveIT.java` — import → RestAssured/MockMvc hit mock plane
- [ ] `OpenApiImportPage.test.tsx` — default select, tag group, success summary, ProblemDetail Alert
- [ ] `e2e/openapi-import.spec.ts` — journey
- [ ] pom.xml dependency `swagger-parser:2.1.45` + `dependency:tree` check vs springdoc
- [ ] Spike: confirm remote `$ref` does not network when using `readContents` only

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Admin API open in v2.0 (same as IMEX); deploy-layer protection |
| V3 Session Management | no | Stateless pass-through; no preview session |
| V4 Access Control | no | No RBAC this milestone |
| V5 Input Validation | yes | Version gate; max-bytes; BranchConfigValidator; reject malformed |
| V6 Cryptography | no | N/A |

### Known Threat Patterns for OpenAPI import

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Oversized upload DoS | Denial of Service | `ImexProperties.maxBytes` (D-20) |
| Remote `$ref` SSRF | Information Disclosure / Spoofing | `readContents` only; no remote resolve |
| Billion-laughs YAML / alias bombs | Denial of Service | Prefer parser’s non-legacy YAML path; keep max-bytes; avoid `setLegacyYamlDeserialization(true)` [CITED: ParseOptions javadoc legacy flag] |
| Script injection via generated body | Tampering | `bodyMode=STATIC` only; no auto script/template (D-11) |
| Accidental Swagger2 support | Elevation of feature scope | Explicit reject (D-19) |

## Recommendations for Claude's Discretion items

| Discretion item | Recommendation |
|-----------------|----------------|
| API paths | **`POST /api/openapi/preview`** and **`POST /api/openapi/import`** — parallel to `/api/import-export/*` |
| Preview storage | **Pass-through** raw `content` on both calls; no server temp store |
| Schema→JSON rules | **In-repo `SchemaExampleGenerator`** with rules table above (depth 8, cycle→null, …) |
| No / only default responses | Empty→`200`+`{}`; `default`→status 200; `isDefault` prefers 200 then first 2xx |
| Route | **`/openapi`**; SpaFallback forward required |
| Menu | Label「OpenAPI 导入」; icon `ApiOutlined`; place **immediately after**「配置迁移」 |
| Success summary | `created` / `overwritten` / `skipped` only |
| YAML library | **Do not add SnakeYAML directly** — use swagger-parser’s YAML support |

## Project Constraints (from .cursor/rules/)

From `.cursor/rules/automated-testing.mdc` [VERIFIED: file contents]:

- All new **features** and **UI behavior** must include automated tests in the **same change**.
- **Backend:** JUnit (`*Test.java`), integration (`*IT.java` via failsafe).
- **Frontend:** Vitest + RTL for components; Playwright for user journeys.
- Pure visual style/layout verification not required (human UI-SPEC); interactive behavior **is** required (submit, validation, API errors, list refresh).
- Do not mark work complete without passing tests; bugfixes need regression tests.

Planner must allocate Wave 0 fixtures + RED tests and keep D-22 / OAS-01..05 covered before phase complete.

## Sources

### Primary (HIGH confidence)
- [VERIFIED] `ImportExportController.java`, `ImportExportService.java`, `ImportTransactionApplier.java`, `ImexProperties.java` — preview/commit + rebuild + maxBytes
- [VERIFIED] `MockConfig.java` — `ResponseBranch` / `BodyMode.STATIC`
- [VERIFIED] `PathPatternClassifier.java`, `SpaFallbackConfig.java`, `App.tsx`, `imex.ts`
- [VERIFIED] Maven Central metadata `io.swagger.parser.v3:swagger-parser` latest **2.1.45**
- [CITED] https://github.com/swagger-api/swagger-parser README (v2.1.45 tag) — JSON/YAML, OAS 3.1 since 2.1.0, Maven coords, Swagger2 conversion note
- [CITED] https://github.com/swagger-api/swagger-core/wiki/Swagger-2.X---OpenAPI-3.1 — parser 2.1.x OAS 3.1 support

### Secondary (MEDIUM confidence)
- [CITED] ParseOptions javadoc — resolve / legacy YAML flags
- [CITED] swagger-inflector 3.0.0 POM — Jersey/Jetty weight → reject for example gen
- [CITED] openapi4j archived — reject
- [CITED] swagger-parser issue #2261 — Jackson 3 not yet native; coexistence expected

### Tertiary (LOW confidence)
- [ASSUMED] Exact remote-ref disable flags beyond avoiding `readLocation` — confirm in Wave 0 spike (A1)

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — Maven metadata + official README + in-repo IMEX analogs
- Architecture: **HIGH** — locked CONTEXT + proven Phase 11 patterns
- Pitfalls: **HIGH** for Swagger2/rebuild/SPA; **MEDIUM** for remote `$ref` hardening details
- Schema example rules: **MEDIUM** — discretionary but specified for planner/tests

**Research date:** 2026-07-24
**Valid until:** 2026-08-24 (parser patch releases move quickly; re-check maven-metadata before implement)
