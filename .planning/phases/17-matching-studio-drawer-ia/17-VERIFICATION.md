---
phase: 17-matching-studio-drawer-ia
verified: 2026-07-30T17:54:05Z
status: gaps_found
score: 14/15 must-haves verified
behavior_unverified: 0
overrides_applied: 0
re_verification:
  previous_status: human_needed
  previous_score: 15/15
  gaps_closed: []
  gaps_remaining:
    - "Existing delay/fault/script/JSON_ASSERT EndpointDrawer cases pass after openStudioTab helper (D-10)"
  regressions:
    - "delayMs create-mode first test times out (30s) — not load-only flake; fails alone and in full gate"
gaps:
  - truth: "Existing delay/fault/script/JSON_ASSERT EndpointDrawer cases pass after openStudioTab helper (D-10)"
    status: failed
    reason: "EndpointDrawer delayMs (06-03) 'renders delay field with label, presets, and clear in create mode' times out at 30s when opening/asserting 故障 tab content. Reproduced: (1) full gate 66/67 EXIT:1; (2) named -t run alone EXIT:1; (3) not cured by WIP fireEvent openStudioTab helper in working tree."
    artifacts:
      - path: "mock-board-ui/src/components/EndpointDrawer.test.tsx"
        issue: "openStudioTab + delayMs create-mode case — timeout; uncommitted WIP helper (visibleStudioTabs/fireEvent) still red"
    missing:
      - "Stabilize openStudioTab for 故障 in create mode so delayMs/fault suites complete under testTimeout"
      - "Re-run gate green: vitest EndpointDrawer + MatchingRuleFields + TryMatchPanel (67/67) and tsc clean on committed tree"
decision_coverage:
  honored: 9
  total: 10
  not_honored:
    - "D-10 existing EndpointDrawer suites green after openStudioTab — gate red"
---

# Phase 17: Matching Studio Drawer IA Verification Report

**Phase Goal:** Users can scan Matching / Responses / Faults (and branch list) in a reorganized EndpointDrawer, with a dedicated Try-match panel shell ready for dry-run wiring
**Verified:** 2026-07-30T17:54:05Z
**Status:** gaps_found
**Re-verification:** Yes — after prior `human_needed` report; automated D-10 regression gate now fails consistently

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | User navigates Matching / Responses / Faults (and branch list) without a single long scroll for primary matching controls (ROADMAP SC1 / STUDIO-01) | ✓ VERIFIED | `matching-studio-tabs` labels 匹配/响应/故障/试匹配; branch `listbox` `响应分支列表`; STUDIO (D-10) passed in full gate |
| 2 | Matching tab preserves MatchingRuleFields (Q/H, body asserts, help, legacy convert); suite green (ROADMAP SC2 / STUDIO-02) | ✓ VERIFIED | Matching children = `<MatchingRuleFields />`; MatchingRuleFields.test.tsx all green in gate |
| 3 | Dedicated Try-match panel shell in Matching Studio layout (ROADMAP SC3 / STUDIO-03) | ✓ VERIFIED | `TryMatchPanel` under 试匹配; `data-testid="try-match-panel"`; title 试匹配（不发真实请求）; TryMatchPanel.test.tsx green; no fetch/axios/api |
| 4 | Method/path remain visible while editing (ROADMAP SC4 / D-03) | ✓ VERIFIED | Sticky `endpoint-identity-strip` with sole method/path Form.Items; STUDIO asserts GET + path placeholder |
| 5 | Studio Tabs locked labels 匹配 / 响应 / 故障 / 试匹配 (D-01) | ✓ VERIFIED | EndpointDrawer items + STUDIO getByRole tab ×4 |
| 6 | Studio Tabs `destroyOnHidden={false}` (D-01) | ✓ VERIFIED | Explicit `destroyOnHidden={false}` on studio Tabs |
| 7 | Branch rail persistent; branch switch resets `studioTab` → matching (D-02) | ✓ VERIFIED | Rail + `useEffect` on `selectedBranchIndex`; STUDIO adds/selects 分支 2 under Matching |
| 8 | Matching = MatchingRuleFields only; Responses/Faults field split (D-04) | ✓ VERIFIED | Tab children split in EndpointDrawer.tsx; no ResponseSection/FaultSection modules |
| 9 | FAULT_ALERT on 故障; muted reminder on 响应 when faultMode (D-05) | ✓ VERIFIED | Code paths present; fault suite exercised in gate (passed cases) |
| 10 | MatchingRuleFields compose-only / untouched (D-06, D-07) | ✓ VERIFIED | Phase 17 commits UI drawer/panel/tests; MatchingRuleFields history pre-dates Phase 17 |
| 11 | TryMatchPanel shell: testid, locked title, no try-match API (D-08, D-09) | ✓ VERIFIED | TryMatchPanel.tsx Empty + disabled 运行试匹配; no API client |
| 12 | 试匹配 mounts TryMatchPanel (D-08) | ✓ VERIFIED | `children: <TryMatchPanel />` |
| 13 | D-10 Vitest: four tabs + Matching compose + shell + identity (STUDIO-01/02/03) | ✓ VERIFIED | `describe('STUDIO (D-10)')` passed in full gate |
| 14 | tsc clean (`tsconfig.app.json --noEmit`) | ✓ VERIFIED | EXIT 0 after WIP typed `el: Element` (working tree); confirm on commit |
| 15 | Existing delay/fault/script/JSON_ASSERT cases pass via `openStudioTab` (D-10) | ✗ FAILED | Full gate **66 passed / 1 failed**; failed: `delayMs (06-03) renders delay field with label, presets, and clear in create mode` — **30s testTimeout**, reproduced alone with `-t`. Not a one-off load flake. |

**Score:** 14/15 truths verified (0 present, behavior-unverified)

### Deferred Items

None — D-10 suite green is in-phase (17-03), not owned by Phase 18+.

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `mock-board-ui/src/components/EndpointDrawer.tsx` | Sticky identity + studio Tabs + field split + TryMatchPanel | ✓ VERIFIED | Substantive + wired |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | Unchanged compose target | ✓ VERIFIED | Still under 匹配 |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | Presentational shell | ✓ VERIFIED | Shell only |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | Thin shell Vitest | ✓ VERIFIED | Green |
| `mock-board-ui/src/components/EndpointDrawer.test.tsx` | D-10 STUDIO + openStudioTab migrations | ✗ STUB/UNSTABLE | STUDIO green; delayMs create-mode timeout; WIP uncommitted openStudioTab (fireEvent) still red |

**Artifacts:** 4/5 verified (test harness gap)

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| method/path Form.Items | Sticky identity strip | Single registration | ✓ WIRED | |
| studio Tabs | MatchingRuleFields / response / fault / TryMatchPanel | items children | ✓ WIRED | |
| selectedBranchIndex | studioTab | useEffect → matching | ✓ WIRED | |
| 试匹配 | TryMatchPanel | import + render | ✓ WIRED | |
| openStudioTab | delay/fault suites | Click 故障/响应 before asserts | ✗ NOT_WIRED/UNSTABLE | Helper does not reliably complete create-mode 故障 path within timeout |

**Wiring:** 4/5 connections verified

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
|----------|---------------|--------|--------------------|--------|
| Identity strip | method / path | Form.Items | Live form values | ✓ FLOWING |
| Matching tab | MatchingRuleFields trees | Form.List responses[i] | Same as v2.1 | ✓ FLOWING |
| TryMatchPanel | N/A | Static Empty | Intentional (Phase 18 API) | ✓ FLOWING (static-by-design) |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Phase 17 Vitest gate | `npx vitest run --maxWorkers=1 --pool=threads src/components/EndpointDrawer.test.tsx src/components/MatchingRuleFields.test.tsx src/components/TryMatchPanel.test.tsx` | 66 passed, **1 failed** (delayMs create-mode timeout ~54s), EXIT 1 | ✗ FAIL |
| Named delayMs re-run | `npx vitest run -t "renders delay field with label" src/components/EndpointDrawer.test.tsx` | timeout 30s, EXIT 1 | ✗ FAIL |
| Typecheck | `npx tsc -p tsconfig.app.json --noEmit` | EXIT 0 (working tree) | ✓ PASS |

### Probe Execution

| Probe | Command | Result | Status |
|-------|---------|--------|--------|
| — | — | No phase probes declared | SKIPPED |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| STUDIO-01 | 17-01, 17-03 | Scan Matching/Responses/Faults + branch; sticky identity | ⚠️ PARTIAL | Product IA present + STUDIO green; D-10 regression suite not fully green |
| STUDIO-02 | 17-02, 17-03 | MatchingRuleFields under 匹配; suite green | ✓ SATISFIED | Compose + MatchingRuleFields.test green |
| STUDIO-03 | 17-03 | try-match-panel + locked copy | ✓ SATISFIED | Shell wired + tests green |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| TryMatchPanel.tsx | ~14 | “即将提供” Empty | ℹ️ Info | Intentional Phase 17 shell (D-08) |
| EndpointDrawer.test.tsx | openStudioTab | Uncommitted WIP fireEvent helper | ⚠️ Warning | Attempted flake fix; still red; do not treat as verified fix |
| — | — | TBD/FIXME/XXX in phase product files | none | |

### Human Verification Required

Deferred until automated D-10 gate is green. Prior manual-only items (sticky scroll CSS, tab IA density) remain UI-SPEC sign-off after gap closure — not the current blocker.

## Gaps Summary

**Blocker:** D-10 requires existing EndpointDrawer delay/fault/script/JSON_ASSERT cases to pass after `openStudioTab`. The create-mode delayMs smoke test **times out at 30s** both in the full gate and when run alone — treat as **real regression/flake-bug**, not load-only noise.

**Not gaps:** Studio Tabs IA, MatchingRuleFields compose, TryMatchPanel shell, sticky identity strip implementation — present and covered by STUDIO + component tests that did pass.

**Next:** `/gsd-plan-phase 17 --gaps` (or surgical test-harness fix for `openStudioTab`/故障 create-mode), then re-verify. **Do not** start Phase 18 discuss until this gate is green and verification status is `passed` (or human_needed only for UI-SPEC visuals).

**Handoff (auto_chain):** Phase 18 discuss is next *after* Phase 17 verification passes. `workflow.auto_advance: false` — do not auto-start discuss. Premature ROADMAP `[x] Phase 17 complete` should be reverted until gap closure + re-verify.

---

_Verified: 2026-07-30T17:54:05Z_
_Verifier: Claude (gsd-verifier)_
