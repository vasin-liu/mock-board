import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  Alert,
  App,
  Button,
  Card,
  Checkbox,
  Empty,
  Flex,
  Input,
  Modal,
  Radio,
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
import { listEndpoints, type Endpoint } from '../api/endpoints'
import {
  buildBackupFilename,
  buildExportFilename,
  commitImport,
  downloadJson,
  exportConfig,
  previewImport,
  type ConflictAction,
  type ConflictItem,
  type ConfigPackageDocument,
  type ImportResult,
  type ImportStrategy,
  type Resolution,
} from '../api/imex'
import { METHOD_COLORS } from './EndpointTable'

const ACTION_OPTIONS: { value: ConflictAction; label: string }[] = [
  { value: 'OVERWRITE', label: '覆盖' },
  { value: 'SKIP', label: '跳过' },
  { value: 'CREATE', label: '新建' },
]

type ImportSource = 'upload' | 'paste'

/**
 * 配置迁移 — Export + Import per UI-SPEC (D-01–D-16).
 */
export function ConfigMigrationPage() {
  const { message } = App.useApp()

  // --- Export state ---
  const [endpoints, setEndpoints] = useState<Endpoint[]>([])
  const [loadingList, setLoadingList] = useState(true)
  const [selectedRowKeys, setSelectedRowKeys] = useState<React.Key[]>([])
  const [includeSettings, setIncludeSettings] = useState(true)
  const [anonymize, setAnonymize] = useState(false)
  const [exporting, setExporting] = useState(false)

  // --- Import state ---
  const [importTab, setImportTab] = useState<ImportSource>('upload')
  const [pasteText, setPasteText] = useState('')
  const [documentJson, setDocumentJson] = useState<string | null>(null)
  const [uploadFileName, setUploadFileName] = useState<string | null>(null)
  const [strategy, setStrategy] = useState<ImportStrategy>('MERGE')
  const [importSettings, setImportSettings] = useState(true)
  const [previewing, setPreviewing] = useState(false)
  const [committing, setCommitting] = useState(false)
  const [conflicts, setConflicts] = useState<ConflictItem[] | null>(null)
  const [localEndpointCount, setLocalEndpointCount] = useState(0)
  const [resolutions, setResolutions] = useState<Record<string, ConflictAction>>({})
  const [previewReady, setPreviewReady] = useState(false)
  const [errorTitle, setErrorTitle] = useState<string | null>(null)
  const [errorDetail, setErrorDetail] = useState<string | null>(null)
  const [errorItems, setErrorItems] = useState<{ path?: string; message?: string }[]>([])
  const [successResult, setSuccessResult] = useState<ImportResult | null>(null)
  const [replaceModalOpen, setReplaceModalOpen] = useState(false)
  const [confirmWord, setConfirmWord] = useState('')
  const [backupBeforeReplace, setBackupBeforeReplace] = useState(true)

  useEffect(() => {
    let cancelled = false
    ;(async () => {
      try {
        const list = await listEndpoints()
        if (!cancelled) {
          setEndpoints(list)
        }
      } catch {
        if (!cancelled) {
          message.error('接口列表加载失败')
        }
      } finally {
        if (!cancelled) {
          setLoadingList(false)
        }
      }
    })()
    return () => {
      cancelled = true
    }
  }, [message])

  const invalidatePreview = useCallback(() => {
    setConflicts(null)
    setResolutions({})
    setPreviewReady(false)
    setLocalEndpointCount(0)
  }, [])

  const clearAlerts = useCallback(() => {
    setErrorTitle(null)
    setErrorDetail(null)
    setErrorItems([])
    setSuccessResult(null)
  }, [])

  const exportColumns: ColumnsType<Endpoint> = useMemo(
    () => [
      {
        title: '方法',
        dataIndex: 'method',
        key: 'method',
        width: 100,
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
        title: '启用',
        dataIndex: 'enabled',
        key: 'enabled',
        width: 80,
        render: (enabled: boolean) => (enabled ? '是' : '否'),
      },
    ],
    [],
  )

  const rowSelection: TableProps<Endpoint>['rowSelection'] = {
    selectedRowKeys,
    onChange: (keys) => setSelectedRowKeys(keys),
  }

  const runExport = useCallback(
    async (endpointIds: string[] | undefined, filename: string) => {
      const result = await exportConfig({
        endpointIds,
        includeSettings,
        anonymize,
      })
      if (!result.ok) {
        return false
      }
      downloadJson(filename, result.document)
      return true
    },
    [anonymize, includeSettings],
  )

  const handleExportClick = async (endpointIds: string[] | undefined) => {
    setExporting(true)
    try {
      const ok = await runExport(endpointIds, buildExportFilename())
      if (ok) {
        message.success('已开始下载配置文件')
      } else {
        message.error('导出失败，请稍后重试')
      }
    } catch {
      message.error('导出失败，请稍后重试')
    } finally {
      setExporting(false)
    }
  }

  const handleExportAll = () => {
    void handleExportClick(undefined)
  }

  const handleExportSelected = () => {
    if (selectedRowKeys.length === 0) return
    void handleExportClick(selectedRowKeys.map(String))
  }

  const setDocumentFromText = (text: string, fileName: string | null) => {
    setDocumentJson(text)
    setUploadFileName(fileName)
    invalidatePreview()
    clearAlerts()
  }

  const uploadProps: UploadProps = {
    accept: '.json,application/json',
    maxCount: 1,
    fileList: uploadFileName
      ? [{ uid: '-1', name: uploadFileName, status: 'done' }]
      : [],
    beforeUpload: (file) => {
      const name = file.name.toLowerCase()
      if (!name.endsWith('.json')) {
        message.error('仅支持 .json 文件')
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
    setDocumentJson(value.trim() ? value : null)
    setUploadFileName(null)
    invalidatePreview()
    clearAlerts()
  }

  const handleStrategyChange = (next: ImportStrategy) => {
    setStrategy(next)
    invalidatePreview()
    clearAlerts()
  }

  const resolveDocumentText = (): string | null => {
    if (importTab === 'paste') {
      return pasteText.trim() ? pasteText : null
    }
    return documentJson
  }

  const handlePreview = async () => {
    clearAlerts()
    invalidatePreview()

    const raw = resolveDocumentText()
    if (!raw) {
      if (importTab === 'paste') {
        setErrorTitle('预览失败')
        setErrorDetail('请粘贴有效的配置 JSON')
      } else {
        setErrorTitle('预览失败')
        setErrorDetail('请先上传 .json 配置包')
      }
      return
    }

    let document: ConfigPackageDocument
    try {
      document = JSON.parse(raw) as ConfigPackageDocument
    } catch {
      setErrorTitle('预览失败')
      setErrorDetail('JSON 无法解析，请检查格式')
      return
    }

    setPreviewing(true)
    try {
      const result = await previewImport({ document, strategy })
      if (!result.ok) {
        setErrorTitle('预览失败')
        setErrorDetail(result.detail ?? '预览失败')
        setErrorItems(result.errors ?? [])
        return
      }
      const items = result.preview.conflicts ?? []
      setConflicts(items)
      setLocalEndpointCount(result.preview.localEndpointCount)
      const defaults: Record<string, ConflictAction> = {}
      for (const c of items) {
        defaults[c.conflictKey] = c.defaultAction ?? 'OVERWRITE'
      }
      setResolutions(defaults)
      setPreviewReady(true)
      setDocumentJson(raw)
    } catch {
      setErrorTitle('预览失败')
      setErrorDetail('导入服务暂时不可用，请稍后重试')
      message.error('导入服务暂时不可用，请稍后重试')
    } finally {
      setPreviewing(false)
    }
  }

  const buildResolutions = (): Resolution[] => {
    if (!conflicts) return []
    return conflicts.map((c) => ({
      conflictKey: c.conflictKey,
      action: resolutions[c.conflictKey] ?? 'OVERWRITE',
    }))
  }

  const doCommitImport = async () => {
    const raw = documentJson
    if (!raw) return
    let document: ConfigPackageDocument
    try {
      document = JSON.parse(raw) as ConfigPackageDocument
    } catch {
      setErrorTitle('导入失败，数据库未更改')
      setErrorDetail('JSON 无法解析，请检查格式')
      return
    }

    setCommitting(true)
    clearAlerts()
    try {
      const result = await commitImport({
        document,
        strategy,
        importSettings,
        resolutions: strategy === 'MERGE' ? buildResolutions() : [],
      })
      if (!result.ok) {
        setErrorTitle('导入失败，数据库未更改')
        setErrorDetail(result.detail ?? '导入失败')
        setErrorItems(result.errors ?? [])
        return
      }
      setSuccessResult(result.result)
      invalidatePreview()
      setReplaceModalOpen(false)
      setConfirmWord('')
    } catch {
      setErrorTitle('导入失败，数据库未更改')
      setErrorDetail('导入服务暂时不可用，请稍后重试')
      message.error('导入服务暂时不可用，请稍后重试')
    } finally {
      setCommitting(false)
    }
  }

  const handleMergeCommit = () => {
    void doCommitImport()
  }

  const handleReplaceOpen = () => {
    setConfirmWord('')
    setBackupBeforeReplace(true)
    setReplaceModalOpen(true)
  }

  const handleReplaceConfirm = async () => {
    if (confirmWord.trim() !== '替换') return

    if (backupBeforeReplace) {
      try {
        const ok = await runExport(undefined, buildBackupFilename())
        if (!ok) {
          message.error('备份下载失败，仍可继续替换')
        } else {
          message.success('已开始下载配置文件')
        }
      } catch {
        message.error('备份下载失败，仍可继续替换')
      }
    }

    await doCommitImport()
  }

  const handleResetImport = () => {
    setPasteText('')
    setDocumentJson(null)
    setUploadFileName(null)
    setImportTab('upload')
    setStrategy('MERGE')
    setImportSettings(true)
    invalidatePreview()
    clearAlerts()
    setReplaceModalOpen(false)
    setConfirmWord('')
    setBackupBeforeReplace(true)
  }

  const listEmpty = !loadingList && endpoints.length === 0
  const hasSelection = selectedRowKeys.length >= 1
  const confirmExact = confirmWord.trim() === '替换'
  const confirmMismatch = confirmWord.trim().length > 0 && !confirmExact

  const conflictColumns: ColumnsType<ConflictItem> = [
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
      title: '冲突类型',
      dataIndex: 'type',
      key: 'type',
      width: 120,
      render: (type: ConflictItem['type']) =>
        type === 'ID' ? (
          <Tag color="orange">ID 冲突</Tag>
        ) : (
          <Tag color="gold">路径冲突</Tag>
        ),
    },
    // REPLACE wipes all locals — MERGE action Selects would mislead (D-05 / IMEX WR-03)
    ...(strategy === 'MERGE'
      ? ([
          {
            title: '动作',
            key: 'action',
            width: 140,
            render: (_: unknown, row: ConflictItem) => (
              <Select
                style={{ width: '100%' }}
                options={ACTION_OPTIONS}
                value={resolutions[row.conflictKey] ?? 'OVERWRITE'}
                onChange={(v: ConflictAction) =>
                  setResolutions((prev) => ({ ...prev, [row.conflictKey]: v }))
                }
                aria-label={`冲突动作 ${row.method} ${row.path}`}
              />
            ),
          },
        ] as ColumnsType<ConflictItem>)
      : []),
  ]

  return (
    <>
      <Typography.Title level={4} style={{ marginTop: 0, marginBottom: 8 }}>
        配置迁移
      </Typography.Title>
      <Typography.Paragraph type="secondary" style={{ marginBottom: 24 }}>
        备份、迁移或合并 Mock 配置 JSON。导入成功后立即生效；完成后可自行返回接口列表查看。
      </Typography.Paragraph>
      <Flex vertical gap={24}>
        <Card title="导出">
          <Typography.Paragraph type="secondary" style={{ marginBottom: 8 }}>
            勾选要导出的接口；不勾选则「导出全部」。
          </Typography.Paragraph>
          {listEmpty ? (
            <Empty
              description={
                <span>
                  暂无接口可导出
                  <br />
                  请先在「接口管理」创建接口。
                </span>
              }
              style={{ marginBottom: 16 }}
            />
          ) : (
            <Table<Endpoint>
              rowKey="id"
              size="small"
              loading={loadingList}
              columns={exportColumns}
              dataSource={endpoints}
              rowSelection={rowSelection}
              pagination={false}
              style={{ marginBottom: 16 }}
              aria-label="导出接口列表"
            />
          )}
          <Space orientation="vertical" size={8} style={{ width: '100%' }}>
            <Checkbox
              checked={includeSettings}
              onChange={(e) => setIncludeSettings(e.target.checked)}
              aria-label="包含全局设置"
            >
              包含全局设置
            </Checkbox>
            <div>
              <Typography.Text strong style={{ marginRight: 8 }}>
                端点 ID
              </Typography.Text>
              <Radio.Group
                value={anonymize ? 'anonymize' : 'preserve'}
                onChange={(e) => setAnonymize(e.target.value === 'anonymize')}
                aria-label="端点 ID"
              >
                <Radio value="preserve">保留 ID</Radio>
                <Radio value="anonymize">匿名化</Radio>
              </Radio.Group>
              {anonymize ? (
                <Typography.Paragraph type="secondary" style={{ marginTop: 8, marginBottom: 0 }}>
                  分享配置时使用：导出时重新生成端点与分支 ID，避免泄露本机 UUID。
                </Typography.Paragraph>
              ) : null}
            </div>
            <Space>
              {hasSelection ? (
                <>
                  <Button
                    type="primary"
                    loading={exporting}
                    disabled={listEmpty}
                    onClick={handleExportSelected}
                  >
                    导出选中
                  </Button>
                  <Button loading={exporting} disabled={listEmpty} onClick={handleExportAll}>
                    导出全部
                  </Button>
                </>
              ) : (
                <Button
                  type="primary"
                  loading={exporting}
                  disabled={listEmpty}
                  onClick={handleExportAll}
                >
                  导出全部
                </Button>
              )}
            </Space>
          </Space>
        </Card>

        <Card title="导入">
          <Tabs
            activeKey={importTab}
            onChange={(key) => setImportTab(key as ImportSource)}
            items={[
              {
                key: 'upload',
                label: '上传文件',
                children: (
                  <Upload.Dragger {...uploadProps} aria-label="上传 JSON 配置包">
                    <p className="ant-upload-drag-icon">
                      <InboxOutlined />
                    </p>
                    <p className="ant-upload-text">点击或拖拽上传 .json 配置包</p>
                  </Upload.Dragger>
                ),
              },
              {
                key: 'paste',
                label: '粘贴 JSON',
                children: (
                  <Input.TextArea
                    rows={12}
                    value={pasteText}
                    onChange={(e) => handlePasteChange(e.target.value)}
                    placeholder="在此粘贴导出的配置 JSON…"
                    aria-label="配置 JSON"
                    style={{ fontFamily: 'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace' }}
                  />
                ),
              },
            ]}
          />

          <div style={{ marginTop: 16 }}>
            <Typography.Text strong style={{ marginRight: 8 }}>
              导入策略
            </Typography.Text>
            <Radio.Group
              value={strategy}
              onChange={(e) => handleStrategyChange(e.target.value as ImportStrategy)}
              aria-label="导入策略"
            >
              <Radio value="MERGE">合并</Radio>
              <Radio value="REPLACE">全量替换</Radio>
            </Radio.Group>
            <Typography.Paragraph type="secondary" style={{ marginTop: 8, marginBottom: 8 }}>
              {strategy === 'MERGE'
                ? '按 ID 优先、其次 method+path 对齐冲突；默认可逐条覆盖。'
                : '删除本地全部端点后写入文件内容。须输入确认词「替换」。调用日志不会被删除。'}
            </Typography.Paragraph>
            <Checkbox
              checked={importSettings}
              onChange={(e) => setImportSettings(e.target.checked)}
              aria-label="导入全局设置"
            >
              导入全局设置
            </Checkbox>
          </div>

          <Space style={{ marginTop: 16 }} wrap>
            <Button type="primary" loading={previewing} onClick={() => void handlePreview()}>
              预览导入
            </Button>
            <Button onClick={handleResetImport}>重新选择文件</Button>
          </Space>

          {errorTitle ? (
            <Alert
              type="error"
              showIcon
              style={{ marginTop: 16 }}
              message={errorTitle}
              description={
                <div>
                  {errorDetail ? <div>{errorDetail}</div> : null}
                  {errorItems.length > 0 ? (
                    <ul style={{ margin: '8px 0 0', paddingLeft: 20 }}>
                      {errorItems.map((err, i) => (
                        <li key={`${err.path ?? ''}-${i}`}>
                          <Typography.Text type="danger">
                            {err.path ? `${err.path}: ` : ''}
                            {err.message}
                          </Typography.Text>
                        </li>
                      ))}
                    </ul>
                  ) : null}
                </div>
              }
            />
          ) : null}

          {previewReady && conflicts ? (
            <div style={{ marginTop: 16 }}>
              <Typography.Text strong>冲突预览</Typography.Text>
              {strategy === 'REPLACE' ? (
                <Alert
                  type="warning"
                  showIcon
                  style={{ marginTop: 8, marginBottom: 8 }}
                  message={`全量替换将删除本地全部端点（共 ${localEndpointCount} 个），再写入文件中的端点。`}
                />
              ) : null}
              {conflicts.length === 0 ? (
                <Typography.Paragraph type="secondary" style={{ marginTop: 8 }}>
                  未发现冲突。可确认导入。
                </Typography.Paragraph>
              ) : (
                <Table<ConflictItem>
                  rowKey="conflictKey"
                  size="small"
                  style={{ marginTop: 8 }}
                  pagination={false}
                  columns={conflictColumns}
                  dataSource={conflicts}
                />
              )}
              <div style={{ marginTop: 16 }}>
                {strategy === 'MERGE' ? (
                  <Button
                    type="primary"
                    loading={committing}
                    disabled={!!successResult}
                    onClick={handleMergeCommit}
                  >
                    确认导入
                  </Button>
                ) : (
                  <Button
                    type="primary"
                    danger
                    disabled={!!successResult}
                    onClick={handleReplaceOpen}
                  >
                    确认替换
                  </Button>
                )}
              </div>
            </div>
          ) : null}

          {successResult ? (
            <Alert
              type="success"
              showIcon
              style={{ marginTop: 16 }}
              message="导入成功，配置已即时生效"
              description={
                <div>
                  <div>
                    {`新增 ${successResult.created} · 覆盖 ${successResult.overwritten} · 跳过 ${successResult.skipped} · 新建 ${successResult.createdFromConflict}`}
                  </div>
                  {successResult.settingsImported ? (
                    <div style={{ marginTop: 4 }}>全局设置已更新</div>
                  ) : null}
                  <div style={{ marginTop: 8 }}>
                    <Link to="/">可前往「接口管理」查看最新列表。</Link>
                  </div>
                </div>
              }
            />
          ) : null}
        </Card>
      </Flex>

      <Modal
        title="确认全量替换？"
        open={replaceModalOpen}
        onCancel={() => {
          setReplaceModalOpen(false)
          setConfirmWord('')
        }}
        okText="确认替换"
        cancelText="取消"
        okButtonProps={{
          danger: true,
          disabled: !confirmExact,
          loading: committing,
        }}
        onOk={() => void handleReplaceConfirm()}
        destroyOnHidden
      >
        <Typography.Paragraph>
          此操作不可撤销（库内端点将被替换）。请输入「替换」以继续。
        </Typography.Paragraph>
        <Typography.Text strong>确认词</Typography.Text>
        <Input
          style={{ marginTop: 8 }}
          value={confirmWord}
          onChange={(e) => setConfirmWord(e.target.value)}
          placeholder="请输入：替换"
          aria-label="确认词"
        />
        {confirmMismatch ? (
          <Typography.Paragraph type="danger" style={{ marginTop: 8, marginBottom: 0 }}>
            请输入确认词「替换」
          </Typography.Paragraph>
        ) : null}
        <Checkbox
          style={{ marginTop: 16 }}
          checked={backupBeforeReplace}
          onChange={(e) => setBackupBeforeReplace(e.target.checked)}
        >
          替换前下载当前配置备份
        </Checkbox>
      </Modal>
    </>
  )
}
