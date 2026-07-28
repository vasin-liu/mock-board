/**
 * OpenApiImportPage Vitest — OAS-01..05 / D-01 / D-03–D-06 / D-13–D-14 / D-17 UI contract.
 */
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App as AntApp, ConfigProvider } from 'antd'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as openapiApi from '../api/openapi'
import { OpenApiImportPage } from './OpenApiImportPage'

vi.mock('../api/openapi', async () => {
  const actual = await vi.importActual<typeof openapiApi>('../api/openapi')
  return {
    ...actual,
    previewOpenApi: vi.fn(),
    importOpenApi: vi.fn(),
  }
})

const SAMPLE_DOC = '{"openapi":"3.0.3","paths":{"/pets":{"get":{"operationId":"listPets"}}}}'

const PREVIEW_OPS = {
  operations: [
    {
      key: 'GET /pets',
      method: 'GET',
      path: '/pets',
      operationId: 'listPets',
      tags: ['pets'],
      statusCodes: ['200'],
      exists: false,
      defaultAction: null,
    },
    {
      key: 'POST /pets',
      method: 'POST',
      path: '/pets',
      operationId: 'createPet',
      tags: ['pets'],
      statusCodes: ['201'],
      exists: true,
      defaultAction: 'SKIP' as const,
    },
    {
      key: 'GET /health',
      method: 'GET',
      path: '/health',
      operationId: null,
      tags: [],
      statusCodes: ['200'],
      exists: false,
      defaultAction: null,
    },
  ],
  warnings: [{ kind: 'callbacks', location: '/pets/{id}', message: null }],
}

function renderPage() {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }}>
      <AntApp>
        <MemoryRouter initialEntries={['/openapi']}>
          <OpenApiImportPage />
        </MemoryRouter>
      </AntApp>
    </ConfigProvider>,
  )
}

async function pasteAndPreview(
  user: ReturnType<typeof userEvent.setup>,
  doc = SAMPLE_DOC,
) {
  await user.click(screen.getByRole('tab', { name: '粘贴文档' }))
  const paste = screen.getByLabelText('OpenAPI 文档')
  fireEvent.change(paste, { target: { value: doc } })
  await user.click(screen.getByRole('button', { name: '解析预览' }))
  await waitFor(() => {
    expect(openapiApi.previewOpenApi).toHaveBeenCalled()
  })
}

describe('OpenApiImportPage', () => {
  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  beforeEach(() => {
    vi.mocked(openapiApi.previewOpenApi).mockResolvedValue({
      ok: true,
      preview: PREVIEW_OPS,
    })
    vi.mocked(openapiApi.importOpenApi).mockResolvedValue({
      ok: true,
      result: { created: 2, overwritten: 1, skipped: 1 },
    })
  })

  it('renders Tabs 上传 / 粘贴 and accepts yaml (D-03)', async () => {
    renderPage()
    expect(await screen.findByRole('heading', { name: 'OpenAPI 导入' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: '上传文件' })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: '粘贴文档' })).toBeInTheDocument()
    expect(
      screen.getByText(/点击或拖拽上传 OpenAPI 文档（\.json \/ \.yaml \/ \.yml）/),
    ).toBeInTheDocument()
  })

  it('defaults all operations selected (D-05)', async () => {
    const user = userEvent.setup()
    renderPage()
    await pasteAndPreview(user)

    expect(screen.getByText('操作预览')).toBeInTheDocument()
    expect(screen.getAllByText('方法').length).toBeGreaterThanOrEqual(1)
    expect(screen.getAllByText('路径').length).toBeGreaterThanOrEqual(1)
    expect(screen.getAllByText('operationId').length).toBeGreaterThanOrEqual(1)
    expect(screen.getAllByText('状态码').length).toBeGreaterThanOrEqual(1)
    expect(screen.getByText('已选 3 / 3')).toBeInTheDocument()
  })

  it('groups by tags with 未分组 for untagged ops (D-06)', async () => {
    const user = userEvent.setup()
    renderPage()
    await pasteAndPreview(user)

    expect(screen.getByText('pets')).toBeInTheDocument()
    expect(screen.getByText('未分组')).toBeInTheDocument()
    expect(screen.getByText('/health')).toBeInTheDocument()
  })

  it('group checkbox toggles children and shows indeterminate (D-06)', async () => {
    const user = userEvent.setup()
    renderPage()
    await pasteAndPreview(user)

    const petsGroup = screen.getByLabelText('全选分组 pets') as HTMLInputElement
    expect(petsGroup).toBeChecked()
    expect(petsGroup.indeterminate).toBe(false)

    // Uncheck one row in pets group via table row checkbox
    const petsTable = screen.getByLabelText('操作预览 pets')
    const rowChecks = within(petsTable).getAllByRole('checkbox')
    await user.click(rowChecks[rowChecks.length - 1])

    await waitFor(() => {
      const group = screen.getByLabelText('全选分组 pets') as HTMLInputElement
      expect(group.indeterminate).toBe(true)
    })

    await user.click(screen.getByLabelText('全选分组 pets'))
    await waitFor(() => {
      const group = screen.getByLabelText('全选分组 pets') as HTMLInputElement
      expect(group).toBeChecked()
      expect(group.indeterminate).toBe(false)
    })

    const ungrouped = screen.getByLabelText('全选分组 未分组')
    expect(ungrouped).toBeChecked()
    await user.click(ungrouped)
    await waitFor(() => {
      expect(screen.getByLabelText('全选分组 未分组')).not.toBeChecked()
      expect(screen.getByText(/已选 2 \/ 3/)).toBeInTheDocument()
    })
  })

  it('invalidates preview on document change — UI-SPEC Rule 4', async () => {
    const user = userEvent.setup()
    renderPage()
    await pasteAndPreview(user)

    expect(screen.getByText('操作预览')).toBeInTheDocument()
    expect(screen.getByText('部分特性已跳过，不影响已列出的 HTTP 操作导入')).toBeInTheDocument()

    const paste = screen.getByLabelText('OpenAPI 文档')
    fireEvent.change(paste, { target: { value: SAMPLE_DOC + '\n' } })

    await waitFor(() => {
      expect(screen.queryByText('操作预览')).not.toBeInTheDocument()
      expect(
        screen.queryByText('部分特性已跳过，不影响已列出的 HTTP 操作导入'),
      ).not.toBeInTheDocument()
    })
    expect(screen.getByRole('button', { name: '确认导入' })).toBeDisabled()
  })

  it('shows 已存在 with default 跳过 conflict action (D-13/D-14)', async () => {
    const user = userEvent.setup()
    renderPage()
    await pasteAndPreview(user)

    expect(screen.getByText('已存在')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: '冲突动作 POST /pets' })).toBeInTheDocument()
    expect(screen.getByText('跳过')).toBeInTheDocument()
  })

  it('success Alert shows three counts and stays on /openapi (D-04)', async () => {
    const user = userEvent.setup()
    renderPage()
    await pasteAndPreview(user)

    await user.click(screen.getByRole('button', { name: '确认导入' }))

    expect(await screen.findByText('导入成功，配置已即时生效')).toBeInTheDocument()
    expect(screen.getByText('新增 2 · 覆盖 1 · 跳过 1')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'OpenAPI 导入' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /接口管理/ })).toHaveAttribute('href', '/')
  })

  it('ProblemDetail Alert on parse/validation failure (D-18)', async () => {
    const user = userEvent.setup()
    vi.mocked(openapiApi.previewOpenApi).mockResolvedValue({
      ok: false,
      status: 400,
      detail: '不支持 Swagger 2.0，请先转换为 OpenAPI 3.0 或 3.1',
      code: 'OAS_VALIDATION',
    })
    renderPage()
    await pasteAndPreview(user)

    expect(await screen.findByText('预览失败')).toBeInTheDocument()
    expect(
      screen.getByText('不支持 Swagger 2.0，请先转换为 OpenAPI 3.0 或 3.1'),
    ).toBeInTheDocument()
    expect(screen.queryByText('操作预览')).not.toBeInTheDocument()
  })

  it('commit validation failure says DB unchanged (D-09)', async () => {
    const user = userEvent.setup()
    vi.mocked(openapiApi.importOpenApi).mockResolvedValue({
      ok: false,
      status: 400,
      detail: 'OVERWRITE refused for multi-sibling path',
      code: 'OAS_VALIDATION',
    })
    renderPage()
    await pasteAndPreview(user)
    await user.click(screen.getByRole('button', { name: '确认导入' }))

    expect(await screen.findByText('导入失败，数据库未更改')).toBeInTheDocument()
    expect(screen.getByText('OVERWRITE refused for multi-sibling path')).toBeInTheDocument()
  })

  it('commit network/ambiguous failure says data may be written (D-10)', async () => {
    const user = userEvent.setup()
    vi.mocked(openapiApi.importOpenApi).mockRejectedValue(new Error('network down'))
    renderPage()
    await pasteAndPreview(user)
    await user.click(screen.getByRole('button', { name: '确认导入' }))

    expect(
      await screen.findByText('导入失败，数据可能已写入，请刷新列表确认'),
    ).toBeInTheDocument()
  })

  it('unsupported Alert expandable for callbacks/webhooks (D-17 / OAS-05)', async () => {
    const user = userEvent.setup()
    renderPage()
    await pasteAndPreview(user)

    expect(screen.getByText('部分特性已跳过，不影响已列出的 HTTP 操作导入')).toBeInTheDocument()
    expect(screen.getByText(/共 1 条提示/)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: '展开详情' }))
    expect(screen.getByText(/callbacks: \/pets\/\{id\}/)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: '收起' }))
    expect(screen.queryByText(/callbacks: \/pets\/\{id\}/)).not.toBeInTheDocument()
  })
})
