---
phase: 17
slug: matching-studio-drawer-ia
status: verified
threats_open: 0
asvs_level: 1
created: 2026-07-31
---

# Phase 17 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| Admin SPA → EndpointDrawer Form | Team-authored mock config in browser | method/path, match rules, response bodies, fault fields |
| TryMatchPanel shell → Mock plane | Phase 17 shell must not call mock/evaluate APIs | None (static Empty + disabled CTA) |
| RTL harness → Drawer dialog | Test-only tab chrome / assertions | No production auth or secrets |
| npm install surface | Dependency supply chain | package.json / lockfile (unchanged this phase) |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-17-01 | Elevation of Privilege / Spoofing | TryMatchPanel implying live mock send | medium | mitigate | Locked title 试匹配（不发真实请求）; disabled 运行试匹配; no fetch/axios in TryMatchPanel | closed |
| T-17-02 | Tampering / XSS | Empty description strings | low | mitigate | Static Ant Empty / Typography only; no dangerouslySetInnerHTML | closed |
| T-17-03 | Tampering | Duplicate method/path Form.Item | medium | mitigate | Single `name="method"` / `name="path"` on sticky identity strip (D-03) | closed |
| T-17-04 | Denial of Service | Studio Tabs destroyOnHidden wiping Form | medium | mitigate | `destroyOnHidden={false}` on matching-studio-tabs | closed |
| T-17-05 | Tampering | Accidental MatchingRuleFields mapper rewrite | high | mitigate | Compose-only under 匹配; MatchingRuleFields.tsx history pre-dates Phase 17; suite green | closed |
| T-17-06 | Information Disclosure | Dropping FAULT_ALERT after split | medium | mitigate | FAULT_ALERT on 故障 + FAULT_RESPONSE_REMINDER on 响应 when faultMode set | closed |
| T-17-07 | Spoofing | Tests asserting live try-match | low | mitigate | TryMatchPanel / STUDIO tests assert shell + disabled CTA only | closed |
| T-17-04-01 | Tampering | openStudioTab selecting hidden duplicate tabs | low | mitigate | visibleStudioTabs + fireEvent on Ant tab-btn in visible chrome (D-10) | closed |
| T-17-04-02 | Information Disclosure | Deleting create-mode delay smoke to greenwash | medium | mitigate | delayMs create-mode case retained (label/presets/clear) | closed |
| T-17-SC | Tampering | npm installs | high | accept | No new packages in Phase 17 plans | closed |

*Status: open · closed · open — below high threshold (non-blocking)*  
*Severity: critical > high > medium > low — only open threats at or above `workflow.security_block_on` (high) count toward `threats_open`*  
*Disposition: mitigate · accept · transfer*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-17-SC | T-17-SC | Phase 17 is UI IA + Vitest harness only; plans explicitly prohibit new npm deps. Supply-chain risk unchanged from prior baseline. | Phase 17 plan threat_model (accept) | 2026-07-31 |

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-07-31 | 10 | 10 | 0 | gsd-secure-phase (orchestrator L1; ASVS 1 short-circuit) |

### Evidence notes (L1)

- **T-17-01 / T-17-07:** `TryMatchPanel.tsx` locked copy + `disabled` Button; tests assert shell only
- **T-17-02:** No `dangerouslySetInnerHTML` in TryMatchPanel
- **T-17-03:** Single Form.Item registrations for method/path on `endpoint-identity-strip`
- **T-17-04:** `destroyOnHidden={false}` on studio Tabs
- **T-17-05:** MatchingRuleFields compose; last MatchingRuleFields commits are Phase 14/15
- **T-17-06:** `FAULT_ALERT_MESSAGE` / `FAULT_RESPONSE_REMINDER` wired in EndpointDrawer
- **T-17-04-01 / T-17-04-02:** `visibleStudioTabs` + retained create-mode delay smoke
- **T-17-SC:** Accepted — no Phase 17 package.json dependency adds

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-07-31
