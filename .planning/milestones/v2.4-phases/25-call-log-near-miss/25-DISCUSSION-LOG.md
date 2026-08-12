# Phase 25: Call-log Near-Miss - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-12
**Phase:** 25-Call-log Near-Miss
**Areas discussed:** Shared NearMissSection extract, Recompute API ownership, Expand trigger & BranchSelector freeze, Snapshot→sample reconstruction, Honesty Alert policy
**Mode:** `--auto`

---

## Shared NearMissSection extract

| Option | Description | Selected |
|--------|-------------|----------|
| Extract shared NearMissSection; TryMatch + CallLogs import same | LOGN-01 + Pitfall 7 | ✓ |
| Duplicate List markup in CallLogsPage | Drift risk | |
| Iframe / open TryMatch with seed only | Not isomorphic on log detail | |

**User's choice:** [auto] Extract shared component
**Notes:** Distinct log `data-testid` wrapper; hide distance; server summaries only.

---

## Recompute API ownership

| Option | Description | Selected |
|--------|-------------|----------|
| Admin diagnose-from-log → NearMissDiagnostics; same nearMisses[] | ARCHITECTURE Pattern 2 | ✓ |
| Client builds try-match sample and calls evaluate | Extra draft/scope coupling; harder honesty | |
| Persist near-miss at write time | Anti-feature LOGN-F01 | |

**User's choice:** [auto] diagnose-from-log
**Notes:** Ranking stays server-side; React only renders.

---

## Expand trigger & BranchSelector freeze

| Option | Description | Selected |
|--------|-------------|----------|
| Lazy on expand; never persist; never mock hot path / BranchSelector | LOGN-02 | ✓ |
| Eager compute for all list rows | Costly; unused expands | |
| Feed near-miss into BranchSelector / 404 | Pitfall 4 | |

**User's choice:** [auto] Lazy expand-only recompute
**Notes:** Historical winner on log row unchanged; runner-ups vs **current** config (document drift).

---

## Snapshot→sample reconstruction

| Option | Description | Selected |
|--------|-------------|----------|
| Parse multipart-safe summary into MultipartPartView; never boundary CONTAINS | Phase 23 + PITFALLS | ✓ |
| Pass raw bodyText as string for all Content-Types | Breaks MULTIPART_FIELDS parity | |
| Skip body diagnose entirely for multipart | Weaker than available summary | |

**User's choice:** [auto] Multipart summary → Parts view
**Notes:** Overflow/opaque → honesty flags (D-10).

---

## Honesty Alert policy

| Option | Description | Selected |
|--------|-------------|----------|
| Chinese Alert for absent/truncated/multipart-opaque; best-effort dims | LOGN-03 + Phase 20 | ✓ |
| Hide near-miss entirely when incomplete | Loses useful Q/H signal | |
| Show full confidence without warning | Pitfall 5 | |

**User's choice:** [auto] Honesty Alert + best-effort list
**Notes:** Empty near-miss + Alert alone is valid.

---
