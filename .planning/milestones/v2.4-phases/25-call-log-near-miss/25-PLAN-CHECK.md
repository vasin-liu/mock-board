# Phase 25 — Plan Check

**Checked:** 2026-08-12  
**Phase:** `25-call-log-near-miss`  
**Plans:** `25-01` … `25-05` (5)  
**Sources:** CONTEXT D-01…D-13, RESEARCH, UI-SPEC, VALIDATION, REQUIREMENTS (LOGN-01/02/03), ROADMAP Phase 25, gsd-plan-checker dimensions  
**Verdict:** **PASSED** (0 blockers; 2 warnings hygiene; 1 info)

---

## Checklist (user gate)

| # | Check | Result |
|---|-------|--------|
| 1 | Every CONTEXT decision D-01…D-13 in some plan task (or explicit defer) | **PASS** |
| 2 | LOGN-01, LOGN-02, LOGN-03 each appear in plan frontmatter | **PASS** |
| 3 | Tasks have `read_first` + `acceptance_criteria` + concrete actions | **PASS** |
| 4 | `must_haves` / artifacts / `<verification>` present | **PASS** |
| 5 | Never BranchSelector winner; never persist near-miss; zero new deps | **PASS** |
| 6 | Nyquist: VALIDATION maps tasks; automated tests for UI behavior | **PASS** |
| 7 | UI-SPEC surfaces covered by plans | **PASS** |
| 8 | Waves sensible; wiring extract → reconstruct → API → CallLogs → freeze | **PASS** |

---

## Dimension results (gsd-plan-checker)

| Dim | Name | Result | Notes |
|-----|------|--------|-------|
| 1 | Requirement coverage | **PASS** | LOGN-01 → 01, 04; LOGN-02 → 02, 03, 04, 05; LOGN-03 → 03, 04 |
| 2 | Task completeness | **PASS** | All 10 tasks: files + concrete action + `read_first` + `<verify><automated>` + `acceptance_criteria` |
| 3 | Dependency correctness | **PASS*** | Acyclic: 02→03; {01,03}→04; 03→05. Intra-wave 03→02 documented in ROADMAP (*info below) |
| 4 | Key links planned | **PASS** | Shared section↔CallLogs; reconstructor↔MatchRequest; analyze-only↔warnings→Alert |
| 5 | Scope sanity | **PASS** | 2 tasks/plan; ≤5 files/plan; deferred LOGN-F01 / NEAR-F01 excluded |
| 6 | Verification derivation | **PASS** | must_haves truths/artifacts/key_links/prohibitions + plan-level `<verification>` on all five |
| 7 | Context compliance | **PASS** | D-01…D-13 mapped; BranchSelector / Flyway / MockDispatchFilter / mime4j / ranking libs frozen |
| 7b | Scope reduction | **PASS** | No silent shrink; config-drift note is CONTEXT-allowed discretion (UI-SPEC + 04) |
| 7c | Architectural tier | **PASS** | Ranking SoT stays BE (`NearMissDiagnostics`); FE presentation + Alert only; admin plane only |
| 8 | Nyquist compliance | **PASS** | VALIDATION.md maps all task IDs; `nyquist_compliant: true`; no watch flags |
| 9 | Cross-plan data contracts | **PASS** | `NearMissCandidate[]` + server `warnings: string[]`; GET `/api/logs/{id}/near-miss`; testids `log-near-misses` / `log-near-miss-honesty` |
| 10 | CLAUDE.md / stack | **PASS** | JDK21/Boot4, Vitest+JUnit, zero new Maven/npm deps, no WireMock embed, no BranchSelector fork |
| 11 | Research resolution | **PASS*** | Q1–Q3,Q5 RESOLVED in RESEARCH; Q4 planned→locked in UI-SPEC/04 (*hygiene warning) |
| 12 | Pattern compliance | **PASS** | Plans `@` / read_first PATTERNS.md + UI-SPEC; TryMatchService / Phase 20 Alert analogs cited |

\*See Warnings / Info below.

---

## CONTEXT decision coverage (D-01…D-13)

| ID | Decision (abbrev) | Plan / task coverage |
|----|-------------------|----------------------|
| D-01 | Extract shared `NearMissSection`; both surfaces import | 01-T1/T2 extract+import; 04-T1 CallLogs import |
| D-02 | Title / hide distance / server summaries; `log-near-misses` testid | 01-T1 props+Vitest; 04-T1 `data-testid="log-near-misses"` |
| D-03 | Shared Vitest owns isomorphic; TryMatch smoke; CallLogs expand | 01-T1/T2; 04-T2 |
| D-04 | Lazy on expand; no Flyway / no persist | 03-T1/T2 no save; 04-T1 always fetch; 05-T1 NoPersist |
| D-05 | Admin diagnose-from-log; same `nearMisses[]`; no FE ranking | 03-T1 GET + service; 04-T1 `getLogNearMiss` |
| D-06 | Never BranchSelector winner; never mock hot path | 03 prohibitions+T2; 05-T1/T2 freeze |
| D-07 | Reuse K=`mock.try-match.near-miss-limit` (5) | 03-T1 `@Value`; 03-T2 K-cap |
| D-08 | Multipart summary → `MultipartPartView`; never string CONTAINS | 02-T1/T2; 03-T2 multipart proof |
| D-09 | Method/path/Q/H from row+snapshot; absent → best-effort + honesty | 03-T1 MatchRequest build |
| D-10 | Chinese Alert: absent / truncated / multipart-opaque | 03-T1 `warnings[]`; 04-T1/T2 Alert triad |
| D-11 | Alert ≠ complete diagnosis; empty+Alert valid | 04 must_haves + T2 empty rules |
| D-12 | Thin wire: server `warnings[]` (Option A) | 03-T1 LogNearMissResponse; 04 render-only |
| D-13 | Vitest+BE proofs; try-match regression; zero new deps | 01–05; pom/package untouched; 05-T2 suite |

**Deferred (CONTEXT):** Persist near-miss (LOGN-F01); mock 404 near-miss (NEAR-F01); historical config versioning; FILENAME_CONTAINS; mime4j / binary equality — correctly out of plan scope.

---

## Requirement frontmatter

| Req | Plans claiming it | Covering work |
|-----|-------------------|---------------|
| LOGN-01 | 01, 04 | Shared extract + CallLogs isomorphic mount |
| LOGN-02 | 02, 03, 04, 05 | Reconstruct → diagnose → lazy expand → no-persist/BranchSelector freeze |
| LOGN-03 | 03, 04 | Server honesty `warnings[]` + CallLogs Alert matrix |

---

## Wave / dependency graph

```text
Wave 1: 01 (extract NearMissSection)
Wave 2: 02 ──► 03 (intra-wave depends_on 02)
        (02 may start ∥ after/with wave 1 — ROADMAP)
Wave 3: 04 (depends 01, 03)
Wave 4: 05 (depends 03 — closing BranchSelector / no-persist gate)
```

- Never BranchSelector winner / never persist / never MockDispatchFilter diagnose / zero new deps — enforced in must_haves + prohibitions across 01–05.
- Same-file conflicts only across waves (`TryMatchPanel` 01 only; CallLogs 04 only; diagnose service 03 then 05 tests).

---

## Nyquist / VALIDATION

| Task | Automated verify | UI behavior? |
|------|------------------|--------------|
| 01-T1 | `npm test -- NearMissSection` | shared section chrome |
| 01-T2 | `NearMissSection` + `TryMatchPanel` | try-match smoke after extract |
| 02-T1/T2 | `SnapshotBodyReconstructorTest` | — |
| 03-T1/T2 | `RequestLogNearMissServiceTest` (+ reconstructor) | — (honesty strings server) |
| 04-T1 | `CallLogsPage` + `NearMissSection` | expand diagnose + Alert + section |
| 04-T2 | `CallLogsPage` + section + TryMatchPanel | honesty triad + empty rules |
| 05-T1 | `RequestLogNearMissNoPersistTest` | — |
| 05-T2 | BranchSelector + TryMatch + diagnose suite | — |

VALIDATION.md maps all task IDs; `nyquist_compliant: true`; Wave 0 gaps assigned to plans 01–05; framework install: none.

---

## UI-SPEC surface coverage

| Surface | Plan |
|---------|------|
| Shared `NearMissSection` + `data-testid` prop / default `try-match-near-misses` | 01 |
| Title「接近命中的分支」; hide distance; empty omit | 01 |
| CallLogs expand: always `getLogNearMiss`; loading/error copy | 04 |
| Honesty Alert `log-near-miss-honesty` / message「接近命中诊断不完整」 | 04 |
| Config-drift secondary `log-near-miss-config-drift` | 04 |
| Near-miss root `log-near-misses` when list visible | 04 |
| Empty+warnings → Alert alone; empty+no warnings → silent omit | 04 |
| Continuity (table/drawer chrome frozen; no persist claim; no client rank) | 04 prohibitions |

Manual-only Alert placement/spacing correctly left in VALIDATION (style not automated).

---

## RESEARCH Open Questions

| # | Status in RESEARCH | Plan lock |
|---|--------------------|-----------|
| 1 GET vs POST | RESOLVED → GET | 03 |
| 2 `warnings[]` vs honesty flags | RESOLVED → server `warnings[]` | 03 + UI-SPEC |
| 3 Client evaluate-as-diagnose | RESOLVED → no | 03/04 |
| 4 Config-drift UX depth | Still labeled **OPEN (planner)** in RESEARCH | **Locked in UI-SPEC + 04** (secondary note) |
| 5 File-part aggression | RESOLVED → filename + opaque honesty | 02 |

---

## Issues

### Blockers

None.

### Warnings (should fix — non-blocking)

```yaml
issues:
  - dimension: research_resolution
    severity: warning
    finding: "RESEARCH.md Open Question 4 still marked OPEN (planner) though 25-UI-SPEC.md and 25-04-PLAN.md lock the config-drift secondary note."
    affected_field: "25-RESEARCH.md ## Open Questions #4"
    suggested_fix: "Mark Q4 RESOLVED: one secondary Chinese note under Alert/section when diagnose OK (UI-SPEC copy); docs-only rejected."

  - dimension: task_completeness
    severity: warning
    finding: "Plan 02-T1 and 03-T1 <verify> run test classes created only in Task 2 of the same plan; T1 alone cannot go green until T2 lands."
    affected_field: "25-02-PLAN.md T1 verify; 25-03-PLAN.md T1 verify"
    suggested_fix: "Optional: stub empty test class in T1, or move verify for T1 to compile-only / defer full surefire to T2 (executor runs tasks sequentially — acceptable as-is)."
```

### Info

```yaml
  - dimension: dependency_correctness
    severity: info
    finding: "Plan 03 is wave 2 but depends_on plan 02 (also wave 2). Plan 02 has depends_on: [] with wave: 2 (ROADMAP: parallel with wave 1 completion). Executor must honor depends_on, not only wave."
    affected_field: "25-02/03-PLAN.md wave / depends_on"
    suggested_fix: "Optional: bump 03 to wave 3 for strict wave=max(deps)+1, or leave as-is with ROADMAP note (same pattern as Phase 24)."
```

---

## Fix list (if revising before execute)

1. **Optional hygiene:** Update `25-RESEARCH.md` Q4 to `RESOLVED` citing UI-SPEC / plan-04 config-drift note.
2. **Optional:** Align plan-03 `wave:` with `depends_on: [02]` (wave 3) if wave-parallel runners ignore `depends_on`.
3. **Optional:** Soften 02-T1/03-T1 verify until T2 creates the test class.

No mandatory plan rewrites required for execution.

---

## Coverage summary

| Requirement | Plans | Status |
|-------------|-------|--------|
| LOGN-01 | 01, 04 | Covered |
| LOGN-02 | 02, 03, 04, 05 | Covered |
| LOGN-03 | 03, 04 | Covered |

| Plan | Tasks | Wave | depends_on | Status |
|------|-------|------|------------|--------|
| 01 | 2 | 1 | [] | Valid |
| 02 | 2 | 2 | [] | Valid (wave>1 without hard dep — ROADMAP) |
| 03 | 2 | 2 | [02] | Valid (intra-wave dep) |
| 04 | 2 | 3 | [01, 03] | Valid |
| 05 | 2 | 4 | [03] | Valid |

**Plans verified. Ready for `/gsd-execute-phase 25`.**
