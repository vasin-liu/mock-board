import { expect, test } from '@playwright/test'
import { openCreateDrawer, saveDrawer, selectMethod } from './helpers/endpoint'

const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

test.describe('create → call → assert (Phase 2 core loop)', () => {
  test('UI-created endpoint is immediately callable on mock.port', async ({ page, request }) => {
    const path = `/e2e-${Date.now()}`
    const body = '{"e2e":true}'

    const drawer = await openCreateDrawer(page)

    await drawer.getByLabel('路径').fill(path)
    await drawer.getByLabel('Content-Type').fill('application/json')
    await drawer.getByLabel('响应体').fill(body)
    await selectMethod(drawer, 'GET')

    const createResponse = page.waitForResponse(
      (res) => res.url().includes('/api/endpoints') && res.request().method() === 'POST',
    )
    await saveDrawer(drawer)

    const postRes = await createResponse
    expect(postRes.status(), `create failed: ${await postRes.text()}`).toBe(201)

    await expect(page.getByText(/接口已创建，已即时生效/)).toBeVisible({ timeout: 5_000 })
    await expect(drawer).not.toBeVisible()

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(path)
    await expect(page.getByRole('cell', { name: path })).toBeVisible()

    const mockResponse = await request.get(`${mockPlaneBase}${path}`)
    expect(mockResponse.status()).toBe(200)
    expect(mockResponse.headers()['content-type']).toMatch(/application\/json/)
    expect(await mockResponse.text()).toBe(body)
  })
})
