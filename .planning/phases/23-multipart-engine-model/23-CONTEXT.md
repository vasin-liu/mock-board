# Phase 23: Multipart Engine + Model - Context

**Gathered:** 2026-08-09
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.4 research + MPART-02..05 + BodyMatcher/IMEX patterns)

<domain>
## Phase Boundary

Deliver **capped `multipart/form-data` parse + field-name body matching** on the mock plane so upload requests stop silently soft-missing via `RequestBodyReader` → `null`. Include Chinese diagnose for failed multipart field rules, admin save validation, and IMEX additive round-trip with fail-loud unknown types.

**In scope:** MPART-02, MPART-03, MPART-04, MPART-05 — replace multipart→null reader with capped parts view; new `BodyMatchType` + field rules on `BodyRule`; `BodyMatcher` match + Chinese diagnose; `BranchConfigValidator` save checks; Attribution summary; multipart-aware optional snapshot summary (not full binaries); unit op-matrix + dispatch/IMEX ITs; zero new Maven deps unless servlet Parts path is proven blocked.

**Out of scope:** Matching Studio UI / Chinese help rows (MPART-01, MPART-06 → Phase 24); try-match multipart sample UX / evaluate wire for pasted multipart (TRY-01 → Phase 24); call-log near-miss isomorphic panel (LOGN-* → Phase 25); binary file content equality; text/raw/XML body types (MATCH-F04-EXT); nested WireMock-complete multipartPatterns; NEAR-F01 mock-404 near-miss; persist near-miss on `request_log`.

</domain>

<decisions>
## Implementation Decisions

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

### Auto-selection log
```
[--auto] Selected all gray areas: Parts parse ownership, Cap policy & over-cap behavior, Wire shape & operators, Chinese diagnose + validation/IMEX, Snapshot multipart summary.
[auto] Parts parse — Q: How end multipart→null? → Selected: "Servlet Part API into parts-aware BodySnapshot; never dual-read; zero new deps" (recommended — ARCHITECTURE Pattern 1 + STACK)
[auto] Caps — Q: Reject vs soft-miss when over cap? → Selected: "Hard yml caps (32 parts / 64KiB per part / total≤body max); soft miss + Chinese overflow diagnose; no binary equality" (recommended — MPART-04 + soft-miss tradition)
[auto] Wire/ops — Q: Model shape? → Selected: "BodyMatchType.MULTIPART_FIELDS + multipartFields AND list; PRESENT|EQUALS|CONTAINS|FILENAME_EQUALS; no raw-boundary CONTAINS" (recommended — FEATURES MVP + COMPAT additive)
[auto] Diagnose/IMEX — Q: Fail style? → Selected: "Chinese structured diagnose via BodyMatcher.diagnose; schemaVersion 1 additive; unknown type fail-loud" (recommended — MPART-03/05 + COMPAT-01)
[auto] Snapshot — Q: Phase 23 depth? → Selected: "Multipart-safe summary + opacity/trunc flags when snapshot on; never store full binaries" (recommended — FEATURES dependency note + Phase 25 honesty)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.4 Multipart Matching + Log Near-Miss; MATCH-F04 field-name only; Key Decisions (IMEX fail-loud, soft miss, near-miss never BranchSelector)
- `.planning/REQUIREMENTS.md` — MPART-02..MPART-05 (Phase 23); MPART-01/06/TRY-01 Phase 24; LOGN-* Phase 25
- `.planning/ROADMAP.md` — Phase 23 goal + four success criteria
- `.planning/STATE.md` — engine → Studio → log near-miss order; MATCH-F04-EXT deferred

### Research (v2.4)
- `.planning/research/SUMMARY.md` — silent multipart soft-miss landmine; field-first MVP; phase order 23→24→25
- `.planning/research/ARCHITECTURE.md` — Pattern 1 parts-aware BodySnapshot; seam table; build order
- `.planning/research/FEATURES.md` — MVP ops; anti-features (binary equality, persist near-miss)
- `.planning/research/PITFALLS.md` — Pitfall 1 null multipart; Pitfall 6 IMEX silent drop; never CONTAINS on raw multipart text
- `.planning/research/STACK.md` — servlet Part API; zero new deps; mime4j only if blocked

### Prior phase context
- `.planning/milestones/v2.1-phases/13-json-assert-engine-admin-api/13-CONTEXT.md` — BodyRule additive shape; soft miss; ProblemDetail errors[]; op matrix as help source of truth
- `.planning/milestones/v2.1-phases/16-compatibility-verification-closeout/16-CONTEXT.md` — schemaVersion 1 additive; unknown BodyMatchType fail-loud
- `.planning/milestones/v2.3-phases/20-request-snapshot/20-CONTEXT.md` — snapshot default off; 64 KiB persist cap; honesty flags
- `.planning/milestones/v2.3-phases/21-panel-near-miss/21-CONTEXT.md` — diagnose feeds near-miss; never BranchSelector
- `.planning/milestones/v1.0-phases/03-multidimensional-matching/03-CONTEXT.md` — body matching foundation / BodySnapshot

### Code (integration points)
- `src/main/java/com/mockboard/dispatch/RequestBodyReader.java` — multipart early-return `null` (must change)
- `src/main/java/com/mockboard/engine/matching/BodyMatchType.java` — add `MULTIPART_FIELDS`
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — match + diagnose
- `src/main/java/com/mockboard/engine/matching/BranchSelector.java` — unchanged orchestration
- `src/main/java/com/mockboard/engine/matching/NearMissDiagnostics.java` — consume multipart diagnose
- `src/main/java/com/mockboard/domain/MockConfig.java` — `BodyRule` additive fields
- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — save-time validation
- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — summarize multipart
- `src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java` — multipart-safe summary
- `src/main/java/com/mockboard/admin/ImportExportService.java` / IMEX validation — fail-loud unknown types
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — op matrix home
- `src/main/resources/application.yml` — `mock.request-body-max-bytes` / snapshot knobs
- `.cursor/rules/automated-testing.mdc` — tests required with feature

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `RequestBodyReader` — sole mock-plane body gate; today returns `null` for `multipart/*` (the bug this phase ends)
- `BodyMatcher` / `BodyMatcherTest` — extend switch + diagnose like `JSON_ASSERT`
- `BranchConfigValidator` + `ImportValidationException` ProblemDetail `errors[]` — save/IMEX validation pattern
- `AttributionBuilder.summarizeBodyRule` — add multipart case
- `RequestSnapshotCapture` — extend for multipart-safe summary when snapshot enabled
- `NearMissDiagnostics` — already calls `BodyMatcher.diagnose`; multipart details should flow without BranchSelector changes

### Established Patterns
- Soft miss on parse/type mismatch (never 500 from matcher)
- Additive `BodyRule` JSON column fields — no Flyway rewrite of historical body rules
- schemaVersion 1 IMEX + fail-loud unknown enums (COMPAT-01)
- yml/env caps for body/snapshot sizes; dual-plane mock vs admin
- Op matrix in tests is the source of truth for later UI help (Phase 14/24 pattern)

### Integration Points
- `MockDispatchFilter` → `RequestBodyReader.read` → `MatchRequest` → `BranchSelector` → `BodyMatcher`
- IMEX copy path already passes `bodyRule()` through — new type must serialize and validate
- Phase 24 will bind Studio rows + try-match samples to the same parts normalization — keep helper shared at dispatch/admin boundary

</code_context>

<specifics>
## Specific Ideas

- Research explicitly calls out WireMock-style part **name** matching as table stakes; mock-board ships a **narrower** field-first surface (not full multipartPatterns).
- Never match by scanning raw multipart boundary text with CONTAINS/REGEX.
- Phase 24 try-match “field builder vs raw paste” is deferred UX — not a Phase 23 blocker if live mock ITs prove parity.

</specifics>

<deferred>
## Deferred Ideas

- Matching Studio multipart field rows + Chinese summary/help → Phase 24 (MPART-01, MPART-06)
- Try-match multipart sample construction / evaluate wire UX → Phase 24 (TRY-01)
- Call-log isomorphic near-miss + honesty Alerts → Phase 25 (LOGN-01..03)
- Binary/size-class file matchers beyond presence/filename → Future
- Per-part Content-Type / header matchers → Future
- text/raw/XML body match types → MATCH-F04-EXT Future
- Persist near-miss on `request_log` → anti-feature for v2.4
- NEAR-F01 always-on near-miss in mock 404 bodies → Future

</deferred>

---

*Phase: 23-Multipart Engine + Model*
*Context gathered: 2026-08-09*
