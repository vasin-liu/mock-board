# Phase 23: Multipart Engine + Model - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-09
**Phase:** 23-Multipart Engine + Model
**Areas discussed:** Parts parse ownership, Cap policy & over-cap behavior, Wire shape & operators, Chinese diagnose + validation/IMEX, Snapshot multipart summary
**Mode:** `--auto`

---

## Parts parse ownership

| Option | Description | Selected |
|--------|-------------|----------|
| Servlet Part API → parts-aware BodySnapshot; never dual-read; zero new deps | Research Pattern 1 + STACK | ✓ |
| Always raw-byte MIME parse (mime4j first) | Extra dependency; only if Parts blocked | |
| Keep null + match CONTAINS on boundary text | Status-quo trap / PITFALLS anti-pattern | |

**User's choice:** [auto] Servlet Part API → parts-aware BodySnapshot
**Notes:** Recommended default from ARCHITECTURE/STACK; mime4j only as escape hatch.

---

## Cap policy & over-cap behavior

| Option | Description | Selected |
|--------|-------------|----------|
| Hard yml caps + soft miss + Chinese overflow diagnose; no binary equality | Aligns MPART-04 + soft-miss tradition | ✓ |
| HTTP 413 reject as primary outcome | Changes mock upload contract for all traffic | |
| Unbounded buffer then truncate in matcher only | DoS risk on shared server | |

**User's choice:** [auto] Hard caps (32 parts / 64KiB per part / total≤body max) + soft miss
**Notes:** Parse-time enforcement; soft miss never 500.

---

## Wire shape & operators

| Option | Description | Selected |
|--------|-------------|----------|
| MULTIPART_FIELDS + multipartFields AND; PRESENT\|EQUALS\|CONTAINS\|FILENAME_EQUALS | Field-first MVP | ✓ |
| Reuse CONTAINS/REGEX on raw multipart body | Brittle boundaries | |
| Full WireMock multipartPatterns nested matchers | Scope explosion | |

**User's choice:** [auto] MULTIPART_FIELDS field-rule list
**Notes:** Op matrix frozen for Phase 24 help; FILENAME_CONTAINS optional discretion.

---

## Chinese diagnose + validation/IMEX

| Option | Description | Selected |
|--------|-------------|----------|
| Structured Chinese diagnose + ProblemDetail save validation + schemaVersion 1 fail-loud | MPART-03/05 + COMPAT-01 | ✓ |
| English-only diagnose strings | Breaks near-miss/try-match Chinese UX | |
| Silent drop unknown type on import | Pitfall 6 | |

**User's choice:** [auto] Chinese diagnose + fail-loud IMEX
**Notes:** Reuse FailedAssertDetail-compatible shape for NearMissDiagnostics.

---

## Snapshot multipart summary

| Option | Description | Selected |
|--------|-------------|----------|
| Multipart-safe summary + opacity/trunc flags when snapshot on | Unblocks Phase 25 honesty | ✓ |
| Defer all snapshot work to Phase 25 | Risks missing groundwork | |
| Persist full binary parts | Secrets/DoS/DB bloat | |

**User's choice:** [auto] Multipart-safe summary when snapshot enabled
**Notes:** Default-off snapshot contract from Phase 20 unchanged.

---

## Claude's Discretion

- Exact type/property names; FILENAME_CONTAINS inclusion; mock-plane multipart enablement; Chinese string wording; whether minimal synthetic parts appear in Phase 23 try-match ITs.

## Deferred Ideas

- Studio UI, try-match multipart UX → Phase 24
- Call-log near-miss → Phase 25
- Binary equality, text/XML raw, NEAR-F01 → Future
