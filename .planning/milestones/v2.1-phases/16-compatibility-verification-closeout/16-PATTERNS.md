# Phase 16: Compatibility + Verification Closeout - Pattern Map

**Mapped:** 2026-07-30
**Files analyzed:** 6
**Analogs found:** 6 / 6

Phase is docs+tests closeout only: extend IMEX IT, optional fail-loud ApiTest, EndpointDrawer TS2345 fix, `docs/imex-compatibility.md` + README link. No new UI/API surfaces. COMPAT-02 suites (`BodyMatcherTest`, `BranchDispatchIT`, filtered Vitest) are **re-run only** — not pattern-mapped as new deliverables.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` | test | request-response | **self** + `BranchDispatchIT` (BodyRule seed) | exact (extend self) |
| `src/test/java/com/mockboard/admin/ImportExportApiTest.java` | test | request-response | **self** (`rejectSchemaVersion`) | exact (extend self) |
| `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` | test | transform | **self** (serde unit) | exact (optional alt) |
| `mock-board-ui/src/components/EndpointDrawer.test.tsx` | test | request-response | **self** L206–210 + `endpoints.ts` types | exact (one-line fix) |
| `docs/imex-compatibility.md` | config | file-I/O | `docs/DEPLOY.md` | role-match |
| `README.md` | config | file-I/O | **self** Deployment link block | exact |

Optional fixture (discretion): `src/test/resources/imex/unknown-body-type.json` → analog `src/test/resources/imex/unsupported-schema.json` (exact). Prefer inline Map builders in ApiTest when possible; RoundTripIT should use typed `MockConfig` builders (existing pattern).

## Pattern Assignments

### `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` (test, request-response)

**Analog (wipe/export/import/LIVE):** same file — `exportWipeImportMockHit`  
**Analog (BodyRule / JSON_ASSERT seed + mock POST):** `src/test/java/com/mockboard/dispatch/BranchDispatchIT.java`  
**Analog (legacy JSON_PATH serde expectations):** `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java`

**Imports pattern** (RoundTripIT lines 1–25 + BranchDispatchIT matching imports):
```java
import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.JsonAssertOp;
import com.mockboard.engine.matching.JsonSemanticMode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
// AssertJ + UUID + List as in existing IT
```

**Core wipe → import → LIVE pattern** (ImportExportRoundTripIT lines 113–184) — copy structure; do not invent a new IMEX subsystem:
```java
// Export selected IDs → assert schemaVersion == 1
ResponseEntity<Map<String, Object>> exported =
        client.post()
                .uri(imexBase() + "/export")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("endpointIds", List.of(endpointId.toString()), "includeSettings", false))
                .retrieve()
                .toEntity(JSON_MAP);
assertThat(exported.getBody().get("schemaVersion")).isEqualTo(1);

// Wipe REPLACE empty → re-import exported document → mock-plane hit
```

**BodyRule construction pattern** (BranchDispatchIT lines 319–367) — seed JSON_ASSERT branch:
```java
MockConfig.BodyRule assertRule =
        new MockConfig.BodyRule(
                BodyMatchType.JSON_ASSERT,
                null,
                null,
                List.of(
                        new MockConfig.BodyAssert("$.user", JsonAssertOp.EXISTS, null),
                        new MockConfig.BodyAssert("$.id", JsonAssertOp.EQ, "\"u1\"")));
MockConfig.ResponseBranch matchBranch =
        new MockConfig.ResponseBranch(
                UUID.randomUUID().toString(),
                null,
                true,
                null,
                false,
                null,
                null,
                assertRule,  // bodyRule slot
                200,
                "text/plain",
                null,
                MockConfig.BodyMode.STATIC,
                "matched-exists-eq",
                null,
                null,
                null,
                null);
```

**Legacy JSON_PATH sibling expectations** (BodyRuleJsonAssertSerdeTest lines 46–57) — after re-import, admin GET must keep:
```java
assertThat(restored.type()).isEqualTo(BodyMatchType.JSON_PATH);
assertThat(restored.value()).isEqualTo("$.a");
assertThat(restored.asserts()).isNull(); // no forced rewrite to JSON_ASSERT
```

**New test shape (D-06) — combine analogs:**
1. Create endpoint A with `JSON_ASSERT` + asserts (BranchDispatchIT seed).
2. Create endpoint B with `JSON_PATH` value `"$.legacy"` / `asserts=null` (serde test expectations).
3. Export both IDs → assert `schemaVersion == 1` (RoundTripIT).
4. REPLACE wipe empty → re-import exported package (RoundTripIT).
5. GET A: `type=JSON_ASSERT`, asserts unchanged; GET B: `type=JSON_PATH`, not rewritten.
6. Mock POST to A with matching body → expected branch body (BranchDispatchIT mock POST + RoundTripIT `mockHit`).

**Anti-patterns:** Do not bump `CURRENT_SCHEMA_VERSION`; do not rewrite `JSON_PATH`→`JSON_ASSERT` on import; prefer inline typed builders over new fixture JSON for RoundTripIT.

---

### `src/test/java/com/mockboard/admin/ImportExportApiTest.java` (test, request-response) — optional D-05

**Analog:** same file — `rejectSchemaVersion` (lines 607–625) + `loadFixture` (894–897) + `packageWithEndpoint` Map builders (812–841)

**Fail-loud preview pattern** (lines 607–625) — copy for unknown `bodyRule.type`:
```java
@Test
void rejectSchemaVersion() throws IOException {
    String unsupported = loadFixture("imex/unsupported-schema.json");
    ResponseEntity<Map<String, Object>> response =
            client.post()
                    .uri(imexBase() + "/preview")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_PROBLEM_JSON)
                    .body("{\"document\":" + unsupported + ",\"strategy\":\"MERGE\"}")
                    .exchange(
                            (req, res) ->
                                    ResponseEntity.status(res.getStatusCode())
                                            .body(res.bodyTo(JSON_MAP)));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    Map<String, Object> problem = response.getBody();
    assertThat(problem).isNotNull();
    assertThat(problem.get("code")).isEqualTo("IMEX_VALIDATION");
}
```

**Critical assertion difference for unknown enum (Pitfall 3):**
- Schema mismatch → `ImportValidationException` → `code=IMEX_VALIDATION` (as above).
- Unknown `bodyRule.type` → Jackson `HttpMessageNotReadableException` → Spring default ProblemDetail via `ResponseEntityExceptionHandler`.
- **Assert:** HTTP 400 + ProblemDetail body present; **do not** require `code=IMEX_VALIDATION` (GlobalExceptionHandler only sets `code` for `ImportValidationException` — lines 62–72).

**Fixture pattern** (`src/test/resources/imex/unsupported-schema.json`) — if using classpath fixture, clone shape with `schemaVersion: 1` and `"bodyRule": { "type": "NOT_A_REAL_TYPE" }` on a response branch. Or build document inline via `packageWithEndpoint`-style HashMaps and inject `bodyRule`.

**Prefer preview** (no persist) over import with side effects — matches existing fail-closed tests.

---

### `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` (test, transform) — optional unit alt

**Analog:** same file — ObjectMapper round-trip / legacy path (lines 16–71)

**Unit deserialize fail pattern** (extend with AssertJ thrownBy):
```java
private static final ObjectMapper MAPPER = new ObjectMapper();

@Test
void unknownBodyMatchTypeFailsDeserialize() {
    assertThatThrownBy(() ->
            MAPPER.readValue(
                    "{\"type\":\"NOT_A_REAL_TYPE\",\"value\":null}",
                    MockConfig.BodyRule.class))
            .isInstanceOf(Exception.class); // Jackson InvalidFormat / DatabindException
}
```

**Recommendation (from RESEARCH):** Prefer HTTP-level `ImportExportApiTest` so ProblemDetail visibility matches D-04 operator wording; this unit test is acceptable minimum if IT flaky.

---

### `mock-board-ui/src/components/EndpointDrawer.test.tsx` (test, request-response)

**Analog:** same file L206–210 (typed update failure mock) + `mock-board-ui/src/api/endpoints.ts` L109–115

**Type contract** (`endpoints.ts` lines 109–115):
```typescript
export type CreateEndpointResult =
  | { ok: true; duplicateWarning?: boolean }
  | { ok: false; status: number; detail?: string; branchId?: string }

export type UpdateEndpointResult =
  | { ok: true; endpoint: Endpoint }
  | { ok: false; status: number; conflict?: boolean; detail?: string; branchId?: string }
```

**Asymmetry (Pitfall 5):** `createEndpoint` success `{ ok: true }` is valid; `updateEndpoint` success **requires** `endpoint`. Only fix the update mock.

**Broken line (963) → fix:**
```typescript
// BEFORE (TS2345):
const updateSpy = vi.spyOn(endpointsApi, 'updateEndpoint').mockResolvedValue({ ok: true })

// AFTER — reuse fixture already in describe block (editEndpointWithAssert @ L889):
const updateSpy = vi
  .spyOn(endpointsApi, 'updateEndpoint')
  .mockResolvedValue({ ok: true, endpoint: editEndpointWithAssert })
```

**Do not:** redesign EndpointDrawer; change create spies; broaden typing of `UpdateEndpointResult`.

**Verify after fix:** `npx tsc -p tsconfig.app.json --noEmit` and filtered Vitest including `EndpointDrawer.test.tsx`.

---

### `docs/imex-compatibility.md` (config, file-I/O) — NEW

**Analog:** `docs/DEPLOY.md` (operator-facing durable docs)

**Docs structure pattern** (DEPLOY.md lines 1–25):
```markdown
# mock-board Deployment Guide

## Overview
...
## H2 local development
...
| Setting | Value |
|---------|-------|
```

**Content outline for COMPAT-01 (D-04) — copy section style, not deployment content:**
```markdown
# IMEX compatibility (schemaVersion 1)

## Additive fields
- Packages stay on schemaVersion 1 (`ConfigPackageDocument.CURRENT_SCHEMA_VERSION`)
- `JSON_ASSERT` + `asserts[]` are additive on BodyRule — no schema bump

## Older runtimes
- Must fail import clearly on unknown `bodyRule.type`
- Must NEVER silently strip `JSON_ASSERT` / asserts
- Silent strip is a **bug**, not a compatibility feature

## Mechanism
- `ConfigPackageDocument`: `@JsonIgnoreProperties(ignoreUnknown = false)` (top-level)
- `MockConfig`: `ignoreUnknown = true` (unknown **keys** only)
- `BodyMatchType` enum: unknown **values** fail Jackson deserialize (intended fail-loud)

## Operator UI
- Config Migration page — no MERGE redesign in this phase
```

**Canonical annotation facts to cite accurately:**
- `ConfigPackageDocument.java` L15–23: `ignoreUnknown=false`, `CURRENT_SCHEMA_VERSION = 1`
- `MockConfig.java` L30–33: class-level `ignoreUnknown=true`

---

### `README.md` (config, file-I/O)

**Analog:** existing Deployment section (lines 1–9)

**Link pattern:**
```markdown
## Deployment

See **[docs/DEPLOY.md](docs/DEPLOY.md)** for ...
```

**Add sibling section** (title discretion: Compatibility / Import-Export):
```markdown
## Compatibility / Import-Export

See **[docs/imex-compatibility.md](docs/imex-compatibility.md)** for schemaVersion 1 additive rules,
JSON_ASSERT round-trip expectations, and older-runtime fail-loud (never silent strip).
```

Keep README short — one link + one sentence, matching Deployment brevity.

---

## Shared Patterns

### IMEX IT harness (`@SpringBootTest` + RestClient + mock.port)
**Source:** `ImportExportRoundTripIT.java` L31–65, `ImportExportApiTest.java` L44–91  
**Apply to:** RoundTripIT extension; optional ApiTest unknown-type  
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
// @DynamicPropertySource registers free mock.port
// admin: http://localhost:{serverPort}/api/...
// mock plane: http://localhost:{mockPort}/...
```

### AssertJ + HTTP status assertions
**Source:** all existing admin ITs  
**Apply to:** new RoundTrip / ApiTest methods  
```java
assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK); // or BAD_REQUEST
assertThat(exported.getBody().get("schemaVersion")).isEqualTo(1);
```

### ProblemDetail fail-loud (schema vs Jackson enum)
**Source:** `ImportExportApiTest.rejectSchemaVersion` + `GlobalExceptionHandler` L62–72  
**Apply to:** optional unknown-type test + docs wording  
- Service validation → `IMEX_VALIDATION` code property  
- Jackson enum bind failure → 400 ProblemDetail, **code may be absent**

### BodyRule / BodyAssert typed constructors
**Source:** `MockConfig.java` L258–267; `BranchDispatchIT` / `BodyRuleJsonAssertSerdeTest`  
**Apply to:** RoundTripIT seed endpoints  
```java
public record BodyRule(
        BodyMatchType type,
        String value,
        JsonSemanticMode semanticMode,
        List<BodyAssert> asserts) {}
public record BodyAssert(String path, JsonAssertOp op, String value) {}
```

### Frontend update mock typing
**Source:** `endpoints.ts` UpdateEndpointResult; EndpointDrawer conflict mock L206–210  
**Apply to:** D-09 fix only  
```typescript
| { ok: true; endpoint: Endpoint }
```

### Verify commands (re-run, not new files)
**Source:** 16-RESEARCH.md Validation Architecture  
**Apply to:** closeout verify plan — always `.\build.ps1` (host JAVA may be 8); Vitest `maxWorkers=1` + `pool=threads`; IT-only skip npm flags.

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| — | — | — | None — all Phase 16 touch points have exact or role-match analogs |

## Metadata

**Analog search scope:** `src/test/java/com/mockboard/admin/`, `src/test/java/com/mockboard/dispatch/`, `src/test/java/com/mockboard/domain/`, `src/main/java/com/mockboard/domain/`, `src/main/java/com/mockboard/admin/`, `src/test/resources/imex/`, `docs/`, `README.md`, `mock-board-ui/src/components/`, `mock-board-ui/src/api/`  
**Files scanned:** ~15 primary + 4 IMEX fixtures  
**Pattern extraction date:** 2026-07-30
