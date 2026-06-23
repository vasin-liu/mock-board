import { render, screen } from '@testing-library/react'
import { App as AntApp, ConfigProvider } from 'antd'
import { describe, expect, it, vi } from 'vitest'
import App from './App'

vi.mock('./api/endpoints', () => ({
  listEndpoints: vi.fn().mockResolvedValue([]),
  createEndpoint: vi.fn(),
}))

describe('App smoke', () => {
  it('renders the admin page title', () => {
    render(
      <ConfigProvider>
        <AntApp>
          <App />
        </AntApp>
      </ConfigProvider>,
    )
    expect(screen.getByRole('heading', { name: 'Mock 接口管理' })).toBeInTheDocument()
  })
})
