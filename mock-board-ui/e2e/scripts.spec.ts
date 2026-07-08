import { expect, test } from '@playwright/test'
import {
  fillBranchResponse,
  fillEndpointShell,
  mockPlaneBase,
  openCreateDrawer,
  saveDrawer,
  setResponseBodyMode,
} from './helpers/endpoint'

test.describe('Phase 9 script E2E (DYN-03..DYN-07)', () => {
  test('@echo scriptEchoQuery — request.query.id in response', async ({ page, request }) => {
    const path = `/script-echo-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'script',
      body: 'return { status: 200, body: { id: request.query.id } };',
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const res = await request.get(`${mockPlaneBase}${path}?id=42`)
    expect(res.status()).toBe(200)
    const json = await res.json()
    expect(json.id).toBe('42')
  })

  test('@status scriptStatusOverride — return 201', async ({ page, request }) => {
    const path = `/script-status-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'script',
      body: "return { status: 201, body: 'created' };",
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(201)
    expect(await res.text()).toBe('created')
  })

  test('@blocked rejectsDangerousScriptOnSave — Java.type blocked', async ({ page }) => {
    const path = `/script-danger-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'script',
      body: "var rt = Java.type('java.lang.Runtime'); return { body: 'pwned' };",
    })
    const saveResponse = page.waitForResponse(
      (res) =>
        res.url().includes('/api/endpoints') &&
        res.request().method() === 'POST' &&
        res.status() === 400,
    )
    await drawer.getByRole('button', { name: /保\s*存/ }).click()
    const res = await saveResponse
    expect(res.status()).toBe(400)
    await expect(page.getByText('无法保存：存在脚本错误')).toBeVisible({ timeout: 10_000 })
  })

  test('@failure scriptRuntimeFailureInLogs — 500 and log diagnosis', async ({ page, request }) => {
    const path = `/script-fail-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'script',
      body: "throw new Error('boom');",
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const mockResponse = await request.get(`${mockPlaneBase}${path}`)
    expect(mockResponse.status()).toBe(500)
    const body = await mockResponse.json()
    expect(body.error).toBe('script execution failed')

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

    await expect(page.getByTestId('log-dynamic-render-failed-tag').first()).toBeVisible()
    await expect(page.getByTestId('log-render-failure-kind-script').first()).toBeVisible()

    await page.locator('.ant-table-row-expand-icon').first().click()
    await expect(page.getByTestId('log-render-failure-message')).toContainText('boom')
  })

  test('@preserve modeSwitchPreservesBody — static to script keeps text', async ({ page }) => {
    const preserveText = 'return { status: 200, body: { preserved: true } };'
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path: `/script-preserve-${Date.now()}` })
    await drawer.getByRole('textbox', { name: '响应体' }).fill(preserveText)
    await setResponseBodyMode(drawer, 'script')
    const editor = drawer.getByTestId('script-body-editor')
    await expect(editor.locator('.view-lines')).toContainText('preserved')
  })
})
