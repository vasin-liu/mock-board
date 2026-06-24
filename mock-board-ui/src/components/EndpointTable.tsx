import { useMemo, useState } from 'react'
import { Empty, Input, Table, Tag, Tooltip } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import type { Endpoint, PathType } from '../api/endpoints'

const METHOD_COLORS: Record<string, string> = {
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
}

export function EndpointTable({ data, loading }: EndpointTableProps) {
  const [query, setQuery] = useState('')

  const filtered = useMemo(() => {
    const term = query.trim().toLowerCase()
    if (!term) {
      return [...data].sort((a, b) => {
        const aTime = a.updatedAt ? Date.parse(a.updatedAt) : 0
        const bTime = b.updatedAt ? Date.parse(b.updatedAt) : 0
        return bTime - aTime
      })
    }
    return data.filter(
      (row) =>
        row.method.toLowerCase().includes(term) ||
        row.path.toLowerCase().includes(term),
    )
  }, [data, query])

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
      title: 'Content-Type',
      key: 'contentType',
      render: (_: unknown, row: Endpoint) => row.config?.contentType ?? '—',
    },
    {
      title: '更新时间',
      key: 'updatedAt',
      render: (_: unknown, row: Endpoint) =>
        row.updatedAt ? new Date(row.updatedAt).toLocaleString('zh-CN') : '—',
    },
  ]

  return (
    <>
      <Input.Search
        placeholder="搜索方法或路径"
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
