import { useCallback, useEffect, useState } from 'react'
import {
  ApiOutlined,
  CloudSyncOutlined,
  FileTextOutlined,
  SettingOutlined,
} from '@ant-design/icons'
import { App as AntApp, Flex, Layout, Menu, Typography } from 'antd'
import { BrowserRouter, Link, Route, Routes, useLocation } from 'react-router-dom'
import './App.css'
import {
  listEndpoints,
  patchEndpointEnabled,
  type Endpoint,
} from './api/endpoints'
import { CreateEndpointDrawerTrigger, EndpointDrawer } from './components/EndpointDrawer'
import { EndpointTable } from './components/EndpointTable'
import { CallLogsPage } from './components/CallLogsPage'
import { ConfigMigrationPage } from './components/ConfigMigrationPage'
import { GlobalFallbackSettings } from './components/GlobalFallbackSettings'
import { OpenApiImportPage } from './components/OpenApiImportPage'

const { Content, Header } = Layout

function EndpointsPage({
  data,
  loading,
  refetch,
}: {
  data: Endpoint[]
  loading: boolean
  refetch: () => void
}) {
  const [editing, setEditing] = useState<Endpoint | null>(null)

  const handleToggleEnabled = useCallback(
    async (id: string, enabled: boolean) => {
      await patchEndpointEnabled(id, enabled)
      await refetch()
    },
    [refetch],
  )

  return (
    <>
      <Flex justify="space-between" align="center" style={{ marginBottom: 24 }}>
        <Typography.Title level={4} style={{ margin: 0 }}>
          Mock 接口管理
        </Typography.Title>
        <CreateEndpointDrawerTrigger onSaved={refetch} existingEndpoints={data} />
      </Flex>
      <EndpointTable
        data={data}
        loading={loading}
        onEdit={setEditing}
        onToggleEnabled={handleToggleEnabled}
        onDeleted={refetch}
      />
      {editing ? (
        <EndpointDrawer
          mode="edit"
          open
          initialData={editing}
          existingEndpoints={data}
          onSaved={() => {
            void refetch()
            setEditing(null)
          }}
          onClose={() => setEditing(null)}
        />
      ) : null}
    </>
  )
}

function AppShell() {
  const { message } = AntApp.useApp()
  const location = useLocation()
  const [data, setData] = useState<Endpoint[]>([])
  const [loading, setLoading] = useState(true)

  const refetch = useCallback(async () => {
    setLoading(true)
    try {
      setData(await listEndpoints())
    } catch {
      message.error('接口列表加载失败')
    } finally {
      setLoading(false)
    }
  }, [message])

  useEffect(() => {
    void refetch()
  }, [refetch])

  // D-16: returning to home after import refreshes list (AppShell state does not remount)
  useEffect(() => {
    if (location.pathname === '/') {
      void refetch()
    }
  }, [location.pathname, refetch])

  const selectedKey =
    location.pathname === '/settings'
      ? '/settings'
      : location.pathname === '/logs'
        ? '/logs'
        : location.pathname === '/openapi'
          ? '/openapi'
          : location.pathname === '/migration'
            ? '/migration'
            : '/'

  return (
    <Layout style={{ minHeight: '100vh', background: '#f5f5f5' }}>
      <Header style={{ background: '#fff', padding: '0 32px', borderBottom: '1px solid #f0f0f0' }}>
        <Menu
          mode="horizontal"
          selectedKeys={[selectedKey]}
          items={[
            { key: '/', label: <Link to="/">接口管理</Link> },
            {
              key: '/migration',
              icon: <CloudSyncOutlined />,
              label: <Link to="/migration">配置迁移</Link>,
            },
            {
              key: '/openapi',
              icon: <ApiOutlined />,
              label: <Link to="/openapi">OpenAPI 导入</Link>,
            },
            {
              key: '/logs',
              icon: <FileTextOutlined />,
              label: <Link to="/logs">调用日志</Link>,
            },
            {
              key: '/settings',
              icon: <SettingOutlined />,
              label: <Link to="/settings">全局设置</Link>,
            },
          ]}
        />
      </Header>
      <Content style={{ padding: 32, maxWidth: 1200, margin: '0 auto', width: '100%' }}>
        <Routes>
          <Route
            path="/"
            element={<EndpointsPage data={data} loading={loading} refetch={refetch} />}
          />
          <Route path="/migration" element={<ConfigMigrationPage />} />
          <Route path="/openapi" element={<OpenApiImportPage />} />
          <Route path="/logs" element={<CallLogsPage />} />
          <Route path="/settings" element={<GlobalFallbackSettings />} />
        </Routes>
      </Content>
    </Layout>
  )
}

function App() {
  return (
    <BrowserRouter>
      <AppShell />
    </BrowserRouter>
  )
}

export default App
