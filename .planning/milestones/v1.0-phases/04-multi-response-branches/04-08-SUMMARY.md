# Plan 04-08 Summary: EndpointTable + API client + Playwright D-43

**Status:** Complete  
**Wave:** 5

## Delivered

- **`EndpointTable.tsx`** — 分支数 column, enabled `Switch`, edit/delete actions, extended search (method/path/description/branch name)
- **`EndpointTable.test.tsx`** — 8 tests (branch count, toggle, delete confirm, branch-name search)
- **`endpoints.ts`** — `deleteEndpoint`/`patchEndpointEnabled` throw on failure; `ProblemDetail.code` typing
- **`App.tsx`** — edit drawer state, table callbacks wired to PATCH/DELETE + refetch
- **`e2e/helpers/endpoint.ts`** — shared create/save/branch helpers for `responses[]` model
- **`e2e/branches.spec.ts`** — D-43 four journeys (multi-branch, edit, delete, disable)
- **`e2e/matching.spec.ts`** — refactored to helpers; query miss expects default-branch fallback
- **`EndpointDrawer.tsx`** — `mergeResponses` + `currentResponses()` fix for multi-branch save payload (id/enabled/isDefault)
- **`SpaFallbackConfig.java`** — `/settings` SPA forward for Spring-served static UI
- **`playwright.config.ts`** — E2E via Spring Boot on 18080/18081 (run `npm run build` first)

## Verification

- `npx vitest run` — 23/23 GREEN
- `npx playwright test e2e/branches.spec.ts e2e/matching.spec.ts` — 8/8 GREEN
- `build.ps1 -q -DforkCount=1 test` — GREEN (clear `SERVER_PORT`/`MOCK_PORT` env if dev server was running)

## Notes

- Multi-branch drawer only mounts selected branch `Form.Item`s; save merges `responsesState` with form values to keep branch metadata.
- Query matching E2E now uses conditional branch + default fallback branch (Phase 4 model).
