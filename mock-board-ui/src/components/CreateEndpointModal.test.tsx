import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as endpointsApi from '../api/endpoints'
import { CreateEndpointModal } from './CreateEndpointModal'

function renderModal(onCreated = vi.fn()) {
  return {
    onCreated,
    ...render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <AntApp>
          <CreateEndpointModal onCreated={onCreated} />
        </AntApp>
      </ConfigProvider>,
    ),
  }
}

function openButton() {
  return screen.getAllByRole('button', { name: /新建接口/ })[0]!
}

function saveButton() {
  return screen.getByRole('button', { name: /保\s*存/ })
}

function fillBody(value: string) {
  fireEvent.change(screen.getByLabelText('响应体'), { target: { value } })
}

describe('CreateEndpointModal', () => {
  afterEach(() => {
    cleanup()
  })

  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('opens with defaults when clicking 新建接口', async () => {
    const user = userEvent.setup()
    renderModal()
    await user.click(openButton())
    expect(screen.getByRole('dialog', { name: '新建接口' })).toBeInTheDocument()
    expect(screen.getByLabelText('Content-Type')).toHaveValue('application/json')
  })

  it('shows required validation messages', async () => {
    const user = userEvent.setup()
    renderModal()
    await user.click(openButton())
    await user.click(saveButton())
    expect(await screen.findByText('请输入路径')).toBeInTheDocument()
    expect(screen.getByText('请输入响应体')).toBeInTheDocument()
  })

  it('rejects paths without a leading slash', async () => {
    const user = userEvent.setup()
    renderModal()
    await user.click(openButton())
    await user.type(screen.getByLabelText('路径'), 'users')
    await user.click(saveButton())
    expect(await screen.findByText('路径需以 / 开头')).toBeInTheDocument()
  })

  it('closes and calls onCreated on 201', async () => {
    const user = userEvent.setup()
    const onCreated = vi.fn()
    const createSpy = vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: true })
    renderModal(onCreated)

    await user.click(openButton())
    await user.type(screen.getByLabelText('路径'), '/live')
    fillBody('{"ok":true}')
    await user.click(saveButton())

    await waitFor(() => expect(createSpy).toHaveBeenCalledTimes(1))
    await waitFor(() => expect(onCreated).toHaveBeenCalledTimes(1))
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: '新建接口' })).toBeNull(),
    )
  })

  it('shows duplicate error only once on 409', async () => {
    const user = userEvent.setup()
    const createSpy = vi
      .spyOn(endpointsApi, 'createEndpoint')
      .mockResolvedValue({ ok: false, status: 409 })
    renderModal()

    await user.click(openButton())
    await user.type(screen.getByLabelText('路径'), '/dup')
    fillBody('{"dup":true}')
    await user.click(saveButton())

    expect(await screen.findByText('该「方法 + 路径」已存在，请修改后重试')).toBeInTheDocument()
    expect(createSpy).toHaveBeenCalledTimes(1)
    expect(screen.getAllByText('该「方法 + 路径」已存在，请修改后重试')).toHaveLength(1)
  })

  it('keeps modal open on 409 duplicate', async () => {
    const user = userEvent.setup()
    vi.spyOn(endpointsApi, 'createEndpoint').mockResolvedValue({ ok: false, status: 409 })
    renderModal()

    await user.click(openButton())
    await user.type(screen.getByLabelText('路径'), '/dup-other')
    fillBody('{"dup":true}')
    await user.click(saveButton())

    expect(await screen.findByText('该「方法 + 路径」已存在，请修改后重试')).toBeInTheDocument()
    expect(screen.getByRole('dialog', { name: '新建接口' })).toBeInTheDocument()
  })
})
