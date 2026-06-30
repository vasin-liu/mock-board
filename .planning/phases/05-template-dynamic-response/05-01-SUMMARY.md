---
phase: 05-template-dynamic-response
plan: 01
subsystem: api
tags: [handlebars, template, mock-engine]
requires:
  - phase: 04-multi-response-branches
    provides: multi-branch dispatch and ResponseBranch model
provides:
  - Handlebars template render pipeline with bodyMode static|template
  - Request helpers queryParam header body method path
  - Template compile validation on admin save
tech-stack:
  added: [handlebars 4.5.1, caffeine]
  patterns: [TemplateContextHolder empty root D-09, version-keyed compile cache]
key-files:
  created:
    - src/main/java/com/mockboard/engine/template/TemplateRenderService.java
    - src/main/java/com/mockboard/engine/template/MockboardHandlebars.java
    - src/main/java/com/mockboard/engine/template/helper/RequestHelpers.java
  modified:
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
requirements-completed: [DYN-01]
completed: 2026-06-29
---

# Plan 05-01 Summary

**Handlebars template pipeline wired into mock dispatch with request-variable helpers and save-time compile validation.**

## Accomplishments

- Added `bodyMode` (`static`|`template`) on `ResponseBranch` with backward-compatible default `static`
- `TemplateRenderService` compiles/caches templates; `MockDispatchFilter` renders template branches on mock plane
- Request helpers: `method`, `path`, `queryParam`, `header`, `body`, `urlParam` (urlParam completed in 05-04)
- `BranchConfigValidator` rejects block helpers/partials at save time with `branchId=` prefix for ProblemDetail mapping

## Tests

- `RequestHelpersTest`, `TemplateRenderServiceTest`, `BranchDispatchIT` template echo cases
