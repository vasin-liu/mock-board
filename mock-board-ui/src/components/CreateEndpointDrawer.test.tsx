import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as endpointsApi from '../api/endpoints'
import { CreateEndpointDrawer } from './CreateEndpointDrawer'

const existing: endpointsApi.Endpoint[] = [
  {
    id: '1',
    method: 'GET',
    path: '/dup',
    pathType: 'EXACT',
    priority: 5,
    enabled: true,
    config: {},
  },
]

function renderDrawer(onCreated = vi.fn()) {
  return {
    onCreated,
    ...render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <AntApp>
          <CreateEndpointDrawer onCreated={onCreated} existingEndpoints={existing} />
        </AntApp>
      </ConfigProvider>,
    ),
  }
}

function openButton() {
  return screen.getByRole('button', { name: /新建接口/ })
}

function drawerRoot() {
  return within(screen.getByRole('dialog'))
}

function saveButton() {
  return screen.getByRole('button', { name: /保\s*存/ })
}

describe('CreateEndpointDrawer', () => {
  afterEach(() => {
    cleanup()
  })

  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('opens drawer with four tabs', async () => {
    const user = userEvent.setup()
    renderDrawer()
    await user.click(openButton())
    const drawer = drawerRoot()
    expect(drawer.getByText('新建接口')).toBeInTheDocument()
    expect(drawer.getByRole('tab', { name: '路径' })).toBeInTheDocument()
    expect(drawer.getByRole('tab', { name: 'Query' })).toBeInTheDocument()
    expect(drawer.getByRole('tab', { name: 'Header' })).toBeInTheDocument()
    expect(drawer.getByRole('tab', { name: 'Body' })).toBeInTheDocument()
  })

  it('shows validation for required path fields', async () => {
    const user = userEvent.setup()
    const createSpy = vi.spyOn(endpointsApi, 'createEndpoint')
    renderDrawer()
    await user.click(openButton())
    await waitFor(() => expect(screen.getByRole('dialog')).toBeInTheDocument())
    await user.click(saveButton())
    await waitFor(() => expect(createSpy).not.toHaveBeenCalled())
  })

  it('adds and removes query rule row', async () => {
    const user = userEvent.setup()
    renderDrawer()
    await user.click(openButton())
    const drawer = drawerRoot()
    await user.click(drawer.getByRole('tab', { name: 'Query' }))
    await user.click(drawer.getByRole('button', { name: /添加条件/ }))
    expect(drawer.getByLabelText('参数名')).toBeInTheDocument()
    await user.click(drawer.getByRole('button', { name: '删除条件' }))
    expect(drawer.queryByLabelText('参数名')).not.toBeInTheDocument()
  })

  it('shows body conditional input for JSONPath mode', async () => {
    const user = userEvent.setup()
    renderDrawer()
    await user.click(openButton())
    const drawer = drawerRoot()
    await user.click(drawer.getByRole('tab', { name: 'Body' }))
    await user.click(drawer.getByRole('combobox', { name: /匹配方式/ }))
    await user.click(screen.getByTitle('JSONPath'))
    expect(drawer.getByLabelText('JSONPath 表达式')).toBeInTheDocument()
  })

  it('shows server duplicate warning after create', async () => {
    const user = userEvent.setup()
    vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({
      ok: true,
      duplicateWarning: true,
    })
    renderDrawer()

    await user.click(openButton())
    const drawer = drawerRoot()
    fireEvent.change(drawer.getByPlaceholderText('/users'), { target: { value: '/unique' } })
    fireEvent.change(drawer.getByLabelText('Content-Type'), {
      target: { value: 'application/json' },
    })
    fireEvent.change(drawer.getByPlaceholderText('{"ok": true}'), {
      target: { value: '{"ok":true}' },
    })
    await user.click(saveButton())

    expect(
      await screen.findByText('已存在相同方法与路径的接口，请确认优先级与匹配条件是否正确'),
    ).toBeInTheDocument()
  })

  it('closes on successful create', async () => {
    const user = userEvent.setup()
    const onCreated = vi.fn()
    vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })
    renderDrawer(onCreated)

    await user.click(openButton())
    const drawer = drawerRoot()
    fireEvent.change(drawer.getByPlaceholderText('/users'), { target: { value: '/fresh' } })
    fireEvent.change(drawer.getByLabelText('Content-Type'), {
      target: { value: 'application/json' },
    })
    fireEvent.change(drawer.getByPlaceholderText('{"ok": true}'), {
      target: { value: '{"ok":true}' },
    })
    await user.click(saveButton())

    await waitFor(() => expect(onCreated).toHaveBeenCalledTimes(1))
  })
})
