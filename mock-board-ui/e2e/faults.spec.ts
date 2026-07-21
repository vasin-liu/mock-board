import { expect, test } from '@playwright/test'
import {
  editDrawer,
  fillBranchResponse,
  fillEndpointShell,
  mockPlaneBase,
  openCreateDrawer,
  saveDrawer,
  tableRow,
} from './helpers/endpoint'

test.describe('Phase 6 fault injection E2E (D-40)', () => {
  test('@delay configure delay and assert response timing + body', async ({ page, request }) => {
    const path = `/fault-delay-${Date.now()}`
    const body = '{"delayed":true}'
    const delayMs = 500

    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      delayMs,
      body,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const start = Date.now()
    const res = await request.get(`${mockPlaneBase}${path}`)
    const elapsed = Date.now() - start

    expect(res.status()).toBe(200)
    expect(await res.text()).toBe(body)
    expect(elapsed).toBeGreaterThanOrEqual(350)
  })

  test('@error configure status 500 with custom body', async ({ page, request }) => {
    const path = `/fault-500-${Date.now()}`
    const body = '{"error":"injected"}'

    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      statusCode: 500,
      body,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(500)
    expect(await res.text()).toBe(body)
  })

  test('@overlay delay + status 500 waits then returns configured payload', async ({
    page,
    request,
  }) => {
    const path = `/fault-overlay-${Date.now()}`
    const body = '{"fault":"delay-plus-500"}'
    const delayMs = 500

    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      delayMs,
      statusCode: 500,
      body,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const start = Date.now()
    const res = await request.get(`${mockPlaneBase}${path}`)
    const elapsed = Date.now() - start

    expect(res.status()).toBe(500)
    expect(await res.text()).toBe(body)
    expect(elapsed).toBeGreaterThanOrEqual(350)
  })

  test('@echo reopen edit drawer echoes delayMs', async ({ page, request }) => {
    const path = `/fault-echo-${Date.now()}`
    const delayMs = 1000
    const body = '{"echo":true}'

    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      delayMs,
      body,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const probe = await request.get(`${mockPlaneBase}${path}`)
    expect(probe.status()).toBe(200)

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(path)
    await tableRow(page, path).getByRole('button', { name: '编辑接口' }).click()
    const edit = editDrawer(page)

    await expect(edit.getByRole('spinbutton', { name: '响应延迟毫秒' })).toHaveValue(String(delayMs))
    await expect(edit.getByText(`延迟 ${delayMs}ms`)).toBeVisible()
  })

  test('@extended configure gateway timeout and assert mock-plane 504', async ({
    page,
    request,
  }) => {
    const path = `/fault-gateway-${Date.now()}`
    const delayMs = 500

    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      faultMode: 'timeout',
      timeoutStyle: 'gateway',
      delayMs,
      // Branch status/body remain editable but must not be written (D-03 / Alert)
      statusCode: 200,
      body: '{"shouldNotAppear":true}',
      contentType: 'application/json',
    })
    await expect(drawer.getByText(/等待「响应延迟」后返回 HTTP 504/)).toBeVisible()
    await saveDrawer(drawer)

    const start = Date.now()
    const res = await request.get(`${mockPlaneBase}${path}`)
    const elapsed = Date.now() - start

    expect(res.status()).toBe(504)
    expect(await res.text()).toContain('gateway timeout')
    expect(elapsed).toBeGreaterThanOrEqual(350)
  })
})
