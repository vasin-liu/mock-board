import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import type { ComponentProps } from 'react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as endpointsApi from '../api/endpoints'
import { EndpointDrawer } from './EndpointDrawer'

vi.mock('@monaco-editor/react', () => ({
  default: ({
    value,
    onChange,
    language,
  }: {
    value?: string
    onChange?: (v: string | undefined) => void
    language?: string
  }) => (
    <textarea
      data-testid="monaco-mock"
      data-language={language}
      aria-label={language === 'javascript' ? '脚本响应体' : '模板响应体'}
      value={value ?? ''}
      onChange={(e) => onChange?.(e.target.value)}
    />
  ),
}))

const existing: endpointsApi.Endpoint[] = [
  {
    id: '1',
    method: 'GET',
    path: '/dup',
    pathType: 'EXACT',
    priority: 5,
    enabled: true,
    config: { responses: [] },
  },
]

const editEndpoint: endpointsApi.Endpoint = {
  id: 'ep-1',
  method: 'POST',
  path: '/items',
  pathType: 'EXACT',
  priority: 3,
  enabled: true,
  version: 2,
  config: {
    description: 'test endpoint',
    responses: [
      {
        id: 'branch-1',
        enabled: true,
        isDefault: true,
        statusCode: 200,
        contentType: 'application/json',
        body: '{"ok":true}',
      },
    ],
  },
}

function renderDrawer(
  props: Partial<ComponentProps<typeof EndpointDrawer>> = {},
  onSaved = vi.fn(),
) {
  const onClose = props.onClose ?? vi.fn()
  return {
    onSaved,
    onClose,
    ...render(
      <ConfigProvider theme={{ token: { motion: false } }} wave={{ disabled: true }}>
        <AntApp>
          <EndpointDrawer
            mode="create"
            open
            existingEndpoints={existing}
            onSaved={onSaved}
            onClose={onClose}
            {...props}
          />
        </AntApp>
      </ConfigProvider>,
    ),
  }
}

function drawerRoot() {
  return within(screen.getByRole('dialog'))
}

function visibleStudioTabs(drawer: ReturnType<typeof within>) {
  const nodes = drawer.getAllByTestId('matching-studio-tabs')
  return nodes.find((el: Element) => el.closest('[aria-hidden="true"]') == null) ?? nodes[0]
}

/** Top-level studio tab chrome only (excludes nested MatchingRuleFields Query/Header/Body). */
function studioTabChrome(studio: HTMLElement, name: string): HTMLElement {
  const nav =
    studio.querySelector<HTMLElement>(':scope > .ant-tabs-nav') ??
    studio.querySelector<HTMLElement>('.ant-tabs-nav')
  if (!nav) {
    throw new Error(`openStudioTab("${name}"): matching-studio-tabs nav not found`)
  }
  const chrome = Array.from(nav.querySelectorAll<HTMLElement>('.ant-tabs-tab')).find((el) =>
    (el.textContent ?? '').includes(name),
  )
  if (!chrome) {
    throw new Error(`openStudioTab("${name}"): tab chrome not found in visible studio Tabs`)
  }
  return chrome
}

async function openStudioTab(
  _user: ReturnType<typeof userEvent.setup>,
  drawer: ReturnType<typeof within>,
  name: '匹配' | '响应' | '故障' | '试匹配',
) {
  const studio = visibleStudioTabs(drawer) as HTMLElement
  const chrome = studioTabChrome(studio, name)
  // fireEvent on Ant tab button — userEvent.click on unscoped getByRole('tab') hangs (D-10).
  const btn = chrome.querySelector<HTMLElement>('.ant-tabs-tab-btn') ?? chrome
  fireEvent.click(btn)
}

function saveButton() {
  return screen.getByRole('button', { name: /保\s*存/ })
}

describe('EndpointDrawer', () => {
  afterEach(() => {
    cleanup()
  })

  beforeEach(() => {
    vi.restoreAllMocks()
    vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(editEndpoint)
  })

  it('renders create mode with one default branch', () => {
    renderDrawer()
    const drawer = drawerRoot()
    expect(drawer.getByText('新建接口')).toBeInTheDocument()
    expect(drawer.getByText('接口信息')).toBeInTheDocument()
    expect(drawer.getByText('响应分支')).toBeInTheDocument()
    expect(drawer.getByText('分支 1')).toBeInTheDocument()
    expect(drawer.getByText('默认')).toBeInTheDocument()
    expect(
      drawer.getByText('默认分支不参与条件匹配，仅在其他分支均未命中时返回。'),
    ).toBeInTheDocument()
  })

  describe('STUDIO (D-10)', () => {
    it('shows four studio tabs, Matching compose, try-match shell, and sticky identity', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()

      const studioTabs = drawer.getByTestId('matching-studio-tabs')
      expect(within(studioTabs).getByRole('tab', { name: '匹配' })).toBeInTheDocument()
      expect(within(studioTabs).getByRole('tab', { name: '响应' })).toBeInTheDocument()
      expect(within(studioTabs).getByRole('tab', { name: '故障' })).toBeInTheDocument()
      expect(within(studioTabs).getByRole('tab', { name: '试匹配' })).toBeInTheDocument()

      expect(
        drawer.getByText('默认分支不参与条件匹配，仅在其他分支均未命中时返回。'),
      ).toBeInTheDocument()

      await openStudioTab(user, drawer, '试匹配')
      expect(drawer.getByTestId('try-match-panel')).toBeInTheDocument()
      expect(drawer.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
      // Create-mode: no endpointId → log-seed hidden (TRY-04 / UI-SPEC)
      expect(drawer.queryByTestId('try-match-log-seed')).not.toBeInTheDocument()
      expect(drawer.queryByText(/即将提供/)).not.toBeInTheDocument()

      await openStudioTab(user, drawer, '匹配')
      await user.click(drawer.getByRole('button', { name: /添加分支/ }))
      await waitFor(() => expect(drawer.getByText('分支 2')).toBeInTheDocument())
      await user.click(drawer.getByText('分支 2'))
      expect(drawer.getByRole('tab', { name: 'Query' })).toBeInTheDocument()
      expect(drawer.getByRole('tab', { name: 'Header' })).toBeInTheDocument()
      expect(drawer.getByRole('tab', { name: 'Body' })).toBeInTheDocument()

      const identity = drawer.getByTestId('endpoint-identity-strip')
      expect(identity).toBeInTheDocument()
      expect(within(identity).getByText('GET')).toBeInTheDocument()
      expect(within(identity).getByPlaceholderText(/\/users/)).toBeInTheDocument()
    })

    it('edit mode passes endpointId so log-seed control is visible on 试匹配 tab', async () => {
      vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(editEndpoint)
      const user = userEvent.setup()
      renderDrawer({ mode: 'edit', initialData: editEndpoint })
      const drawer = drawerRoot()

      await waitFor(() => {
        expect(drawer.getByDisplayValue('/items')).toBeInTheDocument()
      })

      await openStudioTab(user, drawer, '试匹配')
      expect(drawer.getByTestId('try-match-panel')).toBeInTheDocument()
      expect(drawer.getByText('试匹配（不发真实请求）')).toBeInTheDocument()
      expect(drawer.getByTestId('try-match-log-seed')).toBeInTheDocument()
      expect(drawer.getByRole('button', { name: /从最近调用日志填充/ })).toBeInTheDocument()
    })

    it('passes formDirty — dirty form disables live CTA; create-mode omits endpointId (D-05/D-04)', async () => {
      const user = userEvent.setup()
      const { unmount } = renderDrawer({ mode: 'edit', initialData: editEndpoint })
      const drawer = drawerRoot()

      await waitFor(() => {
        expect(drawer.getByDisplayValue('/items')).toBeInTheDocument()
      })

      await openStudioTab(user, drawer, '试匹配')
      expect(drawer.getByTestId('try-match-live')).toBeEnabled()
      expect(drawer.getByTestId('try-match-run')).toBeEnabled()

      const identity = drawer.getByTestId('endpoint-identity-strip')
      const pathInput = within(identity).getByDisplayValue('/items')
      fireEvent.change(pathInput, { target: { value: '/items-dirty' } })

      await waitFor(() => {
        expect(drawer.getByTestId('try-match-live')).toBeDisabled()
      })
      expect(drawer.getByTestId('try-match-run')).toBeEnabled()
      unmount()

      renderDrawer({ mode: 'create' })
      const createDrawer = drawerRoot()
      await openStudioTab(user, createDrawer, '试匹配')
      expect(createDrawer.queryByTestId('try-match-log-seed')).not.toBeInTheDocument()
      expect(createDrawer.getByTestId('try-match-live')).toBeDisabled()
    })
  })

  it('shows edit mode title', () => {
    renderDrawer({ mode: 'edit', initialData: editEndpoint })
    expect(screen.getByText('编辑接口 — POST /items')).toBeInTheDocument()
  })

  it('loads edit form fields from getEndpoint', async () => {
    const paramEndpoint: endpointsApi.Endpoint = {
      id: 'ep-param',
      method: 'GET',
      path: '/orgs/{orgId}/users/{userId}',
      pathType: 'PARAM',
      priority: 5,
      enabled: true,
      version: 1,
      config: {
        responses: [
          {
            id: 'b1',
            name: '主分支',
            enabled: true,
            isDefault: true,
            statusCode: 200,
            contentType: 'application/json',
            bodyMode: 'template',
            body: '{"org":"{{urlParam \'orgId\'}}"}',
          },
          {
            id: 'b2',
            enabled: true,
            isDefault: false,
            statusCode: 404,
            contentType: 'text/plain',
            body: 'missing',
          },
        ],
      },
    }
    vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(paramEndpoint)

    renderDrawer({ mode: 'edit', initialData: { ...paramEndpoint, config: { responses: [] } } })

    await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-param'))

    const drawer = drawerRoot()
    await waitFor(() => {
      expect(drawer.getByDisplayValue('/orgs/{orgId}/users/{userId}')).toBeInTheDocument()
    })
    expect(drawer.getByText('路径参数')).toBeInTheDocument()
    expect(drawer.getByText('主分支')).toBeInTheDocument()
    expect(drawer.getByText('分支 2')).toBeInTheDocument()
    const user = userEvent.setup()
    await openStudioTab(user, drawer, '响应')
    expect(drawer.getByDisplayValue('application/json')).toBeInTheDocument()
    expect(drawer.getByText('编辑接口 — GET /orgs/{orgId}/users/{userId}')).toBeInTheDocument()
  })

  it('unsaved close triggers confirm when form is dirty', async () => {
    const user = userEvent.setup()
    const onClose = vi.fn()
    renderDrawer({ onClose })

    const drawer = drawerRoot()
    await user.click(drawer.getByRole('button', { name: /添加分支/ }))
    await waitFor(() => expect(drawer.getByText('分支 2')).toBeInTheDocument())

    const cancelBtn = document.querySelector(
      '.ant-drawer-footer .ant-btn:not(.ant-btn-primary)',
    ) as HTMLElement
    expect(cancelBtn).toBeTruthy()
    await user.click(cancelBtn)

    expect(onClose).not.toHaveBeenCalled()
    expect(screen.getAllByText('放弃未保存的更改？').length).toBeGreaterThan(0)
  })

  it('adds second branch and updates sidebar count', async () => {
    const user = userEvent.setup()
    renderDrawer()
    const drawer = drawerRoot()

    await user.click(drawer.getByRole('button', { name: /添加分支/ }))

    expect(drawer.getByText('分支 1')).toBeInTheDocument()
    expect(drawer.getByText('分支 2')).toBeInTheDocument()
  })

  it('409 conflict shows reload affordance', async () => {
    const user = userEvent.setup()
    vi.spyOn(endpointsApi, 'updateEndpoint').mockResolvedValue({
      ok: false,
      status: 409,
      conflict: true,
    })
    vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue({
      ...editEndpoint,
      version: 3,
    })

    renderDrawer({ mode: 'edit', initialData: editEndpoint })

    await user.click(saveButton())

    await waitFor(() => {
      expect(
        screen.getByText('配置已被他人修改，请重新加载后再保存'),
      ).toBeInTheDocument()
    })

    await user.click(screen.getByRole('button', { name: '重新加载' }))
    await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-1'))
  })

  it('POST payload includes config.responses with branch id', async () => {
    const user = userEvent.setup()
    const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

    renderDrawer()

    const drawer = drawerRoot()
    fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/new-api' } })
    await user.click(saveButton())

    await waitFor(() => expect(createSpy).toHaveBeenCalled())
    const payload = createSpy.mock.calls[0][0]
    expect(payload.config.responses).toBeDefined()
    expect(payload.config.responses!.length).toBeGreaterThanOrEqual(1)
    expect(payload.config.responses![0].id).toBeTruthy()
    expect(payload.config.responses![0].isDefault).toBe(true)
  })

  it('switches to template mode and shows Monaco editor', async () => {
    const user = userEvent.setup()
    renderDrawer()
    const drawer = drawerRoot()
    await openStudioTab(user, drawer, '响应')
    await user.click(drawer.getByText('模板'))

    await waitFor(() => {
      expect(screen.getByTestId('template-body-editor')).toBeInTheDocument()
    })
  })

  it('buildBranchPayload sends bodyMode template when responseBodyMode is template', async () => {
    const user = userEvent.setup()
    const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

    renderDrawer()
    const drawer = drawerRoot()
    fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/tpl-api' } })
    await openStudioTab(user, drawer, '响应')
    await user.click(drawer.getByText('模板'))
    const bodyField = await screen.findByTestId('monaco-mock')
    fireEvent.change(bodyField, { target: { value: "{{queryParam 'id'}}" } })
    await user.click(saveButton())

    await waitFor(() => expect(createSpy).toHaveBeenCalled())
    const payload = createSpy.mock.calls[0][0]
    expect(payload.config.responses![0].bodyMode).toBe('template')
  })

  describe('delayMs (06-03)', () => {
    it(
      'renders delay field with label, presets, and clear in create mode',
      () => {
        // Pure fireEvent path: userEvent.setup/click leaves open handles or hangs under
        // create-mode 故障 open (D-10). Allow headroom for Ant Design timer drain.
        renderDrawer()
        const drawer = drawerRoot()
        const studio = visibleStudioTabs(drawer) as HTMLElement
        const tabBtn =
          studioTabChrome(studio, '故障').querySelector<HTMLElement>('.ant-tabs-tab-btn') ??
          studioTabChrome(studio, '故障')
        fireEvent.click(tabBtn)
        expect(drawer.getByText('响应延迟 (ms)')).toBeInTheDocument()
        expect(drawer.getByPlaceholderText('例如 500')).toBeInTheDocument()
        expect(drawer.getByRole('button', { name: '设置延迟 500 毫秒' })).toBeInTheDocument()
        expect(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' })).toBeInTheDocument()
        expect(drawer.getByRole('button', { name: '设置延迟 3000 毫秒' })).toBeInTheDocument()
        expect(drawer.getByRole('button', { name: '清除响应延迟' })).toBeInTheDocument()
        expect(
          drawer.getByText('保存后 Mock 面按配置等待再返回响应；留空表示无延迟'),
        ).toBeInTheDocument()
      },
      120_000,
    )

    it('preset 500 sets delay value and shows orange sidebar tag', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '故障')

      await user.click(drawer.getByRole('button', { name: '设置延迟 500 毫秒' }))

      await waitFor(() => {
        expect(drawer.getByText('延迟 500ms')).toBeInTheDocument()
      })
      const tag = drawer.getByText('延迟 500ms').closest('.ant-tag')
      expect(tag).toHaveClass('ant-tag-orange')
    })

    it(
      'preset 1000 and 3000 update delay input',
      async () => {
        // fireEvent: userEvent.click hangs under heavier TryMatchPanel mount (D-10 / 18-05).
        const user = userEvent.setup()
        renderDrawer()
        const drawer = drawerRoot()
        await openStudioTab(user, drawer, '故障')

        fireEvent.click(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' }))
        await waitFor(() => {
          expect(drawer.getByDisplayValue('1000')).toBeInTheDocument()
        })

        fireEvent.click(drawer.getByRole('button', { name: '设置延迟 3000 毫秒' }))
        await waitFor(() => {
          expect(drawer.getByDisplayValue('3000')).toBeInTheDocument()
        })
      },
      120_000,
    )

    it(
      'clear delay removes value and sidebar tag',
      async () => {
        const user = userEvent.setup()
        renderDrawer()
        const drawer = drawerRoot()
        await openStudioTab(user, drawer, '故障')

        fireEvent.click(drawer.getByRole('button', { name: '设置延迟 500 毫秒' }))
        await waitFor(() => expect(drawer.getByText('延迟 500ms')).toBeInTheDocument())

        fireEvent.click(drawer.getByRole('button', { name: '清除响应延迟' }))

        await waitFor(() => {
          expect(drawer.queryByText('延迟 500ms')).not.toBeInTheDocument()
        })
        expect(drawer.queryByDisplayValue('500')).not.toBeInTheDocument()
      },
      120_000,
    )

    it('includes delayMs in POST payload when set', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/delay-api' } })
      await openStudioTab(user, drawer, '故障')
      await user.click(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' }))
      await user.click(saveButton())

      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      const payload = createSpy.mock.calls[0][0]
      expect(payload.config.responses![0].delayMs).toBe(1000)
    })

    it(
      'omits delayMs from POST payload when cleared',
      async () => {
        const user = userEvent.setup()
        const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

        renderDrawer()
        const drawer = drawerRoot()
        fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/no-delay' } })
        await openStudioTab(user, drawer, '故障')
        fireEvent.click(drawer.getByRole('button', { name: '设置延迟 500 毫秒' }))
        fireEvent.click(drawer.getByRole('button', { name: '清除响应延迟' }))
        fireEvent.click(saveButton())

        await waitFor(() => expect(createSpy).toHaveBeenCalled())
        const branch = createSpy.mock.calls[0][0].config.responses![0]
        expect(branch).not.toHaveProperty('delayMs')
      },
      120_000,
    )

    it('blocks save when delay is below minimum', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/bad-delay' } })
      await openStudioTab(user, drawer, '故障')

      const delayInput = drawer.getByRole('spinbutton', { name: '响应延迟毫秒' })
      await user.clear(delayInput)
      await user.type(delayInput, '0')
      await user.click(saveButton())

      await waitFor(() => {
        expect(drawer.getByText('延迟至少 1 毫秒')).toBeInTheDocument()
      })
      expect(createSpy).not.toHaveBeenCalled()
    })

    it('blocks save when delay exceeds maximum', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/slow-delay' } })
      await openStudioTab(user, drawer, '故障')

      const delayInput = drawer.getByRole('spinbutton', { name: '响应延迟毫秒' })
      await user.clear(delayInput)
      await user.type(delayInput, '60001')
      await user.click(saveButton())

      await waitFor(() => {
        expect(drawer.getByText('延迟不能超过 60000 毫秒')).toBeInTheDocument()
      })
      expect(createSpy).not.toHaveBeenCalled()
    })

    it('loads delayMs from getEndpoint in edit mode', async () => {
      const user = userEvent.setup()
      const delayedEndpoint: endpointsApi.Endpoint = {
        ...editEndpoint,
        config: {
          responses: [
            {
              id: 'branch-delay',
              enabled: true,
              isDefault: true,
              statusCode: 200,
              contentType: 'application/json',
              body: '{}',
              delayMs: 1500,
            },
          ],
        },
      }
      vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(delayedEndpoint)

      renderDrawer({ mode: 'edit', initialData: delayedEndpoint })
      const drawer = drawerRoot()

      await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-1'))
      await openStudioTab(user, drawer, '故障')
      await waitFor(() => {
        expect(drawer.getByDisplayValue('1500')).toBeInTheDocument()
      })
      expect(drawer.getByText('延迟 1500ms')).toBeInTheDocument()
    })

    it('copyBranchInheritsDelayMs', async () => {
      const user = userEvent.setup()
      const delayedEndpoint: endpointsApi.Endpoint = {
        ...editEndpoint,
        config: {
          responses: [
            {
              id: 'branch-delay',
              enabled: true,
              isDefault: true,
              statusCode: 200,
              contentType: 'application/json',
              body: '{}',
              delayMs: 2000,
            },
          ],
        },
      }
      vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(delayedEndpoint)

      renderDrawer({ mode: 'edit', initialData: delayedEndpoint })
      const drawer = drawerRoot()
      await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-1'))
      await openStudioTab(user, drawer, '故障')
      await waitFor(() => expect(drawer.getByText('延迟 2000ms')).toBeInTheDocument())

      await user.click(drawer.getByRole('button', { name: '复制分支' }))

      await waitFor(() => expect(drawer.getByText('分支 2')).toBeInTheDocument())
      const delayTags = drawer.getAllByText('延迟 2000ms')
      expect(delayTags.length).toBeGreaterThanOrEqual(2)
    })

    it(
      'does not show warning when delay and status 500 are combined',
      async () => {
        const user = userEvent.setup()
        const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

        renderDrawer()
        const drawer = drawerRoot()
        fireEvent.change(drawer.getByPlaceholderText(/\/users/), {
          target: { value: '/fault-delay' },
        })
        await openStudioTab(user, drawer, '响应')
        fireEvent.click(drawer.getByRole('button', { name: '500' }))
        await openStudioTab(user, drawer, '故障')
        fireEvent.click(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' }))
        fireEvent.click(saveButton())

        await waitFor(() => expect(createSpy).toHaveBeenCalled())
        const payload = createSpy.mock.calls[0][0]
        expect(payload.config.responses![0].statusCode).toBe(500)
        expect(payload.config.responses![0].delayMs).toBe(1000)
        expect(screen.queryByText(/延迟与状态码冲突|状态码与延迟冲突/)).not.toBeInTheDocument()
      },
      120_000,
    )
  })

  it('copyBranchInheritsResponseBodyMode', async () => {
    const user = userEvent.setup()
    const templateEndpoint: endpointsApi.Endpoint = {
      ...editEndpoint,
      config: {
        responses: [
          {
            id: 'branch-tpl',
            enabled: true,
            isDefault: true,
            statusCode: 200,
            contentType: 'application/json',
            bodyMode: 'template',
            body: '{{uuid}}',
          },
        ],
      },
    }

    vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(templateEndpoint)

    renderDrawer({ mode: 'edit', initialData: templateEndpoint })
    const drawer = drawerRoot()
    await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-1'))
    await waitFor(() =>
      expect(screen.queryByText(/正在加载接口详情/)).not.toBeInTheDocument(),
    )
    await openStudioTab(user, drawer, '响应')
    expect(drawer.getAllByText('模板').length).toBeGreaterThan(0)
    await user.click(drawer.getByRole('button', { name: '复制分支' }))

    await waitFor(() => expect(drawer.getByText('分支 2')).toBeInTheDocument())
    const templateTags = drawer.getAllByText('模板')
    expect(templateTags.length).toBeGreaterThanOrEqual(2)
  })

  describe('script response mode (09-06)', () => {
    it('Segmented has three options; script mode shows ScriptApiCheatSheet', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '响应')

      expect(drawer.getByText('静态')).toBeInTheDocument()
      expect(drawer.getByText('模板')).toBeInTheDocument()
      expect(drawer.getByText('脚本')).toBeInTheDocument()
      expect(drawer.getByTestId('response-body-mode-segmented')).toBeInTheDocument()

      await user.click(drawer.getByText('脚本'))

      await waitFor(() => {
        expect(screen.getByTestId('script-api-cheat-sheet')).toBeInTheDocument()
      })
      await user.click(screen.getByText('脚本 API 速查'))
      expect(screen.getByText('不支持 async / Promise（v2.0）')).toBeInTheDocument()
    })

    it('script mode shows script-body-editor with javascript language', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '响应')

      await user.click(drawer.getByText('脚本'))

      await waitFor(() => {
        expect(screen.getByTestId('script-body-editor')).toBeInTheDocument()
      })
      expect(screen.getByTestId('monaco-mock')).toHaveAttribute('data-language', 'javascript')
    })

    it('sidebar shows orange 脚本 Tag when branch mode is script', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '响应')

      await user.click(drawer.getByText('脚本'))

      const sidebar = drawer.getByRole('listbox', { name: '响应分支列表' })
      await waitFor(() => {
        const tag = within(sidebar).getByText('脚本').closest('.ant-tag')
        expect(tag).toHaveClass('ant-tag-orange')
      })
    })

    it('mode switch static→script→static preserves body text', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '响应')

      const bodyField = drawer.getByLabelText('响应体')
      fireEvent.change(bodyField, { target: { value: '{{queryParam \'id\'}}' } })

      await user.click(drawer.getByText('脚本'))
      await waitFor(() => expect(screen.getByTestId('script-body-editor')).toBeInTheDocument())
      expect(screen.getByTestId('monaco-mock')).toHaveValue("{{queryParam 'id'}}")

      await user.click(drawer.getByText('静态'))
      await waitFor(() => {
        expect(drawer.getByDisplayValue("{{queryParam 'id'}}")).toBeInTheDocument()
      })
    })

    it('save error with branchId applies field error for script', async () => {
      const user = userEvent.setup()
      const createSpy = vi
        .spyOn(endpointsApi, 'createEndpoint')
        .mockImplementation(async (input) => ({
          ok: false,
          status: 400,
          branchId: input.config.responses![0].id,
          detail: 'Illegal return',
        }))

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/script-api' } })
      await openStudioTab(user, drawer, '响应')
      await user.click(drawer.getByText('脚本'))
      await waitFor(() => expect(screen.getByTestId('script-body-editor')).toBeInTheDocument())
      await user.click(saveButton())

      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      await waitFor(() => {
        expect(screen.getByText('无法保存：存在脚本错误')).toBeInTheDocument()
      })
      expect(drawer.getByText(/脚本错误/)).toBeInTheDocument()
    })

    it('buildBranchPayload sends bodyMode script when responseBodyMode is script', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/script-api' } })
      await openStudioTab(user, drawer, '响应')
      await user.click(drawer.getByText('脚本'))
      const bodyField = await screen.findByTestId('monaco-mock')
      fireEvent.change(bodyField, {
        target: { value: 'return { status: 200, body: { ok: true } };' },
      })
      await user.click(saveButton())

      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      expect(createSpy.mock.calls[0][0].config.responses![0].bodyMode).toBe('script')
    })
  })

  describe('faultMode (10-05)', () => {
    const ALERT_MSG =
      '当前已启用扩展故障：保存后 Mock 面不会写出「响应」页签中的状态码、Header 与 Body（字段仍可编辑，切回「无」后生效）。'
    const HELP_NONE = '不注入扩展故障；响应按下方状态码与 Body 正常返回（可叠加延迟）。'
    const HELP_TIMEOUT_CLOSE =
      '等待「响应延迟」后关闭已建立的连接，不返回完整 HTTP 响应。须配置延迟。'
    const HELP_CONNECTION_RESET =
      '尽快（可叠加延迟）以 TCP RST 断开；客户端通常看到 Connection reset。与「超时 → 断连」不同：RST 为连接重置，断连为延迟后正常关闭。'
    const HELP_TRUNCATED =
      '固定 HTTP 200：按已保存 Body 原文截断写出（不渲染模板/脚本）。可叠加延迟。'

    async function selectFaultOption(
      user: ReturnType<typeof userEvent.setup>,
      optionLabel: string,
      comboboxName = '故障类型',
    ) {
      const select = screen.getByRole('combobox', { name: comboboxName })
      await user.click(select)
      await waitFor(() => {
        expect(document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)')).toBeTruthy()
      })
      const dropdown = document.querySelector(
        '.ant-select-dropdown:not(.ant-select-dropdown-hidden)',
      ) as HTMLElement
      const option = within(dropdown).getByText(optionLabel)
      await user.click(option)
    }

    it('renders 故障类型 options 无/超时/连接重置/畸形 and none help', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '故障')

      expect(drawer.getByText('故障类型')).toBeInTheDocument()
      expect(drawer.getByText(HELP_NONE)).toBeInTheDocument()
      expect(drawer.queryByText(ALERT_MSG)).not.toBeInTheDocument()

      await user.click(drawer.getByRole('combobox', { name: '故障类型' }))
      await waitFor(() => {
        expect(document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)')).toBeTruthy()
      })
      const dropdown = document.querySelector(
        '.ant-select-dropdown:not(.ant-select-dropdown-hidden)',
      ) as HTMLElement
      expect(within(dropdown).getByText('无')).toBeInTheDocument()
      expect(within(dropdown).getByText('超时')).toBeInTheDocument()
      expect(within(dropdown).getByText('连接重置')).toBeInTheDocument()
      expect(within(dropdown).getByText('畸形')).toBeInTheDocument()
    })

    it('selecting 超时 shows Radio close default, help, Alert; fields stay editable', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '故障')

      await selectFaultOption(user, '超时')

      await waitFor(() => {
        expect(drawer.getByLabelText('超时方式')).toBeInTheDocument()
      })
      expect(drawer.getByRole('radio', { name: '断连' })).toBeChecked()
      expect(drawer.getByText(HELP_TIMEOUT_CLOSE)).toBeInTheDocument()
      expect(drawer.getByText(ALERT_MSG)).toBeInTheDocument()
      expect(drawer.getByText('超时故障必须配置延迟（1–60000 毫秒）；等待后再断连或返回网关 504')).toBeInTheDocument()

      await openStudioTab(user, drawer, '响应')
      const statusInput = drawer.getByRole('spinbutton', { name: '状态码' })
      expect(statusInput).not.toBeDisabled()
      const bodyField = drawer.getByLabelText('响应体')
      expect(bodyField).not.toBeDisabled()
    })

    it('selecting 无 hides Alert and omits fault fields from POST payload', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/fault-none' } })
      await openStudioTab(user, drawer, '故障')

      await selectFaultOption(user, '超时')
      await waitFor(() => expect(drawer.getByText(ALERT_MSG)).toBeInTheDocument())
      await selectFaultOption(user, '无')

      await waitFor(() => {
        expect(drawer.queryByText(ALERT_MSG)).not.toBeInTheDocument()
        expect(drawer.getByText(HELP_NONE)).toBeInTheDocument()
      })

      await user.click(saveButton())
      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      const branch = createSpy.mock.calls[0][0].config.responses![0]
      expect(branch).not.toHaveProperty('faultMode')
      expect(branch).not.toHaveProperty('timeoutStyle')
      expect(branch).not.toHaveProperty('malformedPreset')
    })

    it('timeout without delayMs blocks save with 超时故障必须设置响应延迟', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), {
        target: { value: '/fault-timeout-no-delay' },
      })
      await openStudioTab(user, drawer, '故障')
      await selectFaultOption(user, '超时')
      await user.click(saveButton())

      await waitFor(() => {
        expect(drawer.getByText('超时故障必须设置响应延迟')).toBeInTheDocument()
      })
      expect(createSpy).not.toHaveBeenCalled()
    })

    it('malformed without preset blocks with 请选择畸形预设', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), {
        target: { value: '/fault-malformed-no-preset' },
      })
      await openStudioTab(user, drawer, '故障')
      await selectFaultOption(user, '畸形')
      await user.click(saveButton())

      await waitFor(() => {
        expect(drawer.getByText('请选择畸形预设')).toBeInTheDocument()
      })
      expect(createSpy).not.toHaveBeenCalled()
    })

    it('sidebar shows 超时 Tag and 延迟 Tag when delay set', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '故障')

      await selectFaultOption(user, '超时')
      await user.click(drawer.getByRole('button', { name: '设置延迟 500 毫秒' }))

      await waitFor(() => {
        expect(drawer.getByText('延迟 500ms')).toBeInTheDocument()
      })
      const timeoutTag = drawer.getAllByText('超时').find((el) => el.closest('.ant-tag'))
      expect(timeoutTag).toBeTruthy()
      expect(timeoutTag!.closest('.ant-tag')).toHaveClass('ant-tag-magenta')
      expect(drawer.getByText('延迟 500ms').closest('.ant-tag')).toHaveClass('ant-tag-orange')
    })

    it('copy branch inherits faultMode and children', async () => {
      const user = userEvent.setup()
      const faultEndpoint: endpointsApi.Endpoint = {
        ...editEndpoint,
        config: {
          responses: [
            {
              id: 'branch-fault',
              enabled: true,
              isDefault: true,
              statusCode: 200,
              contentType: 'application/json',
              body: '{}',
              delayMs: 1000,
              faultMode: 'timeout',
              timeoutStyle: 'gateway',
            },
          ],
        },
      }
      vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(faultEndpoint)

      renderDrawer({ mode: 'edit', initialData: faultEndpoint })
      const drawer = drawerRoot()
      await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-1'))
      await openStudioTab(user, drawer, '故障')
      await waitFor(() => {
        const tags = drawer.getAllByText('超时').filter((el) => el.closest('.ant-tag'))
        expect(tags.length).toBeGreaterThanOrEqual(1)
      })

      await user.click(drawer.getByRole('button', { name: '复制分支' }))

      await waitFor(() => expect(drawer.getByText('分支 2')).toBeInTheDocument())
      const timeoutTags = drawer.getAllByText('超时').filter((el) => el.closest('.ant-tag'))
      expect(timeoutTags.length).toBeGreaterThanOrEqual(2)
    })

    it('help swaps for connection_reset and truncated_body preset', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()
      await openStudioTab(user, drawer, '故障')

      await selectFaultOption(user, '连接重置')
      await waitFor(() => {
        expect(drawer.getByText(HELP_CONNECTION_RESET)).toBeInTheDocument()
      })

      await selectFaultOption(user, '畸形')
      await selectFaultOption(user, '截断 Body', '畸形预设')

      await waitFor(() => {
        expect(drawer.getByText(HELP_TRUNCATED)).toBeInTheDocument()
      })
    })

    it('includes timeout fault fields in POST when configured with delay', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), {
        target: { value: '/fault-timeout-ok' },
      })
      await openStudioTab(user, drawer, '故障')
      await selectFaultOption(user, '超时')
      await user.click(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' }))
      await user.click(saveButton())

      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      const branch = createSpy.mock.calls[0][0].config.responses![0]
      expect(branch.faultMode).toBe('timeout')
      expect(branch.timeoutStyle).toBe('close')
      expect(branch.delayMs).toBe(1000)
      expect(branch).not.toHaveProperty('malformedPreset')
    })

    it('loads faultMode from getEndpoint in edit mode', async () => {
      const user = userEvent.setup()
      const faultEndpoint: endpointsApi.Endpoint = {
        ...editEndpoint,
        config: {
          responses: [
            {
              id: 'branch-fault',
              enabled: true,
              isDefault: true,
              statusCode: 200,
              contentType: 'application/json',
              body: '{}',
              delayMs: 800,
              faultMode: 'connection_reset',
            },
          ],
        },
      }
      vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(faultEndpoint)

      renderDrawer({ mode: 'edit', initialData: faultEndpoint })
      const drawer = drawerRoot()

      await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-1'))
      await openStudioTab(user, drawer, '故障')
      await waitFor(() => {
        const resetTags = drawer
          .getAllByText('连接重置')
          .filter((el) => el.closest('.ant-tag'))
        expect(resetTags.length).toBeGreaterThanOrEqual(1)
        expect(drawer.getByText(HELP_CONNECTION_RESET)).toBeInTheDocument()
        expect(drawer.getByText(ALERT_MSG)).toBeInTheDocument()
      })
    })
  })

  describe('JSON_ASSERT (14-04)', () => {
    const editEndpointWithAssert: endpointsApi.Endpoint = {
      id: 'ep-assert',
      method: 'POST',
      path: '/assert-api',
      pathType: 'EXACT',
      priority: 5,
      enabled: true,
      version: 1,
      config: {
        description: 'assert endpoint',
        responses: [
          {
            id: 'branch-default',
            enabled: true,
            isDefault: true,
            statusCode: 200,
            contentType: 'application/json',
            body: '{}',
          },
          {
            id: 'branch-assert',
            name: '带断言',
            enabled: true,
            isDefault: false,
            statusCode: 200,
            contentType: 'application/json',
            body: '{"ok":true}',
            bodyRule: {
              type: 'JSON_ASSERT',
              asserts: [{ path: '$.user.id', op: 'NOT_EMPTY' }],
            },
          },
        ],
      },
    }

    const editEndpointWithJsonPath: endpointsApi.Endpoint = {
      id: 'ep-json-path',
      method: 'POST',
      path: '/legacy-path',
      pathType: 'EXACT',
      priority: 5,
      enabled: true,
      version: 1,
      config: {
        responses: [
          {
            id: 'branch-default',
            enabled: true,
            isDefault: true,
            statusCode: 200,
            contentType: 'application/json',
            body: '{}',
          },
          {
            id: 'branch-legacy',
            name: '旧路径',
            enabled: true,
            isDefault: false,
            statusCode: 200,
            contentType: 'application/json',
            body: '{}',
            bodyRule: {
              type: 'JSON_PATH',
              value: '$.legacy.path',
              semanticMode: null,
            },
          },
        ],
      },
    }

    it('JSON_ASSERT: loads path_assert tier and round-trips asserts on save', async () => {
      const user = userEvent.setup()
      const updateSpy = vi
        .spyOn(endpointsApi, 'updateEndpoint')
        .mockResolvedValue({ ok: true, endpoint: editEndpointWithAssert })
      vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(editEndpointWithAssert)

      renderDrawer({ mode: 'edit', initialData: editEndpointWithAssert })
      const drawer = drawerRoot()

      await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-assert'))
      await waitFor(() => expect(drawer.getByText('带断言')).toBeInTheDocument())

      await user.click(drawer.getByText('带断言'))
      await user.click(drawer.getByRole('tab', { name: 'Body' }))

      await waitFor(() => {
        expect(drawer.getByTestId('body-tier-segmented')).toBeInTheDocument()
      })
      const tier = drawer.getByTestId('body-tier-segmented')
      expect(
        within(tier).getByText('路径断言').closest('.ant-segmented-item-selected'),
      ).toBeTruthy()
      expect(drawer.getByDisplayValue('$.user.id')).toBeInTheDocument()
      expect(drawer.getByText('$.user.id 非空')).toBeInTheDocument()
      expect(drawer.queryByText('(旧) 路径非空')).not.toBeInTheDocument()

      await user.click(saveButton())

      await waitFor(() => expect(updateSpy).toHaveBeenCalled())
      const payload = updateSpy.mock.calls[0][1]
      const assertBranch = payload.config.responses!.find((r) => r.id === 'branch-assert')
      expect(assertBranch?.bodyRule).toEqual({
        type: 'JSON_ASSERT',
        asserts: [{ path: '$.user.id', op: 'NOT_EMPTY' }],
      })
      expect(assertBranch?.bodyRule).not.toHaveProperty('value')
      expect(assertBranch?.bodyRule).not.toHaveProperty('semanticMode')
    })

    it('JSON_PATH: loads whole tier with Alert without auto-convert', async () => {
      const user = userEvent.setup()
      vi.spyOn(endpointsApi, 'getEndpoint').mockResolvedValue(editEndpointWithJsonPath)

      renderDrawer({ mode: 'edit', initialData: editEndpointWithJsonPath })
      const drawer = drawerRoot()

      await waitFor(() => expect(endpointsApi.getEndpoint).toHaveBeenCalledWith('ep-json-path'))
      await waitFor(() => expect(drawer.getByText('旧路径')).toBeInTheDocument())

      await user.click(drawer.getByText('旧路径'))
      await user.click(drawer.getByRole('tab', { name: 'Body' }))

      await waitFor(() => {
        expect(drawer.getByTestId('body-tier-segmented')).toBeInTheDocument()
      })
      const tier = drawer.getByTestId('body-tier-segmented')
      expect(
        within(tier).getByText('整段 Body').closest('.ant-segmented-item-selected'),
      ).toBeTruthy()
      expect(drawer.getByText('(旧) 路径非空')).toBeInTheDocument()
      expect(drawer.getByDisplayValue('$.legacy.path')).toBeInTheDocument()
      expect(drawer.getByTestId('legacy-json-path-convert')).toBeInTheDocument()
      expect(drawer.queryByRole('button', { name: /添加断言/ })).not.toBeInTheDocument()
    })
  })
})
