import { useMemo, useState } from 'react'
import { Empty, Input, Table, Tag } from 'antd'
import type { Endpoint } from '../api/endpoints'

const METHOD_COLORS: Record<string, string> = {
  GET: 'blue',
  POST: 'green',
  PUT: 'gold',
  PATCH: 'geekblue',
  DELETE: 'red',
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
      return data
    }
    return data.filter(
      (row) =>
        row.method.toLowerCase().includes(term) ||
        row.path.toLowerCase().includes(term),
    )
  }, [data, query])

  const columns = [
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
      render: (path: string) => <span style={{ fontFamily: 'monospace' }}>{path}</span>,
    },
    {
      title: 'Content-Type',
      key: 'contentType',
      render: (_: unknown, row: Endpoint) => row.config?.contentType ?? '—',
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
