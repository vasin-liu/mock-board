import { expect, test } from '@playwright/test'

/**
 * SC-6 / D-17 / D-18 IMEX journey: export → clear (REPLACE empty) → import paste → mock-plane LIVE.
 * Prefer paste JSON for stability; ports from playwright.config / MOCK_PLANE_BASE_URL.
 */
const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'
const adminBase = process.env.PLAYWRIGHT_BASE_URL ?? 'http://127.0.0.1:18080'

const EMPTY_PACKAGE = {
  schemaVersion: 1,
  exportedAt: '2026-07-23T12:00:00Z',
  endpoints: [] as unknown[],
}

async function pastePreviewReplace(page: import('@playwright/test').Page, json: string) {
  await page.getByRole('tab', { name: '粘贴 JSON' }).click()
  await page.getByLabel('配置 JSON').fill(json)
  await page.getByRole('radio', { name: '全量替换' }).click()
  const importSettings = page.getByRole('checkbox', { name: '导入全局设置' })
  if (await importSettings.isChecked()) {
    await importSettings.click()
  }
  await page.getByRole('button', { name: '预览导入' }).click()
  await expect(page.getByRole('button', { name: '确认替换' })).toBeVisible({ timeout: 15_000 })
  await page.getByRole('button', { name: '确认替换' }).click()
  await page.getByLabel('确认词').fill('替换')
  // Uncheck backup download to avoid download side-effects in CI
  const backup = page.getByRole('checkbox', { name: '替换前下载当前配置备份' })
  if (await backup.isChecked()) {
    await backup.click()
  }
  await page.getByRole('dialog').getByRole('button', { name: '确认替换' }).click()
  await expect(page.getByText('导入成功，配置已即时生效')).toBeVisible({ timeout: 15_000 })
}

test.describe('config import/export migration', () => {
  test('export → clear → import → mock-plane call', async ({ page, request }) => {
    const path = `/imex-e2e-${Date.now()}`
    const body = '{"imexE2e":true}'

    // Seed endpoint then export (admin plane) — SC-6 export step
    const createRes = await request.post(`${adminBase}/api/endpoints`, {
      data: {
        method: 'GET',
        path,
        priority: 5,
        enabled: true,
        config: {
          description: 'imex e2e seed',
          responses: [
            {
              id: crypto.randomUUID(),
              name: 'OK',
              enabled: true,
              isDefault: true,
              statusCode: 200,
              contentType: 'application/json',
              bodyMode: 'static',
              body,
            },
          ],
        },
      },
    })
    expect(createRes.status(), await createRes.text()).toBe(201)
    const created = await createRes.json()
    const realId = created.endpoint?.id ?? created.id

    const exportRes = await request.post(`${adminBase}/api/import-export/export`, {
      data: {
        endpointIds: [realId],
        includeSettings: false,
        anonymize: false,
      },
    })
    expect(exportRes.status(), await exportRes.text()).toBe(200)
    const exported = await exportRes.json()
    expect(exported.schemaVersion).toBe(1)

    await page.goto('/migration')
    await expect(page.getByRole('heading', { name: '配置迁移' })).toBeVisible()

    // Clear via UI REPLACE empty
    await pastePreviewReplace(page, JSON.stringify(EMPTY_PACKAGE))

    // Reset form so we can import again
    await page.getByRole('button', { name: '重新选择文件' }).click()

    // Import exported package via paste REPLACE
    await pastePreviewReplace(page, JSON.stringify(exported))

    const mockResponse = await request.get(`${mockPlaneBase}${path}`)
    expect(mockResponse.status()).toBe(200)
    expect(mockResponse.headers()['content-type']).toMatch(/application\/json/)
    expect(await mockResponse.text()).toBe(body)
  })
})
