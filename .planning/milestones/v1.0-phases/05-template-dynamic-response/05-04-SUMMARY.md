---
phase: 05-template-dynamic-response
plan: 04
subsystem: api
tags: [path-params, urlParam, routing]
requires:
  - phase: 05-template-dynamic-response
    provides: 05-01 template pipeline
provides:
  - PARAM path capture map on MatchResult
  - urlParam helper reads captured segments
tech-stack:
  patterns: [PathPattern.matchAndExtract, URL-decoded urlParams]
key-files:
  modified:
    - src/main/java/com/mockboard/engine/matching/PathMatcher.java
    - src/main/java/com/mockboard/engine/matching/MatchResult.java
    - src/main/java/com/mockboard/engine/routing/RoutingTable.java
requirements-completed: [DYN-01]
completed: 2026-06-29
---

# Plan 05-04 Summary

**PARAM routes expose captured path segments to templates via `{{urlParam 'name'}}`.**

## Accomplishments

- `PathMatcher.extractUrlParams` uses `PathPattern.matchAndExtract` with URL decoding
- `MatchResult` carries `urlParams`; `RoutingTable` populates on winning endpoint
- `MockDispatchFilter` passes captures into `TemplateContext`

## Tests

- `PathMatcherTest`, `RequestHelpersTest#urlParam_readsCaptureMap`, `BranchDispatchIT#templateUrlParamEcho`
