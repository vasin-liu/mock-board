import { expect, test } from '@playwright/test'
import {
  addBranch,
  copyBranch,
  createSingleBranchEndpoint,
  deleteBranchInDrawer,
  editDrawer,
  fillBranchQueryRule,
  fillBranchResponse,
  fillEndpointShell,
  mockPlaneBase,
  openCreateDrawer,
  saveDrawer,
  selectBranch,
  setDefaultBranch,
  tableRow,
} from './helpers/endpoint'

const adminBase = process.env.VITE_API_PROXY ?? 'http://127.0.0.1:18080'

test.describe('Phase 4 multi-branch E2E (D-43)', () => {
  test.beforeAll(async ({ request }) => {
    await request.put(`${adminBase}/api/settings`, {
      data: {
        fallbackStatus: null,
        fallbackBody: null,
        fallbackContentType: null,
      },
    })
  })
  test('multi-branch — query branch vs default', async ({ page, request }) => {
    const path = `/branches-multi-${Date.now()}`

    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      body: '{"branch":"default"}',
      contentType: 'application/json',
    })

    await addBranch(drawer)
    await fillBranchResponse(drawer, {
      name: 'query-hit',
      body: '{"branch":"hit"}',
      contentType: 'application/json',
      statusCode: 201,
    })
    await fillBranchQueryRule(drawer, { param: 'key', value: 'hit' })
    await saveDrawer(drawer)

    const hit = await request.get(`${mockPlaneBase}${path}?key=hit`)
    expect(hit.status()).toBe(201)
    expect(await hit.text()).toBe('{"branch":"hit"}')

    const fallback = await request.get(`${mockPlaneBase}${path}`)
    expect(fallback.status()).toBe(200)
    expect(await fallback.text()).toBe('{"branch":"default"}')
  })

  test('edit branch — table edit updates mock plane immediately', async ({ page, request }) => {
    const path = `/branches-edit-${Date.now()}`
    const initialBody = '{"version":1}'
    const updatedBody = '{"version":2}'

    await page.goto('/')
    await createSingleBranchEndpoint(page, { path, body: initialBody })

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(path)
    await tableRow(page, path).getByRole('button', { name: '编辑接口' }).click()

    const drawer = editDrawer(page)
    await expect(drawer).toBeVisible()
    await fillBranchResponse(drawer, { body: updatedBody })
    await saveDrawer(drawer, { method: 'PUT' })

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(200)
    expect(await res.text()).toBe(updatedBody)
  })

  test('delete endpoint — confirm modal removes mock route', async ({ page, request }) => {
    const path = `/branches-delete-${Date.now()}`

    await page.goto('/')
    await createSingleBranchEndpoint(page, { path, body: '{"gone":false}' })

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(path)
    await tableRow(page, path).getByRole('button', { name: '删除接口' }).click()

    const confirm = page.locator('.ant-modal-confirm')
    await expect(confirm.locator('.ant-modal-confirm-title')).toHaveText('确认删除接口？')
    await confirm.getByRole('button', { name: /删\s*除/ }).click()
    await expect(page.getByText('接口已删除')).toBeVisible()

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(404)
    const body = (await res.json()) as { error?: string }
    expect(body.error).toBe('no mock matched')
  })

  test('disable endpoint — Switch toggles mock availability', async ({ page, request }) => {
    const path = `/branches-disable-${Date.now()}`

    await page.goto('/')
    await createSingleBranchEndpoint(page, { path, body: '{"active":true}' })

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(path)
    const toggle = tableRow(page, path).getByRole('switch', { name: '启用接口' })

    await toggle.click()
    await expect(page.getByText('接口已禁用')).toBeVisible()

    const disabled = await request.get(`${mockPlaneBase}${path}`)
    expect(disabled.status()).toBe(404)

    await toggle.click()
    await expect(page.getByText('接口已启用')).toBeVisible()

    const enabled = await request.get(`${mockPlaneBase}${path}`)
    expect(enabled.status()).toBe(200)
    expect(await enabled.text()).toBe('{"active":true}')
  })

  test('branch management — copy, default, delete in drawer', async ({ page }) => {
    const path = `/branches-mgmt-${Date.now()}`

    const drawer = await openCreateDrawer(page)
    await fillEndpointShell(drawer, { path })
    await fillBranchResponse(drawer, {
      name: 'alpha',
      body: '{"branch":"alpha"}',
      contentType: 'application/json',
    })

    await addBranch(drawer)
    await fillBranchResponse(drawer, {
      name: 'beta',
      body: '{"branch":"beta"}',
      contentType: 'application/json',
    })
    await fillBranchQueryRule(drawer, { param: 'tier', value: 'vip' })

    await copyBranch(drawer)
    await expect(drawer.getByRole('option', { name: /beta 副本/ })).toBeVisible()

    await selectBranch(drawer, 'beta')
    await setDefaultBranch(drawer)
    await expect(drawer.getByRole('option', { name: /beta .*默认/ })).toBeVisible()

    await selectBranch(drawer, /beta 副本/)
    await deleteBranchInDrawer(drawer)
    await expect(drawer.getByRole('option', { name: /beta 副本/ })).toHaveCount(0)

    await saveDrawer(drawer)
    await expect(page.getByText(/接口已创建/)).toBeVisible()
    await expect(tableRow(page, path).getByText('2 个分支')).toBeVisible()
  })

  test('list search — filters by branch display name', async ({ page }) => {
    const vipPath = `/search-vip-${Date.now()}`
    const otherPath = `/search-other-${Date.now()}`

    await page.goto('/')
    await createSingleBranchEndpoint(page, {
      path: vipPath,
      body: '{}',
    })
    const vipDrawer = editDrawer(page)
    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill(vipPath)
    await tableRow(page, vipPath).getByRole('button', { name: '编辑接口' }).click()
    await expect(vipDrawer).toBeVisible()
    await fillBranchResponse(vipDrawer, { name: 'vip-users', body: '{"tier":"vip"}' })
    await saveDrawer(vipDrawer, { method: 'PUT' })

    await createSingleBranchEndpoint(page, { path: otherPath, body: '{"tier":"std"}' })

    await page.getByPlaceholder('搜索方法、路径、描述或分支名').fill('vip-users')
    await expect(tableRow(page, vipPath)).toBeVisible()
    await expect(tableRow(page, otherPath)).toHaveCount(0)
  })
})
