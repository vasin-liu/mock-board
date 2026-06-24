import { expect, test } from '@playwright/test'

const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

test.describe('Phase 3 matching E2E', () => {
  test('query condition matching', async ({ page, request }) => {
    const path = `/test-query-${Date.now()}`

    await page.goto('/')
    await page.getByRole('button', { name: /新建接口/ }).click()
    const drawer = page.locator('.ant-drawer').filter({ hasText: '新建接口' })
    await expect(drawer).toBeVisible()

    await drawer.getByLabel('路径').fill(path)
    await drawer.getByLabel('Content-Type').fill('application/json')
    await drawer.getByLabel('响应体').fill('{"matched":true}')

    await drawer.getByRole('tab', { name: 'Query' }).click()
    await drawer.getByRole('button', { name: /添加条件/ }).click()
    await drawer.getByLabel('参数名').fill('key')
    await drawer.getByLabel('值').fill('abc')

    const createResponse = page.waitForResponse(
      (res) => res.url().includes('/api/endpoints') && res.request().method() === 'POST',
    )
    await drawer.getByRole('button', { name: /^保存$/ }).click()
    expect((await createResponse).status()).toBe(201)

    const match = await request.get(`${mockPlaneBase}${path}?key=abc`)
    expect(match.status()).toBe(200)
    expect(await match.text()).toBe('{"matched":true}')

    const miss = await request.get(`${mockPlaneBase}${path}?key=xyz`)
    expect(miss.status()).not.toBe(200)
  })

  test('path parameter matching', async ({ page, request }) => {
    const path = `/users/{id}-e2e-${Date.now()}`

    await page.goto('/')
    await page.getByRole('button', { name: /新建接口/ }).click()
    const drawer = page.locator('.ant-drawer').filter({ hasText: '新建接口' })
    await drawer.getByLabel('路径').fill(path)
    await drawer.getByLabel('Content-Type').fill('application/json')
    await drawer.getByLabel('响应体').fill('{"user":true}')

    const createResponse = page.waitForResponse(
      (res) => res.url().includes('/api/endpoints') && res.request().method() === 'POST',
    )
    await drawer.getByRole('button', { name: /^保存$/ }).click()
    expect((await createResponse).status()).toBe(201)

    const id = '42'
    const normalizedPath = path.replace('{id}', id)
    const match = await request.get(`${mockPlaneBase}${normalizedPath}`)
    expect(match.status()).toBe(200)
    expect(await match.text()).toBe('{"user":true}')
  })

  test('global fallback settings', async ({ page, request }) => {
    await page.goto('/settings')
    await page.getByLabel('状态码').fill('503')
    await page.getByLabel('Content-Type').fill('application/json')
    await page.getByLabel('响应体').fill('{"down":true}')

    const saveResponse = page.waitForResponse(
      (res) => res.url().includes('/api/settings') && res.request().method() === 'PUT',
    )
    await page.getByRole('button', { name: '保存' }).click()
    expect((await saveResponse).status()).toBe(200)

    const miss = await request.get(`${mockPlaneBase}/unmatched-path-${Date.now()}`)
    expect(miss.status()).toBe(503)
    expect(await miss.text()).toBe('{"down":true}')
  })

  test('priority ordering', async ({ page, request }) => {
    const path = `/priority-test-${Date.now()}`

    async function createEndpoint(body: string, priority: number) {
      await page.goto('/')
      await page.getByRole('button', { name: /新建接口/ }).click()
      const drawer = page.locator('.ant-drawer').filter({ hasText: '新建接口' })
      await drawer.getByLabel('路径').fill(path)
      await drawer.getByLabel('Content-Type').fill('application/json')
      await drawer.getByLabel('响应体').fill(body)
      await drawer.getByRole('button', { name: '自定义数字' }).click()
      await drawer.getByLabel('精确优先级（1–99，越小越优先）').fill(String(priority))
      const createResponse = page.waitForResponse(
        (res) => res.url().includes('/api/endpoints') && res.request().method() === 'POST',
      )
      await drawer.getByRole('button', { name: /^保存$/ }).click()
      const confirm = page.getByRole('button', { name: '继续保存' })
      if (await confirm.isVisible().catch(() => false)) {
        await confirm.click()
      }
      expect((await createResponse).status()).toBe(201)
    }

    await createEndpoint('"low"', 9)
    await createEndpoint('"high"', 1)

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(200)
    expect(await res.text()).toBe('"high"')
  })
})
