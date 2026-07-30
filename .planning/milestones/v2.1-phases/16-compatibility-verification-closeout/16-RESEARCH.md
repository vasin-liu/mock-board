# Phase 16: Compatibility + Verification Closeout - Research

**Researched:** 2026-07-30
**Domain:** IMEX additive compatibility (schemaVersion 1) + automated closeout gates (JUnit / failsafe / Vitest / tsc)
**Confidence:** HIGH (codebase-verified against Phases 13–15 artifacts + live IMEX sources)

---

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### IMEX schemaVersion & additive contract (COMPAT-01)
- **D-01:** Keep config package `schemaVersion` at **1** (`ConfigPackageDocument.CURRENT_SCHEMA_VERSION`). Do **not** bump the version for `JSON_ASSERT` / `asserts[]` — they are additive fields on the existing nested `MockConfig` / `BodyRule` shape.
- **D-02:** IMEX export/import must **round-trip** `JSON_ASSERT` (type + `asserts[]`) unchanged. Historical `JSON_PATH` rows must continue to round-trip **without** forced rewrite to `JSON_ASSERT` / `NOT_EMPTY`.
- **D-03:** OpenAPI import remains unchanged for this phase — still must not be required to emit `JSON_ASSERT` drafts (MATCH-F05 stays deferred).

#### Older-runtime fail-loud documentation (COMPAT-01)
- **D-04:** Ship durable operator/dev documentation (recommended path: `docs/imex-compatibility.md`, linked from root `README.md`) stating:
  1. Packages stay on `schemaVersion: 1`; `JSON_ASSERT` is an additive body match type.
  2. A runtime that does **not** know `BodyMatchType.JSON_ASSERT` **must fail import clearly** (deserialize / validation error with visible ProblemDetail / `IMEX_VALIDATION` — or equivalent), and must **never silently strip** unknown body types or assert rows.
  3. Mechanism note: nested `MockConfig` uses `@JsonIgnoreProperties(ignoreUnknown = true)` for *unknown keys*, but an **unknown enum value** for `bodyRule.type` still fails Jackson deserialize on older enums — that is the intended fail-loud path; do not enable “read unknown enum as null” or strip-on-unknown for body match types.
- **D-05:** Documentation is the primary COMPAT-01 deliverable for “older runtimes.” Do **not** implement a parallel “simulate old runtime” binary. Optionally add a **current-runtime** regression that an unrecognized `bodyRule.type` string fails import with a clear validation/ProblemDetail response (mirrors the fail-loud contract) if no such coverage exists.

#### IMEX round-trip proof (COMPAT-01)
- **D-06:** Add or extend automated IMEX coverage so a package containing at least one `JSON_ASSERT` branch **exports → imports → still dispatches** (or admin GET returns identical `bodyRule`). Prefer extending existing `ImportExportRoundTripIT` / `ImportExportApiTest` patterns rather than a new IMEX subsystem. Include a fixture that also carries a legacy `JSON_PATH` sibling to prove no forced rewrite.

#### Automated coverage gates (COMPAT-02)
- **D-07:** Closeout gate must prove **all** of the following green (re-run existing suites; fill gaps only if a COMPAT-02 bullet is missing):
  - **Unit op matrix:** `BodyMatcherTest` covers EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX against null / missing / `[]` / `{}` / `""` / scalars (Phase 13 source of truth — do not reopen semantics).
  - **Dispatch ITs:** ≥2 live cases in `BranchDispatchIT` (EXISTS+EQ and EMPTY already shipped; keep them green; soft-miss coverage may remain but is not a new requirement).
  - **Vitest:** mode switch (Whole vs Path asserts), value visibility (`needsAssertValueField`), Chinese summaries, help Collapse + op tooltips, legacy `JSON_PATH` load + optional convert — reuse Phase 14/15 filtered suites; prefer host-stable Vitest pool (`maxWorkers=1`, threads, teardownTimeout) already set in `vitest.config.ts`.
- **D-08:** Phase 16 verify commands should be **explicit and reproducible** in plans (Maven toolchains / `build.ps1` flags for failsafe on JDK8 hosts; filtered Vitest patterns for MatchingRuleFields / EndpointDrawer / matchingHelp / matchSummaries). Full `npm test` is nice-to-have if stable; filtered green is the acceptance floor when host workers flake.

#### EndpointDrawer tsc hygiene
- **D-09:** Fold the Phase 15 deferred `EndpointDrawer.test.tsx` TS2345 (`{ ok: true }` missing `endpoint` on `UpdateEndpointResult`) into this phase and **fix it** so `npx tsc -p tsconfig.app.json --noEmit` exits 0 for the closeout typecheck gate. Scope is that one mock return shape (or equivalent minimal typing fix) — not an EndpointDrawer redesign.

### Claude's Discretion
- Exact doc filename/section layout under `docs/` as long as README links it and COMPAT-01 wording is unambiguous.
- Whether fail-loud unknown-type coverage is a dedicated IT vs unit deserialize test.
- Whether to add a small IMEX fixture JSON under `src/test/resources` vs inline builders.
- Ordering of plans (docs-first vs tests-first) — prefer tests that lock round-trip + gates, then docs, or docs + tests in parallel plans if small.

### Deferred Ideas (OUT OF SCOPE)
- OpenAPI import emitting `JSON_ASSERT` from schema → MATCH-F05 (future)
- IMEX multi-sibling MERGE UX → IMEX-F01 (v2.0 carry)
- Podman local image build → OPS-F01
- Try-match / dry-run panel → MATCH-F01
- Full EndpointDrawer IA redesign → MATCH-F02
- Forced Flyway rewrite of historical `JSON_PATH` → rejected (Phase 13 D-14)

None — discussion stayed within phase scope aside from the deferred list above.
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| COMPAT-01 | IMEX remains additive on config `schemaVersion` 1; `JSON_ASSERT` is round-tripped; documentation states older runtimes that do not understand `JSON_ASSERT` must fail import clearly (not silently strip) | Keep `CURRENT_SCHEMA_VERSION=1`; extend `ImportExportRoundTripIT` for JSON_ASSERT+JSON_PATH sibling; ship `docs/imex-compatibility.md` + README link; optional unknown-enum import fail-loud test |
| COMPAT-02 | Automated coverage includes unit op matrix (null/missing/`[]`/`{}`/`""`/scalars), ≥2 dispatch ITs (e.g. EXISTS+EQ, EMPTY), and Vitest for mode switch / value visibility / summaries / help / legacy load+convert | Re-run Phase 13–15 suites as closeout gate; fill gaps only (IMEX IT + EndpointDrawer TS2345); do not reopen op semantics |
</phase_requirements>

---

## Summary

Phase 16 is a **docs + tests closeout**, not a new feature phase. Engine/API (13), Body/help UI (14), and Query/Header polish (15) already shipped the behaviors COMPAT-02 lists. The remaining COMPAT-01 hole is **live IMEX proof** that `JSON_ASSERT` (+ legacy `JSON_PATH` sibling) survives export → wipe → import without `schemaVersion` bump or forced rewrite, plus **operator documentation** of the older-runtime fail-loud contract. Hygiene: fix one `UpdateEndpointResult` mock so `tsc --noEmit` is green.

**Primary recommendation:** Four fine plans — (1) extend `ImportExportRoundTripIT` (+ optional unknown-type fail-loud in `ImportExportApiTest`), (2) fix `EndpointDrawer.test.tsx` TS2345, (3) write `docs/imex-compatibility.md` + README link, (4) re-run COMPAT-02 verify commands and mark REQUIREMENTS complete. No new libraries; no UI-SPEC; no schema bump.

---

## Gap Analysis (COMPAT-01 / COMPAT-02)

| Bullet | Status | Evidence | Phase 16 action |
|--------|--------|----------|-----------------|
| `schemaVersion` stays **1** | ✅ Already satisfied | `ConfigPackageDocument.CURRENT_SCHEMA_VERSION = 1`; export asserts `schemaVersion==1` in `ImportExportRoundTripIT` [VERIFIED: codebase] | Do **not** change constant; assert still `1` in new IT |
| `JSON_ASSERT` IMEX round-trip | ❌ **Gap** | `ImportExportRoundTripIT` only seeds default branch (no `bodyRule`); no `JSON_ASSERT` in any `ImportExport*` test [VERIFIED: codebase grep] | **Must add** D-06 IT |
| Legacy `JSON_PATH` not force-rewritten on IMEX | ⚠️ Partial | Unit serde `BodyRuleJsonAssertSerdeTest` keeps `asserts=null`; no IMEX sibling proof [VERIFIED: codebase] | Include JSON_PATH sibling in same package/IT |
| Older-runtime fail-loud **docs** | ❌ **Gap** | No `docs/imex-compatibility.md`; README only links `docs/DEPLOY.md` [VERIFIED: filesystem] | Create + README link (D-04) |
| Unknown `bodyRule.type` fail-loud regression | ❌ Missing (optional) | No test for unrecognized enum string on import [VERIFIED: codebase grep] | Recommend add in `ImportExportApiTest` or unit ObjectMapper (D-05 discretion) |
| Unit op matrix (`BodyMatcherTest`) | ✅ Satisfied | 13-VERIFICATION: 18 tests; EXISTS…REGEX + empty/missing/`[]`/`{}`/`""`/scalars [CITED: 13-VERIFICATION.md] | Re-run only |
| ≥2 dispatch ITs | ✅ Satisfied | `jsonAssertExistsAndEqHitsBranch`, `jsonAssertEmptyHitsBranch` (+ soft-miss) [CITED: 13-VERIFICATION.md] | Re-run only |
| Vitest BODY/HELP/QH behaviors | ✅ Satisfied | 14-VERIFICATION filtered 29-pass; 15-VERIFICATION MatchingRuleFields+matchSummaries 40-pass [CITED: 14/15-VERIFICATION.md] | Re-run filtered gate |
| `tsc` closeout hygiene | ❌ **Gap** | Line 963: `updateEndpoint` mock `{ ok: true }` vs `UpdateEndpointResult` requiring `endpoint` [VERIFIED: deferred-items.md + endpoints.ts] | Fix per D-09 |
| OpenAPI → JSON_ASSERT | Deferred | MATCH-F05 [CITED: CONTEXT D-03] | Do nothing |
| UI-SPEC | Not required | Closeout docs+tests; no new surfaces [CITED: additional_context] | Skip |

---

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| schemaVersion gate / package envelope | API / Backend | — | `ConfigPackageDocument` + `enforceSchemaVersion` |
| Nested bodyRule / asserts persistence | Database / Storage | API / Backend | JSON column via JPA; additive fields on `MockConfig` |
| IMEX export → import → LIVE rebuild | API / Backend | — | `ImportExportService` / `ImportTransactionApplier` + `RouteRegistry.rebuild` |
| Fail-loud unknown `BodyMatchType` | API / Backend | — | Jackson enum deserialize before service logic |
| Operator compatibility docs | CDN / Static (repo docs) | — | `docs/imex-compatibility.md` + README |
| Op-matrix / dispatch proof | API / Backend (existing tests) | — | Re-run `BodyMatcherTest` / `BranchDispatchIT` |
| UI behavior proof | Browser / Client (existing Vitest) | — | Re-run filtered suites |
| tsc mock typing hygiene | Browser / Client | — | Test-only `UpdateEndpointResult` shape |

---

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK | 21 (via `build.ps1` / `toolchains.xml`) | Compile + failsafe | Project baseline; host `java` may be 8 [VERIFIED: build.ps1 + env probe] |
| Spring Boot | 4.1.0 | MVC admin + IMEX | Parent POM [VERIFIED: pom.xml] |
| JUnit Jupiter | via `spring-boot-starter-test` | Unit + IT | Boot 4 / Jupiter 6 only [VERIFIED: pom.xml] |
| Maven Failsafe | BOM-managed | `*IT.java` | Existing `ImportExportRoundTripIT`, `BranchDispatchIT` [VERIFIED: codebase] |
| Jackson 3 (`tools.jackson.*`) | Boot BOM | Package + BodyRule serde | Domain already uses it [VERIFIED: codebase] |
| Vitest | ^4.1.9 (resolved 4.1.9) | Frontend gate | `vitest.config.ts` pool defaults [VERIFIED: package.json + node_modules] |
| TypeScript | ~6.0.2 | `tsc --noEmit` gate | D-09 closeout [VERIFIED: package.json] |
| React Testing Library | existing | UI behavior | Phase 14/15 suites [VERIFIED: codebase] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| AssertJ | via starter-test | IT assertions | Mirror existing IMEX ITs |
| RestClient | Spring 7 | Admin + mock-plane hits | Same as `ImportExportRoundTripIT` |
| Ant Design / React | existing | Unchanged | No UI feature work |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Extend `ImportExportRoundTripIT` | New IMEX subsystem / migrator | Forbidden by D-06 — scope creep |
| Docs + optional unknown-type test | Legacy-runtime simulator binary | Forbidden by D-05 |
| Filtered Vitest | Always full `npm test` | Host flake risk (D-08) |
| Fix one mock shape | Redesign EndpointDrawer | Forbidden by D-09 |

**Installation:** None — **no new packages** for this phase.

**Version verification:** Spring Boot 4.1.0, Vitest 4.1.9, TypeScript ~6.0.2, React ^19.2.6 read from repo on 2026-07-30. [VERIFIED: codebase]

---

## Package Legitimacy Audit

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | N/A | **No installs** |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none  

Phase 16 uses only already-adopted project dependencies.

---

## Architecture Patterns

### System Architecture Diagram

```text
Operator / CI
    │
    ├─► POST /api/import-export/export ──► ConfigPackageDocument (schemaVersion=1)
    │         │                                 │
    │         │                                 ├─ PackageEndpoint.config : MockConfig
    │         │                                 │     └─ responses[].bodyRule
    │         │                                 │           type: JSON_ASSERT | JSON_PATH | …
    │         │                                 │           asserts[] (JSON_ASSERT only)
    │         ▼
    ├─► POST /api/import-export/import
    │         │
    │         ├─ Jackson bind ImportRequest.document
    │         │     • unknown top-level keys → reject (ignoreUnknown=false on package)
    │         │     • unknown bodyRule.type enum → FAIL (HttpMessageNotReadable / ProblemDetail)
    │         │     • unknown nested keys on MockConfig → ignored (ignoreUnknown=true)
    │         ├─ enforceSchemaVersion (==1)
    │         ├─ lightValidateEndpoints → BranchConfigValidator (JSON_ASSERT asserts)
    │         ├─ MERGE/REPLACE apply
    │         └─ RouteRegistry.rebuild() → LIVE mock plane
    │
    └─► Docs: docs/imex-compatibility.md ← README link
```

### Recommended Project Structure (touch points only)

```
docs/
  imex-compatibility.md          # NEW — COMPAT-01 operator contract
README.md                        # link to docs/imex-compatibility.md
src/test/java/com/mockboard/admin/
  ImportExportRoundTripIT.java   # EXTEND — JSON_ASSERT + JSON_PATH sibling
  ImportExportApiTest.java       # OPTIONAL — unknown bodyRule.type → 400
src/test/resources/imex/         # OPTIONAL fixture JSON (or inline builders)
mock-board-ui/src/components/
  EndpointDrawer.test.tsx        # FIX line ~963 UpdateEndpointResult mock
```

### Pattern 1: Extend live IMEX round-trip (D-06)

**What:** Second `@Test` in `ImportExportRoundTripIT` that creates endpoints with typed `MockConfig.BodyRule`, exports, REPLACE-wipes, re-imports, then asserts admin GET `bodyRule` identity **and** mock-plane hit for the JSON_ASSERT branch.  
**When to use:** Always for COMPAT-01 automated proof.  
**Why:** Existing IT already proves wipe/import/LIVE rebuild; only bodyRule coverage is missing. [VERIFIED: ImportExportRoundTripIT.java]

### Pattern 2: Document ignoreUnknown keys ≠ unknown enums (D-04)

**What:** Docs must state both Jackson annotations and the intended failure mode.  
**When to use:** Operator + contributor README.  
**Why:** Design already locked additive `schemaVersion` 1. [CITED: docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md § IMEX]

### Pattern 3: Re-run, don't rewrite COMPAT-02 suites (D-07/D-08)

**What:** Cite exact Windows commands from Phase 13–15 VERIFICATION reports.  
**When to use:** Final verify plan / phase gate.  
**Why:** Suites already green; rewriting wastes scope and risks semantic reopen.

### Anti-Patterns to Avoid

- **Bump schemaVersion for JSON_ASSERT:** Breaks additive contract (D-01).
- **Rewrite JSON_PATH → JSON_ASSERT on import:** Rejected since Phase 13 D-14.
- **Enable READ_UNKNOWN_ENUM_AS_NULL / strip unknown body types:** Turns fail-loud into silent data loss (D-04).
- **Simulate old runtime binary:** Out of scope (D-05).
- **Reopen BodyMatcher op semantics or UI-SPEC:** Phases 13–15 locked.
- **Vitest `isolate: false`:** Caused cross-file pollution in Phase 14; keep threads + maxWorkers=1 + teardownTimeout. [CITED: STATE.md / 14-VERIFICATION]

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| IMEX JSON_ASSERT proof | New IMEX framework / schema migrator | Extend `ImportExportRoundTripIT` | D-06; existing wipe/import/LIVE path |
| Older-runtime proof | Dual-classpath simulator | Docs + optional current unknown-enum test | D-05 |
| Op-matrix coverage | New parameterized suite from scratch | Existing `BodyMatcherTest` | Phase 13 source of truth |
| UI behavior coverage | Playwright E2E for every assert | Filtered Vitest (14/15) | D-07/D-08; already green |
| tsc error | Broad EndpointDrawer refactor | One-line mock `{ ok: true, endpoint: … }` | D-09 |
| ProblemDetail mapping | Custom error DTO for docs demo | Existing `GlobalExceptionHandler` + Spring `HttpMessageNotReadable` | Already ASVS-aligned |

**Key insight:** Closeout = **prove existing seams** + **document the enum fail-loud contract** — not new product surface.

---

## Common Pitfalls

### Pitfall 1: Host JAVA_HOME is JDK 8
**What goes wrong:** `./mvnw` without toolchains fails or uses wrong JDK; failsafe never runs on 21.  
**Why it happens:** Default `java -version` on this host is OpenJDK 8. [VERIFIED: env probe 2026-07-30]  
**How to avoid:** Always `.\build.ps1 …` or `.\mvnw -t toolchains.xml …`. For IT-only: skip frontend npm install.  
**Warning signs:** `Unsupported class file` / toolchain resolution errors.

### Pitfall 2: Confusing ignoreUnknown keys with unknown enums
**What goes wrong:** Docs or code change that “ignore unknown” is thought to swallow `JSON_ASSERT` on old runtimes → silent strip.  
**Why it happens:** `MockConfig` has `ignoreUnknown=true`. [VERIFIED: MockConfig.java]  
**How to avoid:** Docs call out: unknown **keys** ignored; unknown **enum values** fail deserialize. Never add enum-as-null.  
**Warning signs:** Tests that expect import success with typo `bodyRule.type`.

### Pitfall 3: Expecting `IMEX_VALIDATION` code for Jackson enum failure
**What goes wrong:** Test asserts `code=IMEX_VALIDATION` but Spring returns generic 400 ProblemDetail from `HttpMessageNotReadableException` (handler does not map that to IMEX code). [VERIFIED: GlobalExceptionHandler.java — only `ImportValidationException` sets `code`]  
**How to avoid:** Assert HTTP 400 + ProblemDetail body present; treat `IMEX_VALIDATION` as optional/`or equivalent` per D-04. Schema mismatch tests already use `IMEX_VALIDATION` via `enforceSchemaVersion`.  
**Warning signs:** Brittle `assertThat(problem.get("code")).isEqualTo("IMEX_VALIDATION")` on raw unknown enum.

### Pitfall 4: Round-trip IT without JSON_PATH sibling
**What goes wrong:** Proves JSON_ASSERT only; misses “no forced rewrite” (D-02/D-06).  
**How to avoid:** Same package (or same wipe/import session) includes a `JSON_PATH` endpoint/branch; assert GET still `type=JSON_PATH` and `asserts` null/absent.

### Pitfall 5: Create vs Update mock asymmetry
**What goes wrong:** `createEndpoint` success is `{ ok: true }` (valid); `updateEndpoint` requires `{ ok: true; endpoint: Endpoint }` — only update mocks TS2345. [VERIFIED: endpoints.ts L109–115, EndpointDrawer.test.tsx:963]  
**How to avoid:** Fix only `updateSpy` at the JSON_ASSERT edit test; leave create spies alone.

### Pitfall 6: Vitest worker flake
**What goes wrong:** Full parallel suite hangs/fails on Windows.  
**How to avoid:** Rely on `vitest.config.ts` (`pool: 'threads'`, `maxWorkers: 1`, `teardownTimeout: 120_000`) and filtered file lists (D-08). [VERIFIED: vitest.config.ts]

### Pitfall 7: Skipping frontend install flags on IT-only Maven
**What goes wrong:** Failsafe verify rebuilds UI unnecessarily / fails on Node.  
**How to avoid:** Use Phase 13 flags: `-Dskip.installnodenpm=true -Dskip.npm=true -Dsurefire.skip=true` for IT-only. [CITED: 13-VERIFICATION.md]

---

## Code Examples

### IMEX round-trip skeleton (extend ImportExportRoundTripIT)

```java
// Source: mirror BranchDispatchIT bodyRule construction + ImportExportRoundTripIT wipe/import
// [VERIFIED: BranchDispatchIT.java, ImportExportRoundTripIT.java]

@Test
void jsonAssertAndLegacyJsonPathRoundTrip() {
    // 1) Create endpoint A: BodyRule JSON_ASSERT with EXISTS (+ optional EQ)
    // 2) Create endpoint B: BodyRule JSON_PATH value "$.legacy" asserts=null
    // 3) Export both IDs → assert schemaVersion == 1
    // 4) REPLACE wipe with empty package → re-import exported document
    // 5) GET A: type JSON_ASSERT, asserts unchanged; GET B: type JSON_PATH, not rewritten
    // 6) Mock POST to A with matching body → expected branch body (LIVE after rebuild)
}
```

### Optional unknown-type fail-loud (ImportExportApiTest)

```java
// Source: pattern from ImportExportApiTest.rejectSchemaVersion + raw JSON body
// [VERIFIED: ImportExportApiTest.java]

@Test
void rejectUnknownBodyMatchType() {
    // document schemaVersion=1 with responses[0].bodyRule.type = "NOT_A_REAL_TYPE"
    // POST /api/import-export/preview or /import
    // expect HTTP 400 + ProblemDetail (code may be absent — not IMEX_VALIDATION)
    // assert endpointCount unchanged if using import with side effects
}
```

Prefer **preview** or assert no persist if using import, matching existing transactional fail-closed tests.

### Unit alternative (discretion)

```java
// Source: BodyRuleJsonAssertSerdeTest ObjectMapper pattern
// [VERIFIED: BodyRuleJsonAssertSerdeTest.java]

@Test
void unknownBodyMatchTypeFailsDeserialize() {
    assertThatThrownBy(() ->
        MAPPER.readValue("{\"type\":\"NOT_A_REAL_TYPE\",\"value\":null}", MockConfig.BodyRule.class))
        .isInstanceOf(Exception.class); // Jackson InvalidFormat / DatabindException
}
```

**Recommendation:** Prefer **HTTP-level** `ImportExportApiTest` so ProblemDetail visibility matches D-04 operator wording; unit deserialize is acceptable minimum if IT flaky. [ASSUMED: planner pick]

### EndpointDrawer TS2345 fix (D-09)

```typescript
// Source: endpoints.ts UpdateEndpointResult + editEndpointWithAssert fixture
// File: mock-board-ui/src/components/EndpointDrawer.test.tsx ~963
// [VERIFIED: codebase]

const updateSpy = vi
  .spyOn(endpointsApi, 'updateEndpoint')
  .mockResolvedValue({ ok: true, endpoint: editEndpointWithAssert })
```

### Docs outline (recommended)

```markdown
# IMEX compatibility (schemaVersion 1)

## Additive fields
- schemaVersion remains 1
- JSON_ASSERT + asserts[] are additive on BodyRule

## Older runtimes
- Must fail import clearly on unknown bodyRule.type
- Must NEVER silently strip JSON_ASSERT / asserts
- Silent strip is a **bug**, not a compatibility feature

## Mechanism
- ConfigPackageDocument: ignoreUnknown=false (top-level)
- MockConfig: ignoreUnknown=true (unknown keys only)
- BodyMatchType enum: unknown values fail Jackson deserialize

## Operator UI
- Config Migration page (`ConfigMigrationPage`) — no MERGE redesign
```

Path: `docs/imex-compatibility.md`; link from `README.md` under a short “Compatibility” or “Import/Export” bullet. [ASSUMED: section title]

---

## Project Constraints (from .cursor/rules/)

From `.cursor/rules/automated-testing.mdc` [VERIFIED: file]:

1. All new **features** and **UI behavior** must include automated tests in the same change.
2. **Backend:** JUnit `*Test.java`; integration `*IT.java` via failsafe.
3. **Frontend:** Vitest + RTL for components; Playwright for user journeys.
4. **Not required:** pure visual style/layout (colors, spacing, typography) — human UI-SPEC sign-off.
5. **Still required:** interactive behavior (submit, validation, API errors, list refresh).
6. Do not mark work complete without **passing** tests; bug fixes need regression tests.

**Phase 16 application:**

- New IMEX round-trip behavior proof → **must** ship with the IT (D-06) — satisfies rule.
- Docs-only plan may omit tests but cannot alone close COMPAT-01 without the IT plan.
- TS2345 fix is test hygiene; after fix, `tsc` + affected Vitest must pass.
- UI-SPEC **not** required (no new UI surfaces) — aligns with “visual not required.”
- Do **not** claim COMPAT-02 complete without re-running the listed automated commands.

Also honor CLAUDE.md / stack: JDK 21, Spring Boot 4.x, MVC + virtual threads, no WireMock embed, H2 PostgreSQL mode — unchanged this phase. [CITED: CLAUDE.md]

---

## Validation Architecture

> `workflow.nyquist_validation: true` in `.planning/config.json` [VERIFIED: config.json]

### Test Framework

| Property | Value |
|----------|-------|
| Backend unit | JUnit Jupiter via Surefire (`*Test.java`) |
| Backend IT | Failsafe (`*IT.java`) |
| Frontend | Vitest 4.1.9 + RTL + jsdom |
| Config | `pom.xml` surefire/failsafe; `mock-board-ui/vitest.config.ts` |
| Quick run (unit) | `.\build.ps1 -q "-Dtest=BodyMatcherTest" test` |
| Quick run (IMEX IT) | `.\build.ps1 -q "-Dskip.installnodenpm=true" "-Dskip.npm=true" "-Dsurefire.skip=true" "-Dit.test=ImportExportRoundTripIT" verify` |
| Full COMPAT-02 gate | Commands in table below |
| Typecheck | `cd mock-board-ui; npx tsc -p tsconfig.app.json --noEmit` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| COMPAT-01 | schemaVersion remains 1 on export | IT | `ImportExportRoundTripIT` (existing + new) | ✅ extend |
| COMPAT-01 | JSON_ASSERT export→import→dispatch / GET identity | IT | New method in `ImportExportRoundTripIT` | ❌ Wave 0 |
| COMPAT-01 | JSON_PATH sibling not rewritten | IT | Same new method | ❌ Wave 0 |
| COMPAT-01 | Docs state fail-loud / no silent strip | Manual doc review + README link | N/A automated | ❌ Wave 0 (`docs/imex-compatibility.md`) |
| COMPAT-01 | Unrecognized bodyRule.type → clear 400 | API test or unit serde | `ImportExportApiTest` or `BodyRuleJsonAssertSerdeTest` | ❌ optional Wave 0 |
| COMPAT-02 | Op matrix null/missing/`[]`/`{}`/`""`/scalars | unit | See cmd A | ✅ `BodyMatcherTest` |
| COMPAT-02 | ≥2 dispatch ITs EXISTS+EQ, EMPTY | IT | See cmd B | ✅ `BranchDispatchIT` |
| COMPAT-02 | Vitest mode/value/summaries/help/legacy | component | See cmd D | ✅ Phase 14/15 files |
| COMPAT-02 / D-09 | tsc clean | typecheck | See cmd E | ⚠️ file exists, type error |

### Explicit verify commands (Windows)

**A — Unit op matrix (+ related):**
```powershell
.\build.ps1 -q "-Dtest=BodyMatcherTest,BodyRuleJsonAssertSerdeTest,BranchConfigValidatorTest" test
```

**B — Dispatch ITs:**
```powershell
.\build.ps1 -q "-Dskip.installnodenpm=true" "-Dskip.npm=true" "-Dsurefire.skip=true" "-Dit.test=BranchDispatchIT" verify
```

**C — IMEX round-trip IT (after Wave 0 add):**
```powershell
.\build.ps1 -q "-Dskip.installnodenpm=true" "-Dskip.npm=true" "-Dsurefire.skip=true" "-Dit.test=ImportExportRoundTripIT" verify
```

**D — Filtered Vitest (COMPAT-02 UI floor):**
```powershell
cd mock-board-ui
npx vitest run --maxWorkers=1 --pool=threads `
  src/matching/matchSummaries.test.ts `
  src/matching/matchingHelp.test.ts `
  src/components/MatchingRuleFields.test.tsx `
  src/components/EndpointDrawer.test.tsx
```
Optional name filter (Phase 14 style) if suite too slow:
```powershell
npx vitest run --maxWorkers=1 --pool=threads `
  src/matching/matchSummaries.test.ts `
  src/matching/matchingHelp.test.ts `
  src/components/MatchingRuleFields.test.tsx `
  src/components/EndpointDrawer.test.tsx `
  -t "summarizeBodyAssert|matchingHelp|needsAssertValueField|mapper|body assert|JSON_PATH convert|匹配规则说明|操作符|JSON_ASSERT|JSON_PATH:|QH-"
```

**E — Typecheck:**
```powershell
cd mock-board-ui
npx tsc -p tsconfig.app.json --noEmit
```

### Sampling Rate

- **Per task commit:** Narrowest command for touched layer (A or C or E).
- **Per wave merge:** A+C or D+E as applicable.
- **Phase gate:** A + B + C + D + E all exit 0 before `/gsd-verify-work`.

### Wave 0 Gaps

- [ ] Extend `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — JSON_ASSERT + JSON_PATH sibling round-trip (COMPAT-01 / D-06)
- [ ] Optional: unknown `bodyRule.type` fail-loud in `ImportExportApiTest` or serde unit (D-05)
- [ ] Create `docs/imex-compatibility.md` + README link (D-04)
- [ ] Fix `mock-board-ui/src/components/EndpointDrawer.test.tsx:963` UpdateEndpointResult mock (D-09)
- [ ] Framework install: **none** — Maven/Vitest already present

*(Existing BodyMatcherTest / BranchDispatchIT / Phase 14–15 Vitest cover COMPAT-02 behavioral bullets — re-run only.)*

---

## Security Domain

> `workflow.security_enforcement: true`, ASVS L1, `security_block_on: high` [VERIFIED: .planning/config.json]

Each PLAN must include a `threat_model` section; **block on high**.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Admin IMEX assumed trusted network (existing posture) |
| V3 Session Management | no | — |
| V4 Access Control | no (unchanged) | No new authz surface |
| V5 Input Validation | **yes** | Jackson enum fail-loud; `BranchConfigValidator`; `enforceSchemaVersion`; maxBytes |
| V6 Cryptography | no | — |
| V7 Error Handling | **yes** | ProblemDetail; `server.error.include-stacktrace=never` [CITED: GlobalExceptionHandler] |

### Known Threat Patterns for IMEX closeout

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Malicious package with unknown body types silently accepted / stripped | Tampering | Fail deserialize; document never-strip; optional regression test |
| Oversized import DoS | Denial of Service | Existing `enforceMaxBytes` / asserts list cap (32) — do not weaken |
| ProblemDetail stack leak | Information Disclosure | Keep include-stacktrace=never; do not add debug dumps to docs samples |
| Assert REGEX ReDoS via imported package | Denial of Service | Existing REGEX max length 512 in validator — do not reopen |
| Docs encouraging “ignore unknown enums” | Elevation / Tampering | Explicit anti-pattern in `imex-compatibility.md` |

**High-risk blockers for planner:** Any plan that enables enum-as-null, strips unknown body types, or bumps schemaVersion without migration story → **block**.

---

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 (GraalVM/Zulu paths in build.ps1) | Maven compile/IT | ✓ via build.ps1 | 21.x paths in script | Adjust build.ps1 paths |
| Default `java` on PATH | — | ✓ but **JDK 8** | 1.8.0_472 | **Do not use** — always build.ps1/toolchains |
| Node.js | Vitest / tsc | ✓ | v24.5.0 | — |
| npm | Vitest | ✓ | 12.0.1 | — |
| toolchains.xml | Maven toolchain | ✓ | present | — |
| Vitest installed | Frontend gate | ✓ | 4.1.9 | `npm ci` in mock-board-ui |

**Missing dependencies with no fallback:** none for this phase (assuming build.ps1 JDK paths still valid on executor machine).

**Missing dependencies with fallback:** Host JAVA_HOME=8 → always use `build.ps1`.

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| schemaVersion bump for every field | Additive nested fields on schemaVersion 1 | v2.0 IMEX + v2.1 design | JSON_ASSERT needs no package version bump |
| Forced Flyway rewrite of JSON_PATH | Keep execute + optional UI convert | Phase 13 D-14 | IMEX must not rewrite either |
| Full npm test as only gate | Filtered Vitest + maxWorkers=1 | Phase 14 pool fix | Phase 16 acceptance floor |

**Deprecated/outdated:**

- Treating “ignoreUnknown=true on MockConfig” as license to accept unknown enums — incorrect; document the distinction.

---

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | HTTP unknown-enum import yields ProblemDetail without necessarily `code=IMEX_VALIDATION` | Pitfalls / Code Examples | Over-strict test fails; soften assertion |
| A2 | README section title “Compatibility” / “Import/Export” is fine | Docs outline | Cosmetic — discretion allows any clear link |
| A3 | Prefer HTTP fail-loud test over pure unit deserialize | Discretion | Unit-only still meets D-05 optional bar |
| A4 | build.ps1 JDK paths remain valid on planner/executor hosts | Environment | Need path edit before verify |

**If wrong:** Planner softens assertions / doc link text; does not change D-01..D-09 locks.

---

## Open Questions (RESOLVED)

1. **Fixture style for round-trip IT**
   - What we know: `src/test/resources/imex/*.json` exists for ApiTest; RoundTripIT uses inline Java builders.
   - What's unclear: which is clearer for dual bodyRule shapes.
   - Recommendation: **inline typed `MockConfig` builders** in RoundTripIT (type-safe); optional golden JSON only if ApiTest unknown-type case wants a file.
   - **RESOLVED:** Use **inline typed `MockConfig` builders** in `ImportExportRoundTripIT` (plan 16-01 Task 1); no new classpath fixture required for the round-trip IT. ApiTest unknown-type may use inline Map builders or an optional fixture file.

2. **Unknown-type test required or optional?**
   - What we know: D-05 says optional if coverage missing (it is missing).
   - Recommendation: **Include** a small ApiTest or serde test in the IMEX plan — cheap insurance for “never strip.”
   - **RESOLVED:** **Include** HTTP-level `ImportExportApiTest` unknown `bodyRule.type` fail-loud (plan 16-01 Task 2) — assert HTTP 400 + ProblemDetail; do not require `code=IMEX_VALIDATION`.

No blocking open questions for planning.

---

## Sources

### Primary (HIGH confidence)
- `.planning/phases/16-compatibility-verification-closeout/16-CONTEXT.md` — D-01..D-09 locks
- `.planning/REQUIREMENTS.md` — COMPAT-01, COMPAT-02
- `.planning/phases/13|14|15-*-VERIFICATION.md` — green suite evidence
- `ConfigPackageDocument.java`, `ImportExportService.java`, `MockConfig.java`, `BodyMatchType.java`
- `ImportExportRoundTripIT.java`, `ImportExportApiTest.java`, `BodyMatcherTest.java`, `BranchDispatchIT.java`
- `mock-board-ui/src/api/endpoints.ts`, `EndpointDrawer.test.tsx:963`, `vitest.config.ts`
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` § IMEX / OpenAPI
- `.cursor/rules/automated-testing.mdc`, `.planning/config.json`

### Secondary (MEDIUM confidence)
- Phase 13–15 STATE.md decision residue (Vitest pool lessons)
- Spring `ResponseEntityExceptionHandler` default for `HttpMessageNotReadableException` (behavior inferred from handler inheritance; not re-probed with a live request this session) [ASSUMED for exact ProblemDetail fields]

### Tertiary (LOW confidence)
- Exact README heading wording for the docs link

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new deps; versions from repo
- Architecture: HIGH — IMEX path and annotations verified in source
- Pitfalls: HIGH — JDK8 host, enum vs ignoreUnknown, UpdateEndpointResult asymmetry verified
- Gap analysis: HIGH — grepped absence of JSON_ASSERT in IMEX tests; missing docs file

**Research date:** 2026-07-30  
**Valid until:** 2026-08-30 (stable closeout domain)

---

## RESEARCH COMPLETE

**Phase:** 16 — Compatibility + Verification Closeout  
**Confidence:** HIGH

### Key findings
1. **COMPAT-02 is mostly already green** — re-run `BodyMatcherTest`, `BranchDispatchIT`, and filtered Vitest; do not rewrite suites.
2. **COMPAT-01’s real code gap is IMEX** — `ImportExportRoundTripIT` never exercises `JSON_ASSERT`; add JSON_ASSERT + legacy `JSON_PATH` sibling round-trip (D-06).
3. **Docs gap** — create `docs/imex-compatibility.md` (schemaVersion 1, fail-loud unknown enum, never silent strip) and link from `README.md`.
4. **tsc gap** — one `updateEndpoint` mock at `EndpointDrawer.test.tsx:963` needs `endpoint: editEndpointWithAssert`.
5. **Windows verify** — always `build.ps1` + toolchains (host Java is 8); Vitest `maxWorkers=1`; IT-only skips npm.

### Recommended plan wave split (fine)

| Wave / Plan | Focus | Req | Deliverables |
|-------------|-------|-----|--------------|
| **16-01 IT** | IMEX round-trip + optional unknown-type fail-loud | COMPAT-01 | Extend `ImportExportRoundTripIT`; optional `ImportExportApiTest` / serde |
| **16-02 tsc** | EndpointDrawer mock typing | D-09 / gate | Fix TS2345; `tsc --noEmit` 0 |
| **16-03 docs** | Operator contract | COMPAT-01 | `docs/imex-compatibility.md` + README link |
| **16-04 verify** | Closeout gates | COMPAT-02 (+01 proof) | Re-run cmds A–E; mark REQUIREMENTS; threat_model per plan |

Prefer **IT → tsc → docs → verify** (locks behavior before documenting). Docs may parallel tsc if staffing allows — both are small and independent of each other.
