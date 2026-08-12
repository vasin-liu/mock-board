# Phase 23: Multipart Engine + Model - Research

**Researched:** 2026-08-09
**Domain:** Servlet multipart parse + body-match engine (MPART-02..05)
**Confidence:** HIGH (codebase seams + locked CONTEXT); MEDIUM (Tomcat Filter `getParts` enablement details)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
### Parts parse ownership (kill silent null)
- **D-01:** When `Content-Type` starts with `multipart/`, `RequestBodyReader` **must not return `null`**. Parse via servlet `Part` API into a structured parts view under hard caps. Non-multipart keeps today’s bounded raw/decoded text path.
- **D-02:** Single ownership: multipart Content-Type → Parts path only; **never** dual-read the input stream as raw bytes. Prefer **zero new Maven dependencies** (STACK). Introduce Commons FileUpload / mime4j only if research during planning proves Tomcat `getParts()` unusable on the mock plane.
- **D-03:** Extend the body carrier so match/diagnose/snapshot share one normalization (research Pattern 1). Prefer enriching `BodySnapshot` (or a tightly coupled sibling reachable from `MatchRequest`) with `List<MultipartPartView>` + overflow/truncation flags — do not invent a parallel match pipeline that bypasses `BranchSelector` → `BodyMatcher`.

### Hard caps (MPART-04)
- **D-04:** Enforce configurable hard caps (yml/env, same style as `mock.request-body-max-bytes`):
  - **max part count** default **32**
  - **max bytes per part** default **65536** (64 KiB) for buffered text/metadata used in matching
  - **max total multipart bytes** default aligned with **`mock.request-body-max-bytes`** (1 MiB) or a dedicated key documented beside it
  Caps apply at parse time — never buffer unbounded file bytes for matching.
- **D-05:** Over-cap / parse failure → **soft branch miss** (never 500). Stop reading further parts; set an overflow/truncated flag on the parts view; Chinese diagnose must explain the cap (usable by near-miss later). Do **not** introduce a new mock-plane HTTP 413 as the primary match outcome (would change upload contract for all traffic).
- **D-06:** Full binary file equality is **out of scope**. File parts participate as presence (+ optional filename) only.

### Wire shape & operators (engine source of truth)
- **D-07:** Add `BodyMatchType.MULTIPART_FIELDS` (name locked for IMEX). Extend `BodyRule` additively with `List<MultipartFieldRule> multipartFields` (4th/5th component alongside `asserts` / `assertGroups`). Legacy JSON_* / CONTAINS / REGEX rows unchanged.
- **D-08:** Suggested wire shape (planner may refine field names; semantics locked):
  ```json
  {
    "type": "MULTIPART_FIELDS",
    "multipartFields": [
      { "name": "token", "op": "EQUALS", "value": "abc" },
      { "name": "file", "op": "PRESENT" },
      { "name": "file", "op": "FILENAME_EQUALS", "value": "a.pdf" }
    ]
  }
  ```
- **D-09:** Operators (frozen for Phase 24 help — same pattern as Phase 13 op matrix):
  - **PRESENT** — part with `name` exists (text or file)
  - **EQUALS** — text part decoded value exact-equals `value` (UTF-8); missing/file-only part → miss
  - **CONTAINS** — text part substring contains `value`; missing/file-only → miss
  - **FILENAME_EQUALS** — file part’s submitted filename exact-equals `value`; missing/non-file → miss
  - Optional **FILENAME_CONTAINS** only if cheap; otherwise defer (Claude’s discretion). Do **not** ship REGEX on multipart fields in Phase 23.
- **D-10:** Multiple `multipartFields` combine with **AND**. Empty list invalid on save; at runtime empty → no-match (`false`). Duplicate part names: matching uses the **first** part with that name (document in diagnose/help later).
- **D-11:** Content-Type is not multipart, or parts view unavailable/overflowed when rule is `MULTIPART_FIELDS` → **soft miss** + Chinese diagnose (not 500). Never fall back to CONTAINS/JSON on raw multipart boundary text (PITFALLS anti-pattern).

### Chinese diagnose (MPART-03)
- **D-12:** Extend `BodyMatcher.diagnose` for `MULTIPART_FIELDS` so each failed field rule yields a structured failed detail with **Chinese** user-facing message (field name + op + reason). Must be consumable by existing `NearMissDiagnostics` / try-match near-miss DTO shape (Phase 21/24/25 reuse) — prefer reusing `FailedAssertDetail` or a compatible extension rather than a one-off string-only path.
- **D-13:** Cap/overflow diagnose is distinct from “field missing” so operators can tell DoS protection from rule mismatch.

### Admin validation & attribution
- **D-14:** `BranchConfigValidator`: `MULTIPART_FIELDS` requires ≥1 field rule; each needs non-blank `name` + non-null `op`; `value` required for EQUALS / CONTAINS / FILENAME_*; reject unknown ops. ProblemDetail `errors[]` with indexed paths (mirror ASSERT validation).
- **D-15:** `AttributionBuilder.summarizeBodyRule` includes a stable multipart summary (e.g. `body multipart name PRESENT && token EQUALS`).

### IMEX (MPART-05)
- **D-16:** Stay on **schemaVersion 1** additive. Export/import round-trips `MULTIPART_FIELDS` + `multipartFields`. Unknown `BodyMatchType` (and unknown multipart ops) **fail loud** with ProblemDetail — never silently drop (COMPAT-01 / Pitfall 6). Add IMEX round-trip + unknown-type rejection tests in this phase.

### Snapshot honesty groundwork (for Phase 25)
- **D-17:** When `mock.logs.snapshot-enabled` is on, **do not** persist full binary part payloads. Persist a **multipart-safe summary** (part names, isFile, filename, truncated text values under snapshot body cap) and/or an explicit **multipart-opaque / truncated** flag so Phase 25 honesty Alerts have a signal. When snapshot is off, leave columns null (Phase 20 contract unchanged).

### Testing & deps
- **D-18:** Required automated coverage in this phase: (1) multipart request + matching field rule → branch hit; (2) over-cap → soft miss + diagnose, no unbounded buffer; (3) failed field → Chinese diagnose detail; (4) IMEX round-trip + unknown type fail-loud. Prefer MockMvc multipart fixtures / `MockMultipartFile`. Frontend Vitest not required for Phase 23 (no Studio UI).
- **D-19:** Zero new Maven/npm dependencies by default (STACK).

### Claude's Discretion
- Exact Java type names (`MultipartPartView`, `MultipartFieldOp`, BodySnapshot record evolution vs wrapper).
- Whether FILENAME_CONTAINS ships in 23 or waits.
- Exact default property key names for part-count / per-part caps.
- How Tomcat multipart is enabled on the **mock** plane only (admin plane already may differ).
- Exact Chinese diagnose string wording (must stay honest and field-indexed).
- Whether try-match evaluate can accept a minimal synthetic parts payload in 23 for parity ITs, or wait for Phase 24 wire — live mock-plane ITs are mandatory either way.

### Deferred Ideas (OUT OF SCOPE)
- Matching Studio multipart field rows + Chinese summary/help → Phase 24 (MPART-01, MPART-06)
- Try-match multipart sample construction / evaluate wire UX → Phase 24 (TRY-01)
- Call-log isomorphic near-miss + honesty Alerts → Phase 25 (LOGN-01..03)
- Binary/size-class file matchers beyond presence/filename → Future
- Per-part Content-Type / header matchers → Future
- text/raw/XML body match types → MATCH-F04-EXT Future
- Persist near-miss on `request_log` → anti-feature for v2.4
- NEAR-F01 always-on near-miss in mock 404 bodies → Future
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| MPART-02 | Mock plane matches `multipart/form-data` by field rules (no silent null-body soft-miss) | Replace `RequestBodyReader` multipart→`null`; Parts→`BodySnapshot.parts`; `BodyMatchType.MULTIPART_FIELDS` + `BodyMatcher` switch; live dispatch IT |
| MPART-03 | Failed multipart field rule → Chinese diagnose usable by try-match / near-miss | `BodyMatcher.diagnose` per-field `FailedAssertDetail` (JSON_ASSERT pattern); `NearMissDiagnostics` already calls diagnose |
| MPART-04 | Hard caps on part count / part+total bytes; no full binary equality | yml caps at parse; overflow flag + soft miss; file = PRESENT/FILENAME only |
| MPART-05 | IMEX additive schemaVersion 1; unknown body match types fail loud | Extend `BodyRule` serde; existing `rejectUnknownBodyMatchType` pattern; new round-trip + unknown-op tests |
</phase_requirements>

## Summary

Phase 23 kills the status-quo landmine: `RequestBodyReader` returns `null` for `Content-Type` starting with `multipart/`, so every body rule soft-misses uploads without explanation. [VERIFIED: `RequestBodyReader.java` L34–36] The locked design is Pattern 1 from milestone ARCHITECTURE: single Parts parse at the dispatch body-reader boundary into an enriched `BodySnapshot`, then the existing `BranchSelector` → `BodyMatcher` pipeline — no parallel matcher. [CITED: `.planning/research/ARCHITECTURE.md` Pattern 1]

The non-obvious planning risk is **container multipart enablement on a terminating Filter**. `MockDispatchFilter` runs at `HIGHEST_PRECEDENCE` and **ends the chain on `mock.port`**, so Spring’s `MultipartConfigElement` on `DispatcherServlet` alone does not guarantee `request.getParts()` works. Servlet / Spring docs require multipart-config (or Tomcat `allowCasualMultipartParsing`) for Filter-time Parts access; `getParts` throws `IllegalStateException` without it or when over container max sizes. [CITED: Jakarta EE Web Profile `HttpServletRequest#getParts`] [CITED: Spring Framework `MultipartFilter` javadoc] Planner must treat Tomcat casual multipart + aligned `spring.servlet.multipart.*` limits as Wave-0/early tasks, still with **zero new Maven deps** (D-19). Soft-miss on over-cap/parse failure remains the product contract (D-05) — catch container exceptions; do not introduce mock-plane HTTP 413 as the primary outcome.

**Primary recommendation:** Enrich `BodySnapshot` with capped `List<MultipartPartView>` + overflow flags; add `MULTIPART_FIELDS` + `multipartFields` AND-list; enable Tomcat casual multipart via existing `DualConnectorConfig` customizer; extend diagnose/validator/IMEX/snapshot summary; prove with unit op-matrix + RestClient multipart dispatch IT (project already prefers RestClient over MockMvc for Boot 4 ITs).

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Multipart parse + caps | API / Backend (mock dispatch) | — | `RequestBodyReader` on mock plane owns normalization |
| Field-rule match + Chinese diagnose | API / Backend (engine) | — | `BodyMatcher` / `NearMissDiagnostics` reuse |
| Admin save validation | API / Backend (admin) | — | `BranchConfigValidator` ProblemDetail `errors[]` |
| IMEX round-trip / fail-loud | API / Backend (admin IMEX) | — | schemaVersion 1 additive; Jackson enum fail-loud |
| Snapshot multipart-safe summary | API / Backend (logging) | Database / Storage | Optional columns already exist; no new near-miss persist |
| Matching Studio / try-match UX | Browser / Client | API | **Deferred Phase 24** |
| Call-log near-miss UI | Browser / Client | API | **Deferred Phase 25** |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK | 21 (project `java.version`) | Runtime | Project mandate; Loom already enabled [VERIFIED: `pom.xml` / `application.yml`] |
| Spring Boot | 4.1.0 | Web MVC + embedded Tomcat 11 | Parent BOM [VERIFIED: `pom.xml`] |
| Jakarta Servlet `Part` API | Servlet 6.1 (Boot 4 / EE 11) | Parse `multipart/form-data` | Zero new deps; STACK baseline [CITED: `.planning/research/STACK.md`] |
| Jackson 3 (`tools.jackson.*`) | BOM-managed | `BodyRule` / IMEX serde | Already used for `JSON_ASSERT` additive fields [VERIFIED: codebase] |
| JUnit Jupiter 6 + AssertJ | via `spring-boot-starter-test` | Unit + IT | Boot 4 test baseline |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Spring `MockPart` / `MockHttpServletRequest` | test scope | Unit-test Parts without Tomcat | `RequestBodyReaderTest` multipart cases |
| Spring `RestClient` + `MultiValueMap` multipart | test scope | Live mock-port IT | Match project IT style (`MockDispatchIT`, `BranchDispatchIT`) [VERIFIED: test sources] |
| Spring Boot `MultipartAutoConfiguration` | Boot default (`spring.servlet.multipart.enabled` matchIfMissing=true) | Registers `MultipartConfigElement` on Servlets | Align max sizes with app caps [CITED: Spring Boot `MultipartAutoConfiguration` API] |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Servlet `Part` + Tomcat casual parsing | Apache Commons FileUpload / mime4j | Only if Wave-0 proves `getParts()` unusable on mock Filter (D-02/D-19) |
| Field-first `MULTIPART_FIELDS` | WireMock-complete `multipartPatterns` | Explicitly deferred — richer ANY/ALL + nested headers out of scope [CITED: wiremock.org/docs/request-matching] |
| Soft miss on over-cap | HTTP 413 | Locked out by D-05 (would change upload contract) |

**Installation:** none — D-19 zero new Maven/npm dependencies.

**Version verification:** Spring Boot parent `4.1.0`, `java.version` 21 confirmed in `pom.xml` this session. [VERIFIED: `pom.xml`] No new packages to `npm view` / Maven Central legitimacy-check.

## Package Legitimacy Audit

> Phase installs **no** external packages (D-19).

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | — | N/A — no installs |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

*If Wave-0 proves Parts blocked and planner proposes mime4j/FileUpload, re-run `gsd-tools query package-legitimacy check --ecosystem maven …` before adding coordinates.*

## Architecture Patterns

### System Architecture Diagram

```text
multipart/form-data HTTP
        |
        v
+-----------------------+
| MockDispatchFilter    |  (mock.port only; terminates chain)
|  RequestBodyReader    |-- Content-Type multipart? --+
+-----------------------+                             |
        | non-multipart                               | Parts path ONLY
        v                                             v
 bounded raw/decoded text              Tomcat getParts() (casual parse)
                                                   |
                                                   v
                              BodySnapshot{parts[], overflow flags}
                                                   |
                                                   v
                              MatchRequest -> BranchSelector -> BodyMatcher
                                                   |
                     +-----------------------------+-----------------------------+
                     v                             v                             v
              MULTIPART_FIELDS              legacy JSON_*/                 soft miss +
              AND field ops                 CONTAINS/REGEX                 Chinese diagnose
                     |                             |                             |
                     +--------------+--------------+                             |
                                    v                                            |
                           Winner branch / miss <--------------------------------+
                                    |
                                    v
                 RequestSnapshotCapture (opt-in): multipart-safe summary
                 (no full binaries; truncated/opaque signal for Phase 25)
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── dispatch/
│   ├── RequestBodyReader.java      # MOD — multipart Parts path + caps
│   ├── RequestSnapshotCapture.java # MOD — multipart-safe summary
│   ├── MockDispatchFilterConfig.java # MOD — inject multipart cap props into reader
│   └── MockDispatchFilter.java     # likely unchanged orchestration
├── config/
│   └── DualConnectorConfig.java    # MOD — Tomcat allowCasualMultipartParsing
├── engine/matching/
│   ├── BodyMatchType.java          # MOD — MULTIPART_FIELDS
│   ├── MultipartFieldOp.java       # NEW — PRESENT|EQUALS|CONTAINS|FILENAME_EQUALS
│   ├── BodyMatcher.java            # MOD — match + diagnose
│   └── NearMissDiagnostics.java    # MOD optional — bodyCost for multipart field count
├── domain/
│   └── MockConfig.java             # MOD — BodyRule.multipartFields + MultipartFieldRule
├── admin/
│   ├── BranchConfigValidator.java  # MOD — MULTIPART_FIELDS save checks
│   └── dto/FailedAssertDetail.java # MOD optional — factory for multipart rows
└── logging/
    └── AttributionBuilder.java     # MOD — summarizeBodyRule multipart

src/main/resources/application.yml  # MOD — multipart cap keys + servlet multipart max
src/test/java/com/mockboard/
├── dispatch/RequestBodyReaderTest.java
├── engine/matching/BodyMatcherTest.java   # op matrix home
├── admin/BranchConfigValidatorTest.java
├── domain/BodyRuleMultipartSerdeTest.java # NEW (mirror BodyRuleJsonAssertSerdeTest)
├── admin/ImportExportApiTest.java         # round-trip + unknown type/op
└── dispatch/MultipartDispatchIT.java      # NEW — live mock.port hit
```

### Pattern 1: Parts-aware BodySnapshot (locked)

**What:** Extend `RequestBodyReader.BodySnapshot` with multipart fields, e.g.:

```java
// Recommended shape (Claude discretion on exact names)
public record BodySnapshot(
        byte[] rawBytes,
        String decodedText,
        String contentType,
        List<MultipartPartView> multipartParts,
        boolean multipartOverflow,
        String multipartOverflowReason // Chinese-ready machine key or enum name
) {
    public record MultipartPartView(
            String name,
            boolean file,
            String submittedFilename, // null for text parts
            String textValue,         // null for file / over-cap skipped body
            boolean valueTruncated) {}
}
```

**When to use:** Always for match + diagnose + snapshot. Non-multipart: `multipartParts == null` (or empty) and overflow false; keep today’s `rawBytes`/`decodedText`. Multipart: **do not** fill `decodedText` with raw boundary bytes (D-11 / Pitfall). [CITED: `.planning/research/PITFALLS.md`]

**Compatibility note:** Every `new BodySnapshot(...)` and `new MockConfig.BodyRule(...)` call site updates when records gain components — budget a mechanical compile-fix wave (same as Phase 13 `assertGroups`). [VERIFIED: widespread `BodyRule` 5-arg constructors in tests]

### Pattern 2: Soft-miss diagnose like JSON_ASSERT

**What:** For `MULTIPART_FIELDS`, `matches()` AND-folds field rules; `diagnose()` returns **one `FailedAssertDetail` per failed rule** (reuse `path`=field name, `op`=op name, `type`=`MULTIPART_FIELDS`, Chinese `summary`). Overflow/unavailable parts emit a **distinct** detail (D-13) before or instead of field-missing noise.

**When to use:** Always — feeds `NearMissDiagnostics` without BranchSelector changes. [VERIFIED: `NearMissDiagnostics.diagnoseBody` → `BodyMatcher.diagnose`]

**Recommendation (discretion):** Treat `bodyCost` for `MULTIPART_FIELDS` like `JSON_ASSERT` (`failedBody.size()`) so near-miss ranking reflects multi-field distance. [ASSUMED] — small `NearMissDiagnostics` tweak; confirm in plan if desired.

### Pattern 3: Tomcat casual multipart for Filter plane

**What:** In `DualConnectorConfig`’s `TomcatServletWebServerFactory` customizer (or sibling bean), call `context.setAllowCasualMultipartParsing(true)` so `getParts()` works when the target servlet lacks multipart-config — required because the mock Filter may never reach `DispatcherServlet`. [CITED: Spring `MultipartFilter` javadoc] [CITED: Tomcat `Context.setAllowCasualMultipartParsing` usage via Spring Boot customizer patterns]

**Also set** Boot multipart size properties to the same total ceiling as `mock.matching.request-body-max-bytes` so the container does not buffer unbounded uploads to disk before app caps apply:

```yaml
spring:
  servlet:
    multipart:
      max-file-size: ${MOCK_REQUEST_BODY_MAX_BYTES:1048576}
      max-request-size: ${MOCK_REQUEST_BODY_MAX_BYTES:1048576}
mock:
  matching:
    request-body-max-bytes: ${MOCK_REQUEST_BODY_MAX_BYTES:1048576}
    multipart-max-parts: ${MOCK_MULTIPART_MAX_PARTS:32}
    multipart-max-part-bytes: ${MOCK_MULTIPART_MAX_PART_BYTES:65536}
```

App caps still enforce part-count and **matching buffer** size (skip/truncate part body reads for files). On `IllegalStateException` / `ServletException` from `getParts`, return a non-null `BodySnapshot` with `multipartOverflow=true` (never `null`, never 500). [CITED: Jakarta `getParts` throws]

### Anti-Patterns to Avoid

- **CONTAINS/REGEX on raw multipart boundary text** — unstable; forbidden (D-11).
- **Dual-read stream** (raw bytes then `getParts`) — empty parts / flaky ITs (Pitfall 2).
- **Returning `null` BodySnapshot for multipart** — recreates the landmine (Pitfall 1).
- **HTTP 413 as primary over-cap outcome** — locked out (D-05).
- **Silent IMEX drop of unknown type/op** — COMPAT-01 / Pitfall 6.
- **Persisting full file bytes in snapshot** — D-17 / Phase 25 honesty.
- **New Maven MIME parser “just in case”** — only after Parts path proven blocked (D-02/D-19).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| MIME multipart framing | Custom boundary scanner | Servlet `Part` / Tomcat parser | Spec edge cases, encodings, nested headers |
| Near-miss DTO | New string-only diagnose path | `FailedAssertDetail` | Phase 21/24/25 already consume this shape |
| IMEX schema bump | schemaVersion 2 for one field | Additive schemaVersion 1 | Project COMPAT tradition |
| Binary file equality | Hash/byte compare engines | PRESENT + FILENAME_EQUALS | Explicitly out of scope (D-06) |
| Filter multipart without container help | Hope DispatcherServlet config applies | `allowCasualMultipartParsing` (+ Boot multipart max) | Spec attaches multipart-config to Servlet, not Filter |

**Key insight:** The hard part is not the op matrix — it is **making Parts parse succeed on a terminating Filter** while preserving soft-miss semantics and zero new deps.

## Common Pitfalls

### Pitfall 1: Silent multipart soft-miss (status quo)
**What goes wrong:** Body rules never see parts.  
**Why:** `RequestBodyReader` returns `null` for multipart. [VERIFIED: code + `RequestBodyReaderTest.returnsNullForMultipart`]  
**How to avoid:** Non-null Parts snapshot + regression that flips today’s test.  
**Warning signs:** Upload IT still hits default branch despite PRESENT rule.

### Pitfall 2: Filter `getParts` without casual multipart
**What goes wrong:** `IllegalStateException` / empty parts → mistaken “Parts API unusable” → wrong dep spike.  
**Why:** Spec multipart-config is Servlet-scoped; mock Filter terminates chain. [CITED: MultipartFilter javadoc; Jakarta getParts]  
**How to avoid:** Wave-0 IT: POST multipart to `mock.port` before full matcher work; enable casual parsing.  
**Warning signs:** Works in `MockHttpServletRequest.addPart` unit tests, fails only in `*DispatchIT`.

### Pitfall 3: Container 413/500 before soft-miss
**What goes wrong:** Oversized upload returns container error instead of branch soft-miss.  
**Why:** `maxFileSize` / `maxRequestSize` throw `IllegalStateException`.  
**How to avoid:** Align Boot multipart max with app total cap; catch parse exceptions → overflow snapshot (D-05).  
**Warning signs:** IT expects soft miss but gets 500/413.

### Pitfall 4: Unbounded file buffering for matching
**What goes wrong:** Heap pressure reading every file part fully.  
**Why:** Convenience `part.getInputStream().readAllBytes()`.  
**How to avoid:** File parts: metadata only (`name`, `submittedFilename`, `file=true`); text parts: bounded read ≤ per-part cap; stop at part-count/total caps.  
**Warning signs:** Memory spikes on large upload PRESENT-only rules.

### Pitfall 5: IMEX silent enum drop
**What goes wrong:** Older servers drop unknown types; configs lie.  
**Why:** Jackson misconfig or custom deserializer.  
**How to avoid:** Keep default fail-loud enum deser; extend `ImportExportApiTest.rejectUnknownBodyMatchType`; add unknown `MultipartFieldOp` case. [VERIFIED: existing COMPAT-01 test]  
**Warning signs:** Preview returns 200 with stripped `bodyRule`.

### Pitfall 6: BodyRule constructor churn misses a call site
**What goes wrong:** Compile failures mid-phase or `null` multipartFields NPEs.  
**Why:** Java records require all components.  
**How to avoid:** Grep `new MockConfig.BodyRule(` and `new BodySnapshot(`; prefer null-safe accessors in matcher.  
**Warning signs:** Large red compile after first model commit.

## Code Examples

### Detect file vs text part (Servlet)

```java
// Source: Jakarta Servlet Part API (submittedFileName)
boolean isFile = part.getSubmittedFileName() != null;
String filename = part.getSubmittedFileName(); // null for form fields
```

[CITED: Jakarta Servlet `Part#getSubmittedFileName`]

### WireMock behavioral reference (narrower MVP)

```java
// Source: https://wiremock.org/docs/request-matching/ — table stakes = part name
stubFor(post(urlEqualTo("/upload"))
    .withMultipartRequestBody(
        aMultipart().withName("info").withBody(equalToJson("{}"))));
```

mock-board ships field-first ops only — not WireMock ANY/ALL nested multipartPatterns. [CITED: wiremock.org/docs/request-matching]

### BodyMatcher diagnose shape (reuse FailedAssertDetail)

```java
// Pattern mirrored from BodyMatcher.toDetail / FailedAssertDetail.assertFailure
FailedAssertDetail.multipartFieldFailure(
    field.name(),
    field.op().name(),
    field.value(),
    actual,
    "字段 token EQUALS 未命中：期望=abc 实际=«缺失»");
// type component = "MULTIPART_FIELDS"; groupIndex = -1 or field index
```

[VERIFIED: `FailedAssertDetail` factory pattern in codebase]

### Live IT sketch (RestClient, not MockMvc)

```java
// Align with BranchDispatchIT / MockDispatchIT dual-port style
MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
form.add("token", "abc");
form.add("file", new ByteArrayResource("x".getBytes()) {
    @Override public String getFilename() { return "a.pdf"; }
});
mockClient().post().uri(path)
    .contentType(MediaType.MULTIPART_FORM_DATA)
    .body(form)
    .exchange(...);
```

[ASSUMED] exact RestClient multipart resource typing — verify in Wave 0 against Spring 7 message converters; project already uses RestClient for mock-port ITs. [VERIFIED: `MockDispatchIT` RestClient pattern]

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Skip multipart (`null` snapshot) | Capped Parts view + field matchers | Phase 23 (this) | Uploads become matchable |
| CONTAINS on whole body | Part-name field ops | WireMock/Mockoon practice | Stable vs boundary noise |
| Nashorn / ad-hoc MIME libs | Servlet Part + optional mime4j only if blocked | STACK v2.4 | Zero-dep default |

**Deprecated/outdated:**
- Treating multipart as “unsupported → null body” for a mock server that claims upload matching.
- Embedding WireMock multipartPatterns wholesale (PROJECT out of scope).

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `NearMissDiagnostics.bodyCost` should count multipart field failures like JSON_ASSERT | Pattern 2 | Ranking quality only — match correctness unaffected |
| A2 | RestClient `MultiValueMap` + `ByteArrayResource` is sufficient for Boot 4.1 multipart ITs without MockMvc | Code Examples / Validation | May need alternate fixture; Wave 0 settles |
| A3 | Encoding multipart summary JSON into `RequestSnapshotPayload.bodyText` + `truncated=true` is enough for Phase 25 honesty without a new Flyway column | Snapshot / D-17 | Phase 25 may still want an explicit flag later |
| A4 | FILENAME_CONTAINS can wait for Phase 24 | Discretion | Tiny op deferral only |
| A5 | Setting casual multipart on the shared Tomcat Context is acceptable (admin plane also gets it) | Pattern 3 | Slightly broader attack surface on admin port; mitigate with Boot multipart max sizes |

## Open Questions (RESOLVED)

1. **Does `getParts()` work on mock.port after only `allowCasualMultipartParsing`?**
   - What we know: Filter terminates before DispatcherServlet; MultipartFilter docs call out Tomcat casual parsing. [CITED]
   - What's unclear: Boot 4.1 + additional connector interaction quirks.
   - **RESOLVED:** Prove via `MultipartDispatchIT` (plan 23-08) after Tomcat casual multipart + yml caps (23-02/03). Introduce mime4j **only if** casual-multipart `getParts()` fails on mock.port (D-02 escape hatch).

2. **Should try-match evaluate gain synthetic parts in Phase 23?**
   - What we know: Live mock ITs are mandatory (D-18); TRY-01 UI deferred to 24; `TryMatchService.toBodySnapshot` today only wraps string body. [VERIFIED: `TryMatchService`]
   - **RESOLVED:** No try-match evaluate wire in Phase 23. Unit/diagnose tests build `BodySnapshot` with parts directly (package-private/test factory). Live mock-port IT remains the parity gate (23-08). TRY-01 → Phase 24.

3. **Exact Chinese overflow wording**
   - **RESOLVED:** Freeze distinguish-able overflow vs missing strings in `BodyMatcherTest` (plan 23-04), e.g. `超过部件数量上限(32)` vs `部件内容超过字节上限` vs `multipart 解析失败` / field-missing copy (D-13); same freeze-in-test pattern as Phase 13 op matrix.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Maven compile/test | ✓ installed, ✗ not on PATH | zulu-jdk21.0.9 at `E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9` (PATH/`JAVA_HOME` → JDK 8) | Set `JAVA_HOME` to JDK 21 for builds |
| Maven 3.9+ | Backend tests | ✓ | 3.9.3 | — |
| Spring Boot 4.1 / Tomcat (embedded) | Multipart Filter IT | ✓ via project | 4.1.0 | — |
| Node/npm | Phase 23 frontend | N/A | — | Not required (D-18) |
| Knowledge graph | Research enrichment | ✗ | — | Grep/code read used |

**Missing dependencies with no fallback:**
- None for planning; execution must point Maven at JDK 21 (`pom` requires 21).

**Missing dependencies with fallback:**
- Default `java` on PATH is 8 — use explicit `JAVA_HOME` for phase execution.

Step 2.6: External runtime deps identified (JDK/Maven/Tomcat embedded) — audited above. No Docker/Postgres required for Phase 23 unit/IT path (H2).

## Validation Architecture

> `workflow.nyquist_validation` is enabled in `.planning/config.json`. [VERIFIED: config.json]

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 + AssertJ + Spring Boot Test (`spring-boot-starter-test`) |
| Config file | `pom.xml` surefire/failsafe (existing) |
| Quick run command | `mvn -q -Dtest=BodyMatcherTest,RequestBodyReaderTest,BranchConfigValidatorTest test` |
| Full suite command | `mvn -q verify` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| MPART-02 | Multipart + field rule → branch hit | IT | `mvn -q -Dtest=MultipartDispatchIT test` (or failsafe IT name) | ❌ Wave 0 |
| MPART-02 | Parts snapshot non-null for multipart | unit | `mvn -q -Dtest=RequestBodyReaderTest test` | ✅ exists (must **invert** `returnsNullForMultipart`) |
| MPART-03 | Failed field → Chinese `FailedAssertDetail` | unit | `mvn -q -Dtest=BodyMatcherTest test` | ✅ extend |
| MPART-04 | Over-cap → overflow soft miss, no unbounded buffer | unit (+ IT) | `BodyMatcherTest` / `RequestBodyReaderTest` | ❌ Wave 0 cases |
| MPART-05 | IMEX round-trip MULTIPART_FIELDS | IT | `ImportExportApiTest` | ✅ extend |
| MPART-05 | Unknown BodyMatchType fail-loud | IT | `ImportExportApiTest#rejectUnknownBodyMatchType` | ✅ exists |
| MPART-05 | Unknown MultipartFieldOp fail-loud | unit/IT | serde + import preview | ❌ Wave 0 |
| D-14 | Admin save validation indexed paths | unit | `BranchConfigValidatorTest` | ✅ extend |
| D-15 | Attribution summary | unit | `AttributionBuilderTest` | ✅ extend |
| D-17 | Snapshot summary no binaries | unit | `RequestSnapshotCaptureTest` | ✅ extend |

### Sampling Rate

- **Per task commit:** targeted surefire classes for touched seam
- **Per wave merge:** `mvn -q test` (unit) + relevant `*IT`
- **Phase gate:** `mvn -q verify` green before `/gsd-verify-work`

### Wave 0 Gaps

- [ ] `MultipartDispatchIT` (or extend `BranchDispatchIT`) — live mock.port multipart hit (MPART-02)
- [ ] Invert/replace `RequestBodyReaderTest.returnsNullForMultipart`
- [ ] `BodyMatcherTest` multipart op matrix (PRESENT/EQUALS/CONTAINS/FILENAME_EQUALS + AND + overflow diagnose)
- [ ] `BodyRuleMultipartSerdeTest` (mirror `BodyRuleJsonAssertSerdeTest`)
- [ ] Tomcat casual-multipart + Boot multipart max config
- [ ] Cap property wiring on `RequestBodyReader` bean
- [ ] Framework install: none — use existing Maven toolchain with **JDK 21**

## Security Domain

> `security_enforcement` enabled; ASVS level 1. [VERIFIED: `.planning/config.json`]

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Out of scope |
| V3 Session Management | no | Out of scope |
| V4 Access Control | partial | Dual-port isolation unchanged; mock plane remains open by design |
| V5 Input Validation | yes | Hard part/count/byte caps; admin `BranchConfigValidator`; no unbounded buffering |
| V6 Cryptography | no | — |
| V7 Error Handling | yes | Soft miss / ProblemDetail — never leak stack traces (`server.error.include-stacktrace: never`) [VERIFIED: `application.yml`] |
| V14 Config | yes | Caps via yml/env; H2 console stays disabled |

### Known Threat Patterns for multipart upload matching

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Multipart bomb / many huge parts | Denial of Service | Part-count + per-part + total caps; Boot multipart max; stop-on-overflow (D-04/D-05) |
| Binary payload persistence in logs | Information Disclosure | Snapshot summary only; no full file bytes (D-17); snapshot default off |
| Script/template injection via part text | Tampering | Existing script sandbox unchanged; matching treats text as data; no new script surface |
| Casual multipart on admin port | Elevation / DoS | Keep Boot max sizes tight; admin API already size-gated elsewhere (IMEX max-bytes) |

## Project Constraints (from CLAUDE.md)

- **Stack:** JDK 21 + Spring Boot 4.x; custom mock engine (not embed WireMock); H2 with storage abstraction; v1 REST/HTTP; config live after save.
- **MVC + virtual threads** (already enabled) — keep imperative Parts/match path; do not introduce WebFlux for this phase.
- **Jackson 3** namespace (`tools.jackson.*`) — do not reintroduce Jackson 2 APIs.
- **Automated testing mandatory** for features (`.cursor/rules/automated-testing.mdc`) — D-18 aligns; no frontend Vitest required in Phase 23.
- **GSD workflow:** research/plan artifacts under `.planning/`; this file is the phase research deliverable.

## Discretion Recommendations (for planner)

| Topic | Recommendation | Confidence |
|-------|----------------|------------|
| FILENAME_CONTAINS | **Defer** to Phase 24 help matrix | HIGH product fit |
| Cap property keys | `mock.matching.multipart-max-parts` / `multipart-max-part-bytes`; total = `request-body-max-bytes` | HIGH consistency |
| Tomcat enablement | `allowCasualMultipartParsing=true` on shared Context + Boot multipart max alignment | MEDIUM–HIGH (Wave-0 verify) |
| Chinese strings | Field-indexed; separate overflow vs missing vs wrong-type (file vs text) | HIGH |
| Try-match wire | Live IT mandatory; synthetic `BodySnapshot` for unit diagnose; evaluate multipart sample wire → Phase 24 | HIGH |
| Snapshot flag | Summary JSON in `bodyText` + `truncated=true` when any file/omission (reuse BODY_PARTIAL honesty) — **no Flyway** in 23 | MEDIUM (A3) |

## Sources

### Primary (HIGH confidence)
- Codebase: `RequestBodyReader`, `BodyMatcher`, `BodyMatchType`, `MockConfig.BodyRule`, `BranchConfigValidator`, `FailedAssertDetail`, `NearMissDiagnostics`, `RequestSnapshotCapture`, `DualConnectorConfig`, `MockDispatchFilterConfig`, `ImportExportApiTest`, `TryMatchService`
- `.planning/phases/23-multipart-engine-model/23-CONTEXT.md` (D-01..D-19 locked)
- `.planning/research/{SUMMARY,ARCHITECTURE,FEATURES,PITFALLS,STACK}.md`
- `.planning/REQUIREMENTS.md` MPART-02..05; `.planning/ROADMAP.md` Phase 23
- Jakarta EE Web Profile `HttpServletRequest#getParts` — IllegalStateException conditions
- Spring Boot `MultipartAutoConfiguration` — default-enabled multipart config element
- Spring Framework `MultipartFilter` javadoc — Filter multipart + Tomcat casual parsing note
- WireMock Request Matching — multipartPatterns / `aMultipart().withName`

### Secondary (MEDIUM confidence)
- Community Spring Boot recipes for `TomcatContextCustomizer` + `allowCasualMultipartParsing`
- RestClient multipart body construction details for Boot 4.1 (Wave-0 confirm)

### Tertiary (LOW confidence)
- Exact Tomcat temp-file cleanup behavior under high upload churn (monitor in IT; not a product blocker)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new deps; Boot 4.1 / Servlet Parts locked by CONTEXT + STACK
- Architecture: HIGH — seams mapped in code; Filter/Parts enablement is the main MEDIUM risk
- Pitfalls: HIGH — status-quo null + IMEX fail-loud already proven in project history

**Research date:** 2026-08-09
**Valid until:** 2026-09-08 (30 days — stable servlet APIs; re-check if Boot multipart defaults change)
