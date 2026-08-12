# Phase 24: Matching Studio + Try-match Multipart - Research

**Researched:** 2026-08-10
**Domain:** Matching Studio multipart body tier + try-match structured parts evaluate (MPART-01, MPART-06, TRY-01)
**Confidence:** HIGH (engine frozen in Phase 23; UI/try-match seams verified in codebase); MEDIUM (exact RestClient multipart live-send typing on Boot 4.1)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

### Matching Studio body surface (MPART-01 / MPART-06)
- **D-01:** Add a third Body tier **`multipart`** alongside existing `whole` / `path_assert`. Selecting it emits wire `type: MULTIPART_FIELDS` + `multipartFields[]` (never mix with JSON_ASSERT / whole modes on the same rule).
- **D-02:** Field editor uses **compact Query/Header-style rows**: name + op + optional value. Operators exposed = engine lock from Phase 23: **PRESENT | EQUALS | CONTAINS | FILENAME_EQUALS**. AND across rows; first-part-wins for duplicate names (document in help).
- **D-03:** Chinese **per-row summary** (mirror `summarizeQueryRule` / assert summaries) and Collapse help via new `MULTIPART_FIELD_OP_HELP` (Phase 13/14 pattern: definition + examples from `BodyMatcherTest` / `MultipartFieldOp`).
- **D-04:** Rewrite `getBodyTabHelp()` multipart section: **remove** “multipart 请求不支持 Body 匹配”; document caps (32 parts / 64KiB / total≤body max), soft-miss on overflow, no binary equality, no raw-boundary CONTAINS.
- **D-05:** Form mappers (`toBodyRule` / `fromBodyRule`) round-trip `MULTIPART_FIELDS` ↔ `bodyTier: 'multipart'` + field list; empty list invalid on save (backend already validates — UI should block obvious empties).

### Try-match sample + evaluate parity (TRY-01)
- **D-06:** Prefer **structured parts** over raw multipart MIME paste (avoids mime4j; STACK/FEATURES). Extend `TryMatchRequest.Sample` additively with optional `parts` (name locked in planning; shape mirrors `BodySnapshot.MultipartPartView`: `name`, `file`, `submittedFilename?`, `textValue?`). Existing `body` string remains for non-multipart samples.
- **D-07:** When `parts` is non-empty (or Content-Type starts with `multipart/`), `TryMatchService` builds a **parts-aware** `BodySnapshot` (`multipartParts`, `decodedText=null`, overflow flags default false unless sample exceeds documented caps). **Do not** parse raw MIME from `body` string. Cap enforcement should reuse the same numeric limits as mock-plane yml where practical.
- **D-08:** UI: compact **multipart sample field builder** under try-match Body area (toggle or auto when editing multipart rules). Auto-ensure sample `Content-Type` is `multipart/form-data` when parts are used. Raw body textarea stays for non-multipart.
- **D-09:** Evaluate hit/miss/diagnose for multipart rules **must match** an equivalent live mock request using the same field values (backend unit/IT: build identical `BodySnapshot` / compare outcomes). Reuse `BodyMatcher` — no parallel matcher.
- **D-10:** **Live send** (`TryMatchLiveSender`): when sample has parts, send a real multipart request (Spring multipart client / MultiValueMap), not a string body. If live multipart proves costly in one plan, evaluate parity is the hard gate; live send must not silently lie (disable or error with Chinese message rather than posting raw boundary text as `application/json`).

### Ops / deferred engine expansion
- **D-11:** **Do not** add `FILENAME_CONTAINS` or REGEX multipart ops in Phase 24 — keep UI help 1:1 with Phase 23 engine. (Phase 23 deferred FILENAME_CONTAINS; still deferred.)
- **D-12:** Do **not** extract `NearMissSection` in this phase — Phase 25 owns shared panel + CallLogs.

### Testing
- **D-13:** Required automated coverage: (1) MatchingRuleFields mapper + UI rows round-trip `MULTIPART_FIELDS` (Vitest/RTL); (2) matchingHelp multipart op help + body-tab text no longer claims unsupported; (3) TryMatchPanel builds sample with `parts` and posts evaluate; (4) backend `TryMatchService` / API test: multipart sample + `MULTIPART_FIELDS` rule → same hit/miss as live-style `BodySnapshot` parts. Zero new npm/Maven deps by default.

### Claude's Discretion
- Exact TS field names / Ant Design layout for multipart tier vs sample builder.
- Whether sample wire key is `parts` vs `multipartParts` (prefer one name across FE/BE).
- How aggressively live-send multipart is implemented in the same wave vs evaluate-first wave.
- Exact Chinese help/summary wording (must stay honest and match engine).

### Deferred Ideas (OUT OF SCOPE)
- Call-log isomorphic near-miss + honesty Alerts → Phase 25 (LOGN-01..03)
- Extract shared `NearMissSection` → Phase 25
- FILENAME_CONTAINS / richer file matchers → Future
- Raw MIME paste reconstruction / mime4j → only if structured parts proven insufficient
- Per-part Content-Type matchers → Future
- Binary/size-class file matchers → Future
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| MPART-01 | User can configure multipart field rules on a branch (field name + present/equals/contains; file fields: present, optional filename) | Studio `bodyTier: 'multipart'` → wire `MULTIPART_FIELDS` + `multipartFields[]`; compact name/op/value rows; ops = PRESENT\|EQUALS\|CONTAINS\|FILENAME_EQUALS; mappers round-trip; client empty-list block |
| MPART-06 | Matching Studio lets user edit multipart field rules with Chinese summary/help | `summarizeMultipartField` + `MULTIPART_FIELD_OP_HELP`; rewrite `getBodyTabHelp()` multipart section; remove stale “不支持 Body 匹配” copy in BodyRuleFields intro |
| TRY-01 | Try-match evaluate path accepts multipart samples and uses the same match semantics as the live mock plane | Additive `Sample.parts`; `TryMatchService.toBodySnapshot` parts-aware; UI field builder; evaluate via existing `BodyMatcher`; live send real multipart or honest disable |
</phase_requirements>

## Summary

Phase 23 already shipped the engine: capped Parts parse, `BodyMatchType.MULTIPART_FIELDS`, `MultipartFieldOp` (four ops), `BodyMatcher` match + Chinese diagnose, admin validation, IMEX, and attribution. [VERIFIED: codebase] Phase 24 is the **config + verify** surface: Matching Studio must author those rules, and try-match must feed a **parts-aware** `BodySnapshot` so evaluate outcomes match live mock semantics (TRY-01).

The status-quo landmines for planners:

1. **Stale UI copy** still claims multipart body matching is unsupported (`MatchingRuleFields` intro + `getBodyTabHelp()`). [VERIFIED: `matchingHelp.ts` L178–179; `MatchingRuleFields.tsx` L422]
2. **TS types lag Java** — `BodyMatchType` / `BodyRule` in `endpoints.ts` omit `MULTIPART_FIELDS` and `multipartFields`. [VERIFIED: `endpoints.ts`]
3. **Try-match is string-only** — `TryMatchRequest.Sample` has `body` only; `toBodySnapshot` wraps the string (3-arg `BodySnapshot` → empty parts); live send posts `spec.body(sample.body())`. [VERIFIED: `TryMatchRequest.java`, `TryMatchService.java` L252–259, `TryMatchLiveSender.java` L88–89]

**Primary recommendation:** Mirror Phase 14’s body-tier exclusivity pattern with a third Segmented option `multipart`; clone Query/Header compact rows + `JSON_ASSERT_OP_HELP` for multipart ops; extend Sample with optional `parts` (prefer wire key **`parts`** across FE/BE); build evaluate snapshots with `decodedText=null` + `multipartParts` (never MIME-parse `body`); gate live send honestly. Zero new Maven/npm deps. Do **not** extract `NearMissSection` (Phase 25).

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Multipart field-rule semantics | API / Backend (done Phase 23) | — | `BodyMatcher` / `MultipartFieldOp` frozen; UI must not invent ops |
| Studio multipart authoring + help | Browser / Client | API (existing BodyRule save) | MPART-01/06; validator already rejects empty/bad fields |
| Try-match sample → BodySnapshot | API / Backend (admin) | Browser sample builder | TRY-01 parity; synthetic construction separate from servlet Parts (PITFALLS) |
| Live send multipart honesty | API / Backend (`TryMatchLiveSender`) | Browser CTA disable | D-10; evaluate is hard gate |
| Near-miss panel extract / CallLogs | — | Phase 25 | D-12; keep TryMatchPanel near-miss as-is |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| React 19 + Ant Design 6 | project UI | Segmented body tier, Form.List compact rows, Collapse help | Existing Matching Studio pattern [VERIFIED: Phase 14 + `MatchingRuleFields.tsx`] |
| TypeScript / Vitest + RTL | project UI | Types, mapper + panel tests | automated-testing.mdc + D-13 |
| Spring Boot 4.1 / JDK 21 | project BE | Try-match DTO + service | No new framework surface |
| Jackson 3 | BOM | Additive Sample.parts serde | Existing admin DTO style [VERIFIED] |
| JUnit Jupiter 6 + AssertJ | test | Evaluate parity tests | `TryMatchServiceTest` / BodySnapshot fixtures |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Spring `RestClient` + `MultiValueMap` multipart | existing | Live-send real multipart | D-10 when parts present (same pattern as `MultipartDispatchIT`) [VERIFIED: Phase 23 IT style] |
| Existing `BodyMatcher` / `NearMissDiagnostics` | Phase 23 | Match + diagnose on evaluate | Never fork matcher (D-09) |

### Alternatives Considered (locked out — do not reopen)

| Instead of | Could Use | Why not |
|------------|-----------|---------|
| Structured `Sample.parts` | Raw MIME paste + mime4j | CONTEXT D-06; STACK “mime4j only if Parts blocked” — not for try-match paste |
| Parallel try-match matcher | Reuse `BodyMatcher` | D-09 |
| FILENAME_CONTAINS in UI | Engine expansion | D-11 still deferred |
| Extract `NearMissSection` now | Keep inline in TryMatchPanel | D-12 → Phase 25 |

**Installation:** none — D-13 / STACK zero new deps.

**Version verification:** Engine ops and `BodySnapshot.MultipartPartView` already on JDK 21 / Boot 4.1 tree. [VERIFIED: Phase 23 complete]

## Package Legitimacy Audit

> Phase installs **no** external packages (D-13).

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | — | N/A — no installs |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```text
Matching Studio                          Try-match panel
     |                                         |
 bodyTier=multipart                      parts builder (+ CT multipart)
     |                                         |
 buildBodyRule → MULTIPART_FIELDS         POST /try-match Sample{parts?}
     |                                         |
 Admin save (BranchConfigValidator)       TryMatchService.toBodySnapshot
     |                                         |
     |                              +----------+----------+
     |                              |                     |
     |                         parts non-empty      string body only
     |                              |                     |
     |                    BodySnapshot(                 BodySnapshot(
     |                      multipartParts,               raw, decodedText)
     |                      decodedText=null)
     |                              |                     |
     +------------------------------+---------------------+
                                    v
                    MatchRequest → BranchSelector → BodyMatcher
                                    |
                    hit / miss + FailedAssertDetail (Chinese)
                                    |
                    TryMatchPanel near-miss (unchanged layout; Phase 25 extract)

Live path (optional same wave):
  Sample.parts → TryMatchLiveSender MultiValueMap multipart
  OR honest disable / Chinese error (never string-as-JSON lie)
```

### Recommended Project Structure (touch list overview)

```
mock-board-ui/src/
├── api/endpoints.ts              # MOD — MULTIPART_FIELDS + MultipartFieldRule types
├── api/tryMatch.ts               # MOD — Sample.parts
├── matching/matchingHelp.ts      # MOD — MULTIPART_FIELD_OP_HELP + rewrite body-tab
├── matching/matchSummaries.ts    # MOD — summarizeMultipartField
├── matching/*.test.ts            # MOD — help/summary coverage
├── components/MatchingRuleFields.tsx  # MOD — third tier + rows + mappers
├── components/MatchingRuleFields.test.tsx
├── components/TryMatchPanel.tsx  # MOD — parts builder + sample payload
└── components/TryMatchPanel.test.tsx

src/main/java/com/mockboard/admin/
├── dto/TryMatchRequest.java      # MOD — Sample.parts (+ nested part record)
├── TryMatchService.java          # MOD — parts-aware toBodySnapshot + size caps
└── TryMatchLiveSender.java       # MOD — real multipart OR honest reject

src/test/java/com/mockboard/admin/
├── TryMatchServiceTest.java      # MOD — multipart sample hit/miss parity
└── (optional) TryMatchApiTest / IT — evaluate HTTP contract
```

### Pattern 1: Third body tier exclusivity (mirror Phase 14)

**What:** Extend `BodyTier = '' | 'whole' | 'path_assert' | 'multipart'`. Segmented options add「Multipart 字段」. On tier change, clear opposing form fields (`multipartFields` vs `bodyAssertGroups` vs whole `bodyMode`/`bodyValue`) so save never mixes shapes (Phase 14 D-02 pattern). [CITED: `14-CONTEXT.md` D-01/D-02] [VERIFIED: `MatchingRuleFields.tsx` `onTierChange`]

**Mapper contract:**

```ts
// buildBodyRule when bodyTier === 'multipart'
{ type: 'MULTIPART_FIELDS', multipartFields: [{ name, op, value? }] }

// bodyRuleToForm when type === 'MULTIPART_FIELDS'
{ bodyTier: 'multipart', multipartFields: [...] }
```

Empty `multipartFields` after filter → client should block save / show validation; backend already rejects empty list via `BranchConfigValidator`. [VERIFIED: `BranchConfigValidator.java` MULTIPART_FIELDS path]

### Pattern 2: Compact rows + op value gating

**What:** Reuse Query/Header `Form.List` row chrome (name Input | op Select | conditional value | delete | Chinese summary). Value visible for EQUALS | CONTAINS | FILENAME_EQUALS; hidden/cleared for PRESENT (`needsMultipartValueField`). [VERIFIED: `needsValueField` / assert `needsAssertValueField` pattern]

**Ops Select source:** `MULTIPART_FIELD_OP_HELP` + `optionsFromHelp` (same as `ASSERT_OP_OPTIONS`). Only four ops — no FILENAME_CONTAINS. [VERIFIED: `MultipartFieldOp.java`]

**Summary verbs (recommended align Attribution + Studio):**

| Op | Suggested Chinese verb | Notes |
|----|------------------------|-------|
| PRESENT | 存在 | name only |
| EQUALS | 等于 | text value preview |
| CONTAINS | 包含 | text substring |
| FILENAME_EQUALS | 文件名等于 | filename preview |

Attribution already uses `body multipart name OP && …` (English op names). [VERIFIED: `AttributionBuilder.java` L214–223] Studio summaries should stay Chinese like Query/assert (MPART-06).

### Pattern 3: Structured Sample.parts → parts-aware BodySnapshot

**What:** Additive nested DTO on `TryMatchRequest.Sample`:

```java
// Recommended wire (Claude discretion: prefer key "parts")
public record Sample(
    @NotBlank String method,
    @NotBlank String path,
    Map<String, List<String>> query,
    Map<String, String> headers,
    String body,
    List<SamplePart> parts) {}

public record SamplePart(
    String name,
    boolean file,
    String submittedFilename,
    String textValue) {}
```

Map to `BodySnapshot.MultipartPartView(name, file, submittedFilename, textValue, valueTruncated=false)` with `decodedText=null`, `rawBytes=null` (or empty), `contentType` from headers (ensure `multipart/…`). [VERIFIED: `BodySnapshot` / `MultipartPartView` shape]

**Trigger rules (D-07):**

- If `parts` non-empty → parts path (ignore string `body` for matching; do not MIME-parse).
- Else if Content-Type starts with `multipart/` but parts empty → soft-miss style snapshot (empty/unavailable parts) consistent with `BodyMatcher` “请求不是 multipart / 部件视图不可用” paths — document in plan; prefer UI always sending parts when CT is multipart.
- Else → today’s string `BodySnapshot` path.

**Caps:** Reuse `mock.matching.multipart-max-parts` (32), `multipart-max-part-bytes` (65536), `request-body-max-bytes` (1 MiB). [VERIFIED: `application.yml`] On over-cap sample → set `multipartOverflow=true` + reason key (same keys as reader) rather than 500, ** reject evaluate with Chinese size error for obvious abuse (planner pick; soft-miss closer to live). [ASSUMED] soft-miss preferred for parity with mock plane.

### Pattern 4: Live-send honesty (evaluate hard gate)

**What:** When `parts` present, `TryMatchLiveSender` builds `MultiValueMap` / multipart body (text parts as strings; file parts as `ByteArrayResource` with filename). When live multipart deferred to a later wave within Phase 24, **disable** live CTA or return Chinese error — never post boundary text via existing string `body` path. [CITED: CONTEXT D-10] [VERIFIED: current string-only live send]

### Anti-Patterns to Avoid

- Leaving “multipart 不支持 Body 匹配” help/intro (MPART-06 fail).
- Emitting `MULTIPART_FIELDS` mixed with `asserts` / whole-body value on same rule.
- Exposing FILENAME_CONTAINS / REGEX in Studio (D-11).
- Parsing raw MIME from Sample.body (mime4j / hand-rolled — D-06).
- Parallel matcher for try-match (D-09).
- Live send lying with string body + multipart CT (D-10).
- Extracting `NearMissSection` / CallLogs work (D-12 / Phase 25).
- CONTAINS on raw multipart boundary text (PITFALLS). [CITED: `.planning/research/PITFALLS.md`]

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Multipart MIME parse for evaluate | mime4j / boundary scanner | Structured `Sample.parts` → `BodySnapshot` | STACK + D-06; zero deps |
| Match logic in UI or TryMatchService | Custom field AND fold | `BodyMatcher` via existing evaluate pipeline | D-09; Phase 23 SoT |
| New help subsystem | Ad-hoc strings in JSX | `matchingHelp.ts` + Vitest enum sync | Phase 14 HELP-02 pattern |
| Shared near-miss component | Extract now | Keep TryMatchPanel as-is | Phase 25 / D-12 |
| Binary file equality in sample | Hash compare | `file` + `submittedFilename` only | Engine D-06 / product scope |

**Key insight:** Engine correctness is done; Phase 24 risk is **wire + honesty** — TS/API lag, stale copy, and string-only try-match that cannot express parts.

## Common Pitfalls

### Pitfall 1: Stale “unsupported” copy survives in one surface
**What goes wrong:** Body-tab help fixed but Segmented intro / empty-state still says unsupported.  
**Why:** Two hard-coded strings today. [VERIFIED: `MatchingRuleFields.tsx` L422; `matchingHelp.ts` L179]  
**How to avoid:** Grep `不支持 Body 匹配` and assert absence in `matchingHelp.test.ts` + RTL.  
**Warning signs:** Users still believe uploads cannot be matched.

### Pitfall 2: Mapper drops MULTIPART_FIELDS on load/save
**What goes wrong:** Saved rules reopen as whole/empty; IMEX-imported endpoints uneditable.  
**Why:** `bodyRuleToForm` only knows JSON_ASSERT / whole today. [VERIFIED: `bodyRuleToForm`]  
**How to avoid:** Explicit branch for `MULTIPART_FIELDS`; Vitest round-trip like JSON_ASSERT cases.  
**Warning signs:** Drawer load clears multipartFields.

### Pitfall 3: Evaluate string body with multipart Content-Type
**What goes wrong:** `toBodySnapshot` builds non-multipart snapshot (empty parts) → soft miss “不是 multipart” or wrong path.  
**Why:** 3-arg ctor sets `multipartParts=List.of()`. [VERIFIED: `BodySnapshot` compact ctor + `toBodySnapshot`]  
**How to avoid:** Parts-aware branch before string wrap; UI auto-sets CT + parts together (D-08).  
**Warning signs:** Evaluate miss while live mock IT hits.

### Pitfall 4: Live send posts string while parts exist
**What goes wrong:** Mock plane receives JSON/text, not Parts → false confidence.  
**Why:** `TryMatchLiveSender` always `spec.body(sample.body())`. [VERIFIED]  
**How to avoid:** D-10 honesty gate; tests that parts ⇒ multipart entity or blocked live.  
**Warning signs:** Live “success” with wrong Content-Type / empty parts on server.

### Pitfall 5: UI invents ops / first-part-wins undocumented
**What goes wrong:** Help shows FILENAME_CONTAINS or implies OR / last-wins.  
**Why:** Product pressure; Phase 23 STATE even mentioned FILENAME_CONTAINS “to Phase 24” — CONTEXT D-11 **overrides** and keeps deferred. [CITED: `24-CONTEXT.md` D-11; `STATE.md`]  
**How to avoid:** Help + Vitest key sync exactly to `MultipartFieldOp` enum; document AND + first-part-wins from `BodyMatcherTest`. [VERIFIED: `multipartFieldsAndFold_emptyListMisses_firstPartWins`]

### Pitfall 6: Cap mismatch between evaluate synthetic and live reader
**What goes wrong:** Huge sample parts match in evaluate but soft-miss live (or vice versa).  
**Why:** Try-match may skip injecting multipart cap props.  
**How to avoid:** Inject same yml defaults into `TryMatchService` (or shared constants); parity test with over-cap sample. [ASSUMED] inject via existing `@Value` pattern on service.

## Code Examples

### Studio wire shape (already engine-locked)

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

[CITED: `23-CONTEXT.md` D-08] [VERIFIED: `MockConfig.MultipartFieldRule`]

### Help entry pattern (clone JSON_ASSERT_OP_HELP)

```ts
export const MULTIPART_FIELD_OP_HELP: Record<MultipartFieldOp, HelpEntry> = {
  PRESENT: {
    definition: '部件名存在即可（文本或文件）',
    positive: 'name=token 且请求含 token 部件 → 命中',
    negative: '请求无 token 部件 → 未命中',
  },
  // EQUALS / CONTAINS / FILENAME_EQUALS — derive from BodyMatcherTest
}
```

Source of truth: `BodyMatcherTest` multipart matrix + `MultipartFieldOp`. [VERIFIED: `BodyMatcherTest.java` L386+]

### Evaluate parts → BodySnapshot

```java
// Sketch — prefer this over parsing sample.body()
List<BodySnapshot.MultipartPartView> views = parts.stream()
    .map(p -> new BodySnapshot.MultipartPartView(
        p.name(), p.file(), p.submittedFilename(), p.textValue(), false))
    .toList();
return new BodySnapshot(
    null, null, contentType, views, overflow, overflowReason);
```

[VERIFIED: `BodySnapshot` 6-arg record]

### Live multipart (if same wave)

```java
MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
form.add("token", "abc");
form.add("file", new ByteArrayResource(new byte[0]) {
    @Override public String getFilename() { return "a.pdf"; }
});
spec.contentType(MediaType.MULTIPART_FORM_DATA).body(form);
```

[ASSUMED] RestClient converter details — reuse Phase 23 `MultipartDispatchIT` fixture style. [CITED: `23-RESEARCH.md` Code Examples]

## File Touch List

| File | Action | Requirement |
|------|--------|-------------|
| `mock-board-ui/src/api/endpoints.ts` | MOD | MPART-01 types |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | MOD | MPART-01/06 tier + rows + mappers + intro copy |
| `mock-board-ui/src/matching/matchingHelp.ts` | MOD | MPART-06 help |
| `mock-board-ui/src/matching/matchSummaries.ts` | MOD | MPART-06 summaries |
| `mock-board-ui/src/matching/matchingHelp.test.ts` | MOD | D-13 help assertions |
| `mock-board-ui/src/matching/matchSummaries.test.ts` | MOD | D-13 summary cases |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | MOD | D-13 mapper/UI |
| `mock-board-ui/src/api/tryMatch.ts` | MOD | TRY-01 Sample.parts |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | MOD | TRY-01 builder + payload |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | MOD | D-13 evaluate posts parts |
| `src/main/java/.../dto/TryMatchRequest.java` | MOD | TRY-01 Sample.parts |
| `src/main/java/.../TryMatchService.java` | MOD | TRY-01 toBodySnapshot |
| `src/main/java/.../TryMatchLiveSender.java` | MOD | D-10 honesty |
| `src/test/java/.../TryMatchServiceTest.java` | MOD | D-13 parity |
| `EndpointDrawer.tsx` | MOD only if needed | Pass multipart form fields through load/save (verify; may already forward opaque bodyRule via mappers) |

**Do not touch (Phase 25 / out of scope):** CallLogsPage, NearMissSection extract, `RequestBodyReader` engine (unless tiny shared constant for caps), `MultipartFieldOp` enum expansion.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| UI: “multipart unsupported” | Studio multipart tier + field rules | Phase 24 | Operators can configure MPART-01 |
| Try-match string body only | Structured parts → BodySnapshot | Phase 24 | TRY-01 parity with live |
| Engine null snapshot | Parts + MULTIPART_FIELDS | Phase 23 (done) | Prerequisite |

**Deprecated/outdated:**

- Claiming multipart body matching unsupported in Studio help.
- Trying to paste raw MIME for try-match (FEATURES lists field editor as the path). [CITED: `.planning/research/FEATURES.md`]

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Wire key `parts` (not `multipartParts`) is the better single name FE/BE | Pattern 3 / Discretion | Rename only — keep one name |
| A2 | Soft-miss overflow on over-cap evaluate sample is better than hard IllegalArgumentException | Pattern 3 | UX difference; document either way |
| A3 | EndpointDrawer needs little change if mappers own MULTIPART_FIELDS | File Touch List | May need form field name wiring for `multipartFields` list |
| A4 | Live multipart can ship evaluate-first wave with CTA disable | D-10 / Discretion | Acceptable if honesty message clear |
| A5 | RestClient MultiValueMap multipart works for live send like IT | Pattern 4 | May need resource typing tweak; not a product blocker |

## Open Questions

1. **Sample wire key: `parts` vs `multipartParts`?**
   - What we know: CONTEXT prefers one name; mirrors `MultipartPartView` conceptually. [CITED: D-06 / Discretion]
   - **RESOLVED (research recommendation):** Use **`parts`** on Sample wire (shorter, UI-facing); map internally to `multipartParts` on `BodySnapshot`. Document in PLAN.

2. **FILENAME_CONTAINS in Phase 24?**
   - STATE noted Phase 23 deferral “to Phase 24”; CONTEXT D-11 says still deferred.
   - **RESOLVED:** Honor CONTEXT — **do not ship**; UI 1:1 with four engine ops.

3. **Live multipart same wave vs evaluate-first?**
   - What we know: Evaluate parity is hard gate; live must not lie. [CITED: D-10]
   - **RESOLVED for planning:** Prefer evaluate + Studio in early waves; live multipart or honest disable in a dedicated late wave. Both must be green before phase verify.

4. **Over-cap evaluate behavior: soft-miss vs 400?**
   - **OPEN (planner):** Prefer soft-miss + overflow reason for live parity (A2); if sample construction is fully UI-controlled, client-side cap warnings are enough. Mark decision in PLAN.

5. **Extract NearMissSection?**
   - **RESOLVED:** No — Phase 25 (D-12).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | Maven test | ✓ (project) | 21 | Explicit JAVA_HOME if PATH is older JDK |
| Maven 3.9+ | Backend tests | ✓ | 3.9.x | — |
| Node 20.19+ / 22.12+ | Vitest UI | ✓ (Vite 8 project) | — | — |
| mime4j / new deps | — | N/A | — | **Do not add** |

**Missing dependencies with no fallback:** none for planning.

## Validation Architecture

> `workflow.nyquist_validation` is enabled in `.planning/config.json`. [VERIFIED: config.json]

### Test Framework

| Property | Value |
|----------|-------|
| Frontend | Vitest + RTL (`mock-board-ui`) |
| Backend | JUnit Jupiter 6 + AssertJ (`spring-boot-starter-test`) |
| Quick FE | `npm test -- MatchingRuleFields matchingHelp matchSummaries TryMatchPanel` (cwd `mock-board-ui`) |
| Quick BE | `mvn -q -Dtest=TryMatchServiceTest,BodyMatcherTest test` |
| Full gate | `mvn -q verify` + UI test script used by CI |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| MPART-01 | Mapper round-trip MULTIPART_FIELDS | Vitest | MatchingRuleFields.test | ✅ extend |
| MPART-01 | UI rows add/edit/remove + value gating | Vitest/RTL | MatchingRuleFields.test | ✅ extend |
| MPART-06 | MULTIPART_FIELD_OP_HELP covers all enum ops | Vitest | matchingHelp.test | ✅ extend |
| MPART-06 | Body help no longer claims unsupported; documents caps | Vitest | matchingHelp.test | ✅ extend (invert claim) |
| MPART-06 | Chinese per-row summary | Vitest | matchSummaries.test | ✅ extend |
| TRY-01 | Panel builds sample.parts and posts evaluate | Vitest | TryMatchPanel.test | ✅ extend |
| TRY-01 | Service parts → same hit/miss as BodySnapshot fixture | unit | TryMatchServiceTest | ✅ extend |
| D-10 | Live send multipart or honest disable | unit | TryMatchLiveSender test (new or extend) | ❌ Wave 0 if live wave |
| D-09 | No parallel matcher | review + reuse BodyMatcher | — | engine ✅ |

### Sampling Rate

- **Per task:** targeted Vitest / surefire for touched seam
- **Per wave:** FE suite for Studio/try-match + `TryMatchServiceTest`
- **Phase gate:** FE green + `mvn verify`; success criteria 1–3 from ROADMAP

### Wave 0 Gaps

- [ ] TS `BodyMatchType` + `MultipartFieldOp` + `multipartFields` on `BodyRule`
- [ ] Invert help/tests that currently only assert `/multipart/` presence without forbidding “不支持”
- [ ] `Sample.parts` Java + TS types
- [ ] `toBodySnapshot` parts path
- [ ] Live honesty path (multipart or disable)
- [ ] Framework install: **none**

## Security Domain

> `security_enforcement` enabled; ASVS level 1. [VERIFIED: `.planning/config.json`]

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V5 Input Validation | yes | Cap sample parts; reuse body max; admin validator on save |
| V7 Error Handling | yes | Chinese ProblemDetail / evaluate errors; no stack leak |
| V4 Access Control | partial | Dual-port unchanged; try-match remains admin plane |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Huge try-match parts DoS | Denial of Service | Same part/count/byte caps as mock plane |
| Live send unexpected side effects | Tampering | Existing confirm + saved-only live gates unchanged |
| Lying live multipart | Spoofing / Integrity | D-10 honesty — disable or real multipart |

## Project Constraints (from CLAUDE.md)

- **Tech stack:** JDK 21 + Spring Boot 4.x — user-mandated; Boot 4.x baseline JDK 17+, JDK 21 LTS.
- **Tech stack:** Custom mock engine inspired by WireMock/Mockoon — keep control of UI/DB/script evolution (do not embed WireMock multipartPatterns).
- **Storage:** H2 for v1 with storage abstraction (not central to Phase 24).
- **Deployment:** Shared server + DB config — Studio/try-match must work for team collaboration.
- **Scope:** v1 REST/HTTP only — multipart field-name matching stays within HTTP forms.
- **Core value:** Configure in UI → save → immediately callable — Studio authoring + try-match verify are the operator loop for upload APIs.
- **Automated testing:** Mandatory for new features/UI behavior (Vitest + backend tests in same change). [CITED: `.cursor/rules/automated-testing.mdc`]

## Discretion Recommendations (for planner)

| Topic | Recommendation | Confidence |
|-------|----------------|------------|
| Sample wire key | `parts` | HIGH |
| Segmented label | 「Multipart 字段」or「表单字段」— keep distinct from「路径断言」 | MEDIUM |
| Live send wave | Evaluate-first; live multipart or disable in final wave | HIGH |
| Chinese summary verbs | 存在 / 等于 / 包含 / 文件名等于 | HIGH |
| Empty fields on save | Client required name + ≥1 row; mirror assert empty UX | HIGH |
| Auto CT | When parts non-empty, set `Content-Type: multipart/form-data` (boundary optional — evaluate ignores framing) | HIGH |
| FILENAME_CONTAINS | Stay deferred | HIGH (CONTEXT) |

## Prior UI Phase Pattern (Phase 14)

Folder on disk: `.planning/milestones/v2.1-phases/14-body-assert-ui-in-editor-help/` (CONTEXT referred to “14-matching-studio-json-assert”; same phase).

Reuse:

- Two-tier (now three-tier) body control + clear opposing fields
- `matchingHelp.ts` ownership + Vitest enum coverage
- `matchSummaries.ts` pure Chinese summaries
- `buildBodyRule` / `bodyRuleToForm` as single mapper seam
- Collapse「匹配规则说明」on Body tab

[CITED: `14-CONTEXT.md` / `14-RESEARCH.md`]

## Sources

### Primary (HIGH confidence)
- `.planning/phases/24-matching-studio-try-match-multipart/24-CONTEXT.md` (D-01..D-13)
- `.planning/phases/23-multipart-engine-model/23-CONTEXT.md` (engine ops frozen)
- `.planning/REQUIREMENTS.md` MPART-01/06, TRY-01; `.planning/ROADMAP.md` Phase 24; `.planning/STATE.md`
- `.planning/research/{FEATURES,ARCHITECTURE,PITFALLS,STACK}.md` (v2.4)
- Code: `MatchingRuleFields.tsx`, `matchingHelp.ts`, `TryMatchPanel.tsx`, `tryMatch.ts`, `endpoints.ts`, `TryMatchRequest.java`, `TryMatchService.java`, `TryMatchLiveSender.java`, `RequestBodyReader.BodySnapshot`, `MultipartFieldOp.java`, `BodyMatcher.java` / `BodyMatcherTest.java`, `AttributionBuilder.java`, `BranchConfigValidator.java`
- Prior pattern: `14-CONTEXT.md`, `14-RESEARCH.md`

### Secondary (MEDIUM confidence)
- RestClient live multipart resource typing (confirm against Phase 23 IT)
- Exact EndpointDrawer form-path wiring for new `multipartFields` list

### Tertiary (LOW confidence)
- Whether Playwright journey is needed beyond Vitest (ROADMAP UI hint: yes — Vitest covers interactive behavior; Playwright optional)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new deps; reuse Phase 14/23 patterns
- Architecture: HIGH — seams clear; try-match snapshot is the critical MOD
- Pitfalls: HIGH — stale copy + string-only sample verified in code
- Live send details: MEDIUM — honesty gate locked; implementation wave flexible

**Research date:** 2026-08-10  
**Valid until:** 2026-09-09 (30 days — stable APIs; re-check if try-match DTO gains unrelated fields)

---

## RESEARCH COMPLETE

Phase 24 research is ready for `/gsd-plan-phase 24`. No PLAN.md created; no code implemented.
