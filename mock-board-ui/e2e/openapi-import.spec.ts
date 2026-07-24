import { expect, test } from '@playwright/test'

/**
 * OAS-04 / D-22 OpenAPI import journey: paste → 解析预览 → 确认导入 → mock-plane GET.
 * Wave 0: test.skip until page + API land (12-07/12-08). Do not hardcode 8080 (D-22).
 */
const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

test.describe('OpenAPI import', () => {
  test.skip('paste → preview → import → mock-plane call', async ({ page, request }) => {
    await page.goto('/openapi')
    await page.getByRole('tab', { name: /粘贴/ }).click()
    // Prefer paste for CI stability (IMEX lesson)
    await page.getByRole('button', { name: /解析预览/ }).click()
    await page.getByRole('button', { name: /确认导入/ }).click()
    const res = await request.get(`${mockPlaneBase}/pets`)
    expect(res.ok()).toBeTruthy()
  })
})
