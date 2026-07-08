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
      <ConfigProvider theme={{ token: { motion: false } }}>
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
    await user.click(drawer.getByText('模板'))
    const bodyField = await screen.findByTestId('monaco-mock')
    fireEvent.change(bodyField, { target: { value: "{{queryParam 'id'}}" } })
    await user.click(saveButton())

    await waitFor(() => expect(createSpy).toHaveBeenCalled())
    const payload = createSpy.mock.calls[0][0]
    expect(payload.config.responses![0].bodyMode).toBe('template')
  })

  describe('delayMs (06-03)', () => {
    it('renders delay field with label, presets, and clear in create mode', () => {
      renderDrawer()
      const drawer = drawerRoot()
      expect(drawer.getByText('响应延迟 (ms)')).toBeInTheDocument()
      expect(drawer.getByPlaceholderText('例如 500')).toBeInTheDocument()
      expect(drawer.getByRole('button', { name: '设置延迟 500 毫秒' })).toBeInTheDocument()
      expect(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' })).toBeInTheDocument()
      expect(drawer.getByRole('button', { name: '设置延迟 3000 毫秒' })).toBeInTheDocument()
      expect(drawer.getByRole('button', { name: '清除响应延迟' })).toBeInTheDocument()
      expect(
        drawer.getByText('保存后 Mock 面按配置等待再返回响应；留空表示无延迟'),
      ).toBeInTheDocument()
    })

    it('preset 500 sets delay value and shows orange sidebar tag', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()

      await user.click(drawer.getByRole('button', { name: '设置延迟 500 毫秒' }))

      await waitFor(() => {
        expect(drawer.getByText('延迟 500ms')).toBeInTheDocument()
      })
      const tag = drawer.getByText('延迟 500ms').closest('.ant-tag')
      expect(tag).toHaveClass('ant-tag-orange')
    })

    it('preset 1000 and 3000 update delay input', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()

      await user.click(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' }))
      await waitFor(() => {
        expect(drawer.getByDisplayValue('1000')).toBeInTheDocument()
      })

      await user.click(drawer.getByRole('button', { name: '设置延迟 3000 毫秒' }))
      await waitFor(() => {
        expect(drawer.getByDisplayValue('3000')).toBeInTheDocument()
      })
    })

    it('clear delay removes value and sidebar tag', async () => {
      const user = userEvent.setup()
      renderDrawer()
      const drawer = drawerRoot()

      await user.click(drawer.getByRole('button', { name: '设置延迟 500 毫秒' }))
      await waitFor(() => expect(drawer.getByText('延迟 500ms')).toBeInTheDocument())

      await user.click(drawer.getByRole('button', { name: '清除响应延迟' }))

      await waitFor(() => {
        expect(drawer.queryByText('延迟 500ms')).not.toBeInTheDocument()
      })
      expect(drawer.queryByDisplayValue('500')).not.toBeInTheDocument()
    })

    it('includes delayMs in POST payload when set', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/delay-api' } })
      await user.click(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' }))
      await user.click(saveButton())

      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      const payload = createSpy.mock.calls[0][0]
      expect(payload.config.responses![0].delayMs).toBe(1000)
    })

    it('omits delayMs from POST payload when cleared', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/no-delay' } })
      await user.click(drawer.getByRole('button', { name: '设置延迟 500 毫秒' }))
      await user.click(drawer.getByRole('button', { name: '清除响应延迟' }))
      await user.click(saveButton())

      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      const branch = createSpy.mock.calls[0][0].config.responses![0]
      expect(branch).not.toHaveProperty('delayMs')
    })

    it('blocks save when delay is below minimum', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/bad-delay' } })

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
      await waitFor(() => expect(drawer.getByText('延迟 2000ms')).toBeInTheDocument())

      await user.click(drawer.getByRole('button', { name: '复制分支' }))

      await waitFor(() => expect(drawer.getByText('分支 2')).toBeInTheDocument())
      const delayTags = drawer.getAllByText('延迟 2000ms')
      expect(delayTags.length).toBeGreaterThanOrEqual(2)
    })

    it('does not show warning when delay and status 500 are combined', async () => {
      const user = userEvent.setup()
      const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

      renderDrawer()
      const drawer = drawerRoot()
      fireEvent.change(drawer.getByPlaceholderText(/\/users/), { target: { value: '/fault-delay' } })
      await user.click(drawer.getByRole('button', { name: '500' }))
      await user.click(drawer.getByRole('button', { name: '设置延迟 1000 毫秒' }))
      await user.click(saveButton())

      await waitFor(() => expect(createSpy).toHaveBeenCalled())
      const payload = createSpy.mock.calls[0][0]
      expect(payload.config.responses![0].statusCode).toBe(500)
      expect(payload.config.responses![0].delayMs).toBe(1000)
      expect(screen.queryByText(/延迟.*状态码|状态码.*延迟/)).not.toBeInTheDocument()
    })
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
})
