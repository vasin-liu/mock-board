import { useCallback, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  Alert,
  App,
  Button,
  Card,
  Checkbox,
  Flex,
  Input,
  Select,
  Space,
  Table,
  Tabs,
  Tag,
  Typography,
  Upload,
} from 'antd'
import type { ColumnsType } from 'antd/es/table'
import type { TableProps, UploadProps } from 'antd'
import { InboxOutlined } from '@ant-design/icons'
import {
  importOpenApi,
  previewOpenApi,
  type OpenApiConflictAction,
  type OpenApiImportResult,
  type OpenApiOperationPreview,
  type OpenApiProblemError,
  type OpenApiSelection,
  type OpenApiWarningItem,
} from '../api/openapi'
import { METHOD_COLORS } from './EndpointTable'

const UNGROUPED = '未分组'

const ACTION_OPTIONS: { value: OpenApiConflictAction; label: string }[] = [
  { value: 'SKIP', label: '跳过' },
  { value: 'OVERWRITE', label: '覆盖' },
]

type ImportSource = 'upload' | 'paste'

function groupNameFor(op: OpenApiOperationPreview): string {
  const tags = op.tags?.filter((t) => t && t.trim()) ?? []
  return tags.length > 0 ? tags[0]! : UNGROUPED
}

function formatWarningLine(w: OpenApiWarningItem): string {
  if (w.message) return w.message
  const kind = w.kind ?? 'unknown'
  const loc = w.location ?? ''
  return loc ? `${kind}: ${loc}` : kind
}

/**
 * OpenAPI 导入 — upload/paste → preview → tag-grouped select → commit (UI-SPEC D-01–D-20).
 */
export function OpenApiImportPage() {
  const { message } = App.useApp()

  const [importTab, setImportTab] = useState<ImportSource>('upload')
  const [pasteText, setPasteText] = useState('')
  const [documentText, setDocumentText] = useState<string | null>(null)
  const [uploadFileName, setUploadFileName] = useState<string | null>(null)

  const [previewing, setPreviewing] = useState(false)
  const [committing, setCommitting] = useState(false)
  const [previewReady, setPreviewReady] = useState(false)
  const [operations, setOperations] = useState<OpenApiOperationPreview[]>([])
  const [warnings, setWarnings] = useState<OpenApiWarningItem[]>([])
  const [warningsExpanded, setWarningsExpanded] = useState(false)
  const [selectedKeys, setSelectedKeys] = useState<Set<string>>(new Set())
  const [actions, setActions] = useState<Record<string, OpenApiConflictAction>>({})

  const [errorTitle, setErrorTitle] = useState<string | null>(null)
  const [errorDetail, setErrorDetail] = useState<string | null>(null)
  const [errorItems, setErrorItems] = useState<OpenApiProblemError[]>([])
  const [successResult, setSuccessResult] = useState<OpenApiImportResult | null>(null)

  const invalidatePreview = useCallback(() => {
    setPreviewReady(false)
    setOperations([])
    setWarnings([])
    setWarningsExpanded(false)
    setSelectedKeys(new Set())
    setActions({})
  }, [])

  const clearAlerts = useCallback(() => {
    setErrorTitle(null)
    setErrorDetail(null)
    setErrorItems([])
    setSuccessResult(null)
  }, [])

  const setDocumentFromText = (text: string, fileName: string | null) => {
    setDocumentText(text.trim() ? text : null)
    setUploadFileName(fileName)
    invalidatePreview()
    clearAlerts()
  }

  const uploadProps: UploadProps = {
    accept: '.json,.yaml,.yml',
    maxCount: 1,
    disabled: committing,
    fileList: uploadFileName
      ? [{ uid: '-1', name: uploadFileName, status: 'done' }]
      : [],
    beforeUpload: (file) => {
      const name = file.name.toLowerCase()
      if (!(name.endsWith('.json') || name.endsWith('.yaml') || name.endsWith('.yml'))) {
        message.error('仅支持 .json、.yaml 或 .yml 文件')
        return Upload.LIST_IGNORE
      }
      void file.text().then((text) => {
        setDocumentFromText(text, file.name)
        setPasteText('')
      })
      return false
    },
    onRemove: () => {
      setDocumentFromText('', null)
      return true
    },
  }

  const handlePasteChange = (value: string) => {
    setPasteText(value)
    setDocumentText(value.trim() ? value : null)
    setUploadFileName(null)
    invalidatePreview()
    clearAlerts()
  }

  const resolveDocumentText = (): string | null => {
    if (importTab === 'paste') {
      return pasteText.trim() ? pasteText : null
    }
    return documentText
  }

  const hasDocument = Boolean(resolveDocumentText()?.trim())

  const groups = useMemo(() => {
    const map = new Map<string, OpenApiOperationPreview[]>()
    for (const op of operations) {
      const name = groupNameFor(op)
      const list = map.get(name) ?? []
      list.push(op)
      map.set(name, list)
    }
    // Stable order: named tags first (insertion), 未分组 last
    const entries = [...map.entries()]
    entries.sort(([a], [b]) => {
      if (a === UNGROUPED) return 1
      if (b === UNGROUPED) return -1
      return 0
    })
    return entries
  }, [operations])

  const selectedCount = selectedKeys.size
  const totalCount = operations.length
  const commitEnabled = previewReady && selectedCount >= 1 && !committing && !successResult

  const groupSelectionState = (ops: OpenApiOperationPreview[]) => {
    const selected = ops.filter((op) => selectedKeys.has(op.key)).length
    return {
      checked: selected === ops.length && ops.length > 0,
      indeterminate: selected > 0 && selected < ops.length,
    }
  }

  const toggleGroup = (ops: OpenApiOperationPreview[], selectAll: boolean) => {
    setSelectedKeys((prev) => {
      const next = new Set(prev)
      for (const op of ops) {
        if (selectAll) next.add(op.key)
        else next.delete(op.key)
      }
      return next
    })
  }

  const handlePreview = async () => {
    clearAlerts()
    invalidatePreview()

    const raw = resolveDocumentText()
    if (!raw?.trim()) {
      if (importTab === 'paste') {
        message.error('请粘贴有效的 OpenAPI 文档')
      } else {
        message.error('请先上传或粘贴 OpenAPI 文档')
      }
      return
    }

    setPreviewing(true)
    try {
      const result = await previewOpenApi({
        content: raw,
        filename: uploadFileName,
      })
      if (!result.ok) {
        setErrorTitle('预览失败')
        setErrorDetail(result.detail ?? '预览失败')
        setErrorItems(result.errors ?? [])
        return
      }
      const ops = result.preview.operations ?? []
      const warns = result.preview.warnings ?? []
      setOperations(ops)
      setWarnings(warns)
      setSelectedKeys(new Set(ops.map((o) => o.key)))
      const defaults: Record<string, OpenApiConflictAction> = {}
      for (const op of ops) {
        if (op.exists) {
          defaults[op.key] = op.defaultAction ?? 'SKIP'
        }
      }
      setActions(defaults)
      setDocumentText(raw)
      setPreviewReady(true)
    } catch {
      setErrorTitle('预览失败')
      setErrorDetail('导入服务暂时不可用，请稍后重试')
      message.error('导入服务暂时不可用，请稍后重试')
    } finally {
      setPreviewing(false)
    }
  }

  const handleCommit = async () => {
    const raw = documentText
    if (!raw || !previewReady || selectedCount < 1) return

    setCommitting(true)
    clearAlerts()
    try {
      const selections: OpenApiSelection[] = operations.map((op) => ({
        key: op.key,
        selected: selectedKeys.has(op.key),
        action: op.exists ? (actions[op.key] ?? 'SKIP') : null,
      }))
      const result = await importOpenApi({ content: raw, selections })
      if (!result.ok) {
        // 4xx / validation → transaction rolled back; 5xx → commit may have partially applied (D-09/D-10)
        const maybeWritten = result.status >= 500
        setErrorTitle(
          maybeWritten
            ? '导入失败，数据可能已写入，请刷新列表确认'
            : '导入失败，数据库未更改',
        )
        setErrorDetail(result.detail ?? '导入失败')
        setErrorItems(result.errors ?? [])
        return
      }
      setSuccessResult(result.result)
    } catch {
      setErrorTitle('导入失败，数据可能已写入，请刷新列表确认')
      setErrorDetail('导入服务暂时不可用，请稍后重试')
      message.error('导入服务暂时不可用，请稍后重试')
    } finally {
      setCommitting(false)
    }
  }

  const handleReset = () => {
    setPasteText('')
    setDocumentText(null)
    setUploadFileName(null)
    setImportTab('upload')
    invalidatePreview()
    clearAlerts()
  }

  const columns: ColumnsType<OpenApiOperationPreview> = [
    {
      title: '方法',
      dataIndex: 'method',
      key: 'method',
      width: 90,
      render: (method: string) => (
        <Tag color={METHOD_COLORS[method] ?? 'default'}>{method}</Tag>
      ),
    },
    {
      title: '路径',
      dataIndex: 'path',
      key: 'path',
    },
    {
      title: 'operationId',
      dataIndex: 'operationId',
      key: 'operationId',
      render: (id: string | null | undefined) =>
        id ? (
          id
        ) : (
          <Typography.Text type="secondary">—</Typography.Text>
        ),
    },
    {
      title: '状态码',
      dataIndex: 'statusCodes',
      key: 'statusCodes',
      render: (codes: string[] | null | undefined) => (
        <Space size={4} wrap>
          {(codes ?? []).map((c) => (
            <Tag key={c}>{c}</Tag>
          ))}
        </Space>
      ),
    },
    {
      title: '冲突',
      key: 'conflict',
      width: 90,
      render: (_: unknown, row: OpenApiOperationPreview) =>
        row.exists ? <Tag color="orange">已存在</Tag> : null,
    },
    {
      title: '动作',
      key: 'action',
      width: 140,
      render: (_: unknown, row: OpenApiOperationPreview) => {
        if (!row.exists) return null
        return (
          <Select
            style={{ width: '100%' }}
            options={ACTION_OPTIONS}
            value={actions[row.key] ?? 'SKIP'}
            disabled={committing}
            onChange={(v: OpenApiConflictAction) =>
              setActions((prev) => ({ ...prev, [row.key]: v }))
            }
            aria-label={`冲突动作 ${row.method} ${row.path}`}
          />
        )
      },
    },
  ]

  const inputsDisabled = committing || previewing

  return (
    <>
      <Typography.Title level={4} style={{ marginTop: 0, marginBottom: 8 }}>
        OpenAPI 导入
      </Typography.Title>
      <Typography.Paragraph type="secondary" style={{ marginBottom: 24 }}>
        从 OpenAPI 3.x 规范批量生成 Mock 端点草稿。解析后勾选要导入的接口；导入成功后立即生效，可自行返回接口列表查看。
      </Typography.Paragraph>

      <Card title="导入">
        <Tabs
          activeKey={importTab}
          onChange={(key) => setImportTab(key as ImportSource)}
          items={[
            {
              key: 'upload',
              label: '上传文件',
              children: (
                <Upload.Dragger {...uploadProps} aria-label="上传 OpenAPI 文档">
                  <p className="ant-upload-drag-icon">
                    <InboxOutlined />
                  </p>
                  <p className="ant-upload-text">
                    点击或拖拽上传 OpenAPI 文档（.json / .yaml / .yml）
                  </p>
                </Upload.Dragger>
              ),
            },
            {
              key: 'paste',
              label: '粘贴文档',
              children: (
                <Input.TextArea
                  rows={12}
                  value={pasteText}
                  disabled={inputsDisabled}
                  onChange={(e) => handlePasteChange(e.target.value)}
                  placeholder="在此粘贴 OpenAPI 3.x JSON 或 YAML…"
                  aria-label="OpenAPI 文档"
                  style={{
                    fontFamily:
                      'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace',
                  }}
                />
              ),
            },
          ]}
        />

        <Typography.Paragraph type="secondary" style={{ marginTop: 8, marginBottom: 0 }}>
          单份文档上限 10 MB（与配置迁移共用）。
        </Typography.Paragraph>

        <Space style={{ marginTop: 16 }} wrap>
          <Button
            type="primary"
            loading={previewing}
            disabled={!hasDocument || committing}
            onClick={() => void handlePreview()}
          >
            解析预览
          </Button>
          <Button disabled={committing} onClick={handleReset}>
            重新选择
          </Button>
        </Space>

        {errorTitle ? (
          <Alert
            type="error"
            showIcon
            style={{ marginTop: 16 }}
            title={errorTitle}
            description={
              <Flex vertical gap={4}>
                {errorDetail ? <span>{errorDetail}</span> : null}
                {errorItems.map((e, i) => (
                  <Typography.Text type="danger" key={`${e.path ?? ''}-${i}`}>
                    {e.path ? `${e.path}: ${e.message ?? ''}` : (e.message ?? '')}
                  </Typography.Text>
                ))}
              </Flex>
            }
          />
        ) : null}

        {previewReady && warnings.length > 0 ? (
          <Alert
            type="warning"
            showIcon
            style={{ marginTop: 16 }}
            title="部分特性已跳过，不影响已列出的 HTTP 操作导入"
            description={
              <div>
                <span>共 {warnings.length} 条提示。</span>
                <Button
                  type="link"
                  size="small"
                  onClick={() => setWarningsExpanded((v) => !v)}
                  aria-label={warningsExpanded ? '收起' : '展开详情'}
                >
                  {warningsExpanded ? '收起' : '展开详情'}
                </Button>
                {warningsExpanded ? (
                  <ul style={{ margin: '8px 0 0', paddingLeft: 20 }}>
                    {warnings.map((w, i) => (
                      <li key={`${w.kind}-${w.location}-${i}`}>{formatWarningLine(w)}</li>
                    ))}
                  </ul>
                ) : null}
              </div>
            }
          />
        ) : null}

        {previewReady ? (
          <div style={{ marginTop: 24 }}>
            <Typography.Text strong>操作预览</Typography.Text>
            {operations.length === 0 ? (
              <div style={{ marginTop: 8 }}>
                <Typography.Title level={5} style={{ marginBottom: 4 }}>
                  未解析到可导入的 HTTP 操作
                </Typography.Title>
                <Typography.Paragraph type="secondary">
                  请检查文档是否包含 paths，或是否仅含已跳过的不支持特性。
                </Typography.Paragraph>
              </div>
            ) : (
              <>
                <Typography.Paragraph type="secondary" style={{ marginTop: 8, marginBottom: 8 }}>
                  默认全选；可按分组或逐条取消勾选。已存在的接口默认跳过，可改为覆盖。
                </Typography.Paragraph>
                <Typography.Text type="secondary">
                  已选 {selectedCount} / {totalCount}
                </Typography.Text>

                <Flex vertical gap={16} style={{ marginTop: 8 }}>
                  {groups.map(([tagName, ops]) => {
                    const { checked, indeterminate } = groupSelectionState(ops)
                    return (
                      <div key={tagName}>
                        <Space size={8} style={{ marginBottom: 8 }}>
                          <Checkbox
                            checked={checked}
                            indeterminate={indeterminate}
                            disabled={committing}
                            aria-label={`全选分组 ${tagName}`}
                            onChange={(e) => toggleGroup(ops, e.target.checked)}
                          />
                          <Typography.Text strong>{tagName}</Typography.Text>
                        </Space>
                        <div aria-label={`操作预览 ${tagName}`}>
                          <Table<OpenApiOperationPreview>
                            rowKey="key"
                            size="small"
                            pagination={false}
                            columns={columns}
                            dataSource={ops}
                            rowSelection={
                              {
                                selectedRowKeys: ops
                                  .filter((op) => selectedKeys.has(op.key))
                                  .map((op) => op.key),
                                onChange: (keys) => {
                                  setSelectedKeys((prev) => {
                                    const next = new Set(prev)
                                    for (const op of ops) next.delete(op.key)
                                    for (const k of keys) next.add(String(k))
                                    return next
                                  })
                                },
                                getCheckboxProps: () => ({ disabled: committing }),
                                hideSelectAll: true,
                              } satisfies TableProps<OpenApiOperationPreview>['rowSelection']
                            }
                          />
                        </div>
                      </div>
                    )
                  })}
                </Flex>
              </>
            )}

            <div style={{ marginTop: 16 }}>
              <Button
                type="primary"
                loading={committing}
                disabled={!commitEnabled}
                onClick={() => void handleCommit()}
              >
                确认导入
              </Button>
            </div>
          </div>
        ) : (
          <div style={{ marginTop: 16 }}>
            <Button type="primary" disabled>
              确认导入
            </Button>
          </div>
        )}

        {successResult ? (
          <Alert
            type="success"
            showIcon
            style={{ marginTop: 16 }}
            title="导入成功，配置已即时生效"
            description={
              <Flex vertical gap={4}>
                <span>
                  新增 {successResult.created} · 覆盖 {successResult.overwritten} · 跳过{' '}
                  {successResult.skipped}
                </span>
                <span>
                  可前往
                  <Link to="/">「接口管理」</Link>
                  查看最新列表。
                </span>
              </Flex>
            }
          />
        ) : null}
      </Card>
    </>
  )
}
