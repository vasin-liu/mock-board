import { expect, type Locator, type Page } from '@playwright/test'
import type {
  FaultMode,
  MalformedPreset,
  ResponseBodyMode,
  ResponseBranch,
  TimeoutStyle,
} from '../../src/api/endpoints'

const FAULT_MODE_LABEL: Record<FaultMode | 'none', string> = {
  none: '无',
  timeout: '超时',
  connection_reset: '连接重置',
  malformed: '畸形',
}

const TIMEOUT_STYLE_LABEL: Record<TimeoutStyle, string> = {
  close: '断连',
  gateway: '网关 504',
}

const MALFORMED_PRESET_LABEL: Record<MalformedPreset, string> = {
  truncated_body: '截断 Body',
  wrong_content_length: '错误 Content-Length',
  invalid_json: '无效 JSON',
}

export const mockPlaneBase = process.env.MOCK_PLANE_BASE_URL ?? 'http://127.0.0.1:18081'

export function defaultBranch(overrides: Partial<ResponseBranch> = {}): ResponseBranch {
  return {
    id: crypto.randomUUID(),
    enabled: true,
    isDefault: true,
    statusCode: 200,
    contentType: 'application/json',
    body: '',
    ...overrides,
  }
}

export async function openCreateDrawer(page: Page): Promise<Locator> {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'Mock 接口管理' })).toBeVisible()
  await page.getByRole('button', { name: /新建接口/ }).click()
  const drawer = page.locator('.ant-drawer').filter({ hasText: '新建接口' })
  await expect(drawer).toBeVisible()
  return drawer
}

export function tableRow(page: Page, path: string) {
  return page.getByRole('row').filter({ hasText: path })
}

export async function selectMethod(drawer: Locator, method = 'GET'): Promise<void> {
  const combo = drawer.getByRole('combobox', { name: /方法/ })
  const current = (await combo.textContent()) ?? ''
  if (current.includes(method)) {
    return
  }
  await combo.click()
  await drawer
    .page()
    .locator('.ant-select-dropdown:visible .ant-select-item-option')
    .filter({ hasText: method })
    .click()
}

export async function fillEndpointShell(
  drawer: Locator,
  options: { method?: string; path: string; description?: string } = { path: '' },
): Promise<void> {
  if (options.method && options.method !== 'GET') {
    await selectMethod(drawer, options.method)
  }
  await drawer.getByLabel('路径').fill(options.path)
  if (options.description) {
    await drawer.getByLabel('描述').fill(options.description)
  }
}

export async function selectBranch(drawer: Locator, label: string | RegExp): Promise<void> {
  const options = drawer.getByRole('listbox', { name: '响应分支列表' }).getByRole('option')
  const count = await options.count()
  for (let i = 0; i < count; i++) {
    const option = options.nth(i)
    const name = (await option.locator('strong').textContent())?.trim() ?? ''
    const matches = typeof label === 'string' ? name === label : label.test(name)
    if (matches) {
      await option.click()
      return
    }
  }
  throw new Error(`Branch not found: ${String(label)}`)
}

export async function copyBranch(drawer: Locator): Promise<void> {
  await drawer.getByRole('button', { name: '复制分支' }).click()
}

export async function deleteBranchInDrawer(drawer: Locator): Promise<void> {
  await drawer.getByRole('button', { name: '删除分支' }).click()
  const confirm = drawer.page().locator('.ant-modal-confirm')
  if (await confirm.isVisible({ timeout: 2_000 }).catch(() => false)) {
    await confirm.getByRole('button', { name: /删\s*除/ }).click()
  }
}


export async function setDefaultBranch(drawer: Locator): Promise<void> {
  await drawer.getByRole('radio', { name: '设为默认分支' }).click()
}

export async function addBranch(drawer: Locator): Promise<void> {
  await drawer.getByRole('button', { name: /添加分支/ }).click()
}

export async function fillBranchQueryRule(
  drawer: Locator,
  options: { param: string; value: string },
): Promise<void> {
  await drawer.getByRole('tab', { name: 'Query' }).click()
  await drawer.getByRole('button', { name: /添加条件/ }).click()
  await drawer.getByLabel('参数名').fill(options.param)
  await drawer.getByLabel('值').fill(options.value)
}

export async function setResponseBodyMode(
  drawer: Locator,
  mode: ResponseBodyMode,
): Promise<void> {
  if (mode === 'static') {
    return
  }
  const formItem = drawer.locator('.ant-form-item').filter({ hasText: '响应体类型' })
  const label = mode === 'script' ? '脚本' : '模板'
  const testId = mode === 'script' ? 'script-body-editor' : 'template-body-editor'
  const option = formItem.locator('.ant-segmented-item').filter({ hasText: label })
  const radio = formItem.getByRole('radio', { name: label })
  if (!(await radio.isChecked())) {
    await option.click()
  }
  await expect(radio).toBeChecked({ timeout: 5_000 })
  await drawer.getByTestId(testId).waitFor({ state: 'visible', timeout: 15_000 })
}

export async function fillTemplateBody(drawer: Locator, body: string): Promise<void> {
  const editor = drawer.getByTestId('template-body-editor')
  await editor.waitFor({ state: 'visible' })
  await editor.locator('.monaco-editor').click()
  await drawer.page().keyboard.press('ControlOrMeta+a')
  await drawer.page().keyboard.insertText(body)
}

export async function fillScriptBody(drawer: Locator, code: string): Promise<void> {
  const editor = drawer.getByTestId('script-body-editor')
  await editor.waitFor({ state: 'visible' })
  await editor.locator('.monaco-editor').click()
  await drawer.page().keyboard.press('ControlOrMeta+a')
  await drawer.page().keyboard.insertText(code)
}

export async function setBranchDelay(
  drawer: Locator,
  delayMs: number | 'clear',
): Promise<void> {
  if (delayMs === 'clear') {
    await drawer.getByRole('button', { name: '清除响应延迟' }).click()
    return
  }
  const preset = drawer.getByRole('button', { name: `设置延迟 ${delayMs} 毫秒` })
  if (await preset.isVisible().catch(() => false)) {
    await preset.click()
    return
  }
  const delayInput = drawer.getByRole('spinbutton', { name: '响应延迟毫秒' })
  await delayInput.fill(String(delayMs))
  await delayInput.blur()
}

async function selectAntOption(
  drawer: Locator,
  comboboxName: string | RegExp,
  optionLabel: string,
): Promise<void> {
  const combo = drawer.getByRole('combobox', { name: comboboxName })
  await combo.click()
  await drawer
    .page()
    .locator('.ant-select-dropdown:visible .ant-select-item-option')
    .filter({ hasText: optionLabel })
    .click()
}

/** Set branch faultMode via UI-SPEC Chinese labels (D-14). Pass null/'none' to clear. */
export async function setBranchFaultMode(
  drawer: Locator,
  faultMode: FaultMode | 'none' | null,
): Promise<void> {
  const key = faultMode ?? 'none'
  await selectAntOption(drawer, '故障类型', FAULT_MODE_LABEL[key])
}

export async function setBranchTimeoutStyle(
  drawer: Locator,
  timeoutStyle: TimeoutStyle,
): Promise<void> {
  const label = TIMEOUT_STYLE_LABEL[timeoutStyle]
  // AntD Radio.Button hides the native input; click the visible wrapper label.
  const group = drawer.getByRole('radiogroup', { name: '超时方式' })
  await expect(group).toBeVisible()
  await group.locator('.ant-radio-button-wrapper').filter({ hasText: label }).click()
}

export async function setBranchMalformedPreset(
  drawer: Locator,
  malformedPreset: MalformedPreset,
): Promise<void> {
  await selectAntOption(drawer, '畸形预设', MALFORMED_PRESET_LABEL[malformedPreset])
}

export async function fillBranchResponse(
  drawer: Locator,
  options: {
    name?: string
    body?: string
    contentType?: string
    statusCode?: number
    delayMs?: number | 'clear'
    responseBodyMode?: ResponseBodyMode
    faultMode?: FaultMode | 'none' | null
    timeoutStyle?: TimeoutStyle
    malformedPreset?: MalformedPreset
  } = {},
): Promise<void> {
  if (options.name) {
    const nameInput = drawer.getByLabel('分支名称')
    await nameInput.fill(options.name)
    await nameInput.blur()
  }
  if (options.faultMode !== undefined) {
    await setBranchFaultMode(drawer, options.faultMode)
  }
  if (options.timeoutStyle != null) {
    await setBranchTimeoutStyle(drawer, options.timeoutStyle)
  }
  if (options.malformedPreset != null) {
    await setBranchMalformedPreset(drawer, options.malformedPreset)
  }
  if (options.delayMs != null) {
    await setBranchDelay(drawer, options.delayMs)
  }
  if (options.statusCode != null) {
    await drawer.getByLabel('状态码').fill(String(options.statusCode))
  } else {
    const statusCode = drawer.getByLabel('状态码')
    if ((await statusCode.inputValue()) === '') {
      await drawer.getByRole('button', { name: '200', exact: true }).click()
    }
  }
  if (options.contentType) {
    await drawer.getByLabel('Content-Type').fill(options.contentType)
  }
  if (options.responseBodyMode) {
    await setResponseBodyMode(drawer, options.responseBodyMode)
  }
  if (options.body != null) {
    if (options.responseBodyMode === 'template') {
      await fillTemplateBody(drawer, options.body)
    } else if (options.responseBodyMode === 'script') {
      await fillScriptBody(drawer, options.body)
    } else {
      // Prefer exact textbox — getByLabel('响应体') also matches 响应体类型 segmented.
      await drawer.getByRole('textbox', { name: '响应体' }).fill(options.body)
    }
  }
}

export async function ensureBranchFieldsRegistered(drawer: Locator): Promise<void> {
  const options = drawer.getByRole('listbox', { name: '响应分支列表' }).getByRole('option')
  const count = await options.count()
  for (let i = 0; i < count; i++) {
    await options.nth(i).click()
    const contentType = drawer.getByLabel('Content-Type')
    if ((await contentType.inputValue()) === '') {
      await contentType.fill('application/json')
    }
    const statusCode = drawer.getByLabel('状态码')
    if ((await statusCode.inputValue()) === '') {
      await drawer.getByRole('button', { name: '200', exact: true }).click()
    }
  }
}

export async function saveDrawer(
  drawer: Locator,
  options: { method?: 'POST' | 'PUT'; confirmDuplicate?: boolean } = {},
): Promise<void> {
  await ensureBranchFieldsRegistered(drawer)
  const httpMethod = options.method ?? 'POST'
  const saveResponse = drawer.page().waitForResponse(
    (res) =>
      res.url().includes('/api/endpoints') && res.request().method() === httpMethod,
  )
  await drawer.getByRole('button', { name: /保\s*存/ }).click()
  if (options.confirmDuplicate) {
    const confirm = drawer.page().getByRole('button', { name: '继续保存' })
    if (await confirm.isVisible().catch(() => false)) {
      await confirm.click()
    }
  }
    const res = await saveResponse
  const postedBody = res.request().postData() ?? '(empty)'
  expect(res.status(), `save failed body=${postedBody}`).toBeLessThan(300)
}

/** Create a single-branch endpoint via UI (responses[] model). */
export async function createSingleBranchEndpoint(
  page: Page,
  options: {
    path: string
    body: string
    contentType?: string
    queryRules?: { param: string; value: string }
    priority?: number
  },
): Promise<void> {
  const drawer = await openCreateDrawer(page)
  await fillEndpointShell(drawer, { path: options.path })

  if (options.queryRules) {
    await addBranch(drawer)
    await fillBranchResponse(drawer, {
      body: '{}',
      contentType: options.contentType ?? 'application/json',
    })
    await setDefaultBranch(drawer)
    await selectBranch(drawer, /分支 1/)
  }

  await fillBranchResponse(drawer, {
    body: options.body,
    contentType: options.contentType ?? 'application/json',
  })
  if (options.queryRules) {
    await fillBranchQueryRule(drawer, options.queryRules)
  }
  if (options.priority != null) {
    await drawer.getByRole('button', { name: '自定义数字' }).click()
    await drawer.getByLabel('精确优先级（1–99，越小越优先）').fill(String(options.priority))
  }
  await saveDrawer(drawer, { confirmDuplicate: options.priority != null })
}

export function editDrawer(page: Page): Locator {
  return page.locator('.ant-drawer').filter({ hasText: '编辑接口' })
}
