# Phase 20: Request Snapshot - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-04
**Phase:** 20-Request Snapshot
**Mode:** `--auto`
**Areas discussed:** Capture enablement surface, Header redaction policy, Seed completeness contract, Snapshot API exposure & seed UX

---

## Capture enablement surface

| Option | Description | Selected |
|--------|-------------|----------|
| Yml/env global opt-in only (default false) | `mock.logs.snapshot-enabled` + body max bytes; no Settings UI | ✓ |
| Admin Settings toggle | UI to flip capture at runtime | |
| Per-endpoint storeRequestSnapshot | Flag on each mock endpoint | |

**User's choice:** [auto] Yml/env global opt-in only (default false)
**Notes:** Matches SNAP-04 and Phase 7 yml-only retention pattern; LAN can enable via profile.

---

## Header redaction policy

| Option | Description | Selected |
|--------|-------------|----------|
| SNAP-02 minimum only (Authorization + Cookie) | Exactly the requirement floor | |
| Expanded denylist at write (Auth, Proxy-Authorization, Cookie, Set-Cookie) | Mockoon-style; still no body scan | ✓ |
| Body field-level redaction too | Scan JSON for password/token keys | |

**User's choice:** [auto] Expanded header denylist; no body field redaction
**Notes:** Body PII residual risk documented; deferred field redaction.

---

## Seed completeness contract

| Option | Description | Selected |
|--------|-------------|----------|
| Keep Phase 18 single incomplete Alert forever | Always claim method/path only | |
| seedCompleteness enum + warnings[]; branch Alert copy | METHOD_PATH_ONLY … BODY_FULL; separate snapshot truncation flag | ✓ |
| Boolean hasBody only | Coarse completeness | |

**User's choice:** [auto] seedCompleteness enum + warnings[]
**Notes:** Addresses PITFALLS Pitfall 6 truncation/seed honesty.

---

## Snapshot API exposure & seed UX

| Option | Description | Selected |
|--------|-------------|----------|
| Full snapshot on every list row | Simple seed; larger list payloads / exfil surface | |
| List flags only + GET /api/logs/{id} detail; panel list→detail seed | Safer bulk path; Call Logs fetch on expand | ✓ |
| Detail-only, no panel upgrade beyond method/path | Would fail SNAP-03 | |

**User's choice:** [auto] List flags + detail endpoint; TryMatchPanel seeds via detail
**Notes:** Primary CTA remains「从最近调用日志填充」.

---

## Claude's Discretion

- Exact Chinese Alert strings per completeness level
- Flyway column types for H2+PG
- Optional extra redact-headers property
- Optional Call Logs secondary seed control
- GET-by-id 404/ProblemDetail wording

## Deferred Ideas

- Per-endpoint toggle / Settings UI
- Body field-level redaction
- Response body journaling
- Near-miss (Phase 21) / live send (Phase 22)
- MATCH-F08-LOG / NEAR-F01
