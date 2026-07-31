---
phase: 17-matching-studio-drawer-ia
verified: "2026-07-31T05:50:00Z"
status: passed
score: 15/15 must-haves verified
behavior_unverified: 0
overrides_applied: 0
re_verification:
  previous_status: gaps_found
  previous_score: 14/15
  gaps_closed:

    - Existing delay/fault/script/JSON_ASSERT EndpointDrawer cases pass after openStudioTab helper (D-10)
  gaps_remaining: []
  regressions: []
---

# Phase 17: Matching Studio Drawer IA Verification Report

**Phase Goal:** Users can scan Matching / Responses / Faults (and branch list) in a reorganized EndpointDrawer, with a dedicated Try-match panel shell ready for dry-run wiring
**Verified:** 2026-07-31T05:50:00Z
**Status:** passed
**Re-verification:** Yes — after 17-04 gap closure (`openStudioTab` stabilize) + UAT 2/2 pass

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | User navigates Matching / Responses / Faults (and branch list) without a single long scroll for primary matching controls (ROADMAP SC1 / STUDIO-01) | ✓ VERIFIED | `matching-studio-tabs`; STUDIO (D-10) + gate green |
| 2 | Matching tab preserves MatchingRuleFields (ROADMAP SC2 / STUDIO-02) | ✓ VERIFIED | Matching children = `<MatchingRuleFields />`; MatchingRuleFields.test green |
| 3 | Dedicated Try-match panel shell (ROADMAP SC3 / STUDIO-03) | ✓ VERIFIED | TryMatchPanel under 试匹配; locked title; no try-match API |
| 4 | Method/path remain visible while editing (ROADMAP SC4 / D-03) | ✓ VERIFIED | Sticky `endpoint-identity-strip` |
| 5 | Studio Tabs locked labels 匹配 / 响应 / 故障 / 试匹配 (D-01) | ✓ VERIFIED | EndpointDrawer items + STUDIO |
| 6 | Studio Tabs `destroyOnHidden={false}` (D-01) | ✓ VERIFIED | Explicit on studio Tabs |
| 7 | Branch rail persistent; branch switch resets studioTab → matching (D-02) | ✓ VERIFIED | Rail + `prevBranchIndexRef` guarded effect |
| 8 | Matching = MatchingRuleFields only; Responses/Faults field split (D-04) | ✓ VERIFIED | Tab children split |
| 9 | FAULT_ALERT on 故障; muted reminder on 响应 when faultMode (D-05) | ✓ VERIFIED | Code + fault suite green |
| 10 | MatchingRuleFields compose-only / untouched (D-06, D-07) | ✓ VERIFIED | No MatchingRuleFields.tsx diff in 17-04 |
| 11 | TryMatchPanel shell: testid, locked title, no try-match API (D-08, D-09) | ✓ VERIFIED | Shell only |
| 12 | 试匹配 mounts TryMatchPanel (D-08) | ✓ VERIFIED | children wire |
| 13 | D-10 Vitest: four tabs + Matching compose + shell + identity | ✓ VERIFIED | STUDIO (D-10) in gate |
| 14 | tsc clean (`tsconfig.app.json --noEmit`) | ✓ VERIFIED | EXIT 0 after 17-04 |
| 15 | Existing delay/fault/script/JSON_ASSERT cases pass via openStudioTab (D-10) | ✓ VERIFIED | Full gate **67/67** EXIT 0; create-mode delay smoke green (fireEvent + 120s headroom) |

**Score:** 15/15 truths verified

### Deferred Items

None for automation. UI-SPEC sticky/tab-density visuals remain human-only (see Human Verification).

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `EndpointDrawer.tsx` | Sticky identity + studio Tabs + field split + TryMatchPanel | ✓ VERIFIED | + prevBranchIndexRef guard |
| `MatchingRuleFields.tsx` | Unchanged compose target | ✓ VERIFIED | Untouched in 17-04 |
| `TryMatchPanel.tsx` | Presentational shell | ✓ VERIFIED | Shell only |
| `TryMatchPanel.test.tsx` | Thin shell Vitest | ✓ VERIFIED | Green |
| `EndpointDrawer.test.tsx` | D-10 STUDIO + stable openStudioTab | ✓ VERIFIED | visibleStudioTabs + fireEvent chrome; gate 67/67 |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| method/path Form.Items | Sticky identity strip | Single registration | ✓ WIRED | |
| studio Tabs | Matching / response / fault / TryMatchPanel | items children | ✓ WIRED | |
| selectedBranchIndex | studioTab | effect → matching (guarded) | ✓ WIRED | |
| 试匹配 | TryMatchPanel | import + render | ✓ WIRED | |
| openStudioTab | delay/fault suites | Visible chrome fireEvent | ✓ WIRED | D-10 closed |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Phase 17 Vitest gate | `npx vitest run --maxWorkers=1 --pool=threads src/components/EndpointDrawer.test.tsx src/components/MatchingRuleFields.test.tsx src/components/TryMatchPanel.test.tsx` | **67 passed**, EXIT 0 | ✓ PASS |
| Named delayMs create-mode | `npx vitest run -t "renders delay field with label" src/components/EndpointDrawer.test.tsx` | EXIT 0 (120s testTimeout) | ✓ PASS |
| Typecheck | `npx tsc -p tsconfig.app.json --noEmit` | EXIT 0 | ✓ PASS |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| STUDIO-01 | 17-01..17-04 | Scan Matching/Responses/Faults + branch; sticky identity; D-10 gate | ✓ SATISFIED | IA + 67/67 gate |
| STUDIO-02 | 17-02, 17-03 | MatchingRuleFields under 匹配 | ✓ SATISFIED | Compose + tests |
| STUDIO-03 | 17-03 | try-match-panel + locked copy | ✓ SATISFIED | Shell + tests |

### Decision Coverage

| Decision | Honored | Notes |
|----------|---------|-------|
| D-01..D-09 | ✓ | Prior plans |
| D-10 | ✓ | Restored by 17-04 |

### Human Verification Required

Automated D-10 gate is green. Remaining items are UI-SPEC visual sign-off (not automatable per project testing rules):

1. Sticky identity strip stays visible while scrolling long Drawer body
2. Tab IA density — no redundant section titles competing with 匹配/响应/故障/试匹配

Persisted in `17-UAT.md`. Run `/gsd-verify-work 17` for walkthrough.

## Gaps Summary

**None** — prior D-10 create-mode delayMs timeout closed by 17-04.

---

_Verified: 2026-07-31T05:50:00Z_
_Verifier: orchestrator (inline; gsd-verifier agent unavailable in this runtime)_
