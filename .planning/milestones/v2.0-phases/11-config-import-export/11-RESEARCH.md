# Phase 11: 配置导入导出 - Research

**Researched:** 2026-07-23
**Domain:** Admin API + React UI for versioned Mock config JSON import/export (merge/replace, conflict preview, live registry rebuild)
**Confidence:** HIGH

## Summary

Phase 11 adds a native **mock-board config package** (not WireMock/Mockoon interop) so teams can backup, migrate (including H2→PG per Phase 8 D-07), and version-control endpoint + global settings JSON. Locked decisions D-01–D-18 already fix product behavior; this research maps those decisions onto the existing admin/persistence/LIVE stack.

The codebase already has the right seams: `MockEndpointResponse` / `MockConfig` as the wire document shape, `GlobalSettingsService` for settings, `BranchConfigValidator` for branch invariants (template/script/faults), `RouteRegistry.rebuild()` for LIVE-01, and RFC 7807 `GlobalExceptionHandler`. There is **no** existing file upload/download UI pattern—use client-side `FileReader` + Ant Design `Upload`/`Tabs`/`Input.TextArea`, and POST JSON bodies (avoid multipart). Export can return JSON with Spring `ContentDisposition.attachment()` or let the browser build a Blob download from the same JSON.

**Primary recommendation:** Add `ImportExportController` + `ImportExportService` under `/api/import-export` with three POST endpoints (`export`, `preview`, `import`); package schema field `schemaVersion: 1`; reuse endpoint DTOs/`MockConfig` validation; wrap commit in `@Transactional` and call `registry.rebuild()` **after** commit; ship `ConfigMigrationPage` + Vitest + `ImportExportIT` + Playwright round-trip.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
### 导出范围与文件形态
- **D-01:** 导出内容包含 **Mock 端点**（method/path/config/branches/faults）**与全局兜底设置**（`/api/settings`）。
- **D-02:** 默认提供 **全量导出**；端点列表（或迁移页关联选择）支持 **多选后「导出选中」**；全局设置随文件导出（可有「包含全局设置」勾选）。
- **D-03:** 导出提供 **「保留 ID / 匿名化」** 选项；**默认保留 UUID**（面向本机备份与 H2→PG 迁移）。
- **D-04:** 导出 JSON **必须含 schema 版本字段**（IMEX-04）；具体字段名与版本号由 research/planning 定，须可校验、可向前兼容。

### 合并冲突处理
- **D-05:** 策略为 **合并（merge）** 时，冲突端点的 **默认动作是覆盖（overwrite）**。
- **D-06:** 冲突对齐顺序：**先按端点 ID**，无同 ID 再按 **method+path**。
- **D-07:** 冲突预览中用户可 **逐条** 选择动作：**覆盖 / 跳过 / 新建**；默认全部为覆盖。
- **D-08:** 文件含全局 settings 时，合并默认 **写入覆盖本地 settings**；UI 提供 **「导入全局设置」勾选，默认开启**。

### 全量替换安全护栏
- **D-09:** 选择全量替换时，确认门槛为 **输入确认词「替换」** 后才可执行（防误触）。
- **D-10:** 替换（及导入写库）失败时 **整批事务回滚**——要么全成功要么库不变；禁止半套配置。
- **D-11:** 全量替换是否改写 settings **跟随「导入全局设置」勾选**（勾选则一并按文件替换，不勾则只换端点）。
- **D-12:** 替换前 **自动触发一次当前配置备份下载**：**默认勾选，可取消**；不强制备份成功才允许替换（与 D-09 确认词配合）。

### 导入预览与 UI 入口
- **D-13:** UI 入口为导航中的独立页 **「配置迁移」**（非整页塞进端点列表工具栏）。
- **D-14:** 导入提交支持 **上传 `.json` 文件 + 粘贴 JSON**（Tab 切换）。
- **D-15:** 冲突预览表列 **精简**：method、path、冲突类型（ID / path+method）、动作下拉；不做完整 config diff。
- **D-16:** 导入成功后展示 **页内成功摘要**（新增/覆盖/跳过等计数）；**留在配置迁移页**；用户自行回到端点列表。成功后须使端点列表缓存失效/可刷新，保证即时可见（LIVE）。

### 即时生效与测试门槛
- **D-17:** 导入提交成功后调用既有 **`registry.rebuild()`**（或等价）路径，mock 平面 **立即生效**（LIVE-01）。
- **D-18:** 遵循 `.cursor/rules/automated-testing.mdc`：同变更交付测试。至少覆盖——导出 schema 版本与往返；合并冲突预览/覆盖；全量替换事务回滚与确认词；UI 成功/校验失败反馈。Playwright 覆盖至少一条「导出→（清空或新环境）→导入→调用验证」旅程。

### Claude's Discretion
- 导出文件名约定、`schemaVersion` 精确字段与初始版本号（如 `1`）、匿名化时 branchId 是否一并重生。
- admin API 路径形状（如 `/api/import-export/export|import|preview`）与 preview/commit 两阶段契约。
- 多选导出的选择状态是挂在端点列表页再带到迁移页，还是迁移页内自带端点选择器。
- 校验失败 ProblemDetail 的 `errors[]` 字段粒度；大 JSON 体积上限与请求超时。
- 「配置迁移」页在 `App.tsx` Menu 中的图标与排序（相对端点列表 / 调用日志 / 全局设置）。

### Deferred Ideas (OUT OF SCOPE)
- OpenAPI 3.x 批量生成端点 — Phase 12（可复用本阶段导入预览/勾选 UX 模式）。
- WireMock/Mockoon 原生格式互导 — 未选入 v2.0。
- 调用日志随配置包导入导出 — 不在 IMEX 范围。

None else — discussion stayed within phase scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| IMEX-01 | 用户可导出全部或选定 Mock 配置为版本化 JSON（端点、匹配规则、分支、故障） | Export package DTO + `schemaVersion`; POST export with optional endpoint ID list; include `MockConfig` (responses/faultMode/script bodies) |
| IMEX-02 | 从 JSON 导入；支持合并与全量替换 | `strategy: MERGE \| REPLACE` on commit; transactional apply; settings gated by `importSettings` |
| IMEX-03 | 导入前冲突预览（path+method、ID）；确认后执行 | Two-phase `preview` then `import`; conflict rows with default OVERWRITE |
| IMEX-04 | admin API 完成；schema 版本字段便于向前兼容 | `/api/import-export/*`; reject unsupported `schemaVersion`; ignore unknown fields inside `MockConfig` |
| IMEX-05 | UI 成功/失败反馈与可恢复校验错误 | ProblemDetail + `errors[]`; Ant Design message/Alert + summary counts; Vitest coverage |
</phase_requirements>

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Config package schema + validation | API / Backend | — | Authoritative; prevents corrupted DB writes |
| Conflict detection (ID then method+path) | API / Backend | Browser (display) | Server must match persistence truth; UI only renders preview |
| Merge / replace commit + transaction | API / Backend | Database / Storage | D-10 atomicity; JPA `@Transactional` |
| Live mock plane refresh | API / Backend | — | `RouteRegistry.rebuild()` after successful commit (D-17) |
| File pick / paste / download UX | Browser / Client | — | No server multipart required if JSON in body |
| Confirm word「替换」(D-09) | Browser / Client | — | UX guard only; server still requires explicit REPLACE |
| Pre-replace backup download (D-12) | Browser / Client | API (export) | Client calls export then download; not a server gate |
| Endpoint multi-select for export | Browser / Client | API (filter by IDs) | Prefer migration-page selector (discretion) |
| Success summary + list refresh signal | Browser / Client | — | Stay on page (D-16); refetch endpoints when navigating home |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Spring Boot Web MVC | 4.1.0 (BOM) | Admin REST for export/preview/import | Existing admin plane pattern [VERIFIED: pom.xml] |
| Spring Data JPA | BOM | Bulk persist/delete in one transaction | Storage seam already used [VERIFIED: codebase] |
| Bean Validation | BOM | Re-validate imported `MockConfig` / settings | Same as create/update [VERIFIED: CreateMockEndpointRequest] |
| Jackson 3 (`tools.jackson`) | Boot 4 default | Serialize package JSON | Already used in `RouteRegistry` [VERIFIED: codebase] |
| React 19 + Ant Design 6.4.x | package.json | ConfigMigrationPage UI | Existing admin SPA [VERIFIED: mock-board-ui/package.json] |
| Vitest 4 + RTL + Playwright 1.61 | package.json | Required automated tests (D-18) | Project convention [VERIFIED: package.json] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Spring `ContentDisposition` | Spring Framework 7.0.x | Optional `Content-Disposition: attachment` on export | Server-driven download filename [CITED: docs.spring.io ContentDisposition] |
| Ant Design `Upload` / `Tabs` / `Table` / `Modal` / `Alert` / `Input.TextArea` | antd ^6.4.5 | File pick, paste tab, conflict table, replace confirm | Already depended; no new npm package [VERIFIED: package.json] [CITED: ant.design/components/upload] |
| Browser `Blob` + `URL.createObjectURL` | platform | Client-side `.json` download | Backup + export without multipart [ASSUMED] — ubiquitous browser API |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| JSON body upload | `multipart/form-data` | Multipart needs extra Spring config; paste path still needs JSON body — **prefer JSON body only** |
| New npm download lib | Browser Blob | Unnecessary dependency |
| WireMock/Mockoon format | Native package | Explicitly deferred (CONTEXT) |
| Optimistic `@Version` in package | Omit on export | Avoids false conflicts on re-import; version resets on write [ASSUMED] |

**Installation:** None — no new Maven/npm packages required for this phase.

**Version verification:** Spring Boot parent `4.1.0`, UI `antd@^6.4.5`, `vitest@^4.1.9`, `@playwright/test@^1.61.0` confirmed in repo manifests [VERIFIED: pom.xml / package.json].

## Package Legitimacy Audit

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| *(none — no new packages)* | — | — | — | — | — | N/A |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

*This phase reuses existing Spring Boot / Ant Design / Vitest / Playwright dependencies only.*

## Architecture Patterns

### System Architecture Diagram

```mermaid
flowchart TD
  UI[ConfigMigrationPage] -->|POST export options| ExportAPI["/api/import-export/export"]
  ExportAPI --> BuildPkg[Build package JSON + schemaVersion]
  BuildPkg --> Download[Browser Blob download]

  UI -->|paste or FileReader JSON| PreviewAPI["/api/import-export/preview"]
  PreviewAPI --> Validate[Validate schemaVersion + endpoints]
  Validate --> Conflict[Detect ID then method+path conflicts]
  Conflict --> PreviewUI[Conflict table + actions]

  PreviewUI -->|confirm MERGE/REPLACE| ImportAPI["/api/import-export/import"]
  ImportAPI --> Tx["@Transactional apply"]
  Tx -->|success| Rebuild["RouteRegistry.rebuild()"]
  Tx -->|failure| Rollback[DB unchanged]
  Rebuild --> MockPlane[Mock plane LIVE]
  ImportAPI --> Summary[counts: created/overwritten/skipped]
```

### Recommended Project Structure

```
src/main/java/com/mockboard/admin/
├── ImportExportController.java      # /api/import-export
├── ImportExportService.java         # export/preview/commit
├── dto/imex/
│   ├── ConfigPackageDocument.java   # schemaVersion + endpoints + settings
│   ├── ExportRequest.java
│   ├── PreviewRequest.java / PreviewResponse.java
│   ├── ImportRequest.java / ImportResult.java
│   └── ConflictItem.java            # type, action, method, path, ids
mock-board-ui/src/
├── api/imex.ts
├── components/ConfigMigrationPage.tsx
└── components/ConfigMigrationPage.test.tsx
src/test/java/com/mockboard/admin/
├── ImportExportApiTest.java         # schema, preview, merge, replace rollback
└── ImportExportRoundTripIT.java     # export → wipe → import → mock call
mock-board-ui/e2e/imex.spec.ts
```

### Pattern 1: Native config package (not foreign formats)
**What:** Single JSON document owned by mock-board with integer `schemaVersion`.
**When to use:** Always for IMEX; WireMock/Mockoon remain inspiration-only.
**Lesson from peers:** Mockoon moved to shareable environment JSON files and deprecated proprietary wrap formats [CITED: mockoon.com docs/latest/mockoon-data-files]; WireMock stubs carry optional UUIDs and request/response objects [CITED: wiremock.org/docs/stubbing] — take **version field + stable IDs + pretty JSON for git**, not their schemas.

### Pattern 2: Two-phase preview / commit
**What:** `preview` is read-only (validation + conflict list); `import` applies resolutions inside one transaction.
**When to use:** All imports (merge and replace). Replace still runs preview so UI can show “will delete N local endpoints” summary [ASSUMED — recommended].

### Pattern 3: Rebuild after commit
**What:** Persist inside `@Transactional`; call `registry.rebuild()` on the facade **after** the transactional method returns successfully.
**When to use:** Every successful import (D-17). Avoid rebuild mid-transaction reading partial state.

### Pattern 4: Client-side file I/O over multipart
**What:** Upload = `beforeUpload` prevent default + `file.text()`; Paste = TextArea; Download = Blob.
**When to use:** D-14 and D-12 backup. Keeps API as `application/json` only.

### Anti-Patterns to Avoid
- **Hand-rolled second config model:** Reuse `MockConfig` / settings fields already on admin API.
- **Calling `rebuild()` per endpoint inside the loop:** One rebuild after batch (performance + consistency).
- **Server enforcing Chinese confirm word:** D-09 is UI-only; server trusts `strategy=REPLACE`.
- **Importing `@Version` / audit timestamps as authoritative:** Causes needless conflicts; omit from package or ignore on write.
- **Partial replace without transaction:** Violates D-10.
- **WireMock/Mockoon parsers:** Out of scope; would bloat phase and confuse schemaVersion story.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Attachment filename encoding | Manual `Content-Disposition` string concat | `ContentDisposition.attachment().filename(...)` | RFC 6266 / escaping [CITED: Spring ContentDisposition] |
| Branch template/script/fault validation | Duplicate rules | `BranchConfigValidator` | Already enforces DYN/FAULT invariants [VERIFIED: codebase] |
| Path normalization | Ad-hoc trim | `PathNormalizer` + `PathPatternClassifier.validate` | Same as create/update [VERIFIED: MockEndpointService] |
| ProblemDetail errors | Custom error JSON | Extend `GlobalExceptionHandler` + `ProblemDetail.setProperty` | Existing ASVS V7 pattern [VERIFIED: codebase] |
| UI file picker | Custom dropzone | Ant Design `Upload` (`beforeUpload` return false) | Standard in antd 6 [CITED: ant.design/components/upload] |
| E2E dual-port call | Hardcoded 8080 | Existing Playwright `MOCK_PLANE_BASE_URL` / 18081 pattern | Matches create-call.spec [VERIFIED: e2e] |

**Key insight:** Import is “batch CRUD with conflict policy,” not a new persistence engine—compose existing validators and `rebuild()`.

## Common Pitfalls

### Pitfall 1: Assigned UUID + `GenerationType.UUID`
**What goes wrong:** Preserve-ID import fails or generates new IDs unexpectedly.
**Why:** JPA may treat unset vs set ID differently on `save`.
**How to avoid:** Explicitly `endpoint.setId(uuid)` before save for OVERWRITE/CREATE-with-id; integration-test preserve-ID round-trip.
**Warning signs:** Exported IDs differ after import with `preserveIds=true`.

### Pitfall 2: Rebuild inside open transaction
**What goes wrong:** Registry snapshot misses uncommitted rows or sees partial deletes.
**Why:** `rebuild()` reads repositories immediately.
**How to avoid:** Rebuild only after transactional commit returns.
**Warning signs:** Import 200 but mock plane 404 until restart.

### Pitfall 3: Duplicate method+path after CREATE action
**What goes wrong:** Users create intentional duplicates; routing priority surprises.
**Why:** Repo already allows multiple same method+path (duplicate warning on create) [VERIFIED: MockEndpointService].
**How to avoid:** Document CREATE = new UUID even if path collides; optional warning count in summary [ASSUMED].

### Pitfall 4: Oversized JSON DoS
**What goes wrong:** Huge paste/upload exhausts heap.
**Why:** No `spring.servlet.multipart` / max body configured today [VERIFIED: application.yml].
**How to avoid:** Reject packages over configurable limit (recommend **10 MiB**) with ProblemDetail `code=PAYLOAD_TOO_LARGE`; document in OpenAPI.
**Warning signs:** OOM or multi-second imports.

### Pitfall 5: Forward-compat vs invalid schema
**What goes wrong:** Future clients break or garbage accepted.
**How to avoid:** Require `schemaVersion` present; accept `== 1` only in v1 of IMEX; unknown **top-level** keys → reject or ignore (recommend **reject unknown top-level**); keep `@JsonIgnoreProperties(ignoreUnknown = true)` on `MockConfig` for nested evolution [VERIFIED: MockConfig].
**Warning signs:** Silent drop of `settings` or `endpoints`.

### Pitfall 6: Replace deletes logs unintentionally
**What goes wrong:** Operator loses call history.
**Why:** Naïve `DELETE FROM` without scoping.
**How to avoid:** Only delete `mock_endpoint` rows (and optionally upsert settings); **never** touch `request_log` (deferred).
**Warning signs:** Empty logs page after replace.

### Pitfall 7: UI list stale after import
**What goes wrong:** Endpoints page shows old data (D-16 LIVE visibility).
**Why:** `App.tsx` loads endpoints once; no React Query [VERIFIED: App.tsx].
**How to avoid:** On route enter `/` always refetch (already via mount) **or** expose `window`/`custom event` / lift refetch; simplest: refetch on `location.pathname === '/'` focus/`useEffect` when navigating back—already remounts EndpointsPage when switching routes if structure stays as now [VERIFIED: Routes]. Confirm after adding migration route that returning to `/` remounts and refetches.

## Code Examples

### Recommended package shape (discretion locked by research)

```json
{
  "schemaVersion": 1,
  "exportedAt": "2026-07-23T09:00:00Z",
  "endpoints": [
    {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "method": "GET",
      "path": "/demo",
      "priority": 5,
      "enabled": true,
      "config": { "description": "...", "responses": [/* full ResponseBranch incl. faultMode/bodyMode */] }
    }
  ],
  "settings": {
    "fallbackStatus": 404,
    "fallbackBody": "{\"error\":\"not found\"}",
    "fallbackContentType": "application/json"
  }
}
```

Omit from package: `pathType`, `version`, `createdAt`, `updatedAt`, `updatedBy`. [ASSUMED]

### API contract (discretion)

| Method | Path | Role |
|--------|------|------|
| POST | `/api/import-export/export` | Body: `{ endpointIds?: UUID[], includeSettings?: boolean, anonymize?: boolean }` → package JSON (+ optional Content-Disposition) |
| POST | `/api/import-export/preview` | Body: `{ document, strategy }` → conflicts + counts (no writes) |
| POST | `/api/import-export/import` | Body: `{ document, strategy, importSettings, resolutions[] }` → summary; rebuild |

`resolutions[]`: `{ conflictKey, action: OVERWRITE\|SKIP\|CREATE }` where conflictKey is stable (prefer local endpoint id or `METHOD path`). [ASSUMED]

### Export with ContentDisposition

```java
// Source: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/http/ContentDisposition.html
ContentDisposition disposition = ContentDisposition.attachment()
        .filename("mock-board-export-20260723-090000.json")
        .build();
return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .contentType(MediaType.APPLICATION_JSON)
        .body(document);
```

### Transactional commit + after-commit rebuild

```java
// Prescriptive pattern for D-10 + D-17 [ASSUMED composition of Spring + existing RouteRegistry]
public ImportResult importPackage(ImportRequest request) {
    ImportResult result = applyInTransaction(request); // @Transactional method
    registry.rebuild();
    return result;
}

@Transactional
protected ImportResult applyInTransaction(ImportRequest request) {
    // validate all → merge or deleteAll endpoints → save → optional settings upsert
    // throw on first validation failure → full rollback
}
```

### Conflict detection (D-06)

```java
// Pseudocode — ID first, then method+path [ASSUMED]
for (ImportedEndpoint in : incoming) {
  if (in.id() != null && existingById.containsKey(in.id())) {
    conflicts.add(ID_CONFLICT);
  } else if (existingByMethodPath.containsKey(key(in.method(), in.path()))) {
    conflicts.add(PATH_METHOD_CONFLICT);
  } // else CREATE
}
```

### Anonymize (discretion)

On export with `anonymize=true`: new UUID per endpoint; regenerate every `responses[].id` string; keep method/path/config otherwise. [ASSUMED]

### Client download helper

```typescript
// Browser Blob download — no new dependency [ASSUMED]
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

### Filename convention (discretion)

`mock-board-export-YYYYMMDD-HHmmss.json` (local time or UTC—prefer UTC in `exportedAt`, local ok in filename). [ASSUMED]

### Menu placement (discretion)

Route `/migration`; Menu label「配置迁移」; icon `CloudSyncOutlined` (or `SwapOutlined`); place **after「接口管理」、before「调用日志」**. [ASSUMED]

### Endpoint selection (discretion)

**Self-contained multi-select Table on ConfigMigrationPage** (fetch `listEndpoints()`), not cross-page selection state carried from EndpointTable. Simpler routing; EndpointTable stays unchanged unless a convenience “导出选中” link is added later. [ASSUMED]

### ProblemDetail errors[] (discretion)

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Import validation failed",
  "code": "IMEX_VALIDATION",
  "errors": [
    { "path": "endpoints[2].config.responses", "message": "Exactly one response branch must have isDefault=true" },
    { "path": "schemaVersion", "message": "Unsupported schemaVersion: 99" }
  ]
}
```

Extend `GlobalExceptionHandler` for a dedicated `ImportValidationException`. [ASSUMED]

### Payload limit (discretion)

`mock.imex.max-bytes: 10485760` (10 MiB); enforce in service by measuring UTF-8 bytes of raw body or serialized document before apply. [ASSUMED]

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Mockoon proprietary export wrap | Direct environment JSON files | Mockoon ≥1.16 | Prefer flat versioned document, not nested “export envelope” [CITED: mockoon blog/docs] |
| WireMock file mappings dir | Admin JSON + UUID stubs | long-standing | Optional IDs + bulk replace mental model [CITED: wiremock stubbing] |
| Hand-written disposition headers | `ContentDisposition` builder | Spring 5+ | Safer filenames [CITED: Spring docs] |

**Deprecated/outdated:**
- Implementing foreign-tool import parsers in this phase: deferred / out of scope.
- Multipart-only upload when paste JSON is required: worse UX fit for D-14.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Field name `schemaVersion` (integer), initial `1` | Discretion / package | Rename later breaks early exports—document as v1 contract |
| A2 | Omit JPA `version` and audit fields from package | Package shape | If included, need clear ignore-on-import rules |
| A3 | Anonymize regenerates endpoint UUID **and** branch ids | Discretion | Share leaks branch correlation if only endpoint id anonymized |
| A4 | API prefix `/api/import-export/{export,preview,import}` all POST | Discretion | Planner may prefer GET export for “all”—POST still better for filters |
| A5 | 10 MiB max package size | Pitfalls | Too low for huge script bodies; tune via config |
| A6 | Replace confirm word is UI-only | Pitfalls | If product later wants server-side confirmToken, add then |
| A7 | Migration page owns multi-select; no EndpointTable change required | Discretion | Slightly less convenient from list page |
| A8 | Menu icon CloudSyncOutlined, order after endpoints | Discretion | Pure UX |
| A9 | Browser Blob download is sufficient (no File System Access API) | Stack | Fine for admin SPA |

**If this table is empty:** N/A — assumptions listed above need planner/user acceptance only where they touch product feel (A7/A8).

## Open Questions (RESOLVED)

1. **Should REPLACE preview list endpoints that will be deleted (local-only)?** — **RESOLVED**
   - What we know: D-15 focuses on conflict columns for merge; replace deletes all endpoints.
   - **Decision:** Show **count only** via `PreviewResponse.localEndpointCount` in the REPLACE impact Alert (`全量替换将删除本地全部端点（共 {N} 个）…` per UI-SPEC). No per-endpoint delete list and no conflict-action rows for local-only endpoints. Optional collapsed id/method/path list is out of scope for this phase.
   - Locked by: 11-UI-SPEC replace impact Alert; plans 11-05/11-06/11-08 (preview `localEndpointCount` + UI Alert).

2. **Empty `settings` in file while `importSettings=true`?** — **RESOLVED**
   - **Decision:** **Reject** the import/preview when `importSettings=true` and the package `settings` object is null/missing (`ImportValidationException` / IMEX_VALIDATION). If a settings object is present (including null field values), apply those values as the settings upsert does today. Do not silently clear to defaults.
   - Locked by: plan 11-06 import commit action (reject path); D-08/D-11 checkbox gating.

3. **Concurrent admin edits during import?** — **RESOLVED**
   - **Decision:** No optimistic locking or admin mutex for IMEX. Last-writer-wins after the import `@Transactional` commit; `registry.rebuild()` runs post-commit. Acceptable for v2.0 (no AUTH). Document as a known limitation in SUMMARY/ops notes if useful; do not add locking in Phase 11.
   - Locked by: existing admin open API model; D-10 transactional batch only (not cross-request isolation).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | Backend build/tests | ✓ | 21.0.11 | — |
| Maven | `mvn test` / `verify` | ✓ | 3.9.3 | — |
| Node.js | UI Vitest/Playwright | ✓ | v24.5.0 | — |
| Docker/Podman | Not required for IMEX H2 ITs | — | — | H2 RANDOM_PORT tests like `MockEndpointApiTest` |
| New npm/Maven libs | — | N/A | — | None needed |

**Missing dependencies with no fallback:** none

**Missing dependencies with fallback:** none

Step 2.6 note: Phase is code/config only atop existing runtimes.

## Validation Architecture

> `workflow.nyquist_validation` is **true** in `.planning/config.json` — section required.

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter via `spring-boot-starter-test` (Boot 4.1 / Jupiter 6); Vitest 4.1; Playwright 1.61 |
| Config file | `pom.xml` surefire/failsafe; `mock-board-ui/vitest.config.ts`; `mock-board-ui/playwright.config.ts` |
| Quick run command | `mvn -q -Dtest=ImportExportApiTest test` and `npm test -- ConfigMigrationPage` (from `mock-board-ui`) |
| Full suite command | `mvn verify` + `cd mock-board-ui && npm test && npm run test:e2e` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| IMEX-01 | Export all/selected includes schemaVersion + config/faults/settings | API (`*Test`) | `mvn -Dtest=ImportExportApiTest#exportIncludesSchemaVersion test` | ❌ Wave 0 |
| IMEX-01 | Anonymize regenerates IDs | unit/API | `mvn -Dtest=ImportExportApiTest#exportAnonymize test` | ❌ Wave 0 |
| IMEX-02 | Merge overwrite default; replace deletes then inserts | API | `mvn -Dtest=ImportExportApiTest#mergeAndReplace test` | ❌ Wave 0 |
| IMEX-02 / D-10 | Forced failure mid-replace rolls back | API | `mvn -Dtest=ImportExportApiTest#replaceRollback test` | ❌ Wave 0 |
| IMEX-03 | Preview returns ID vs path+method conflicts; no DB write | API | `mvn -Dtest=ImportExportApiTest#previewConflicts test` | ❌ Wave 0 |
| IMEX-04 | Unsupported schemaVersion → 400 ProblemDetail | API | `mvn -Dtest=ImportExportApiTest#rejectSchemaVersion test` | ❌ Wave 0 |
| IMEX-05 | UI shows validation error + success counts | Vitest/RTL | `npm test -- ConfigMigrationPage` | ❌ Wave 0 |
| IMEX-05 / D-09 | Replace disabled until input「替换」 | Vitest | `npm test -- ConfigMigrationPage` | ❌ Wave 0 |
| D-17 / SC-6 | Export → deleteAll → import → mock plane hit | IT / Playwright | `mvn -Dtest=ImportExportRoundTripIT test` + `npm run test:e2e -- imex.spec.ts` | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** targeted surefire + Vitest file for touched surface
- **Per wave merge:** `ImportExportApiTest` + `ConfigMigrationPage.test.tsx`
- **Phase gate:** Full `mvn verify` + UI unit + Playwright imex journey green before `/gsd-verify-work`

### Wave 0 Gaps

- [ ] `src/test/java/com/mockboard/admin/ImportExportApiTest.java` — IMEX-01..05 API behaviors (follow `MockEndpointApiTest` RestClient + RANDOM_PORT pattern) [VERIFIED: existing test style]
- [ ] `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — success criterion 6 (or fold into ApiTest if naming prefers `*Test` under surefire)
- [ ] `mock-board-ui/src/components/ConfigMigrationPage.test.tsx` — confirm word, preview table actions, error Alert, success summary
- [ ] `mock-board-ui/e2e/imex.spec.ts` — export → clear via API → import → call mock plane
- [ ] Shared fixture JSON under `src/test/resources/imex/` for golden package samples

*(Framework already installed — no Vitest/Playwright install Wave 0.)*

## Security Domain

> `security_enforcement` enabled; ASVS level 1 in config.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Admin API remains open (deployment-layer protection); document same as other `/api` |
| V3 Session Management | no | — |
| V4 Access Control | no | No RBAC in v2.0 |
| V5 Input Validation | yes | Bean Validation + `BranchConfigValidator` + schemaVersion gate + size limit |
| V6 Cryptography | no | No crypto in IMEX |
| V7 Error Handling | yes | ProblemDetail; no stack traces (`server.error.include-stacktrace=never`) [VERIFIED: application.yml] |
| V14 Configuration | yes | Do not expose H2 console; imex max-bytes config |

### Known Threat Patterns for import/export admin JSON

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Malicious script body in import | Elevation / RCE attempt | Existing GraalJS sandbox + `validateCompile` on import path |
| Oversized JSON | Denial of service | `mock.imex.max-bytes` reject |
| Header CRLF in imported config | Tampering / response splitting | Existing header CR/LF rejection in `BranchConfigValidator` |
| Accidental full wipe | Tampering / human error | UI confirm「替换」+ optional backup download (D-09/D-12) |
| Unauthenticated bulk write | Spoofing | Document deploy reverse-proxy auth; no new auth in phase |

## Project Constraints (from .cursor/rules/)

From `.cursor/rules/automated-testing.mdc` (alwaysApply):

- All new **features** and **UI behavior** must include automated tests in the **same change**.
- **Backend**: JUnit (`*Test.java`), integration (`*IT.java` via failsafe).
- **Frontend**: Vitest + RTL for components; Playwright for user journeys.
- Pure visual style/layout verification is **not** required (human UI-SPEC); interactive behavior **is** required (submit, validation, API errors, list refresh).
- Do not mark work complete without passing tests; bugfixes need regression tests.

Aligned with root `CONVENTIONS.md` Definition of Done (`mvn test`/`verify`, `npm test`/`test:e2e`).

## Sources

### Primary (HIGH confidence)

- Codebase: `MockEndpointController`, `MockEndpointService`, `MockConfig`, `GlobalSettings*`, `GlobalExceptionHandler`, `RouteRegistry`, `BranchConfigValidator`, `App.tsx`, `endpoints.ts`, `MockEndpointApiTest`, `application.yml`, `pom.xml`, `package.json`
- Spring Framework 7 Javadoc: `ContentDisposition` — https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/http/ContentDisposition.html
- `.planning/phases/11-config-import-export/11-CONTEXT.md` (D-01..D-18)
- `.planning/REQUIREMENTS.md` IMEX-01..05

### Secondary (MEDIUM confidence)

- Mockoon data files / sharing docs — versioned JSON share model (inspiration only)
- WireMock stubbing docs / stub-mapping schema — UUID + request/response (inspiration only)
- Ant Design Upload component docs — https://ant.design/components/upload

### Tertiary (LOW confidence)

- Exact Tomcat default max HTTP POST size under Boot 4.1 without overrides — treat as unbounded until measured; enforce app-level limit anyway [ASSUMED]

## Metadata

**Confidence breakdown:**

- Standard stack: **HIGH** — reuse verified existing stack; no new packages
- Architecture: **HIGH** — maps cleanly onto admin + rebuild seams; decisions locked
- Pitfalls: **HIGH** for transactional/rebuild/ID; **MEDIUM** for max body tuning

**Research date:** 2026-07-23
**Valid until:** 2026-08-23 (stable domain; revisit if admin auth or OpenAPI phase changes package shape)
