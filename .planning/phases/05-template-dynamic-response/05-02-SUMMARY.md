---
phase: 05-template-dynamic-response
plan: 02
subsystem: api
tags: [datafaker, handlebars, timeout, problem-detail]
requires:
  - phase: 05-template-dynamic-response
    provides: 05-04 urlParam capture
provides:
  - Faker/time/uuid Handlebars helpers zh_CN
  - 1s render timeout on platform executor
  - branchId property on template validation 400 ProblemDetail
tech-stack:
  added: [datafaker 2.5.4]
  patterns: [faker provider whitelist, Future.get 1s render timeout]
key-files:
  created:
    - src/main/java/com/mockboard/engine/template/helper/FakerHelper.java
    - src/main/java/com/mockboard/engine/template/helper/TimeHelpers.java
  modified:
    - src/main/java/com/mockboard/engine/template/TemplateRenderService.java
    - src/main/java/com/mockboard/admin/GlobalExceptionHandler.java
    - src/main/java/com/mockboard/domain/MockConfig.java
requirements-completed: [DYN-02]
completed: 2026-06-29
---

# Plan 05-02 Summary

**Template branches generate fake data and timestamps; runtime hardened with whitelist, timeout, and branch-scoped admin errors.**

## Accomplishments

- `{{faker 'provider.method'}}` with zh_CN Datafaker whitelist (name, internet, phone, address, date, number, lorem, uuid)
- `{{now}}`, `{{date}}`, `{{uuid}}` UTC helpers
- Render executes on dedicated platform-thread pool with 1s `Future.get` timeout (D-39)
- `GlobalExceptionHandler` maps `branchId=` IllegalArgumentException to ProblemDetail `branchId` property
- OpenAPI `@Schema` documents `bodyMode` on `ResponseBranch`

## Tests

- `FakerHelperTest`, `TimeHelpersTest`, `TemplateRenderServiceTest#renderTimeout`
- `MockEndpointApiTest` invalid template/faker 400 with branchId
- `BranchDispatchIT` faker, time, live-reload, render-failure 500
