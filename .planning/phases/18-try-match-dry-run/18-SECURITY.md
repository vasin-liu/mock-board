---
phase: 18
slug: try-match-dry-run
status: verified
threats_open: 0
asvs_level: 1
created: 2026-08-03
---

# Phase 18 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| Admin SPA → `POST /api/endpoints/try-match` | Draft or saved config + pasted sample | method/path/query/headers/body sample; draft MockConfig |
| TryMatchService → RoutingTable / BranchSelector | Match-only evaluation | In-memory MatchRequest; no mock dispatch |
| TryMatchService → RequestLogWriter / DelayScheduler | Must not touch | None (constructor omits these beans) |
| Draft scope → EndpointIndexer | Unsaved Form config compile | Client-supplied MockConfig (same trust as admin save) |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-18-01 | Spoofing | Try-match implying live mock send | medium | mitigate | Locked title 试匹配（不发真实请求）; evaluate-only API; no MockDispatch | closed |
| T-18-02 | Tampering / Integrity | Draft config injection via try-match | medium | mitigate | Same MockConfig validation path as save; match-only (no render/script exec in try-match) | closed |
| T-18-03 | Information Disclosure | Request log written on dry-run | high | mitigate | `tryMatch_doesNotWriteRequestLog` IT; service has no RequestLogWriter | closed |
| T-18-04 | Denial of Service | Oversized sample body | medium | mitigate | `request-body-max-bytes` check → 400 ProblemDetail | closed |
| T-18-05 | Denial of Service | NPE → 500 on incomplete EXACT / null branch name | medium | mitigate | Null-safe HeaderMatcher/QueryMatcher EXACT; resolveBranchName findFirst-then-map; build*Rules filter | closed |
| T-18-06 | Spoofing | scope=live from drawer | low | mitigate | Drawer getDraftConfig never sends live; draft-first wiring (D-04/D-10) | closed |
| T-18-SC | Tampering | npm/Maven deps | high | accept | Zero new deps (D-11); thin tryMatch.ts client only | closed |

---

## Accepted Risks

| Risk | Rationale |
|------|-----------|
| Draft MockConfig is client-authored | Same trust model as admin endpoint save; team-shared server |

---

## Verification Evidence

- TryMatchApiTest / TryMatchServiceTest / EndpointIndexerTest (parity, no log write, header EXACT + null name)
- Vitest MatchingRuleFields incomplete EXACT/REGEX filter
- UAT 2026-08-03: header EXACT try-match retest pass after NPE fixes
