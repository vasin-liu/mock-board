import { expect, test } from '@playwright/test'
import { openCreateDrawer, saveDrawer, selectMethod } from './helpers/endpoint'

const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

test.describe('call logs journey (Phase 7)', () => {
  test('mock call → logs page → expand attribution', async ({ page, request }) => {
    const path = `/e2e-logs-${Date.now()}`
    const body = '{"logged":true}'

    await page.goto('/')
    const drawer = await openCreateDrawer(page)
    await drawer.getByLabel('路径').fill(path)
    await drawer.getByLabel('Content-Type').fill('application/json')
    await drawer.getByLabel('响应体').fill(body)
    await selectMethod(drawer, 'GET')
    await saveDrawer(drawer)
    await expect(page.getByText(/接口已创建/)).toBeVisible({ timeout: 5_000 })

    const mockResponse = await request.get(`${mockPlaneBase}${path}`)
    expect(mockResponse.status()).toBe(200)

    await page.goto('/logs')
    await expect(page.getByRole('heading', { name: '调用日志' })).toBeVisible()

    await expect
      .poll(
        async () => {
          await page.getByRole('button', { name: '刷新' }).click()
          return page.getByText(path).isVisible()
        },
        { timeout: 10_000 },
      )
      .toBe(true)

    await expect(page.getByText('正常命中')).toBeVisible()
    await expect(page.getByText('200')).toBeVisible()

    await page.locator('.ant-table-row-expand-icon').first().click()
    await expect(page.getByText('接口匹配（Stage 1）')).toBeVisible()
    await expect(page.getByText('分支匹配（Stage 2）')).toBeVisible()
    await expect(page.getByText('计分说明')).toBeVisible()
  })

  test('endpoint list 查看日志 deep link prefills filter', async ({ page }) => {
    await page.goto('/')
    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill('/users')
    const logLink = page.getByRole('link', { name: '查看此接口的调用日志' }).first()
    await logLink.click()
    await expect(page).toHaveURL(/endpointId=/)
    await expect(page.getByRole('heading', { name: '调用日志' })).toBeVisible()
  })
})
