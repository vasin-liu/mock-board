import { expect, test } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

/**
 * OAS-04 / D-22 OpenAPI import journey: paste → 解析预览 → 确认导入 → mock-plane GET.
 * Prefer paste for CI stability (IMEX lesson). Do not hardcode 8080.
 */
const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'
const adminBase = process.env.PLAYWRIGHT_BASE_URL ?? 'http://127.0.0.1:18080'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const petstoreMini = fs.readFileSync(
  path.resolve(__dirname, '../../src/test/resources/openapi/petstore-mini.json'),
  'utf8',
)

/** Clear petstore-mini paths so import creates (not SKIP) and LIVE body is fixture. */
async function clearPetstoreConflicts(
  request: import('@playwright/test').APIRequestContext,
): Promise<void> {
  const list = await request.get(`${adminBase}/api/endpoints`)
  expect(list.ok(), await list.text()).toBeTruthy()
  const endpoints = (await list.json()) as Array<{ id: string; path: string }>
  for (const ep of endpoints) {
    if (ep.path === '/pets' || ep.path === '/pets/{id}') {
      const del = await request.delete(`${adminBase}/api/endpoints/${ep.id}`)
      expect(del.ok() || del.status() === 204, await del.text()).toBeTruthy()
    }
  }
}

test.describe('OpenAPI import', () => {
  test('paste → preview → import → mock-plane call', async ({ page, request }) => {
    await clearPetstoreConflicts(request)

    await page.goto('/openapi')
    await expect(page.getByRole('heading', { name: 'OpenAPI 导入' })).toBeVisible()

    await page.getByRole('tab', { name: /粘贴/ }).click()
    await page.getByRole('textbox', { name: 'OpenAPI 文档' }).fill(petstoreMini)

    await page.getByRole('button', { name: /解析预览/ }).click()
    await expect(page.getByText(/已选/)).toBeVisible({ timeout: 15_000 })

    const commit = page.getByRole('button', { name: /确认导入/ })
    await expect(commit).toBeEnabled()
    await commit.click()

    await expect(page.getByText('导入成功，配置已即时生效')).toBeVisible({ timeout: 15_000 })

    const res = await request.get(`${mockPlaneBase}/pets`)
    expect(res.status(), await res.text()).toBe(200)
    expect(res.headers()['content-type'] ?? '').toMatch(/application\/json/)
    const body = await res.text()
    expect(body).toContain('Fluffy')
    expect(body).toContain('pets')
  })
})
