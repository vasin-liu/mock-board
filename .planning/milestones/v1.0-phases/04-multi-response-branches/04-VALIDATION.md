---
phase: 4
slug: multi-response-branches
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-06-25
---

# Phase 4 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (backend) · Vitest + RTL (frontend) · Playwright (E2E) |
| **Config file** | `pom.xml` · `mock-board-ui/vitest.config.ts` · `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `mvn -q -Dtest=BranchScorerTest,BranchSelectorTest test` |
| **Full suite command** | `mvn verify && cd mock-board-ui && npm test` |
| **Estimated runtime** | ~90 seconds (backend) + ~30 seconds (frontend unit) |

---

## Sampling Rate

- **After every task commit:** Run `mvn -q -Dtest=BranchScorerTest,BranchSelectorTest test` (< 10s) or task-specific `-Dtest=ClassName`
- **After every plan wave:** Run `mvn verify` + `cd mock-board-ui && npm test`
- **Before `/gsd-verify-work`:** Full suite + `npx playwright test e2e/branches.spec.ts` green
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 04-01-01 | 01 | 1 | RESP-01 | — | N/A | unit | `mvn -q -Dtest=BranchScorerTest test` | ❌ W0 | ⬜ pending |
| 04-01-02 | 01 | 1 | RESP-01 | — | N/A | unit | `mvn -q -Dtest=BranchSelectorTest test` | ❌ W0 | ⬜ pending |
| 04-01-03 | 01 | 1 | D-11 | — | Migration idempotent | integration | `mvn -q -Dtest=EndpointMigrationIT test` | ❌ W0 | ⬜ pending |
| 04-01-04 | 01 | 1 | RESP-01 | — | Two-stage match | integration | `mvn -q -Dtest=BranchDispatchIT test` | ❌ W0 | ⬜ pending |
| 04-02-01 | 02 | 2 | RESP-02 | — | Status 100–599 | integration | `BranchDispatchIT#statusCodeFromBranch` | ❌ W0 | ⬜ pending |
| 04-02-02 | 02 | 2 | RESP-03 | — | Headers on mock plane | integration | `BranchDispatchIT#responseHeaders` | ❌ W0 | ⬜ pending |
| 04-02-03 | 02 | 2 | RESP-03 | — | Duplicate key+value rejected | integration | `MockEndpointApiTest#rejectsDuplicateHeaderLines` | ❌ extend | ⬜ pending |
| 04-02-04 | 02 | 2 | EP-02 | — | PUT + version | integration | `MockEndpointApiTest#putUpdatesEndpoint` | ❌ extend | ⬜ pending |
| 04-02-05 | 02 | 2 | EP-02 | T-04-01 | 409 on stale version | integration | `MockEndpointApiTest#putConflictReturns409` | ❌ extend | ⬜ pending |
| 04-02-06 | 02 | 2 | EP-03 | — | DELETE 204 | integration | `MockEndpointApiTest#deleteEndpoint` | ❌ extend | ⬜ pending |
| 04-02-07 | 02 | 2 | D-31 | — | PATCH enabled | integration | `MockEndpointApiTest#patchEnabled` | ❌ extend | ⬜ pending |
| 04-03-01 | 03 | 3 | EP-02 | — | Drawer edit mode | component | `cd mock-board-ui && npm test -- EndpointDrawer` | ❌ W0 | ⬜ pending |
| 04-03-02 | 03 | 3 | EP-03 | — | Delete confirm flow | component | `npm test -- EndpointTable` | ❌ W0 | ⬜ pending |
| 04-04-01 | 04 | 4 | D-43 | — | Multi-branch E2E | e2e | `npx playwright test e2e/branches.spec.ts -g "multi-branch"` | ❌ W0 | ⬜ pending |
| 04-04-02 | 04 | 4 | D-43 | — | Edit branch E2E | e2e | `e2e/branches.spec.ts -g "edit branch"` | ❌ W0 | ⬜ pending |
| 04-04-03 | 04 | 4 | D-43 | — | Delete endpoint E2E | e2e | `e2e/branches.spec.ts -g "delete endpoint"` | ❌ W0 | ⬜ pending |
| 04-04-04 | 04 | 4 | D-43 | — | Disable Switch E2E | e2e | `e2e/branches.spec.ts -g "disable endpoint"` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `BranchScorerTest.java` — specificity matrix (body +100, header +10, query +5)
- [ ] `BranchSelectorTest.java` — default branch, disabled skip, tie-break
- [ ] `EndpointMigrationIT.java` — same method+path row merge
- [ ] `BranchDispatchIT.java` — two-stage mock plane responses
- [ ] `EndpointDrawer.test.tsx` — create/edit, unsaved close
- [ ] `e2e/branches.spec.ts` — D-43 four journeys

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Drawer 960px visual layout | D-37 | Pure visual spacing | Human UI-SPEC sign-off per automated-testing.mdc |
| Branch sidebar responsive stack <768px | D-37 discretion | Layout breakpoint | Resize browser; verify sidebar stacks |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-06-25
