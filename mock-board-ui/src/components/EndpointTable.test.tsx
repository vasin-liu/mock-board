import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, describe, expect, it, vi } from 'vitest'
import * as endpointsApi from '../api/endpoints'
import type { Endpoint } from '../api/endpoints'
import { EndpointTable } from './EndpointTable'

vi.mock('../api/endpoints', async () => {
  const actual = await vi.importActual<typeof endpointsApi>('../api/endpoints')
  return {
    ...actual,
    deleteEndpoint: vi.fn(),
  }
})

const sample: Endpoint[] = [
  {
    id: '1',
    method: 'GET',
    path: '/users',
    pathType: 'EXACT',
    priority: 5,
    enabled: true,
    config: {
      contentType: 'application/json',
      description: 'user list',
      responses: [
        {
          id: 'b1',
          name: 'default-branch',
          enabled: true,
          isDefault: true,
          statusCode: 200,
          contentType: 'application/json',
          body: '{}',
        },
        {
          id: 'b2',
          name: 'vip-users',
          enabled: true,
          isDefault: false,
          statusCode: 201,
          contentType: 'application/json',
          body: '{}',
        },
      ],
    },
    updatedAt: '2026-06-24T10:00:00Z',
  },
  {
    id: '2',
    method: 'ANY',
    path: '/api/**',
    pathType: 'WILDCARD',
    priority: 9,
    enabled: true,
    config: {
      contentType: 'application/json',
      responses: [
        {
          id: 'b3',
          enabled: true,
          isDefault: true,
          statusCode: 200,
          contentType: 'application/json',
          body: '{}',
        },
      ],
    },
    updatedAt: '2026-06-24T09:00:00Z',
  },
]

function renderTable(
  data: Endpoint[] = sample,
  props: Partial<{
    onEdit: (endpoint: Endpoint) => void
    onToggleEnabled: (id: string, enabled: boolean) => Promise<void>
    onDeleted: () => void
  }> = {},
) {
  const onEdit = props.onEdit ?? vi.fn()
  const onToggleEnabled = props.onToggleEnabled ?? vi.fn().mockResolvedValue(undefined)
  const onDeleted = props.onDeleted ?? vi.fn()
  return {
    onEdit,
    onToggleEnabled,
    onDeleted,
    ...render(
      <ConfigProvider theme={{ token: { motion: false } }}>
        <AntApp>
          <MemoryRouter>
            <EndpointTable
              data={data}
              onEdit={onEdit}
              onToggleEnabled={onToggleEnabled}
              onDeleted={onDeleted}
            />
          </MemoryRouter>
        </AntApp>
      </ConfigProvider>,
    ),
  }
}

describe('EndpointTable', () => {
  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  it('renders path type tag and priority column', () => {
    renderTable()
    expect(screen.getByText('精确')).toBeInTheDocument()
    expect(screen.getByText('通配')).toBeInTheDocument()
    expect(screen.getByText('5')).toBeInTheDocument()
    expect(screen.getByText('9')).toBeInTheDocument()
  })

  it('renders branch count column', () => {
    renderTable()
    expect(screen.getByText('2 个分支')).toBeInTheDocument()
    expect(screen.getByText('1 个分支')).toBeInTheDocument()
  })

  it('renders ANY method with purple tag', () => {
    renderTable()
    expect(screen.getByText('ANY')).toBeInTheDocument()
  })

  it('filters by path', async () => {
    const user = userEvent.setup()
    renderTable()
    await user.type(screen.getByPlaceholderText('搜索方法、路径、描述或分支名'), 'users')
    expect(screen.getAllByText('/users').length).toBeGreaterThan(0)
    expect(screen.queryByText('/api/**')).not.toBeInTheDocument()
  })

  it('filters by branch name', async () => {
    const user = userEvent.setup()
    renderTable()
    await user.type(screen.getByPlaceholderText('搜索方法、路径、描述或分支名'), 'vip-users')
    expect(screen.getAllByText('/users').length).toBeGreaterThan(0)
    expect(screen.queryByText('/api/**')).not.toBeInTheDocument()
  })

  it('calls onToggleEnabled when Switch is clicked', async () => {
    const user = userEvent.setup()
    const { onToggleEnabled } = renderTable()
    const toggle = screen.getAllByRole('switch', { name: '启用接口' })[0]!
    await user.click(toggle)
    await waitFor(() => {
      expect(onToggleEnabled).toHaveBeenCalledWith('1', false)
    })
  })

  it('confirms delete and calls deleteEndpoint + onDeleted', async () => {
    const user = userEvent.setup()
    vi.mocked(endpointsApi.deleteEndpoint).mockResolvedValue(undefined)
    const { onDeleted } = renderTable()

    await user.click(screen.getAllByRole('button', { name: '删除接口' })[0]!)

    const confirmDialog = await screen.findByRole('dialog')
    expect(within(confirmDialog).getAllByText('确认删除接口？').length).toBeGreaterThan(0)
    expect(within(confirmDialog).getByText('GET /users')).toBeInTheDocument()

    await user.click(within(confirmDialog).getByRole('button', { name: /删\s*除/ }))

    await waitFor(() => {
      expect(endpointsApi.deleteEndpoint).toHaveBeenCalledWith('1')
      expect(onDeleted).toHaveBeenCalled()
    })
  })

  it('shows empty state when no data', () => {
    renderTable([])
    expect(screen.getByText(/暂无接口/)).toBeInTheDocument()
  })

  it('renders 查看日志 link with correct target', () => {
    renderTable()
    const links = screen.getAllByRole('link', { name: '查看此接口的调用日志' })
    expect(links[0]).toHaveAttribute('href', '/logs?endpointId=1')
    expect(links[0]).toHaveTextContent('查看日志')
  })
})
