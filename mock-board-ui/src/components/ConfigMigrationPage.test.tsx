/**
 * Wave 0 Nyquist stubs for ConfigMigrationPage (D-18 / UI-SPEC automated contract).
 * Skipped until 11-08 (confirm「替换」) and 11-09 (success summary, ProblemDetail Alert,
 * export-selected empty) unskip and implement assertions against the real page.
 */
import { describe, it } from 'vitest'

describe.skip('ConfigMigrationPage', () => {
  it('requires confirm word 替换 before REPLACE strategy submit (D-09)', () => {
    // 11-08: unskip — REPLACE confirm input must equal「替换」
  })

  it('renders Tabs for export and import flows', () => {
    // 11-08: unskip — Export / Import tabs present
  })

  it('exposes MERGE and REPLACE strategy radios', () => {
    // 11-08: unskip — strategy radios selectable
  })

  it('shows success summary with created/overwritten/skipped counts', () => {
    // 11-09: unskip — success summary after import
  })

  it('shows ProblemDetail Alert on validation failure', () => {
    // 11-09: unskip — ProblemDetail Alert for IMEX_VALIDATION
  })

  it('blocks export-selected when selection is empty', () => {
    // 11-09: unskip — export-selected empty guard
  })
})
