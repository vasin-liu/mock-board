async page => {
  const admin = '@ADMIN_BASE@'
  const journey = '@JOURNEY@'
  const suffix = '@SMOKE_SUFFIX@'
  const path = `/smoke-${journey}-${suffix}`

  const fillIfEmpty = async (label, value) => {
    const field = page.getByLabel(label)
    const current = await field.inputValue().catch(() => '')
    if (!current) {
      await field.fill(value)
    }
  }

  await page.goto(admin, { waitUntil: 'networkidle' })
  await page.getByRole('heading', { name: 'Mock 接口管理' }).waitFor({ timeout: 30_000 })
  await page.getByRole('button', { name: /新建接口/ }).click()
  const drawer = page.locator('.ant-drawer').filter({ hasText: '新建接口' })
  await drawer.waitFor({ state: 'visible', timeout: 15_000 })

  await drawer.getByLabel('路径').fill(path)
  await fillIfEmpty('Content-Type', 'application/json')

  if (journey === 'delay' || journey === 'overlay') {
    await drawer.getByRole('button', { name: '设置延迟 500 毫秒' }).click()
  }
  if (journey === 'error' || journey === 'overlay') {
    await drawer.getByRole('button', { name: '500', exact: true }).click()
  }

  const bodies = {
    delay: '{"smoke":"delay"}',
    error: '{"smoke":"error500"}',
    overlay: '{"smoke":"overlay"}',
  }
  await drawer.getByLabel('响应体').fill(bodies[journey] || bodies.delay)

  const statusField = drawer.getByLabel('状态码')
  if ((await statusField.inputValue()) === '') {
    await drawer.getByRole('button', { name: '200', exact: true }).click()
  }

  const saveResponse = page.waitForResponse(
    (res) => res.url().includes('/api/endpoints') && res.request().method() === 'POST',
    { timeout: 30_000 },
  )
  await drawer.getByRole('button', { name: /保\s*存/ }).click()
  const saved = await saveResponse
  if (saved.status() >= 300) {
    throw new Error(`save failed: HTTP ${saved.status()}`)
  }

  return JSON.stringify({ journey, path, body: bodies[journey] })
}
