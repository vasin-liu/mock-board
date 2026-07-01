import { useMemo, useState } from 'react'
import { DeleteOutlined, EditOutlined } from '@ant-design/icons'
import { App, Button, Empty, Input, Switch, Table, Tag, Tooltip } from 'antd'
import { Link } from 'react-router-dom'
import type { ColumnsType } from 'antd/es/table'
import { deleteEndpoint, type Endpoint, type PathType } from '../api/endpoints'

export const METHOD_COLORS: Record<string, string> = {
  GET: 'blue',
  POST: 'green',
  PUT: 'gold',
  PATCH: 'geekblue',
  DELETE: 'red',
  ANY: 'purple',
}

const PATH_TYPE_LABELS: Record<PathType, string> = {
  EXACT: '精确',
  PARAM: '参数',
  WILDCARD: '通配',
  REGEX: '正则',
}

const PATH_TYPE_COLORS: Record<PathType, string> = {
  EXACT: 'blue',
  PARAM: 'cyan',
  WILDCARD: 'orange',
  REGEX: 'geekblue',
}

type EndpointTableProps = {
  data: Endpoint[]
  loading?: boolean
  onEdit: (endpoint: Endpoint) => void
  onToggleEnabled: (id: string, enabled: boolean) => Promise<void>
  onDeleted: () => void
}

function branchCount(row: Endpoint): number {
  return row.config?.responses?.length ?? 0
}

function matchesSearch(row: Endpoint, term: string): boolean {
  if (row.method.toLowerCase().includes(term)) return true
  if (row.path.toLowerCase().includes(term)) return true
  const description = row.config?.description?.toLowerCase()
  if (description?.includes(term)) return true
  const names = row.config?.responses?.map((b) => b.name?.toLowerCase() ?? '') ?? []
  return names.some((name) => name.includes(term))
}

export function EndpointTable({
  data,
  loading,
  onEdit,
  onToggleEnabled,
  onDeleted,
}: EndpointTableProps) {
  const { message, modal } = App.useApp()
  const [query, setQuery] = useState('')
  const [enabledOverrides, setEnabledOverrides] = useState<Record<string, boolean>>({})

  const filtered = useMemo(() => {
    const term = query.trim().toLowerCase()
    const rows = term ? data.filter((row) => matchesSearch(row, term)) : data
    return [...rows].sort((a, b) => {
      const aTime = a.updatedAt ? Date.parse(a.updatedAt) : 0
      const bTime = b.updatedAt ? Date.parse(b.updatedAt) : 0
      return bTime - aTime
    })
  }, [data, query])

  const resolveEnabled = (row: Endpoint) => enabledOverrides[row.id] ?? row.enabled

  const handleToggleEnabled = async (row: Endpoint, checked: boolean) => {
    const previous = resolveEnabled(row)
    setEnabledOverrides((current) => ({ ...current, [row.id]: checked }))
    try {
      await onToggleEnabled(row.id, checked)
      message.success(`接口已${checked ? '启用' : '禁用'}`)
      setEnabledOverrides((current) => {
        const next = { ...current }
        delete next[row.id]
        return next
      })
    } catch {
      setEnabledOverrides((current) => ({ ...current, [row.id]: previous }))
      message.error('状态更新失败，请稍后重试')
    }
  }

  const handleDelete = (row: Endpoint) => {
    modal.confirm({
      title: '确认删除接口？',
      content: `${row.method} ${row.path}`,
      okText: '删除',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await deleteEndpoint(row.id)
          message.success('接口已删除')
          onDeleted()
        } catch {
          message.error('删除失败，请稍后重试')
        }
      },
    })
  }

  const columns: ColumnsType<Endpoint> = [
    {
      title: '方法',
      dataIndex: 'method',
      key: 'method',
      render: (method: string) => (
        <Tag color={METHOD_COLORS[method] ?? 'default'}>{method}</Tag>
      ),
    },
    {
      title: '路径',
      dataIndex: 'path',
      key: 'path',
      render: (path: string, row) => (
        <span style={{ fontFamily: 'monospace' }}>
          {path}{' '}
          {row.pathType ? (
            <Tag color={PATH_TYPE_COLORS[row.pathType] ?? 'default'}>
              {PATH_TYPE_LABELS[row.pathType] ?? row.pathType}
            </Tag>
          ) : null}
        </span>
      ),
    },
    {
      title: '分支数',
      key: 'branchCount',
      width: 96,
      render: (_: unknown, row: Endpoint) => `${branchCount(row)} 个分支`,
    },
    {
      title: (
        <Tooltip title="数字越小越优先">
          <span>优先级</span>
        </Tooltip>
      ),
      dataIndex: 'priority',
      key: 'priority',
      width: 88,
    },
    {
      title: '状态',
      key: 'enabled',
      width: 88,
      render: (_: unknown, row: Endpoint) => (
        <Switch
          checked={resolveEnabled(row)}
          aria-label="启用接口"
          onChange={(checked) => void handleToggleEnabled(row, checked)}
        />
      ),
    },
    {
      title: '更新时间',
      key: 'updatedAt',
      render: (_: unknown, row: Endpoint) =>
        row.updatedAt ? new Date(row.updatedAt).toLocaleString('zh-CN') : '—',
    },
    {
      title: '操作',
      key: 'actions',
      width: 160,
      render: (_: unknown, row: Endpoint) => (
        <>
          <Link
            to={`/logs?endpointId=${row.id}`}
            aria-label="查看此接口的调用日志"
          >
            查看日志
          </Link>
          <Button
            type="text"
            icon={<EditOutlined />}
            aria-label="编辑接口"
            onClick={() => onEdit(row)}
          />
          <Button
            type="text"
            danger
            icon={<DeleteOutlined />}
            aria-label="删除接口"
            onClick={() => handleDelete(row)}
          />
        </>
      ),
    },
  ]

  return (
    <>
      <Input.Search
        placeholder="搜索方法、路径、描述或分支名"
        allowClear
        style={{ marginBottom: 12 }}
        onChange={(e) => setQuery(e.target.value)}
      />
      <Table<Endpoint>
        rowKey="id"
        columns={columns}
        dataSource={filtered}
        loading={loading}
        locale={{
          emptyText: (
            <Empty
              description={
                query.trim()
                  ? '暂无匹配结果'
                  : '暂无接口 — 点击右上角「新建接口」创建第一个 Mock 接口'
              }
            />
          ),
        }}
      />
    </>
  )
}
