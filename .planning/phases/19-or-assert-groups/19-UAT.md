---
status: complete
phase: 19-or-assert-groups
source:
  - 19-01-SUMMARY.md
  - 19-02-SUMMARY.md
  - 19-03-SUMMARY.md
  - 19-04-SUMMARY.md
  - 19-05-SUMMARY.md
started: 2026-08-04T00:49:00Z
updated: 2026-08-04T01:49:00Z
---

## Current Test

[testing complete]

## Tests

### 1. Try-match / call-log shows server OR body attribution (||)
expected: 试匹配结果和/或调用日志详情中的 body 归因（matchedBodyRule）在组间用 " || "、组内用 " && "；界面没有另造一套与服务器矛盾的归因文案
result: pass
coverage_id: D3
requirement: OR-04

### 2. 保存校验失败时 assertGroups 路径错误高亮
expected: 嵌套断言校验失败时，抽屉将错误标在对应组/行，或清晰展示 assertGroups[g][i].… 指针（Plan 04 延后为人工 UI-SPEC 签收）
result: pass
coverage_id: D4
requirement: OR-03

### 3. BodyRule exposes additive assertGroups wire field
expected: BodyRule exposes additive assertGroups wire field without schemaVersion bump
result: pass
source: automated
coverage_id: D1
requirement: OR-01

### 4. BodyMatcher OR-of-AND with groups-win
expected: BodyMatcher evaluates OR across groups, AND within group, groups-win over flat asserts
result: pass
source: automated
coverage_id: D2
requirement: OR-01

### 5. Live mock dispatch OR second-group hit
expected: Live mock plane dispatch hits branch when second OR group matches (HTTP 200, not 500)
result: pass
source: automated
coverage_id: D3
requirement: OR-01

### 6. BranchConfigValidator groups-win and caps
expected: BranchConfigValidator enforces groups-win, 8 group cap, 32 total row cap, empty inner group reject
result: pass
source: automated
coverage_id: D1
requirement: OR-02

### 7. ProblemDetail nested assertGroups pointers
expected: ProblemDetail errors[].path uses assertGroups[g][i].field nested pointers (D-05)
result: pass
source: automated
coverage_id: D2
requirement: OR-02

### 8. AttributionBuilder || group summaries
expected: summarizeBodyRule joins assertGroups with || between groups and && within group (D-08 golden)
result: pass
source: automated
coverage_id: D1
requirement: OR-04

### 9. Flat asserts and Q/H summaries unchanged
expected: Flat asserts[] summary byte-stable; Q/H summarize methods untouched (D-09)
result: pass
source: automated
coverage_id: D2
requirement: OR-04

### 10. Nested assert-group editor add/remove
expected: Nested assert-group editor with add/remove groups and rows (D-10)
result: pass
source: automated
coverage_id: D1
requirement: OR-03

### 11. D-03 save policy single vs multi group
expected: D-03 save policy — single group flat asserts; multi-group assertGroups only
result: pass
source: automated
coverage_id: D2
requirement: OR-03

### 12. Help/summaries 组内且、组间或
expected: Help/summaries 组内且、组间或 copy; Q/H help unchanged (D-11/D-12)
result: pass
source: automated
coverage_id: D3
requirement: OR-03

### 13. Jackson assertGroups serde round-trip
expected: Jackson round-trips assertGroups multi-group D-01 wire shape on schemaVersion 1
result: pass
source: automated
coverage_id: D1
requirement: OR-05

### 14. IMEX export→import preserves assertGroups + live OR
expected: IMEX export→import preserves assertGroups and live OR dispatch hits second group
result: pass
source: automated
coverage_id: D2
requirement: OR-05

### 15. Empty inner group fails import fail-loud
expected: Malformed assertGroups (empty inner group) fails import with IMEX_VALIDATION
result: pass
source: automated
coverage_id: D3
requirement: OR-05

### 16. imex-compatibility.md assertGroups operator contract
expected: docs/imex-compatibility.md documents assertGroups additive field, fail-loud contract, pre-OR silent strip hazard, OpenAPI non-emission
result: pass
source: automated
coverage_id: D4
requirement: OR-05

## Summary

total: 16
passed: 16
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

[none]
