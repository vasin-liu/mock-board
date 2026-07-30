# Phase 16: Compatibility + Verification Closeout - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-30
**Phase:** 16-Compatibility + Verification Closeout
**Mode:** `--auto` (single pass; no AskUserQuestion)
**Areas discussed:** IMEX schemaVersion & additive contract, Older-runtime fail-loud docs, IMEX round-trip proof, Automated coverage gates, EndpointDrawer tsc hygiene

---

## Auto-selection log

```
[--auto] Selected all gray areas: IMEX schemaVersion & additive contract, Older-runtime fail-loud docs, IMEX round-trip proof, Automated coverage gates, EndpointDrawer tsc hygiene.
[auto] Todos — todo_count=0; nothing folded.
```

---

## IMEX schemaVersion & additive contract

| Option | Description | Selected |
|--------|-------------|----------|
| Keep schemaVersion 1; additive JSON_ASSERT (recommended) | Matches design; no package version bump | ✓ |
| Bump schemaVersion to 2 for JSON_ASSERT | Breaks additive contract; forces older clients to reject whole packages | |
| Rewrite JSON_PATH on import to JSON_ASSERT | Forced migration; rejected since Phase 13 D-14 | |

**User's choice:** [auto] Keep schemaVersion 1; additive JSON_ASSERT (recommended default)
**Notes:** D-01…D-03. OAS JSON_ASSERT emission stays MATCH-F05 deferred.

---

## Older-runtime fail-loud docs

| Option | Description | Selected |
|--------|-------------|----------|
| Durable docs + optional unknown-type regression (recommended) | `docs/imex-compatibility.md` + README link; document enum fail-loud; optional current-runtime unknown type test | ✓ |
| Docs only, no new tests | Meets COMPAT-01 wording but weaker proof | |
| Ship a “legacy runtime” simulator | Out of scope / heavy | |

**User's choice:** [auto] Durable docs + optional unknown-type regression (recommended default)
**Notes:** D-04…D-05. Emphasize never silently strip; clarify ignoreUnknown keys ≠ unknown enum values.

---

## IMEX round-trip proof

| Option | Description | Selected |
|--------|-------------|----------|
| Extend ImportExportRoundTripIT / ApiTest (recommended) | JSON_ASSERT + legacy JSON_PATH sibling fixture | ✓ |
| Rely only on BodyRule serde unit tests | Misses live IMEX path | |
| New IMEX subsystem / schema migrator | Scope creep | |

**User's choice:** [auto] Extend existing IMEX IT/API test patterns (recommended default)
**Notes:** D-06. Phase 13 deferred this to Phase 16.

---

## Automated coverage gates

| Option | Description | Selected |
|--------|-------------|----------|
| Explicit re-run of unit + IT + filtered Vitest (recommended) | COMPAT-02 bullets; host-stable Vitest; fill gaps only | ✓ |
| Require full npm test always | Host worker flake risk | |
| Re-implement op matrix / UI tests from scratch | Waste; Phase 13–15 already green | |

**User's choice:** [auto] Explicit re-run gates; fill gaps only (recommended default)
**Notes:** D-07…D-08.

---

## EndpointDrawer tsc hygiene

| Option | Description | Selected |
|--------|-------------|----------|
| Fix TS2345 in this phase (recommended) | Unblocks clean `tsc --noEmit` closeout gate; one-line mock shape | ✓ |
| Leave deferred forever | Blocks typecheck acceptance if required | |
| Broad EndpointDrawer test refactor | Out of scope | |

**User's choice:** [auto] Fix TS2345 in Phase 16 (recommended default)
**Notes:** D-09. From Phase 15 `deferred-items.md`.

---

## Claude's Discretion

- Exact `docs/` filename/layout (as long as README links and wording is clear)
- Unknown-type fail-loud as IT vs unit deserialize test
- Fixture as resource file vs inline builders
- Plan ordering (docs vs tests)

## Deferred Ideas

- MATCH-F05 OpenAPI → JSON_ASSERT drafts
- IMEX-F01 multi-sibling MERGE UX
- OPS-F01 Podman local image build
- MATCH-F01 try-match panel; MATCH-F02 EndpointDrawer IA redesign
- Forced Flyway JSON_PATH rewrite (rejected)
