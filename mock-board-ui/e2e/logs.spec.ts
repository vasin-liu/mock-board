import { expect, test, type Page } from '@playwright/test'
import { createSingleBranchEndpoint, mockPlaneBase } from './helpers/endpoint'

async function createGetEndpoint(page: Page, path: string, body: string) {
  await createSingleBranchEndpoint(page, {
    path,
    body,
    contentType: 'application/json',
  })
  await expect(page.getByText(/接口已创建/)).toBeVisible({ timeout: 10_000 })
}

test.describe('call logs journey (Phase 7)', () => {
  test('mock call → logs page → expand attribution', async ({ page, request }) => {
    const path = `/e2e-logs-${Date.now()}`
    const body = '{"logged":true}'

    await createGetEndpoint(page, path, body)

    const mockResponse = await request.get(`${mockPlaneBase}${path}`)
    expect(mockResponse.status()).toBe(200)

    await page.goto('/logs')
    await expect(page.getByRole('heading', { name: '调用日志' })).toBeVisible()

    await expect
      .poll(
        async () => {
          await page.getByRole('button', { name: '刷新' }).click()
          await page.waitForTimeout(300)
          return page.getByText(path).isVisible()
        },
        { timeout: 15_000, intervals: [500, 1000, 2000] },
      )
      .toBe(true)

    await expect(page.getByText('正常命中').first()).toBeVisible()
    await page.locator('.ant-table-row-expand-icon').first().click()
    await expect(page.getByText('接口匹配（Stage 1）')).toBeVisible()
    await expect(page.getByText('分支匹配（Stage 2）')).toBeVisible()
    await expect(page.getByText('计分说明')).toBeVisible()
  })

  test('endpoint list 查看日志 deep link prefills filter', async ({ page }) => {
    const path = `/e2e-logs-link-${Date.now()}`

    await createGetEndpoint(page, path, '{"ok":true}')

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(path)
    await expect(page.getByRole('cell', { name: path })).toBeVisible()

    await page.getByRole('link', { name: '查看此接口的调用日志' }).click()
    await expect(page).toHaveURL(/endpointId=/)
    await expect(page.getByRole('heading', { name: '调用日志' })).toBeVisible()
  })
})
