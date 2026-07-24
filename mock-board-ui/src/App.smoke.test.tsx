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

vi.mock('./api/imex', () => ({
  exportConfig: vi.fn(),
  previewImport: vi.fn(),
  commitImport: vi.fn(),
  downloadJson: vi.fn(),
}))

vi.mock('./api/openapi', () => ({
  previewOpenApi: vi.fn(),
  importOpenApi: vi.fn(),
}))

describe('App smoke', () => {
  it('renders the admin page title and 配置迁移 / OpenAPI 导入 nav', async () => {
    render(
      <ConfigProvider>
        <AntApp>
          <App />
        </AntApp>
      </ConfigProvider>,
    )
    expect(await screen.findByRole('heading', { name: 'Mock 接口管理' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /配置迁移/ })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /OpenAPI 导入/ })).toBeInTheDocument()
  })
})
