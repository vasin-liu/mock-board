# Phase 18: Try-match / dry-run - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-31
**Phase:** 18-try-match-dry-run
**Mode:** `--auto`
**Areas discussed:** Admin API path & match engine, Draft vs saved scope, Result / attribution surface, Log seed completeness, TryMatchPanel UX wiring

---

## Admin API path & match engine

| Option | Description | Selected |
|--------|-------------|----------|
| POST /api/endpoints/try-match + shared matchContext | Collection-level admin dry-run; same RoutingTable path; no MockDispatchFilter | ✓ |
| Nested /api/endpoints/{id}/try-match only | Saved-id only; weaker for create/draft | |
| Client-side JsonPath eval | Faster UX; dual-logic risk | |

**User's choice:** `[auto]` POST /api/endpoints/try-match + shared matchContext (recommended)
**Notes:** Aligns with ARCHITECTURE Pattern 1; Pitfall 1 mitigation.

---

## Draft vs saved scope

| Option | Description | Selected |
|--------|-------------|----------|
| Draft-first ephemeral single-endpoint; endpoint fallback | Clear branch hits; label 草稿/已保存 | ✓ |
| Always full live multi-endpoint registry | Shows sibling priority wins; confuses editors | |
| Saved-only (must Save before try-match) | Violates TRY-02 | |

**User's choice:** `[auto]` Draft-first ephemeral; endpoint scope for saved fallback (recommended)
**Notes:** `live` multi-route optional later; not drawer default.

---

## Result / attribution surface

| Option | Description | Selected |
|--------|-------------|----------|
| Hit branch + AttributionPayload (+ optional status meta) | Same vocabulary as call logs; no render/faults | ✓ |
| Full response body preview via template/script | Heavy; side-effect risk | |
| Custom React “原因” strings | Drift from logs | |

**User's choice:** `[auto]` Hit branch + AttributionPayload (recommended)
**Notes:** TRY-03 / Pitfall 5 extension point for Phase 19 OR.

---

## Log seed completeness

| Option | Description | Selected |
|--------|-------------|----------|
| Partial method/path seed + Alert/warnings[]; TRY-F01 deferred | Honest TRY-04; no schema/privacy change | ✓ |
| Flyway request snapshot in Phase 18 | Full one-click replay | |
| Disable log seed until snapshot ships | Weaker than REQUIREMENTS | |

**User's choice:** `[auto]` Partial seed + warnings; TRY-F01 Future (recommended — REQUIREMENTS)
**Notes:** Overrides research “preferred complete snapshot” for this phase.

---

## TryMatchPanel UX wiring

| Option | Description | Selected |
|--------|-------------|----------|
| Keep locked title/testid; paste + log seed + run + result | Phase 17 mount contract | ✓ |
| Rebrand / move panel out of 试匹配 tab | Breaks STUDIO-03 contract | |
| New npm editor deps | Forbidden by REQUIREMENTS | |

**User's choice:** `[auto]` Keep locked chrome; wire paste/log/run/result (recommended)
**Notes:** Props from EndpointDrawer Form draft + endpointId.

---

## Claude's Discretion

- Query/header paste control shape (KV vs raw)
- Create-mode log-seed visibility
- ProblemDetail copy for validation errors
- Whether API implements unused `live` scope for future

## Deferred Ideas

- OR groups / OR attribution → Phase 19
- TRY-F01 request snapshot → Future
- MATCH-F06 live send → Future
- Sibling-priority live overlay in drawer → later
