---
phase: 10
slug: extended-faults
status: verified
threats_open: 0
asvs_level: 1
created: 2026-07-23
---

# Phase 10 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.
> Aggregated from 10-01…10-06 PLAN `<threat_model>` blocks. ASVS L1 grep-depth verification 2026-07-23.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| Admin client → POST/PUT `/api/endpoints` | Untrusted JSON may set faultMode / child fields | faultMode, timeoutStyle, malformedPreset, delayMs |
| Browser form → admin API JSON | User-controlled fault UI fields | Same fault fields via EndpointDrawer |
| JSON document column → RouteRegistry | Persisted fault config becomes live mock behavior after rebuild | MockConfig responses[] |
| Mock-plane client → MockDispatchFilter | Untrusted HTTP hits configured fault behaviors | Request → delay/RST/504/malformed bytes |
| DelayScheduler bulkhead → platform threads | Wait/queue isolation from request VT | Scheduled fault callbacks |
| Saved branch body → MalformedResponseFactory | Operator-authored body becomes intentional bad HTTP bytes | Raw body bytes |
| Servlet request → Tomcat internals | Catalina unwrap reaches OS socket for close/RST | HttpServletRequest → Socket |
| Admin PUT → RouteRegistry snapshot | Config change must not leave stale fault-free table | LIVE-01 rebuild |
| Playwright → admin + mock ports | Local E2E full stack | Dedicated 18080/18081 |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-10-01 | Tampering | BranchConfigValidator / ResponseBranch | medium | mitigate | Cross-field validation + Bean Validation reject illegal combos (D-04); `MockEndpointApiTest` reject matrix | closed |
| T-10-02 | Information Disclosure | OpenAPI @Schema on fault fields | low | accept | Admin API unauthenticated in v1; schemas document intentional mock faults only | closed |
| T-10-03 | Elevation of Privilege | Nested fault DTO smuggling | low | mitigate | Flat fields only (D-01); ignoreUnknown on MockConfig; unknown enum → 400 | closed |
| T-10-04 | Denial of Service | wrong_content_length clients | medium | accept | Intentional mock fault for QA; admin-only config; body @Size 1MB | closed |
| T-10-05 | Elevation of Privilege | TomcatConnectionFaults unwrap | medium | mitigate | Unwrap only Catalina Request/RequestFacade; no user-controlled class names; MethodHandles cached; not on admin API | closed |
| T-10-06 | Tampering | Malformed preset enum | low | mitigate | Closed `MalformedPreset` enum; unknown values rejected at Jackson/validation (10-01) | closed |
| T-10-07 | Denial of Service | Extended faults without bulkhead | high | mitigate | All waits via `DelayScheduler`; `startAsync` before `schedule`; saturated → 503; never block request VT (FAULT-07) | closed |
| T-10-08 | Spoofing | Gateway 504 vs real upstream | low | accept | Intentional mock semantics; flat `{"error":"gateway timeout"}` | closed |
| T-10-09 | Tampering | Skipping render on faultMode | medium | mitigate | Render skip only when `faultMode != null` (D-03); validator prevents illegal modes | closed |
| T-10-10 | Denial of Service | Delay pool under extended faults | high | mitigate | `FaultDispatchSaturatedIT` proves Rejected→503 for faultMode schedules (D-13) | closed |
| T-10-11 | Repudiation | Call log missing abort status | medium | mitigate | status 0 sentinel + `扩展故障` summary prefix via AttributionBuilder | closed |
| T-10-12 | Tampering | Stale registry after PUT | medium | mitigate | LIVE-01 IT: PUT faultMode → next call uses new mode after rebuild | closed |
| T-10-13 | Tampering | Client omits validation | medium | mitigate | EndpointDrawer field errors + server BranchConfigValidator authoritative (D-04) | closed |
| T-10-14 | Information Disclosure | Help text documents fault effects | low | accept | Intentional operator guidance for mock QA tool | closed |
| T-10-15 | Spoofing | E2E against wrong ports | low | mitigate | playwright.config dedicated ports 18080/18081/15173 | closed |
| T-10-SC | Tampering | npm/pip/cargo installs | high | accept | No new package-manager deps in Phase 10 plans — existing AntD/Playwright/JDK/Tomcat only | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above `workflow.security_block_on` (high) count toward `threats_open`*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

### Mitigation evidence (ASVS L1)

| Threat | Evidence |
|--------|----------|
| T-10-01 / T-10-03 / T-10-06 / T-10-13 | `BranchConfigValidator.java`, `MockConfig` enums, `MockEndpointApiTest`, `EndpointDrawer.tsx` validators |
| T-10-05 | `TomcatConnectionFaults.java` — RequestFacade unwrap + `setSoLinger` only on RST path; unit tests |
| T-10-07 / T-10-09 | `MockDispatchFilter.java` — `needsAsync` on faultMode; startAsync-before-schedule; ExtendedFaultExecutor branch |
| T-10-10 | `FaultDispatchSaturatedIT.java` — concurrent extended-fault saturation → 503 |
| T-10-11 | `AttributionBuilder.summarizeWithExtendedFault`; filter finalizeLog wiring; unit tests |
| T-10-12 | `ExtendedFaultDispatchIT.liveReloadFaultMode` |
| T-10-15 | `mock-board-ui/playwright.config.ts` SERVER_PORT/MOCK_PORT defaults |

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-10-01 | T-10-02 | Admin OpenAPI documents intentional fault fields; v1 admin unauthenticated by product scope | plan 10-01 | 2026-07-21 |
| AR-10-02 | T-10-04 | Malformed Content-Length is deliberate QA fault; bounded by existing body size limits | plan 10-02 | 2026-07-21 |
| AR-10-03 | T-10-08 | Gateway 504 is intentional mock, not impersonation of a real upstream | plan 10-03 | 2026-07-21 |
| AR-10-04 | T-10-14 | Chinese help copy is operator-facing documentation of configured fault effects | plan 10-05 | 2026-07-21 |
| AR-10-05 | T-10-SC | No new npm/Maven coordinates introduced in Phase 10; supply-chain surface unchanged | plans 10-01…10-06 | 2026-07-21 |

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-07-23 | 16 | 16 | 0 | gsd-secure-phase (ASVS L1, register from PLAN threat_model) |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-07-23
