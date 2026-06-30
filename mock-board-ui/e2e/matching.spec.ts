import { expect, test } from '@playwright/test'
import { createSingleBranchEndpoint, mockPlaneBase } from './helpers/endpoint'

test.describe('Phase 3 matching E2E', () => {
  test('query condition matching', async ({ page, request }) => {
    const path = `/test-query-${Date.now()}`

    await createSingleBranchEndpoint(page, {
      path,
      body: '{"matched":true}',
      queryRules: { param: 'key', value: 'abc' },
    })

    const match = await request.get(`${mockPlaneBase}${path}?key=abc`)
    expect(match.status()).toBe(200)
    expect(await match.text()).toBe('{"matched":true}')

    const miss = await request.get(`${mockPlaneBase}${path}?key=xyz`)
    expect(miss.status()).toBe(200)
    expect(await miss.text()).toBe('{}')
  })

  test('path parameter matching', async ({ page, request }) => {
    const path = `/users/{id}-e2e-${Date.now()}`

    await createSingleBranchEndpoint(page, {
      path,
      body: '{"user":true}',
    })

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
    await page.getByRole('button', { name: /保\s*存/ }).click()
    expect((await saveResponse).status()).toBe(200)

    const miss = await request.get(`${mockPlaneBase}/unmatched-path-${Date.now()}`)
    expect(miss.status()).toBe(503)
    expect(await miss.text()).toBe('{"down":true}')
  })

  test('priority ordering', async ({ page, request }) => {
    const path = `/priority-test-${Date.now()}`

    await createSingleBranchEndpoint(page, { path, body: '"low"', priority: 9 })
    await createSingleBranchEndpoint(page, { path, body: '"high"', priority: 1 })

    const res = await request.get(`${mockPlaneBase}${path}`)
    expect(res.status()).toBe(200)
    expect(await res.text()).toBe('"high"')
  })
})
