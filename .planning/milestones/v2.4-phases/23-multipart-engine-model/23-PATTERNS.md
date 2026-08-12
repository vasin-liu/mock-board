# Phase 23: Multipart Engine + Model - Pattern Map

**Mapped:** 2026-08-09
**Files analyzed:** 21
**Analogs found:** 21 / 21

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `dispatch/RequestBodyReader.java` | utility | transform / file-I/O | itself (multipart early-return) + bounded `readBounded` | exact (extend in place) |
| `dispatch/MockDispatchFilterConfig.java` | config | request-response | itself (`requestBodyReader` `@Value` wiring) | exact |
| `config/DualConnectorConfig.java` | config | request-response | itself (`TomcatServletWebServerFactory` customizer) | exact |
| `engine/matching/BodyMatchType.java` | model | — | itself (`JSON_ASSERT` additive enum) | exact |
| `engine/matching/MultipartFieldOp.java` | model | — | `engine/matching/JsonAssertOp.java` | exact |
| `domain/MockConfig.java` (`BodyRule` / `MultipartFieldRule`) | model | CRUD wire | `BodyRule` + `BodyAssert` additive records | exact |
| `engine/matching/BodyMatcher.java` | service | transform / request-response | itself (`JSON_ASSERT` match + diagnose) | exact |
| `admin/dto/FailedAssertDetail.java` | model | request-response | itself (`assertFailure` / `bodyTypeFailure` factories) | exact |
| `engine/matching/NearMissDiagnostics.java` | service | transform | itself (`diagnoseBody` + `bodyCost`) | exact |
| `admin/BranchConfigValidator.java` | service | CRUD / validation | itself (`validateJsonAssert` + indexed `ErrorEntry`) | exact |
| `logging/AttributionBuilder.java` | utility | transform | itself (`summarizeBodyRule` JSON_ASSERT branch) | exact |
| `dispatch/RequestSnapshotCapture.java` | utility | transform | itself (`capture` truncate + honesty flags) | exact |
| `src/main/resources/application.yml` | config | — | itself (`mock.matching.request-body-max-bytes` / snapshot knobs) | exact |
| `dispatch/RequestBodyReaderTest.java` | test | transform | itself (`returnsNullForMultipart` — invert) | exact |
| `engine/matching/BodyMatcherTest.java` | test | transform | itself (JSON_ASSERT op matrix + diagnose) | exact |
| `admin/BranchConfigValidatorTest.java` | test | CRUD | itself (ASSERT indexed-path validation) | role-match |
| `domain/BodyRuleMultipartSerdeTest.java` | test | CRUD | `domain/BodyRuleJsonAssertSerdeTest.java` | exact |
| `admin/ImportExportApiTest.java` | test | CRUD | itself (`rejectUnknownBodyMatchType` + schemaVersion 1) | exact |
| `dispatch/MultipartDispatchIT.java` | test | request-response | `dispatch/BranchDispatchIT.java` (`jsonAssertExistsAndEqHitsBranch`) | exact |
| `logging/AttributionBuilderTest.java` | test | transform | itself (`jsonAssertBodyRuleSummarizesPathAndOpPairs`) | exact |
| `dispatch/RequestSnapshotCaptureTest.java` | test | transform | itself (truncate / null-body honesty) | exact |

## Pattern Assignments

### `dispatch/RequestBodyReader.java` (utility, transform / file-I/O)

**Analog:** `src/main/java/com/mockboard/dispatch/RequestBodyReader.java` (extend in place)

**Imports / ownership pattern** (lines 1–27): sole mock-plane body gate; constructor takes max-bytes cap from config bean.

**Landmine to kill** (lines 29–36) — today multipart returns `null`; Phase 23 must return a non-null Parts-aware snapshot:
```java
public record BodySnapshot(byte[] rawBytes, String decodedText, String contentType) {}

@Nullable
public BodySnapshot read(HttpServletRequest request) throws IOException {
    String contentType = request.getContentType();
    if (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
        return null; // REPLACE: Parts path under hard caps — never null for multipart/*
    }
```

**Bounded-buffer / soft-fail pattern** (lines 62–76) — reuse for per-part / total caps (stop reading; do not throw 500):
```java
@Nullable
private static byte[] readBounded(InputStream input, int maxBytes) throws IOException {
    // ... accumulate; if total > maxBytes return null (caller soft-misses)
}
```

**Copy for planner:** Enrich `BodySnapshot` with `List<MultipartPartView>` + overflow flags (RESEARCH Pattern 1). Multipart path: `request.getParts()` only — never dual-read `getInputStream()`. On over-cap / `IllegalStateException` / `ServletException` → non-null snapshot with `multipartOverflow=true`. Non-multipart keeps `rawBytes`/`decodedText` path unchanged.

---

### `dispatch/MockDispatchFilterConfig.java` (config, request-response)

**Analog:** `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java`

**Cap injection pattern** (lines 30–34):
```java
@Bean
public RequestBodyReader requestBodyReader(
        @Value("${mock.matching.request-body-max-bytes:1048576}") int maxBytes) {
    return new RequestBodyReader(maxBytes);
}
```

**Copy for planner:** Extend bean ctor/`@Value` for `multipart-max-parts` / `multipart-max-part-bytes` (same style). Snapshot knobs already wired on `mockDispatchFilter` (lines 64–66) — leave that pattern; multipart summary lives in `RequestSnapshotCapture`.

---

### `config/DualConnectorConfig.java` (config, request-response)

**Analog:** `src/main/java/com/mockboard/config/DualConnectorConfig.java`

**Tomcat factory customizer pattern** (lines 25–32):
```java
@Bean
public WebServerFactoryCustomizer<TomcatServletWebServerFactory> mockPortConnectorCustomizer(
        @Value("${mock.port:8081}") int mockPort) {
    return factory -> {
        Connector connector = new Connector("org.apache.coyote.http11.Http11NioProtocol");
        connector.setPort(mockPort);
        factory.addAdditionalConnectors(connector);
    };
}
```

**Copy for planner:** Same customizer (or sibling bean) must also set `context.setAllowCasualMultipartParsing(true)` so Filter-time `getParts()` works when the mock Filter terminates before `DispatcherServlet`. Align Boot `spring.servlet.multipart.max-*` with `mock.matching.request-body-max-bytes` in yml (RESEARCH Pattern 3).

---

### `engine/matching/BodyMatchType.java` + `MultipartFieldOp.java` (model)

**Analogs:** `BodyMatchType.java`, `JsonAssertOp.java`

**Enum additive pattern** (`BodyMatchType.java` lines 6–13):
```java
public enum BodyMatchType {
    JSON_EQUAL,
    JSON_SUBSET,
    JSON_PATH,
    JSON_ASSERT,
    CONTAINS,
    REGEX
    // ADD: MULTIPART_FIELDS
}
```

**Op enum pattern** (`JsonAssertOp.java` lines 6–14) — mirror for multipart:
```java
public enum JsonAssertOp {
    EXISTS,
    NOT_EXISTS,
    EMPTY,
    NOT_EMPTY,
    EQ,
    CONTAINS,
    REGEX
}
```

**Copy for planner:** New `MultipartFieldOp` with `PRESENT | EQUALS | CONTAINS | FILENAME_EQUALS` (+ optional `FILENAME_CONTAINS` only if cheap). Keep default Jackson fail-loud enum deser (COMPAT-01) — do not `@JsonEnumDefaultValue` / silent drop.

---

### `domain/MockConfig.java` — `BodyRule` / `MultipartFieldRule` (model, CRUD wire)

**Analog:** `src/main/java/com/mockboard/domain/MockConfig.java` lines 258–268

**Additive record pattern** (Phase 13 `asserts` / `assertGroups`):
```java
public record BodyRule(
        BodyMatchType type,
        @Size(max = 1_048_576) String value,
        JsonSemanticMode semanticMode,
        List<BodyAssert> asserts,
        List<List<BodyAssert>> assertGroups) {}
        // ADD 6th component: List<MultipartFieldRule> multipartFields

public record BodyAssert(String path, JsonAssertOp op, String value) {}
// ADD: public record MultipartFieldRule(String name, MultipartFieldOp op, String value) {}
```

**Copy for planner:** Grep and update every `new MockConfig.BodyRule(` / `new BodySnapshot(` call site (Pitfall 6). Legacy JSON_* / CONTAINS / REGEX rows keep `multipartFields == null`.

---

### `engine/matching/BodyMatcher.java` (service, transform)

**Analog:** itself — `JSON_ASSERT` switch + diagnose factories

**Switch / soft-miss pattern** (lines 35–54):
```java
return switch (rule.type()) {
    case JSON_EQUAL -> jsonEqual(rule, snapshot, objectMapper);
    case JSON_SUBSET -> jsonSubset(rule, snapshot, objectMapper);
    case JSON_PATH -> jsonPath(rule, snapshot);
    case JSON_ASSERT -> jsonAssert(rule, snapshot, objectMapper);
    case CONTAINS -> snapshot.decodedText().contains(rule.value());
    case REGEX -> matchesRegex(snapshot.decodedText(), rule.value(), compiledRegex);
    // ADD: case MULTIPART_FIELDS -> multipartFields(rule, snapshot);
};
```

**Diagnose dispatch** (lines 67–86) — extend so `MULTIPART_FIELDS` gets per-field details like `JSON_ASSERT`, not `bodyTypeFailure` only:
```java
if (rule.type() == BodyMatchType.JSON_ASSERT) {
    return diagnoseJsonAssert(rule, snapshot, objectMapper);
}
// ADD: if (rule.type() == BodyMatchType.MULTIPART_FIELDS) return diagnoseMultipartFields(...);
```

**Chinese per-row detail pattern** (lines 189–213):
```java
String core = String.format(Locale.ROOT, "%s %s 期望=%s 实际=%s", ...);
return FailedAssertDetail.assertFailure(groupIndex, row.path(), opName, expected, actual, summary);
```

**Copy for planner:** AND-fold `multipartFields`; empty list → `false`; first-part-wins on duplicate names; missing/unavailable/overflow → soft miss; overflow diagnose distinct from field-missing (D-13). Prefer `FailedAssertDetail` factory with `type="MULTIPART_FIELDS"` (`path`=field name). Never fall back to CONTAINS on raw boundary text.

---

### `admin/dto/FailedAssertDetail.java` (model, request-response)

**Analog:** itself lines 9–31

```java
public record FailedAssertDetail(
        int groupIndex, String path, String op, String expected, String actual, String summary, String type) {

    public static FailedAssertDetail assertFailure(
            int groupIndex, String path, String op, String expected, String actual, String summary) {
        return new FailedAssertDetail(groupIndex, path, op, expected, actual, summary, "JSON_ASSERT");
    }

    public static FailedAssertDetail bodyTypeFailure(String type, String summary) {
        return new FailedAssertDetail(-1, null, null, null, null, summary, type);
    }
}
```

**Copy for planner:** Add `multipartFieldFailure(...)` (or reuse `assertFailure` with `type="MULTIPART_FIELDS"`) so NearMiss / try-match keep the same DTO shape — no string-only diagnose path.

---

### `engine/matching/NearMissDiagnostics.java` (service, transform)

**Analog:** itself lines 118–138

```java
return BodyMatcher.diagnose(rule, request.bodySnapshot(), objectMapper, branch.bodyRegexPattern());

private static int bodyCost(MockConfig.BodyRule rule, List<FailedAssertDetail> failedBody) {
    if (rule.type() == BodyMatchType.JSON_ASSERT) {
        return failedBody.size();
    }
    return 1;
}
```

**Copy for planner:** Orchestration unchanged if diagnose returns multipart details. Optional: treat `MULTIPART_FIELDS` like `JSON_ASSERT` for `bodyCost` (`failedBody.size()`) — RESEARCH A1.

---

### `admin/BranchConfigValidator.java` (service, CRUD / validation)

**Analog:** itself `validateJsonAssert` + indexed paths (lines 79–241)

**Type-gated entry** (lines 83–92):
```java
if (bodyRule == null || bodyRule.type() != BodyMatchType.JSON_ASSERT) {
    return;
}
```

**≥1 row + indexed ErrorEntry** (lines 145–150, 163–185):
```java
errors.add(new ImportValidationException.ErrorEntry(
        assertsPath, "JSON_ASSERT requires at least one assert"));
// row: responses[i].bodyRule.asserts[j].path / .op / .value
```

**Value-required-by-op** (lines 212–225):
```java
boolean valueRequired =
        op == JsonAssertOp.EQ || op == JsonAssertOp.CONTAINS || op == JsonAssertOp.REGEX;
if (value == null || value.isBlank()) {
    errors.add(new ImportValidationException.ErrorEntry(
            base + ".value", "value is required for " + op.name()));
}
```

**Copy for planner:** Parallel `validateMultipartFields`: ≥1 field; non-blank `name`; non-null `op`; `value` required for EQUALS / CONTAINS / FILENAME_*; reject unknown ops; paths like `responses[i].bodyRule.multipartFields[j].name`.

---

### `logging/AttributionBuilder.java` (utility, transform)

**Analog:** itself `summarizeBodyRule` (lines 191–218)

```java
if (bodyRule.type() == BodyMatchType.JSON_ASSERT) {
    String parts = asserts.stream()
            .map(a -> a.path() + " " + a.op().name())
            .collect(Collectors.joining(" && "));
    return "body json_assert " + parts;
}
return String.format(Locale.ROOT, "body %s %s",
        bodyRule.type().name().toLowerCase(Locale.ROOT), bodyRule.value());
```

**Copy for planner:** Multipart branch e.g. `body multipart name PRESENT && token EQUALS` (D-15). Mirror test in `AttributionBuilderTest.jsonAssertBodyRuleSummarizesPathAndOpPairs`.

---

### `dispatch/RequestSnapshotCapture.java` (utility, transform)

**Analog:** itself lines 41–61

```java
BodySnapshot body = matchRequest.bodySnapshot();
if (body != null && body.decodedText() != null) {
    // UTF-8 truncate → truncated=true
}
return new RequestSnapshotPayload(query, headers, bodyText, true, truncated);
```

**Copy for planner:** When parts present, do **not** persist full binary payloads. Persist multipart-safe summary JSON in `bodyText` + `truncated=true` when any file/omission (RESEARCH A3 / D-17). Snapshot-off → leave columns null (Phase 20 contract). Still never re-read servlet stream.

---

### `src/main/resources/application.yml` (config)

**Analog:** itself `mock.matching` / `mock.logs` blocks

```yaml
mock:
  matching:
    request-body-max-bytes: ${MOCK_REQUEST_BODY_MAX_BYTES:1048576}
  logs:
    snapshot-enabled: ${MOCK_LOG_SNAPSHOT_ENABLED:false}
    snapshot-body-max-bytes: ${MOCK_LOG_SNAPSHOT_BODY_MAX_BYTES:65536}
```

**Copy for planner:** Add `multipart-max-parts` / `multipart-max-part-bytes` beside `request-body-max-bytes`; align `spring.servlet.multipart.max-file-size` / `max-request-size` with total body cap (RESEARCH Pattern 3 yaml).

---

### Tests

#### `RequestBodyReaderTest` — invert landmine

**Analog:** lines 68–76
```java
@Test
void returnsNullForMultipart() throws IOException {
    // INVERT: expect non-null BodySnapshot with parts / overflow flags
    assertThat(reader.read(request)).isNull();
}
```

#### `BodyMatcherTest` — op matrix + Chinese diagnose

**Analog:** JSON_ASSERT op-matrix section + diagnose tests (lines 110+, 289–374)
- Helpers: `assertRule(...)`, `snapshot(...)`, AssertJ on `FailedAssertDetail.path/op/summary`
- Freeze Chinese overflow vs missing strings in assertions (Phase 13/21 pattern)

#### `BodyRuleMultipartSerdeTest` (NEW)

**Analog:** `BodyRuleJsonAssertSerdeTest.java` lines 20–45
```java
var rule = new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, List.of(...), null);
String json = MAPPER.writeValueAsString(rule);
MockConfig.BodyRule restored = MAPPER.readValue(json, MockConfig.BodyRule.class);
```
Mirror for `MULTIPART_FIELDS` + `multipartFields`; also prove legacy types keep `multipartFields` null.

#### `ImportExportApiTest` — fail-loud + round-trip

**Analog:** `rejectUnknownBodyMatchType` lines 631–678
```java
bodyRule.put("type", "NOT_A_REAL_TYPE");
// POST .../preview → HttpStatus.BAD_REQUEST ProblemDetail
```
Add: round-trip `MULTIPART_FIELDS`; unknown `MultipartFieldOp` fail-loud; stay `schemaVersion: 1`.

#### `MultipartDispatchIT` (NEW)

**Analog:** `BranchDispatchIT` dual-port + body-rule hit (lines 34–51, 318–328 pattern)
```java
@DynamicPropertySource
static void registerMockPort(DynamicPropertyRegistry registry) {
    mockPort = findFreePort();
    registry.add("mock.port", () -> mockPort);
}
private RestClient mockClient() {
    return RestClient.create("http://localhost:" + mockPort);
}
// postEndpointWithBranches + mockClient().post().contentType(...).body(...).exchange(...)
```
**Copy for planner:** Prefer RestClient + `MultiValueMap` multipart (project IT style), not MockMvc. Seed branch with `MULTIPART_FIELDS` PRESENT/EQUALS; assert branch hit. Separate over-cap soft-miss case.

#### `AttributionBuilderTest` / `RequestSnapshotCaptureTest` / `BranchConfigValidatorTest`

Extend existing classes with one multipart case each — same AssertJ / helper style as JSON_ASSERT coverage already in those files.

## Shared Patterns

### Soft miss (never 500 from matcher / over-cap)
**Source:** `BodyMatcher` diagnose catch (lines 83–85); `RequestBodyReader` null-on-oversize (lines 38–42); CONTEXT D-05
**Apply to:** Parts parse failures, overflow flags, `MULTIPART_FIELDS` match/diagnose
```java
} catch (RuntimeException ex) {
    // Soft-miss parity with matches() — never throw from diagnose
    return List.of(FailedAssertDetail.bodyTypeFailure(rule.type().name(), summarizeBodyMiss(rule)));
}
```

### Additive schemaVersion 1 + fail-loud enums
**Source:** `ImportExportApiTest.rejectUnknownBodyMatchType`; `BodyRuleJsonAssertSerdeTest`
**Apply to:** `BodyMatchType.MULTIPART_FIELDS`, `MultipartFieldOp`, IMEX round-trip tests
- Stay schemaVersion 1; unknown type/op → HTTP 400 ProblemDetail; never silent drop

### ProblemDetail indexed validation errors
**Source:** `BranchConfigValidator` + `ImportValidationException.ErrorEntry`
**Apply to:** `MULTIPART_FIELDS` save checks (D-14)
- Paths: `responses[i].bodyRule.multipartFields[j].{name,op,value}`

### Cap wiring via `@Value` + yml/env
**Source:** `MockDispatchFilterConfig.requestBodyReader`; `application.yml` `mock.matching.*`
**Apply to:** part-count / per-part / total multipart caps

### Dual-port RestClient IT
**Source:** `BranchDispatchIT` / `MockDispatchIT`
**Apply to:** `MultipartDispatchIT` live mock.port proof (Wave 0 Parts enablement + MPART-02)

### Op matrix as help source of truth
**Source:** `BodyMatcherTest` JSON_ASSERT matrix (Phase 13 → Phase 24 help)
**Apply to:** multipart PRESENT/EQUALS/CONTAINS/FILENAME_EQUALS (+ overflow diagnose strings)

### Single normalization carrier
**Source:** RESEARCH Pattern 1; `MatchRequest.bodySnapshot()` → `BodyMatcher` / `RequestSnapshotCapture` / `NearMissDiagnostics`
**Apply to:** All match/diagnose/snapshot work — no parallel multipart matcher bypassing `BranchSelector`

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| — | — | — | None. Tomcat `allowCasualMultipartParsing` is new *API call* but mounts on existing `DualConnectorConfig` customizer; Parts parse extends `RequestBodyReader`. |

## Metadata

**Analog search scope:** `src/main/java/com/mockboard/{dispatch,engine/matching,domain,admin,logging,config}`, `src/test/java/com/mockboard/{dispatch,engine/matching,domain,admin,logging}`, `src/main/resources/application.yml`
**Files scanned:** ~25 primary seams (+ IT helpers)
**Pattern extraction date:** 2026-08-09
