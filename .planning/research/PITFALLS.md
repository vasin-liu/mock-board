# Pitfalls Research

**Domain:** mock-board v2.4 — adding multipart matching + log near-miss
**Researched:** 2026-08-08
**Confidence:** HIGH

## Critical Pitfalls

### Pitfall 1: Silent multipart soft-miss (status quo trap)

**What goes wrong:**
`RequestBodyReader` returns `null` for `multipart/*`, so body rules never see parts. Users configure CONTAINS/JSON_* that never match uploads; debugging looks like “matcher broken.”

**Why it happens:**
Historical skip to avoid unbounded binary bodies; F04 must replace skip with capped parse — not leave `null` as success path.

**How to avoid:**
Explicit multipart parse path; tests that multipart request with field rule hits; mismatched Content-Type produces clear diagnose text.

**Warning signs:**
ITs still pass with `bodySnapshot == null` treated as “no body rule required.”

**Phase to address:**
Phase 23 (engine)

---

### Pitfall 2: Unbounded part / file buffering (DoS)

**What goes wrong:**
`getParts()` or full binary buffering loads multi-hundred-MB uploads into heap on a shared mock server.

**Why it happens:**
Upload APIs encourage large files; “match file content” feature requests pull implementers toward reading all bytes.

**How to avoid:**
Hard caps: max parts, max part bytes, max total; file parts match on **presence/filename** by default; never require full binary equality in v2.4; align with existing body maxBytes policy.

**Warning signs:**
No config knobs; tests only use tiny fixtures.

**Phase to address:**
Phase 23 (engine) — enforce in reader

---

### Pitfall 3: Double-consume request stream

**What goes wrong:**
Reader reads InputStream for raw bytes **and** calls `getParts()`, or filter reads twice → empty parts / IOException → false misses.

**Why it happens:**
Today’s path is stream-based; servlet multipart uses container parsing.

**How to avoid:**
Single ownership: if multipart Content-Type, only Parts path; never dual-read. Document try-match synthetic body construction separately from servlet requests.

**Warning signs:**
Flaky multipart ITs; “parts empty” only under Tomcat.

**Phase to address:**
Phase 23

---

### Pitfall 4: Feeding near-miss into BranchSelector / mock 404

**What goes wrong:**
Someone “helps” dispatch by using distance ranking for winners, or embeds near-miss in public 404 bodies (NEAR-F01 creep).

**Why it happens:**
WireMock near-miss APIs blur diagnostic vs selection; product pressure for “smarter matching.”

**How to avoid:**
Keep `NearMissDiagnostics` admin-only; code review gate + tests that selector ignores diagnose; F08-LOG only on CallLogs expand.

**Warning signs:**
Imports of NearMissDiagnostics from MockDispatchFilter / BranchSelector.

**Phase to address:**
All phases; especially Phase 25

---

### Pitfall 5: Log near-miss without snapshot honesty

**What goes wrong:**
UI shows empty or misleading near-miss for multipart/truncated logs; users trust it as ground truth.

**Why it happens:**
Snapshot default off; multipart may not serialize cleanly into truncated text body.

**How to avoid:**
Reuse Phase 20 honesty Alerts; if snapshot missing/truncated/multipart-opaque, show explicit Chinese warning and still return best-effort Q/H near-miss.

**Warning signs:**
Silent empty `nearMisses: []` with no explanation on expand.

**Phase to address:**
Phase 25 (and snapshot tweaks in 23 if needed)

---

### Pitfall 6: IMEX / older runtime silent drop

**What goes wrong:**
New multipart BodyMatchType exported to older server → rule dropped → config lies.

**Why it happens:**
Additive schemaVersion 1 requires fail-loud unknown types (established COMPAT-01).

**How to avoid:**
Round-trip tests; import validation rejects unknown type with ProblemDetail.

**Warning signs:**
Import succeeds but bodyRule nullified.

**Phase to address:**
Phase 23–24

---

### Pitfall 7: Divergent NearMiss UI copy

**What goes wrong:**
CallLogs reimplements list markup; panel gets a fix, logs drift → “isomorphic” goal fails.

**Why it happens:**
Copy-paste faster than extract.

**How to avoid:**
Extract `NearMissSection` first in Phase 25 (or end of 24); shared Vitest cases.

**Warning signs:**
Two components with duplicated failedQuery/Header/Body lists.

**Phase to address:**
Phase 25

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| CONTAINS on raw multipart text | Ship “something” fast | Boundary noise; unstable | Never for F04 MVP |
| Persist nearMiss JSON on log | Fast expand | Stale rank; DB growth | Not in v2.4 |
| Match full file bytes | Demo wow | DoS + flaky fixtures | Future with strict caps only |

## Integration Pitfalls

| Pitfall | When It Hits | Prevention | Detection |
|---------|--------------|------------|-----------|
| Try-match paste can’t express multipart | Phase 24 UX | Field builder or documented limitation + fixture upload | Manual + Playwright |
| Live send works, evaluate doesn’t (or reverse) | Dual path parse drift | Shared normalization helper | Parity IT |
| Snapshot redact drops needed part names | Log diagnose weak | Redact values not names; document | Snapshot unit tests |

## Sources

- `RequestBodyReader` multipart early-return
- v2.3 PITFALLS/SUMMARY: BranchSelector freeze; snapshot honesty; no persist near-miss
- WireMock issues around multipart “not present” / environment parse differences
