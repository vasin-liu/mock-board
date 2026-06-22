---
phase: 2
slug: end-to-end-skeleton
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-06-22
---

# Phase 2 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived from 02-RESEARCH.md §Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Backend framework** | JUnit Jupiter 6 via `spring-boot-starter-test` (AssertJ + Mockito); `RestClient` @ `RANDOM_PORT`; Rest Assured 5.5.7 available |
| **Backend config** | `pom.xml` surefire (`**/*Test.java`, H2) + failsafe (`**/*IT.java`, Testcontainers-PG, bound to `verify`) |
| **Frontend framework** | Vitest 4.1.9 + Testing Library (`vitest.config.ts`, `src/test-setup.ts`) |
| **E2E framework** | Playwright 1.61 (`playwright.config.ts`) — "create → call → assert" |
| **Quick run command** | `mvn -q test` (backend, H2, no Docker) · `npm test` (frontend, `vitest run`) |
| **Full suite command** | `mvn verify` (adds Testcontainers-PG `*IT`) + `npm test` + `npx playwright test` |
| **Estimated runtime** | quick ~20–30s; full ~3–6 min (PG container + Playwright) |

---

## Sampling Rate

- **After every task commit:** `mvn -q test` (backend H2) and/or `npm test` (frontend) — < 30s, no Docker
- **After every plan wave:** `mvn verify` (adds PG `*IT`) + `npm test`
- **Before `/gsd-verify-work`:** Full `mvn verify` green + Playwright "create → call → assert" green
- **Max feedback latency:** ~30 seconds (quick run)

---

## Per-Task Verification Map

| Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 02-01 | 1 | RESP-04 / D-03 | T-02 (info-disclosure) | Mock 404 is plain `{error,method,path}` JSON, no stack trace | integration | `mvn -q -Dtest=MockDispatchIT test` | ❌ W0 | ⬜ pending |
| 02-01 | 1 | LIVE-01 | — | Create→immediate hit, no restart | integration | `mvn -q -Dtest=LiveReloadIT test` | ❌ W0 | ⬜ pending |
| 02-01 | 1 | SC-3 | T-02 (EoP/plane isolation) | `/api/endpoints` on mock.port → 404 JSON, admin unreachable | integration | `mvn -q -Dtest=PlaneIsolationIT test` | ❌ W0 | ⬜ pending |
| 02-02 | 2 | RESP-04 / LIVE-01 (D-08) | — | Immutable snapshot, no torn reads | unit | `mvn -q -Dtest=RoutingTableTest test` | ❌ W0 | ⬜ pending |
| 02-02 | 2 | D-11 | — | Shared path normalization (store == dispatch) | unit | `mvn -q -Dtest=PathNormalizerTest test` | ❌ W0 | ⬜ pending |
| 02-03 | 3 | RESP-04 / D-03 / SC-3 | T-02 (plane isolation, header-split) | Port-scoped filter; CRLF-safe contentType write | integration | `mvn -q -Dtest=MockDispatchIT test` | ❌ W0 | ⬜ pending |
| 02-04 | 4 | EP-01 / LIVE-01 / D-12 | T-02-SC, T-02 (V5 input) | Verb allow-list, contentType pattern, body `@Size`, 409 ProblemDetail | integration | `mvn -q -Dtest=MockEndpointApiTest test` | ⚠ extend | ⬜ pending |
| 02-05 | 1 | (UI shell, D-05) | T-02-SC | AntD npm legitimacy gated by human checkpoint | manual+build | `npm run build` | ⚠ extend | ⬜ pending |
| 02-06 | 2 | EP-04 / EP-01 (D-06/D-07) | — | Client-side search; refetch-on-save | component | `npm test` (EndpointTable / CreateEndpointModal) | ❌ W0 | ⬜ pending |
| 02-07 | 5 | EP-01 / EP-04 / RESP-04 / LIVE-01 | — | Full create→call→assert + UI-SPEC visual sign-off | e2e | `npx playwright test e2e/create-call.spec.ts` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `MockDispatchIT.java` — dual-port harness (reuse `DualConnectorStartupTest` free-port `@DynamicPropertySource` + `RestClient` on `mock.port`) — covers RESP-04, D-03
- [ ] `LiveReloadIT.java` — create → immediate hit on `mock.port` (LIVE-01)
- [ ] `PlaneIsolationIT.java` — `/api/endpoints` on mock.port → 404 JSON; admin unreachable (SC-3)
- [ ] `PathNormalizerTest.java` — leading `/`, strip trailing `/`, case-sensitive (D-11)
- [ ] `RoutingTableTest.java` — exact match + immutable rebuild (D-08)
- [ ] Extend `MockEndpointApiTest` — body/contentType + 409 duplicate (D-12)
- [ ] Frontend `EndpointTable.test.tsx` (search filter) + `CreateEndpointModal.test.tsx`
- [ ] Playwright `e2e/create-call.spec.ts` + `playwright.config.ts`
- [ ] Vite dev proxy `/api → http://localhost:8080` for component/dev runs (prod single-jar is same-origin)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| AntD UI visual sign-off vs 02-UI-SPEC | EP-01 / EP-04 | Visual/interaction fidelity (color, spacing, copy, states) not fully automatable | 02-07 `checkpoint:human-verify`: run UI, compare against 02-UI-SPEC Component Inventory + Interaction States |
| `antd` / `@ant-design/icons` npm legitimacy | D-05 | Supply-chain SUS (`too-new`) confirmation | 02-05 `checkpoint:human-verify`: confirm npmjs.com page (downloads, official repo, no postinstall) before install |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags (`npm test` = `vitest run`)
- [x] Feedback latency < 30s (quick run)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-06-22
