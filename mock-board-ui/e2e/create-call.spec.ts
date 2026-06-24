import { expect, test } from '@playwright/test'

const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

test.describe('create → call → assert (Phase 2 core loop)', () => {
  test('UI-created endpoint is immediately callable on mock.port', async ({ page, request }) => {
    const path = `/e2e-${Date.now()}`
    const body = '{"e2e":true}'

    await page.goto('/')

    await expect(page.getByRole('heading', { name: 'Mock 接口管理' })).toBeVisible()

    await page.getByRole('button', { name: /新建接口/ }).click()
    const drawer = page.locator('.ant-drawer').filter({ hasText: '新建接口' })
    await expect(drawer).toBeVisible()

    await drawer.getByLabel('路径').fill(path)
    await drawer.getByLabel('Content-Type').fill('application/json')
    await drawer.getByLabel('响应体').fill(body)

    // AntD Select may not register Form initialValues until interacted with in real browsers.
    await drawer.getByRole('combobox', { name: /方法/ }).click()
    await page.getByTitle('GET').click()

    const createResponse = page.waitForResponse(
      (res) => res.url().includes('/api/endpoints') && res.request().method() === 'POST',
    )
    await drawer.getByRole('button', { name: /^保存$/ }).click()

    const postRes = await createResponse
    expect(postRes.status(), `create failed: ${await postRes.text()}`).toBe(201)

    await expect(page.getByText(/接口已创建，已即时生效/)).toBeVisible({ timeout: 5_000 })
    await expect(drawer).not.toBeVisible()

    await page.getByPlaceholder('搜索方法或路径').fill(path)
    await expect(page.getByRole('cell', { name: path })).toBeVisible()

    const mockResponse = await request.get(`${mockPlaneBase}${path}`)
    expect(mockResponse.status()).toBe(200)
    expect(mockResponse.headers()['content-type']).toMatch(/application\/json/)
    expect(await mockResponse.text()).toBe(body)
  })
})
