# Phase 16: Compatibility + Verification Closeout - Context

**Gathered:** 2026-07-30
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from design + Phases 13–15 locks)

<domain>
## Phase Boundary

Close out v2.1 Matching UX + JSON Body Asserts by proving **IMEX stays additive and safe** on `schemaVersion` 1 and that **automated coverage** for the assert op matrix, live dispatch, and UI behaviors is green end-to-end.

**In scope:** COMPAT-01 (IMEX additive round-trip + docs for older-runtime fail-loud), COMPAT-02 (unit op matrix + ≥2 dispatch ITs + Vitest gates green), small hygiene that unblocks the closeout gate (EndpointDrawer.test.tsx TS2345 if typecheck is in the gate).

**Out of scope:** Engine/op-matrix semantic changes (Phase 13 locked); Body assert / help UI rework (Phase 14 locked); Query/Header polish (Phase 15 locked); `schemaVersion` bump; forced Flyway rewrite of `JSON_PATH`; OpenAPI emitting `JSON_ASSERT` (MATCH-F05); IMEX multi-sibling MERGE UX (IMEX-F01); try-match panel / EndpointDrawer IA redesign.

</domain>

<decisions>
## Implementation Decisions

### IMEX schemaVersion & additive contract (COMPAT-01)
- **D-01:** Keep config package `schemaVersion` at **1** (`ConfigPackageDocument.CURRENT_SCHEMA_VERSION`). Do **not** bump the version for `JSON_ASSERT` / `asserts[]` — they are additive fields on the existing nested `MockConfig` / `BodyRule` shape.
- **D-02:** IMEX export/import must **round-trip** `JSON_ASSERT` (type + `asserts[]`) unchanged. Historical `JSON_PATH` rows must continue to round-trip **without** forced rewrite to `JSON_ASSERT` / `NOT_EMPTY`.
- **D-03:** OpenAPI import remains unchanged for this phase — still must not be required to emit `JSON_ASSERT` drafts (MATCH-F05 stays deferred).

### Older-runtime fail-loud documentation (COMPAT-01)
- **D-04:** Ship durable operator/dev documentation (recommended path: `docs/imex-compatibility.md`, linked from root `README.md`) stating:
  1. Packages stay on `schemaVersion: 1`; `JSON_ASSERT` is an additive body match type.
  2. A runtime that does **not** know `BodyMatchType.JSON_ASSERT` **must fail import clearly** (deserialize / validation error with visible ProblemDetail / `IMEX_VALIDATION` — or equivalent), and must **never silently strip** unknown body types or assert rows.
  3. Mechanism note: nested `MockConfig` uses `@JsonIgnoreProperties(ignoreUnknown = true)` for *unknown keys*, but an **unknown enum value** for `bodyRule.type` still fails Jackson deserialize on older enums — that is the intended fail-loud path; do not enable “read unknown enum as null” or strip-on-unknown for body match types.
- **D-05:** Documentation is the primary COMPAT-01 deliverable for “older runtimes.” Do **not** implement a parallel “simulate old runtime” binary. Optionally add a **current-runtime** regression that an unrecognized `bodyRule.type` string fails import with a clear validation/ProblemDetail response (mirrors the fail-loud contract) if no such coverage exists.

### IMEX round-trip proof (COMPAT-01)
- **D-06:** Add or extend automated IMEX coverage so a package containing at least one `JSON_ASSERT` branch **exports → imports → still dispatches** (or admin GET returns identical `bodyRule`). Prefer extending existing `ImportExportRoundTripIT` / `ImportExportApiTest` patterns rather than a new IMEX subsystem. Include a fixture that also carries a legacy `JSON_PATH` sibling to prove no forced rewrite.

### Automated coverage gates (COMPAT-02)
- **D-07:** Closeout gate must prove **all** of the following green (re-run existing suites; fill gaps only if a COMPAT-02 bullet is missing):
  - **Unit op matrix:** `BodyMatcherTest` covers EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX against null / missing / `[]` / `{}` / `""` / scalars (Phase 13 source of truth — do not reopen semantics).
  - **Dispatch ITs:** ≥2 live cases in `BranchDispatchIT` (EXISTS+EQ and EMPTY already shipped; keep them green; soft-miss coverage may remain but is not a new requirement).
  - **Vitest:** mode switch (Whole vs Path asserts), value visibility (`needsAssertValueField`), Chinese summaries, help Collapse + op tooltips, legacy `JSON_PATH` load + optional convert — reuse Phase 14/15 filtered suites; prefer host-stable Vitest pool (`maxWorkers=1`, threads, teardownTimeout) already set in `vitest.config.ts`.
- **D-08:** Phase 16 verify commands should be **explicit and reproducible** in plans (Maven toolchains / `build.ps1` flags for failsafe on JDK8 hosts; filtered Vitest patterns for MatchingRuleFields / EndpointDrawer / matchingHelp / matchSummaries). Full `npm test` is nice-to-have if stable; filtered green is the acceptance floor when host workers flake.

### EndpointDrawer tsc hygiene
- **D-09:** Fold the Phase 15 deferred `EndpointDrawer.test.tsx` TS2345 (`{ ok: true }` missing `endpoint` on `UpdateEndpointResult`) into this phase and **fix it** so `npx tsc -p tsconfig.app.json --noEmit` exits 0 for the closeout typecheck gate. Scope is that one mock return shape (or equivalent minimal typing fix) — not an EndpointDrawer redesign.

### Claude's Discretion
- Exact doc filename/section layout under `docs/` as long as README links it and COMPAT-01 wording is unambiguous.
- Whether fail-loud unknown-type coverage is a dedicated IT vs unit deserialize test.
- Whether to add a small IMEX fixture JSON under `src/test/resources` vs inline builders.
- Ordering of plans (docs-first vs tests-first) — prefer tests that lock round-trip + gates, then docs, or docs + tests in parallel plans if small.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / design (IMEX + COMPAT)
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — § IMEX / OpenAPI (additive schemaVersion 1; older runtimes fail import clearly; no OAS JSON_ASSERT this milestone); § Persistence (no mandatory Flyway)
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — delivery waves; IMEX smoke / no schemaVersion bump notes

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — COMPAT-01, COMPAT-02 (Pending)
- `.planning/ROADMAP.md` — Phase 16 goal + success criteria
- `.planning/STATE.md` — current position; Phase 13–15 decision residue
- `.planning/PROJECT.md` — v2.1 shipped features; next = Phase 16

### Prior phases (locked — honor, do not reopen)
- `.planning/phases/13-json-assert-engine-admin-api/13-CONTEXT.md` — D-01…D-14 engine/API; D-14 defers IMEX docs to Phase 16
- `.planning/phases/13-json-assert-engine-admin-api/13-VERIFICATION.md` — BodyMatcherTest + BranchDispatchIT evidence already green
- `.planning/phases/14-body-assert-ui-in-editor-help/14-CONTEXT.md` — BODY-*/HELP-*; Vitest behaviors for COMPAT-02 UI bullets
- `.planning/phases/14-body-assert-ui-in-editor-help/14-VERIFICATION.md` — filtered Vitest 29-pass pattern
- `.planning/phases/15-query-header-matchingrulefields-polish/15-CONTEXT.md` — QH-* UI-only; COMPAT deferred here
- `.planning/phases/15-query-header-matchingrulefields-polish/15-VERIFICATION.md` — Phase 15 green
- `.planning/phases/15-query-header-matchingrulefields-polish/deferred-items.md` — EndpointDrawer.test.tsx TS2345 → fold per D-09

### Existing IMEX / validation code
- `src/main/java/com/mockboard/admin/dto/imex/ConfigPackageDocument.java` — `CURRENT_SCHEMA_VERSION = 1`; top-level `ignoreUnknown=false`
- `src/main/java/com/mockboard/admin/ImportExportService.java` — `enforceSchemaVersion`; `lightValidateEndpoints` → `BranchConfigValidator`
- `src/main/java/com/mockboard/domain/MockConfig.java` — nested `ignoreUnknown=true`; `BodyRule` + `asserts`
- `src/main/java/com/mockboard/engine/matching/BodyMatchType.java` — includes `JSON_ASSERT`
- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — ASSERT_VALIDATION on save/import path
- `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — live IMEX round-trip pattern to extend
- `src/test/java/com/mockboard/admin/ImportExportApiTest.java` — schemaVersion / validation ProblemDetail patterns
- `mock-board-ui/src/components/ConfigMigrationPage.tsx` + `mock-board-ui/src/api/imex.ts` — UI IMEX client (no MERGE redesign)
- `mock-board-ui/vitest.config.ts` — host-stable pool defaults for COMPAT-02 Vitest gate

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `ImportExportRoundTripIT` / `ImportExportApiTest` — export → wipe/import → mock hit; schemaVersion=1 fixtures; ProblemDetail `IMEX_VALIDATION`
- `BranchConfigValidator` + `ImportValidationException.CODE_ASSERT_VALIDATION` — import path already validates `JSON_ASSERT` when type is known
- `BodyMatcherTest` + `BranchDispatchIT` — COMPAT-02 backend evidence largely already present from Phase 13
- Phase 14/15 Vitest files — MatchingRuleFields, EndpointDrawer, matchingHelp, matchSummaries
- `ConfigMigrationPage` — operator-facing IMEX UI; docs link can point operators here + `docs/imex-compatibility.md`

### Established Patterns
- Additive evolution: keep `schemaVersion` 1; nested MockConfig ignores unknown *keys*; enums must fail on unknown *values*
- Failsafe on JDK8 host: `build.ps1` + `-Dskip.installnodenpm` / `-Dskip.npm` / surefire.skip for IT-only runs
- Vitest: threads + `maxWorkers=1` + teardownTimeout (avoid `isolate:false` cross-file pollution)

### Integration Points
- IMEX import already calls `branchConfigValidator.validate` on package responses — JSON_ASSERT validation rides that path
- No new admin API surface required for COMPAT-*
- UI Config Migration page needs no MERGE UX work; optional doc link only if lightweight

</code_context>

<specifics>
## Specific Ideas

- Document explicitly that silent strip of `JSON_ASSERT` is a **bug**, not a compatibility feature.
- Round-trip fixture should include both `JSON_ASSERT` and legacy `JSON_PATH` in the same package to make “no forced rewrite” visible in one test.
- Prefer proving COMPAT-02 by **re-running** Phase 13–15 suites over rewriting them; only add tests where a COMPAT bullet is unmet (especially IMEX JSON_ASSERT round-trip, which Phase 13 deferred).

</specifics>

<deferred>
## Deferred Ideas

- OpenAPI import emitting `JSON_ASSERT` from schema → MATCH-F05 (future)
- IMEX multi-sibling MERGE UX → IMEX-F01 (v2.0 carry)
- Podman local image build → OPS-F01
- Try-match / dry-run panel → MATCH-F01
- Full EndpointDrawer IA redesign → MATCH-F02
- Forced Flyway rewrite of historical `JSON_PATH` → rejected (Phase 13 D-14)

None — discussion stayed within phase scope aside from the deferred list above.

</deferred>

---

*Phase: 16-Compatibility + Verification Closeout*
*Context gathered: 2026-07-30*
