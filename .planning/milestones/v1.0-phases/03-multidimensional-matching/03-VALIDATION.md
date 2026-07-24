---
phase: 3
slug: multidimensional-matching
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-06-23
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution. Derived from 03-RESEARCH.md §Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Backend framework** | JUnit Jupiter 6 via `spring-boot-starter-test` (AssertJ); `RestClient` @ `RANDOM_PORT`; dual-port `@DynamicPropertySource` pattern from `MockDispatchIT` |
| **Backend config** | `pom.xml` surefire (`**/*Test.java`, H2) + failsafe (`**/*IT.java`, Testcontainers-PG on `verify`) |
| **Frontend framework** | Vitest 4.1.9 + Testing Library |
| **E2E framework** | Playwright 1.61 — extend `e2e/create-call.spec.ts` + new matching specs |
| **Quick run command** | `mvn -q test` (backend) · `cd mock-board-ui && npm test` (frontend) |
| **Full suite command** | `mvn verify` + `npm test` + `npx playwright test` |
| **Estimated runtime** | quick ~25–40s; full ~4–8 min (PG container + Playwright) |

---

## Sampling Rate

- **After every task commit:** `mvn -q test` (backend matchers) and/or `npm test` (Drawer components) — target < 30s
- **After every plan wave:** `mvn verify` + `npm test`
- **Before `/gsd-verify-work`:** Full suite green; include concurrency IT + Playwright path-param/query/body scenario
- **Max feedback latency:** ~30 seconds (quick run)

---

## Per-Task Verification Map

| Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 03-01 | 1 | MATCH-01 | — | Concrete method beats `ANY` at same pathSpec | unit | `mvn -q -Dtest=MatchScorerTest test` | ❌ W0 | ⬜ pending |
| 03-01 | 1 | MATCH-02 | — | Path specificity ordering; decode + `//` collapse | unit | `mvn -q -Dtest=PathMatcherTest,PathNormalizerTest,MatchScorerTest test` | ❌ W0 | ⬜ pending |
| 03-01 | 1 | MATCH-03 | — | Query exact/regex/absent; multi-value OR | unit | `mvn -q -Dtest=QueryMatcherTest test` | ❌ W0 | ⬜ pending |
| 03-01 | 1 | MATCH-04 | — | Header name case-insensitive | unit | `mvn -q -Dtest=HeaderMatcherTest test` | ❌ W0 | ⬜ pending |
| 03-01 | 2 | MATCH-06 | T-03-01 (ReDoS) | Deterministic ordering matrix; regex length limits | unit | `mvn -q -Dtest=MatchScorerTest test` | ❌ W0 | ⬜ pending |
| 03-02 | 2 | MATCH-05 | T-03-02 (body bomb) | JSON equal/subset; JSONPath; gzip; charset; body cap | unit + integration | `mvn -q -Dtest=BodyMatcherTest test` | ❌ W0 | ⬜ pending |
| 03-03 | 3 | MATCH-07 | T-03-03 (info-disclosure) | Catchall mock → global fallback → 404 JSON; no stack traces | integration | `mvn -q -Dtest=FallbackDispatchIT test` | ❌ W0 | ⬜ pending |
| 03-03 | 3 | LIVE-02 | — | Save under concurrent mock traffic; immutable snapshot | integration | `mvn -q -Dtest=LiveReloadConcurrencyIT test` | ❌ W0 | ⬜ pending |
| 03-03 | 3 | D-07 | — | Duplicate method+path allowed (no 409) | integration | extend `MockEndpointApiTest` | ⚠ extend | ⬜ pending |
| 03-04 | 4 | MATCH-* (UI) | — | Drawer tabs save rules; duplicate-path confirm | component + e2e | `npm test` + `npx playwright test e2e/matching.spec.ts` | ❌ W0 | ⬜ pending |
| 03-04 | 4 | D-16 | — | Duplicate confirm dialog (UI) | component | `CreateEndpointDrawer.test.tsx` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `MatchScorerTest.java` — ordering examples table (MATCH-06)
- [ ] `PathMatcherTest.java` — exact, `{param}`, `*`, `**`, regex (MATCH-02)
- [ ] `PathNormalizerTest.java` — extend decode + double-slash (D-05)
- [ ] `QueryMatcherTest.java` / `HeaderMatcherTest.java` / `BodyMatcherTest.java`
- [ ] `RoutingTableTest.java` — extend from exact-map to scored match
- [ ] `FallbackDispatchIT.java` — catchall + global settings + default 404 (MATCH-07)
- [ ] `LiveReloadConcurrencyIT.java` — LIVE-02
- [ ] Flyway V2 migration test — drops `idx_mock_endpoint_method_path` on H2 + PG
- [ ] `CreateEndpointDrawer.test.tsx` + `e2e/matching.spec.ts`
- [ ] `pom.xml` — add `json-path:3.0.0`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| AntD Drawer/Tabs visual sign-off vs 03-UI-SPEC | D-29..D-33 | Visual/interaction fidelity (tab layout, dynamic rows, path-type tags) not fully automatable | Human checkpoint: compare against 03-UI-SPEC Component Inventory + Interaction States after 03-04 |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 30s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
