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

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| HTTP request body → BodyMatcher | Untrusted request JSON evaluated against team-authored assertGroups at match time | Request JSON; persisted BodyRule config |
| Admin API / IMEX JSON → BranchConfigValidator | Untrusted config from UI or external package must be rejected before persist | MockConfig response branches; nested assertGroups |
| Persisted BodyRule JSON → Engine | Config from DB/IMEX; malformed groups must not crash match path | assertGroups[][] / flat asserts[] |
| Browser form → Admin API | User-authored assert groups on save; must not dual-write unsafe wire shape | BodyRule JSON (assertGroups vs asserts) |
| External IMEX package → ImportExportService | Untrusted package JSON from another env/version | Full endpoint package including assertGroups |
| Pre-OR runtime import | Older runtime may ignore unknown nested keys | assertGroups on JSON_ASSERT rules |
| Attribution strings → UI/logs | Read-only display; must not mislead about Q/H OR semantics | Summarized match attribution text |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-19-01 | Denial of Service | REGEX assert value length / ReDoS | high | mitigate | `BranchConfigValidator.MAX_REGEX_LENGTH=512` enforced on every grouped and flat assert row (`validateAssertValue`); `BranchConfigValidatorTest.regexValueLongerThan512RejectedOnValuePointer`; engine `jsonAssert` soft-miss on compile/eval errors (no 500) | closed |
| T-19-02 | Denial of Service | assertGroups payload size | high | mitigate | `MAX_ASSERT_GROUPS=8`, `MAX_ASSERTS=32` total rows in `validateAssertGroups`; caps apply on admin save and IMEX import (`ImportExportService` → `BranchConfigValidator`); engine soft-miss only at runtime; UI disables at 8/32 (`MatchingRuleFields.tsx`) | closed |
| T-19-03 | Tampering | groups-win precedence / flatten OR / pre-OR silent strip | high | mitigate | Single precedence: non-empty `assertGroups` wins over flat `asserts` in `BodyMatcher.jsonAssert`, `BranchConfigValidator.groupsWin`, `AttributionBuilder.summarizeBodyRule`; D-03 mapper emits `assertGroups` only for multi-group saves (`buildBodyRule`, Vitest D-03 regression); pre-OR hazard documented in `docs/imex-compatibility.md` with operator contract; current runtime validator fail-loud on invalid groups | closed |
| T-19-04 | Tampering | Malformed groups / cap bypass / bad import package | high | mitigate | Validator rejects empty groups/lists, blank paths, invalid ops (`validateAssertGroups`); `ImportExportRoundTripIT.jsonAssertGroupsEmptyInnerGroupFailsImport`; server validator authoritative over UI affordances (ASVS L1 V5) | closed |
| T-19-05 | Spoofing | Q/H OR confusion in summary or help | medium | mitigate | Q/H summarize methods unchanged; body keeps `json_assert` prefix with `\|\|` joiners only for groups; help states Query/Header remain 且 (`matchingHelp.ts`, Vitest) | closed — below high threshold (non-blocking) |
| T-19-SC | Tampering | npm/Maven supply chain | high | mitigate | Zero new npm/Maven deps (D-12/D-16); UI/API changes only | closed |

*Severity: critical > high > medium > low — only open threats at or above `workflow.security_block_on` (high) count toward `threats_open`.*

---

## Accepted Risks

| Risk | Rationale |
|------|-----------|
| Pre-OR runtime silent strip of assertGroups | Transferred to operator contract in `docs/imex-compatibility.md`; deploy OR-capable runtime before sharing multi-group packages |
| Runtime regex length not re-checked in BodyMatcher.evalRegex | Save/import path enforces 512-char cap; direct DB tampering out of L1 scope — same model as other admin-authored config |

*Accepted risks do not resurface in future audit runs.*

---

## Verification Evidence

| Threat | Evidence |
|--------|----------|
| T-19-01 | `BranchConfigValidator.java:236-240`; `BranchConfigValidatorTest.regexValueLongerThan512RejectedOnValuePointer`; `BodyMatcher.jsonAssert` catch → soft miss |
| T-19-02 | `BranchConfigValidator.java:19-21,106-128`; `BranchConfigValidatorTest` cap cases; `MatchingRuleFields.tsx:115-116,738-774` |
| T-19-03 | `BodyMatcher.java:106-123`; `BranchConfigValidator.java:95-99`; `AttributionBuilder.java:196-212`; `MatchingRuleFields.test.tsx` D-03; `docs/imex-compatibility.md` Pre-OR section |
| T-19-04 | `BranchConfigValidator.validateAssertGroups` empty-group rejection; `ImportExportRoundTripIT` negative import case |
| T-19-05 | `AttributionBuilderTest` Q/H no-OR assertions; `matchingHelp.test.ts` 组内且/组间或 copy |
| T-19-SC | Phase plans D-16; no new dependency coordinates in phase scope |

**Audit method:** State B — threat register from PLAN `<threat_model>` blocks (Plans 19-01..19-05); L1 grep + code verification against implementation and test artifacts. UAT 16/16 passed (`19-UAT.md`).

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open (≥ high) | Run By |
|------------|---------------|--------|---------------|--------|
| 2026-08-04 | 6 | 6 | 0 | gsd-secure-phase |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-08-04
