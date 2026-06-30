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
  }: {
    value?: string
    onChange?: (v: string | undefined) => void
  }) => (
    <textarea
      data-testid="monaco-mock"
      aria-label="模板响应体"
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
    fireEvent.change(drawer.getByPlaceholderText('/users'), { target: { value: '/new-api' } })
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
      expect(screen.getByTestId('monaco-mock')).toBeInTheDocument()
    })
  })

  it('buildBranchPayload sends bodyMode template when responseBodyMode is template', async () => {
    const user = userEvent.setup()
    const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })

    renderDrawer()
    const drawer = drawerRoot()
    fireEvent.change(drawer.getByPlaceholderText('/users'), { target: { value: '/tpl-api' } })
    await user.click(drawer.getByText('模板'))
    const bodyField = await screen.findByTestId('monaco-mock')
    fireEvent.change(bodyField, { target: { value: "{{queryParam 'id'}}" } })
    await user.click(saveButton())

    await waitFor(() => expect(createSpy).toHaveBeenCalled())
    const payload = createSpy.mock.calls[0][0]
    expect(payload.config.responses![0].bodyMode).toBe('template')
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

    renderDrawer({ mode: 'edit', initialData: templateEndpoint })
    const drawer = drawerRoot()
    expect(drawer.getAllByText('模板').length).toBeGreaterThan(0)
    await user.click(drawer.getByRole('button', { name: '复制分支' }))

    await waitFor(() => expect(drawer.getByText('分支 2')).toBeInTheDocument())
    const templateTags = drawer.getAllByText('模板')
    expect(templateTags.length).toBeGreaterThanOrEqual(2)
  })
})
