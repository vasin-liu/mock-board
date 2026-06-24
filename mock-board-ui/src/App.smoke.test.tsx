import { render, screen } from '@testing-library/react'
import { App as AntApp, ConfigProvider } from 'antd'
import { describe, expect, it, vi } from 'vitest'
import App from './App'

vi.mock('./api/endpoints', () => ({
  listEndpoints: vi.fn().mockResolvedValue([]),
  createEndpoint: vi.fn(),
}))

vi.mock('./api/settings', () => ({
  getSettings: vi.fn().mockResolvedValue({
    fallbackStatus: null,
    fallbackBody: null,
    fallbackContentType: null,
    updatedAt: null,
  }),
  updateSettings: vi.fn(),
}))

describe('App smoke', () => {
  it('renders the admin page title', async () => {
    render(
      <ConfigProvider>
        <AntApp>
          <App />
        </AntApp>
      </ConfigProvider>,
    )
    expect(await screen.findByRole('heading', { name: 'Mock 接口管理' })).toBeInTheDocument()
  })
})
