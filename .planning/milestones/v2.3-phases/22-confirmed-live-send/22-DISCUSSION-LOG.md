# Phase 22: Confirmed Live Send - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-08-05
**Phase:** 22-Confirmed Live Send
**Mode:** `--auto` (no user questions; research/roadmap recommended defaults)
**Areas discussed:** Confirm gate & API boundary, Saved-only / dirty gate, Loopback transport & live response, Panel Modal / CTA hierarchy

---

## Confirm gate & API boundary

| Option | Description | Selected |
|--------|-------------|----------|
| Separate `/try-match/live` + `confirm:true` | Evaluate endpoint stays dry; server rejects live without confirm | ✓ |
| Boolean flag on evaluate | Single endpoint; `live=true` / omitted defaults risk accidental side effects | |
| Client Modal only | No server confirm field | |

**User's choice:** [auto] Separate live endpoint + server `confirm:true`
**Notes:** ARCHITECTURE Pattern 3 + Pitfall 1; LIVE-01/02/04. Preserve Phase 18 evaluate IT (zero logs).

---

## Saved-only / dirty gate

| Option | Description | Selected |
|--------|-------------|----------|
| Saved registry only; dirty/create disables live | Evaluate stays draft-first; live = 已保存配置 · mock 面 | ✓ |
| Accept draft on live + mutate RouteRegistry | Team-visible draft footgun | |
| Allow live with dirty form hitting saved silently | Silent evaluate≠live mismatch | |

**User's choice:** [auto] Saved-only; dirty/create disables live
**Notes:** Pitfall 2 + LIVE-02. No RouteRegistry hot-patch.

---

## Loopback transport & live response

| Option | Description | Selected |
|--------|-------------|----------|
| Admin RestClient → 127.0.0.1:mock.port | True filter path; dual-port preserved; no SPA CORS | ✓ |
| Browser fetch to mock port | CORS / wrong host on team deploys | |
| Extract parallel MockDispatchCore | Drift risk vs filter | |

**User's choice:** [auto] TryMatchLiveSender loopback
**Notes:** Pattern 3 + Pitfall 9. Truncated body preview; soft log hint; timeout cap ≤30s; same snapshot writer policy (Pitfall 10).

---

## Panel Modal / CTA hierarchy

| Option | Description | Selected |
|--------|-------------|----------|
| Evaluate primary + Modal-confirmed secondary 真发 | Side effects listed; in-flight guard | ✓ |
| Single「发送」CTA / live as default | Undoes TRY-05 / LIVE-01 | |
| Live without Modal (one click) | Confirm theater risk | |

**User's choice:** [auto] Secondary Modal-confirmed 真发; evaluate primary unchanged
**Notes:** LIVE-01 + FEATURES MATCH-F06. Vitest gate before live API.

---

## Claude's Discretion

- Exact Chinese Modal copy and secondary button label
- ProblemDetail strings; default `timeoutMs`; body-preview truncate size
- Whether soft call-log deep-link ships in-phase or as stretch

## Deferred Ideas

- Live→log deep-link polish if sync id flaky
- Browser-direct mock send; draft registry mutate; MATCH-F08-LOG / NEAR-F01; Settings UI for live knobs
