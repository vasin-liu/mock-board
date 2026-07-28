/**
 * ConfigMigrationPage Vitest — IMEX-05 / D-09 / D-16 / D-18 UI behaviors (11-09).
 */
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as endpointsApi from '../api/endpoints'
import * as imexApi from '../api/imex'
import { ConfigMigrationPage } from './ConfigMigrationPage'

vi.mock('../api/endpoints', async () => {
  const actual = await vi.importActual<typeof endpointsApi>('../api/endpoints')
  return { ...actual, listEndpoints: vi.fn() }
})

vi.mock('../api/imex', async () => {
  const actual = await vi.importActual<typeof imexApi>('../api/imex')
  return {
    ...actual,
    exportConfig: vi.fn(),
    previewImport: vi.fn(),
    commitImport: vi.fn(),
    downloadJson: vi.fn(),
  }
})

const SAMPLE_PACKAGE =
  '{"schemaVersion":1,"endpoints":[{"method":"GET","path":"/x","config":{"responses":[]}}]}'

function renderPage() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <MemoryRouter initialEntries={['/migration']}>
          <ConfigMigrationPage />
        </MemoryRouter>
      </AntApp>
    </ConfigProvider>,
  )
}

async function pasteAndPreview(user: ReturnType<typeof userEvent.setup>, packageJson = SAMPLE_PACKAGE) {
  await user.click(screen.getByRole('tab', { name: '粘贴 JSON' }))
  const paste = screen.getByLabelText('配置 JSON')
  fireEvent.change(paste, { target: { value: packageJson } })
  await user.click(screen.getByRole('button', { name: '预览导入' }))
  await waitFor(() => {
    expect(imexApi.previewImport).toHaveBeenCalled()
  })
}

describe('ConfigMigrationPage', () => {
  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  beforeEach(() => {
    vi.mocked(endpointsApi.listEndpoints).mockResolvedValue([
      {
        id: 'ep-1',
        method: 'GET',
        path: '/demo',
        pathType: 'EXACT',
        priority: 0,
        enabled: true,
        config: { responses: [] },
      },
    ])
    vi.mocked(imexApi.previewImport).mockResolvedValue({
      ok: true,
      preview: {
        conflicts: [],
        localEndpointCount: 1,
        conflictCount: 0,
      },
    })
    vi.mocked(imexApi.commitImport).mockResolvedValue({
      ok: true,
      result: {
        created: 1,
        overwritten: 0,
        skipped: 0,
        createdFromConflict: 0,
        settingsImported: true,
      },
    })
    vi.mocked(imexApi.exportConfig).mockResolvedValue({
      ok: true,
      document: { schemaVersion: 1, endpoints: [] },
    })
  })

  it('renders heading 配置迁移 and import Tabs 上传文件 / 粘贴 JSON', async () => {
    renderPage()
    expect(await screen.findByRole('heading', { name: '配置迁移' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: '上传文件' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: '粘贴 JSON' })).toBeInTheDocument()
  })

  it('exposes MERGE and REPLACE strategy radios; importSettings checkbox default checked', async () => {
    renderPage()
    await screen.findByText('导出')
    expect(screen.getByRole('radio', { name: '合并' })).toBeChecked()
    expect(screen.getByRole('radio', { name: '全量替换' })).not.toBeChecked()
    expect(screen.getByRole('checkbox', { name: '导入全局设置' })).toBeChecked()
  })

  it('hides export-selected when no row is selected', async () => {
    renderPage()
    await screen.findByText('导出')
    expect(screen.getByRole('button', { name: '导出全部' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: '导出选中' })).not.toBeInTheDocument()
  })

  it('shows slim conflict columns with default action 覆盖 after preview', async () => {
    const user = userEvent.setup()
    vi.mocked(imexApi.previewImport).mockResolvedValue({
      ok: true,
      preview: {
        conflicts: [
          {
            conflictKey: 'ck-1',
            type: 'PATH_METHOD',
            method: 'GET',
            path: '/demo',
            defaultAction: 'OVERWRITE',
          },
        ],
        localEndpointCount: 1,
        conflictCount: 1,
      },
    })
    renderPage()
    await screen.findByText('导出')
    await pasteAndPreview(user)

    expect(screen.getByText('冲突预览')).toBeInTheDocument()
    expect(screen.getByText('冲突类型')).toBeInTheDocument()
    expect(screen.getByText('动作')).toBeInTheDocument()
    expect(screen.getByText('路径冲突')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: '冲突动作 GET /demo' })).toBeInTheDocument()
    // Ant Select shows selected label text (defaultAction OVERWRITE → 覆盖)
    expect(screen.getByText('覆盖')).toBeInTheDocument()
  })

  it('requires confirm word 替换 before REPLACE strategy submit (D-09)', async () => {
    const user = userEvent.setup()
    renderPage()

    await screen.findByText('导出')

    await user.click(screen.getByRole('radio', { name: '全量替换' }))
    await pasteAndPreview(user)

    await user.click(screen.getByRole('button', { name: '确认替换' }))

    const confirmInput = await screen.findByLabelText('确认词')
    const dialog = screen.getByRole('dialog')
    const modalOk = within(dialog).getByRole('button', { name: '确认替换' })
    expect(modalOk).toBeDisabled()

    await user.type(confirmInput, '替换x')
    expect(modalOk).toBeDisabled()

    await user.clear(confirmInput)
    await user.type(confirmInput, '替换')
    await waitFor(() => {
      expect(modalOk).not.toBeDisabled()
    })
  })

  it('REPLACE hides conflict action Selects and commits resolutions [] (D-05/D-06)', async () => {
    const user = userEvent.setup()
    vi.mocked(imexApi.previewImport).mockResolvedValue({
      ok: true,
      preview: {
        conflicts: [
          {
            conflictKey: 'ck-replace',
            type: 'PATH_METHOD',
            method: 'GET',
            path: '/demo',
            defaultAction: 'OVERWRITE',
          },
        ],
        localEndpointCount: 3,
        conflictCount: 1,
      },
    })
    renderPage()
    await screen.findByText('导出')
    await user.click(screen.getByRole('radio', { name: '全量替换' }))
    await pasteAndPreview(user)

    expect(screen.getByText(/全量替换将删除本地全部端点（共 3 个）/)).toBeInTheDocument()
    expect(screen.getByText('路径冲突')).toBeInTheDocument()
    expect(screen.queryByRole('combobox', { name: /冲突动作/ })).not.toBeInTheDocument()
    expect(screen.queryByText('动作')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: '确认替换' }))
    const confirmInput = await screen.findByLabelText('确认词')
    await user.type(confirmInput, '替换')
    const dialog = screen.getByRole('dialog')
    await waitFor(() => {
      expect(within(dialog).getByRole('button', { name: '确认替换' })).not.toBeDisabled()
    })
    await user.click(within(dialog).getByRole('button', { name: '确认替换' }))

    await waitFor(() => {
      expect(imexApi.commitImport).toHaveBeenCalled()
    })
    expect(imexApi.commitImport).toHaveBeenCalledWith(
      expect.objectContaining({
        strategy: 'REPLACE',
        resolutions: [],
      }),
    )
  })

  it('shows success Alert with counts and stays on page after commit (D-16)', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('导出')
    await pasteAndPreview(user)

    await user.click(screen.getByRole('button', { name: '确认导入' }))

    expect(await screen.findByText('导入成功，配置已即时生效')).toBeInTheDocument()
    expect(screen.getByText(/新增 1 · 覆盖 0 · 跳过 0 · 新建 0/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '配置迁移' })).toBeInTheDocument()
    expect(screen.getByText('导出')).toBeInTheDocument()
  })

  it('shows ProblemDetail error Alert with detail and errors[] messages', async () => {
    const user = userEvent.setup()
    vi.mocked(imexApi.previewImport).mockResolvedValue({
      ok: false,
      status: 400,
      detail: '配置包校验失败',
      code: 'IMEX_VALIDATION',
      errors: [{ path: 'endpoints[0].path', message: '路径不能为空' }],
    })
    renderPage()
    await screen.findByText('导出')
    await pasteAndPreview(user)

    expect(await screen.findByText('预览失败')).toBeInTheDocument()
    expect(screen.getByText('配置包校验失败')).toBeInTheDocument()
    expect(screen.getByText(/endpoints\[0\]\.path: 路径不能为空/)).toBeInTheDocument()
  })
})
