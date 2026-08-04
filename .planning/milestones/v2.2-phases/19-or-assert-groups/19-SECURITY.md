---
phase: 19
slug: or-assert-groups
status: verified
threats_open: 0
asvs_level: 1
created: 2026-08-04
---

# Phase 19 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.
> ASVS L1 · block_on: high · register authored at plan time (Plans 01–05 `<threat_model>`).

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| Admin API → BranchConfigValidator | Save/import JSON_ASSERT body rules | `assertGroups` / `asserts` payloads |
| Mock plane → BodyMatcher | Live / try-match request bodies | JSON body + assert rows (incl. REGEX) |
| UI Form → Admin API | MatchingRuleFields mappers | D-03 wire shape (flat vs groups) |
| IMEX package → Import path | schemaVersion 1 packages | Nested `BodyRule` JSON; Jackson ignoreUnknown |
| Operator → pre-OR runtime | Cross-version import | Documented strip hazard (not silent on current runtime) |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-19-01 | Denial of Service | BodyMatcher / BranchConfigValidator REGEX | high | mitigate | `MAX_REGEX_LENGTH=512` on grouped rows in `validateAssertValue`; engine reuses `evalOne` REGEX path — no new regex entry points | closed |
| T-19-02 | Denial of Service | assertGroups caps | high | mitigate | `MAX_ASSERT_GROUPS=8`, `MAX_ASSERTS=32` total in `BranchConfigValidator`; UI disables add at same caps; IMEX import reuses validator | closed |
| T-19-03 | Tampering | Flatten OR / precedence drift / silent strip | high | mitigate | D-03 mapper: multi-group emits `assertGroups` only (never flatten to `asserts`); engine + validator + AttributionBuilder groups-win; `docs/imex-compatibility.md` pre-OR operator contract | closed |
| T-19-04 | Tampering | Malformed groups accepted / client bypass | high | mitigate | Reject empty lists/inner groups; ProblemDetail nested paths; server validator authoritative; ImportExportRoundTripIT negative empty-inner-group case | closed |
| T-19-05 | Spoofing | Q/H OR confusion | medium | mitigate | Query/Header summarize paths untouched; help states Q/H remain 且; body prefix `body json_assert` | closed |
| T-19-SC | Tampering | Dependency supply chain | high | mitigate | Zero new Maven/npm deps (D-12/D-16) across Plans 01–05 | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above `workflow.security_block_on` (high) count toward `threats_open`*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-19-01 | T-19-03 (pre-OR import) | Older runtimes with `@JsonIgnoreProperties(ignoreUnknown=true)` may strip `assertGroups` while keeping `type: JSON_ASSERT`. Current runtime fail-loud; residual risk is **operator process** documented in `docs/imex-compatibility.md`, not a code gap on this build. | Phase 19 secure-phase (L1) | 2026-08-04 |

*Accepted residual is documented operator hazard, not an open implementation threat on the OR-capable runtime.*

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-08-04 | 6 | 6 | 0 | gsd-secure-phase (ASVS L1 short-circuit + code evidence) |

### Evidence (L1)

- `BranchConfigValidator.java` — `MAX_ASSERT_GROUPS`, `MAX_ASSERTS`, `MAX_REGEX_LENGTH`, `groupsWin`, empty-group reject
- `MatchingRuleFields.tsx` `buildBodyRule` — single group → `asserts`; multi → `assertGroups` only
- `docs/imex-compatibility.md` — assertGroups operator contract + pre-OR strip hazard
- `ImportExportRoundTripIT` — empty inner group → `IMEX_VALIDATION`
- Plans 01–05 — `<threat_model>` register authored at plan time

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-08-04
