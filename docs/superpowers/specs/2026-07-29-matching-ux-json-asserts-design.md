# Matching UX + JSON Body Asserts — Design

**Date:** 2026-07-29  
**Status:** Draft for review  
**Product:** mock-board  
**Context:** Post-v2.0 next-focus brainstorm — experience polish on endpoint/branch matching rules

## Problem

After v2.0, the core “configure → live mock” loop works, but the **matching-rules editor** is hard to use quickly and hard to read at a glance—especially **JSON body / JSONPath**.

Today’s `JSON_PATH` body rule (`BodyMatcher.jsonPath`) only checks that a path resolves to a “non-empty” value. Empty string / empty array / empty object / `null` / missing path all fail. The UI exposes a single expression field. Users therefore cannot cleanly express:

- key exists vs does not exist  
- key equals / contains / regex  
- collection or object is empty  

Query/Header editing is row-based but dense and easy to mis-fill (PRESENT/ABSENT/REGEX). There is little **in-editor help** aligned with real engine semantics.

## Goals

1. **Faster editing** of Query/Header (and Body) match conditions — fewer wrong fields, clearer type-driven UI.  
2. **At-a-glance readability** — human-readable per-row summaries of match intent.  
3. **Structured JSON body asserts** — path + operator [+ expected value], with engine support.  
4. **In-editor help** — collapsible rule docs + per-operator tooltips that match engine behavior.

## Non-goals

- Full EndpointDrawer information-architecture redesign  
- Request “try match” / dry-run panel  
- AUTH / PROXY / STATE / NOTIF features  
- Podman / IMEX multi-sibling MERGE UX  
- Forced DB rewrite migration of all historical `JSON_PATH` rows  
- New match dimensions for multipart / non-JSON beyond current behavior  

## Approach summary

**Primary:** Extend body matching with `JSON_ASSERT` (path + operator list, AND across asserts) and upgrade `MatchingRuleFields` UX. Keep whole-body modes (`JSON_EQUAL`, `JSON_SUBSET`, `CONTAINS`, `REGEX`) and legacy `JSON_PATH` for compatibility.

## Assertion model (Body)

### Top-level body mode (UI)

- **Whole body** — existing types: `JSON_EQUAL`, `JSON_SUBSET`, `CONTAINS`, `REGEX` (and legacy `JSON_PATH` when loading old data).  
- **Path asserts** — new type `JSON_ASSERT` with one or more assert rows.

### Assert row

| Field | Required | Notes |
|-------|----------|--------|
| `path` | yes | JSONPath, e.g. `$.items`, `$.user.id` |
| `op` | yes | See operators |
| `value` | when op needs it | Hidden/cleared when not needed |

Assert rows are combined with **AND** (same as Query/Header rule lists).

### Operators (v1)

| Op | Engine meaning | Expects value |
|----|----------------|---------------|
| `EXISTS` | Path exists and result is not JSON `null` (empty `""` / `[]` / `{}` still count as existing) | no |
| `NOT_EXISTS` | Path missing or JSON `null` | no |
| `EMPTY` | Path exists and is empty array, empty object, or empty string (document exactly in help) | no |
| `NOT_EMPTY` | Path exists and is non-empty string/collection/object (scalars that are non-null count as not-empty) | no |
| `EQ` | Structural/scalar equality after JSON parse of expected vs actual | yes |
| `CONTAINS` | If actual is string → substring; if array → contains element (document; reject ambiguous types as no-match) | yes |
| `REGEX` | Stringify actual, then **find** (partial) match against pattern — document as find, not full `matches()` | yes |

### Legacy `JSON_PATH`

- Semantics unchanged: path resolves to non-null, non-empty string/collection/map → match.  
- UI: show as read-oriented summary “(旧) 路径非空”; optional one-click **convert to path asserts** defaulting to a single `NOT_EMPTY` row (closest to old behavior). Help must state the difference vs `EXISTS`.

## Query / Header UX

- Compact rows: name | type | value (hide value for PRESENT/ABSENT).  
- Quick-add shortcuts: exact / present / regex.  
- Per-row Chinese summary, e.g. `query.id 精确 = "42"`.  
- Clear empty-state copy; AND semantics restated in help.

## In-editor help

- Per Tab (Query / Header / Body): collapsible **「匹配规则说明」** (collapsed by default; optional first-visit expand is nice-to-have, not required for v1).  
- Each operator (and Query/Header type): short Tooltip with definition + one positive and one negative example.  
- Copy lives in a single UI module (e.g. `matchingHelp.ts`) whose operator list is kept in sync with engine ops via checklist in tests or shared enum names. Engine tests are source of truth for behavior.

## Default branch

Unchanged: no condition editing; existing copy that default branch only runs when others miss. Restate in help.

## Data model / API

### Wire shape

**Whole-body (existing):**

```json
{ "type": "JSON_EQUAL", "value": "{...}", "semanticMode": "EQUAL" }
```

**Path asserts (new):**

```json
{
  "type": "JSON_ASSERT",
  "asserts": [
    { "path": "$.items", "op": "EMPTY" },
    { "path": "$.user.id", "op": "EQ", "value": "\"u1\"" }
  ]
}
```

(Exact value encoding:)
- `EQ`: `value` is a JSON text fragment (e.g. `"u1"`, `42`, `true`, `{"a":1}`) parsed then compared to the path result via Jackson tree equality (or equivalent).
- `CONTAINS` / `REGEX`: `value` is a plain string (not re-parsed as JSON object unless the path result is an array element compare for CONTAINS — array element uses JSON parse of `value` when it looks like JSON, else string equality to stringified element). For v1 simplify **array CONTAINS** to: parse `value` as JSON if possible, else treat as string; match if any element equals that.

### Admin API

- Accept `JSON_ASSERT` on create/update; validate path non-blank, op enum, value required when needed.  
- Validation errors: RFC 7807 ProblemDetail with pointer/index to `asserts[i]`.  
- Read returns stored shape unchanged.

### IMEX / OpenAPI

- Additive on existing config package `schemaVersion` 1: new fields allowed.  
- Older runtimes that do not understand `JSON_ASSERT` should fail import clearly (document).  
- OpenAPI import drafts do **not** need to emit `JSON_ASSERT` in this milestone.

### Persistence / migration

- No mandatory Flyway rewrite of historical endpoints.  
- Old `JSON_PATH` continues to execute.  
- Optional UI convert → `JSON_ASSERT` + `NOT_EMPTY`.

## Engine

Extend `BodyMatcher` with `JSON_ASSERT`: evaluate each assert with Jayway JsonPath; AND results. Non-JSON body → no match (same as other JSON_*). Path syntax errors at runtime → no match; prefer save-time validation where feasible. Attribution: reuse existing match attribution; if an extension point exists, surface assert index/op on miss (best-effort, not a blocker).

## Error handling

| Case | Behavior |
|------|----------|
| Invalid assert on save | Field errors + ProblemDetail |
| Non-JSON body at runtime | Branch does not match; no 500 |
| Bad JSONPath at runtime | No match |
| Help vs engine drift | Operator matrix in `BodyMatcherTest` is authoritative; UI help reviewed against that matrix |

## Testing

- Unit: full op matrix (null, missing, `[]`, `{}`, `""`, scalars).  
- IT: ≥2 dispatch cases (`EXISTS`+`EQ`, `EMPTY`).  
- Vitest: mode switch, value visibility, summaries, help visibility, legacy `JSON_PATH` load + convert.  
- No pure visual pixel tests.

## Delivery waves (for planning)

1. Engine + API: `JSON_ASSERT`, validation, `BodyMatcherTest`  
2. UI Body assert form + collapsible help / tooltips  
3. Query/Header row polish + summaries + quick-add  
4. Legacy `JSON_PATH` presentation + optional convert; IMEX smoke  

## Success criteria

- Users can configure exists / not-exists / equals / regex / empty array|object **without** hand-writing empty-trap JSONPath.  
- Common Query exact rule is faster/clearer; each row has a stable Chinese summary.  
- In-editor help explains engine semantics for operators in use.  
- Legacy configs still load and match; optional convert available.  

## Decisions log

| Decision | Choice |
|----------|--------|
| Next product focus | Experience polish → endpoint editor → matching rules |
| Success priority | Faster edit primary; at-a-glance secondary |
| Approach | Structured body asserts + MatchingRuleFields polish (not full drawer redesign / try-match) |
| Body expressiveness | Engine+UI path+op (not templates-only, not docs-only) |
| Help | Required in-editor (collapse + tooltips) |
| Legacy JSON_PATH | Keep; convert default `NOT_EMPTY` |
| REGEX op | Find (partial), not full-string `matches` |
| Multi-assert | AND |

## Out of scope reminders

Try-match panel, AUTH/PROXY/STATE, podman, IMEX MERGE multi-sibling UX, forced data migration, multipart body matching expansion.
