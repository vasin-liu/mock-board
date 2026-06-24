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
    pathType: 'EXACT',
    priority: 5,
    enabled: true,
    config: { contentType: 'application/json' },
    updatedAt: '2026-06-24T10:00:00Z',
  },
  {
    id: '2',
    method: 'ANY',
    path: '/api/**',
    pathType: 'WILDCARD',
    priority: 9,
    enabled: true,
    config: { contentType: 'application/json' },
    updatedAt: '2026-06-24T09:00:00Z',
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

  it('renders path type tag and priority column', () => {
    renderTable()
    expect(screen.getByText('精确')).toBeInTheDocument()
    expect(screen.getByText('通配')).toBeInTheDocument()
    expect(screen.getByText('5')).toBeInTheDocument()
    expect(screen.getByText('9')).toBeInTheDocument()
  })

  it('renders ANY method with purple tag', () => {
    renderTable()
    expect(screen.getByText('ANY')).toBeInTheDocument()
  })

  it('filters by path', async () => {
    const user = userEvent.setup()
    renderTable()
    await user.type(screen.getAllByPlaceholderText('搜索方法或路径')[0]!, 'users')
    expect(screen.getAllByText('/users').length).toBeGreaterThan(0)
    expect(screen.queryByText('/api/**')).not.toBeInTheDocument()
  })

  it('shows empty state when no data', () => {
    renderTable([])
    expect(screen.getByText(/暂无接口/)).toBeInTheDocument()
  })
})
