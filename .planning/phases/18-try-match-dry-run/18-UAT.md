---
status: diagnosed
phase: 18-try-match-dry-run
source: [18-VERIFICATION.md]
started: 2026-08-01T08:15:00Z
updated: 2026-08-03T06:20:00Z
---

## Current Test

[testing complete]

## Tests

### 1. Visual density of paste form in 试匹配 tab
expected: Sample editors + run CTA (and seed when editing) feel scannable in 试匹配; no Empty shell; density comparable to Matching tab
result: issue
reported: "/imex-rt-82dcd889-7443-4811-95c1-8585fa9053bb 新增一个分支，并且设置为请求头 test=123 精确匹配，然后 试匹配 中添加header test=123，运行试匹配报错：试匹配请求失败，请稍后重试"
severity: major

## Summary

total: 1
passed: 0
issues: 1
pending: 0
skipped: 0
blocked: 0

## Gaps

- truth: "Try-match with sample header test=123 against a branch with exact header match test=123 succeeds (returns hit/miss attribution, no request failure toast)"
  status: failed
  reason: "User reported: 新增分支设请求头 test=123 精确匹配，试匹配添加 header test=123 后运行报错「试匹配请求失败，请稍后重试」"
  severity: major
  test: 1
  root_cause: "HeaderMatcher.EXACT called rule.value().equals(value) without null-check. Draft try-match can send headerRules with type=EXACT and value=null (getDraftConfig bypasses Form validate; JSON omits undefined). NPE → HTTP 500 → UI maps to「试匹配请求失败，请稍后重试」。Same pattern in QueryMatcher.EXACT; TryMatchService.lowercaseHeaders Map.copyOf also NPEs on null sample header values."
  artifacts:
    - path: "src/main/java/com/mockboard/engine/matching/HeaderMatcher.java"
      issue: "EXACT NPE when rule.value() is null"
    - path: "src/main/java/com/mockboard/engine/matching/QueryMatcher.java"
      issue: "EXACT NPE when rule.value() is null"
    - path: "src/main/java/com/mockboard/admin/TryMatchService.java"
      issue: "Map.copyOf rejects null header values"
    - path: "mock-board-ui/src/components/MatchingRuleFields.tsx"
      issue: "buildHeaderRules/buildQueryRules emitted EXACT/REGEX with undefined value into draft"
  missing:
    - "Null-safe EXACT match (treat null rule value as no-match)"
    - "Skip null sample header values before Map.copyOf"
    - "Filter incomplete EXACT/REGEX rows in buildHeaderRules/buildQueryRules"
  debug_session: ""
