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

test.describe('Phase 5 template E2E (D-46..D-48)', () => {
  test('@query template query echo', async ({ page, request }) => {
    const path = `/tpl-query-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'template',
      body: `{"id":"{{queryParam 'id'}}"}`,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const res = await request.get(`${mockPlaneBase}${path}?id=42`)
    expect(res.status()).toBe(200)
    expect(await res.text()).toBe('{"id":"42"}')
  })

  test('@faker template faker name', async ({ page, request }) => {
    const path = `/tpl-faker-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'template',
      body: `{"name":"{{faker 'name.fullName'}}"}`,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(200)
    const text = await res.text()
    expect(text).not.toContain('{{faker')
    expect(text).toMatch(/"name":"[^"]+"/)
  })

  test('@urlParam template url param', async ({ page, request }) => {
    const suffix = Date.now()
    const path = `/tpl-users-${suffix}/{id}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'template',
      body: `{"userId":"{{urlParam 'id'}}"}`,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const res = await request.get(`${mockPlaneBase}/tpl-users-${suffix}/alice`)
    expect(res.status()).toBe(200)
    expect(await res.text()).toBe('{"userId":"alice"}')
  })

  test('@live edit template live reload', async ({ page, request }) => {
    const path = `/tpl-live-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'template',
      body: '{"msg":"v1"}',
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const first = await request.get(`${mockPlaneBase}${path}`)
    expect(await first.text()).toBe('{"msg":"v1"}')

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(path)
    await tableRow(page, path).getByRole('button', { name: '编辑接口' }).click()
    const edit = editDrawer(page)
    await fillBranchResponse(edit, {
      responseBodyMode: 'template',
      body: '{"msg":"v2"}',
    })
    await saveDrawer(edit, { method: 'PUT' })

    const second = await request.get(`${mockPlaneBase}${path}`)
    expect(await second.text()).toBe('{"msg":"v2"}')
  })

  test('@monaco template mode shows Monaco editor', async ({ page }) => {
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path: `/tpl-monaco-${Date.now()}` })
    await fillBranchResponse(drawer, { responseBodyMode: 'template', body: '{}' })
    await expect(drawer.getByTestId('template-body-editor')).toBeVisible()
  })

  test('@invalid invalid template blocks save', async ({ page }) => {
    const path = `/tpl-invalid-${Date.now()}`
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'template',
      body: '{{#if x}}y{{/if}}',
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
    await expect(page.getByText('无法保存：存在模板语法错误')).toBeVisible({ timeout: 10_000 })
    await expect(page.getByText('分支「分支 1」模板语法错误')).toBeVisible()
  })

  test('@static static body preserves mustache literals', async ({ page, request }) => {
    const path = `/tpl-static-${Date.now()}`
    const literal = '{"x":"{{not rendered}}"}'
    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      responseBodyMode: 'static',
      body: literal,
      contentType: 'application/json',
    })
    await saveDrawer(drawer)

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(200)
    expect(await res.text()).toBe(literal)
  })
})
