import { useCallback, useEffect, useMemo, useState } from 'react'
import { App, Button, Card, Checkbox, Empty, Flex, Radio, Space, Table, Tag, Typography } from 'antd'
import type { ColumnsType, TableRowSelection } from 'antd/es/table'
import { listEndpoints, type Endpoint } from '../api/endpoints'
import {
  buildExportFilename,
  downloadJson,
  exportConfig,
} from '../api/imex'
import { METHOD_COLORS } from './EndpointTable'

/**
 * 配置迁移 — Export Card (11-08 Task 1). Import Card lands in Task 2.
 */
export function ConfigMigrationPage() {
  const { message } = App.useApp()
  const [endpoints, setEndpoints] = useState<Endpoint[]>([])
  const [loadingList, setLoadingList] = useState(true)
  const [selectedRowKeys, setSelectedRowKeys] = useState<React.Key[]>([])
  const [includeSettings, setIncludeSettings] = useState(true)
  const [anonymize, setAnonymize] = useState(false)
  const [exporting, setExporting] = useState(false)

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

  const columns: ColumnsType<Endpoint> = useMemo(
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

  const rowSelection: TableRowSelection<Endpoint> = {
    selectedRowKeys,
    onChange: (keys) => setSelectedRowKeys(keys),
  }

  const runExport = useCallback(
    async (endpointIds: string[] | undefined) => {
      setExporting(true)
      try {
        const result = await exportConfig({
          endpointIds,
          includeSettings,
          anonymize,
        })
        if (!result.ok) {
          message.error('导出失败，请稍后重试')
          return
        }
        downloadJson(buildExportFilename(), result.document)
        message.success('已开始下载配置文件')
      } catch {
        message.error('导出失败，请稍后重试')
      } finally {
        setExporting(false)
      }
    },
    [anonymize, includeSettings, message],
  )

  const handleExportAll = () => {
    void runExport(undefined)
  }

  const handleExportSelected = () => {
    if (selectedRowKeys.length === 0) return
    void runExport(selectedRowKeys.map(String))
  }

  const listEmpty = !loadingList && endpoints.length === 0
  const hasSelection = selectedRowKeys.length >= 1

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
              columns={columns}
              dataSource={endpoints}
              rowSelection={rowSelection}
              pagination={false}
              style={{ marginBottom: 16 }}
              aria-label="导出接口列表"
            />
          )}
          <Space direction="vertical" size={8} style={{ width: '100%' }}>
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
        <Card title="导入" />
      </Flex>
    </>
  )
}
