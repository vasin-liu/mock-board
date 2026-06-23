# Conventions

## Automated testing (mandatory)

**All new features and UI behavior must ship with automated tests in the same change.** Do not defer tests to a follow-up unless the work is purely visual.

### Default coverage by layer

| Layer | Tool | What to test |
|-------|------|----------------|
| Backend logic / API | JUnit Jupiter + `MockMvc` / `RestClient` | Service rules, validation, HTTP status/body, persistence side effects |
| Backend integration | `*IT.java` (failsafe) | Dual-port dispatch, live reload, DB + registry wiring |
| Frontend components | Vitest + React Testing Library | Forms, tables, error/success messages, user interactions |
| End-to-end flows | Playwright | Create → save → call mock endpoint; critical admin journeys |

### Exceptions (manual / visual only)

Automated tests are **not required** when the sole acceptance criterion is **visual style or layout** (spacing, colors, typography, animation polish). Those may use UI-SPEC checkpoints or human sign-off.

Even then, underlying **behavior** (clicks, API calls, state changes) must still be covered by unit or E2E tests.

### Definition of done

A feature or UI change is not complete until:

1. Automated tests exist and pass locally (`mvn test` / `mvn verify` for backend; `npm test` / `npm run test:e2e` for frontend as appropriate).
2. Tests assert the behavior the user cares about—not implementation trivia.
3. Regressions (e.g. double-submit, duplicate toasts) get a targeted test when fixed.
