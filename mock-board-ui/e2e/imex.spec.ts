import { expect, test } from '@playwright/test'

/**
 * Wave 0 Nyquist stub — SC-6 / D-17 IMEX journey (export → clear → import → mock-plane call).
 * Skipped until 11-09 greens the full path. Do not hardcode admin/mock ports; use env / config.
 */
const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

test.describe('config import/export migration', () => {
  test.skip('export → clear → import → mock-plane call', async ({ page, request }) => {
    await page.goto('/migration')

    // 11-09: export package, REPLACE/clear, import fixture, then assert mock plane
    const path = `/imex-e2e-${Date.now()}`
    void path
    void request
    void mockPlaneBase
    expect(page.url()).toContain('migration')
  })
})
