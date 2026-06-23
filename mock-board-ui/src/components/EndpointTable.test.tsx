import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { afterEach, describe, expect, it } from 'vitest'
import type { Endpoint } from '../api/endpoints'
import { EndpointTable } from './EndpointTable'

const sample: Endpoint[] = [
  {
    id: '1',
    method: 'GET',
    path: '/users',
    config: { contentType: 'application/json' },
  },
  {
    id: '2',
    method: 'POST',
    path: '/orders',
    config: { contentType: 'application/json' },
  },
]

function renderTable(data: Endpoint[] = sample) {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <EndpointTable data={data} />
      </AntApp>
    </ConfigProvider>,
  )
}

describe('EndpointTable', () => {
  afterEach(() => {
    cleanup()
  })

  it('renders all endpoint rows', () => {
    renderTable()
    expect(screen.getAllByText('/users').length).toBeGreaterThan(0)
    expect(screen.getAllByText('/orders').length).toBeGreaterThan(0)
  })

  it('filters by path', async () => {
    const user = userEvent.setup()
    renderTable()
    await user.type(screen.getAllByPlaceholderText('搜索方法或路径')[0]!, 'users')
    expect(screen.getAllByText('/users').length).toBeGreaterThan(0)
    expect(screen.queryByText('/orders')).not.toBeInTheDocument()
  })

  it('filters by method case-insensitively', async () => {
    const user = userEvent.setup()
    renderTable()
    await user.type(screen.getAllByPlaceholderText('搜索方法或路径')[0]!, 'post')
    expect(screen.getAllByText('/orders').length).toBeGreaterThan(0)
    expect(screen.queryByText('/users')).not.toBeInTheDocument()
  })

  it('restores rows when search is cleared', async () => {
    const user = userEvent.setup()
    renderTable()
    const search = screen.getAllByPlaceholderText('搜索方法或路径')[0]!
    await user.type(search, 'users')
    await user.clear(search)
    expect(screen.getAllByText('/users').length).toBeGreaterThan(0)
    expect(screen.getAllByText('/orders').length).toBeGreaterThan(0)
  })

  it('shows empty state when no data', () => {
    renderTable([])
    expect(screen.getByText(/暂无接口/)).toBeInTheDocument()
  })
})
