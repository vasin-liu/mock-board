---
status: complete
phase: 18-try-match-dry-run
source: [18-VERIFICATION.md]
started: 2026-08-01T08:15:00Z
updated: 2026-08-03T08:15:00Z
---

## Current Test

[testing complete]

## Tests

### 1. Visual density of paste form in 试匹配 tab
expected: Sample editors + run CTA (and seed when editing) feel scannable in 试匹配; no Empty shell; density comparable to Matching tab
result: pass
prior_issue: "试匹配 header EXACT test=123 → 试匹配请求失败（NPE in HeaderMatcher + resolveBranchName）"
retest: "2026-08-03 — after null-safe EXACT + resolveBranchName fix; user confirmed pass"

## Summary

total: 1
passed: 1
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

- truth: "Try-match with sample header test=123 against a branch with exact header match test=123 succeeds (returns hit/miss attribution, no request failure toast)"
  status: resolved
  reason: "User reported: 新增分支设请求头 test=123 精确匹配，试匹配添加 header test=123 后运行报错「试匹配请求失败，请稍后重试」"
  severity: major
  test: 1
  root_cause: "Two NPEs on try-match hit path: (1) HeaderMatcher/QueryMatcher EXACT with null rule value; (2) TryMatchService.resolveBranchName used stream.map(name).findFirst() which NPEs via Optional.of when branch name is null (common for newly added unnamed branches with header rules)."
  artifacts:
    - path: "src/main/java/com/mockboard/engine/matching/HeaderMatcher.java"
      issue: "EXACT NPE when rule.value() is null — fixed"
    - path: "src/main/java/com/mockboard/engine/matching/QueryMatcher.java"
      issue: "EXACT NPE when rule.value() is null — fixed"
    - path: "src/main/java/com/mockboard/admin/TryMatchService.java"
      issue: "resolveBranchName NPE on null branch name; Map.copyOf null header values — fixed"
    - path: "mock-board-ui/src/components/MatchingRuleFields.tsx"
      issue: "buildHeaderRules/buildQueryRules emitted EXACT/REGEX with undefined value into draft — fixed"
  missing: []
  debug_session: ""
  resolved_at: "2026-08-03T08:15:00Z"
