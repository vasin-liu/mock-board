---
phase: 5
slug: template-dynamic-response
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-06-29
---

# Phase 5 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (Spring Boot 4.1 starter-test); Vitest 4.x + RTL; Playwright 1.61 |
| **Config file** | `pom.xml` surefire/failsafe; `mock-board-ui/vite.config.ts`; `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `mvn test -Dtest=Template*HelperTest` + `cd mock-board-ui && npm test -- EndpointDrawer` |
| **Full suite command** | `mvn verify` + `cd mock-board-ui && npm run test:e2e` |
| **Estimated runtime** | ~120 seconds (backend) + ~45 seconds (frontend unit) + ~90 seconds (E2E) |

---

## Sampling Rate

- **After every task commit:** `mvn test -Dtest=<focused>Test` and `cd mock-board-ui && npm test -- <Component>.test.tsx`
- **After every plan wave:** `mvn test` + `mock-board-ui/npm test`
- **Before `/gsd-verify-work`:** `mvn verify` + `npm run test:e2e` green
- **Max feedback latency:** 120 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 05-01-01 | 01 | 1 | DYN-01 | T-05-01 | Helpers-only context; no partials | unit | `mvn test -Dtest=Template*HelperTest` | ❌ W0 | ⬜ pending |
| 05-01-02 | 01 | 1 | DYN-01 | — | Template echo on mock plane | integration | `mvn verify -Dit.test=BranchDispatchIT#template*` | ❌ W0 | ⬜ pending |
| 05-01-03 | 01 | 1 | D-35 | T-05-01 | Invalid template blocked on save | unit | `mvn test -Dtest=TemplateRenderServiceTest` | ❌ W0 | ⬜ pending |
| 05-01-04 | 01 | 1 | D-27 | — | Static branch ignores `{{` | integration | `BranchDispatchIT#staticBodyWithMustacheLiteral` | ❌ W0 | ⬜ pending |
| 05-02-01 | 02 | 2 | DYN-02 | T-05-02 | Faker whitelist enforced | unit | `mvn test -Dtest=FakerHelperTest,TimeHelpersTest` | ❌ W0 | ⬜ pending |
| 05-02-02 | 02 | 2 | D-39 | T-05-02 | 1s render timeout | unit | `TemplateRenderServiceTest#renderTimeout` | ❌ W0 | ⬜ pending |
| 05-03-01 | 03 | 3 | DYN-02 | — | Segmented + Monaco mount | component | `npm test -- EndpointDrawer.test.tsx` | ✅ extend | ⬜ pending |
| 05-03-02 | 03 | 3 | D-46 | — | Template query echo E2E | e2e | `npx playwright test e2e/templates.spec.ts -g query` | ❌ W0 | ⬜ pending |
| 05-03-03 | 03 | 3 | D-46 | — | Faker field E2E | e2e | `e2e/templates.spec.ts -g faker` | ❌ W0 | ⬜ pending |
| 05-03-04 | 03 | 3 | D-46 | — | urlParam echo E2E | e2e | `e2e/templates.spec.ts -g urlParam` | ❌ W0 | ⬜ pending |
| 05-03-05 | 03 | 3 | D-48 | — | Invalid template save blocked | e2e | `e2e/templates.spec.ts -g invalid` | ❌ W0 | ⬜ pending |
| 05-03-06 | 03 | 3 | D-48 | — | Static branch regression | e2e | `e2e/templates.spec.ts -g static` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/main/java/com/mockboard/engine/template/` — `TemplateRenderService` + helpers
- [ ] `src/test/java/com/mockboard/engine/template/*HelperTest.java` — parameterized per D-49
- [ ] `src/test/java/com/mockboard/engine/template/TemplateRenderServiceTest.java` — compile/timeout/cache
- [ ] Extend `BranchDispatchIT.java` — template query echo, urlParam, live reload
- [ ] `mock-board-ui/src/components/TemplateBodyEditor.tsx` + Vitest mount test
- [ ] `mock-board-ui/e2e/templates.spec.ts` — D-46..D-48 journeys
- [ ] `mock-board-ui/src/api/endpoints.ts` — `bodyMode?: 'static' | 'template'`
- [ ] `pom.xml` — handlebars 4.5.1, datafaker 2.5.4
- [ ] `mock-board-ui/package.json` — `@monaco-editor/react`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Monaco Handlebars syntax highlighting appearance | D-29 | Pure visual | Human UI-SPEC sign-off per automated-testing.mdc |
| Helper 速查 panel fold/expand layout | D-18 | Visual density | Expand panel; verify copy and examples readable |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
