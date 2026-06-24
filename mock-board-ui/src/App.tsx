import { useCallback, useEffect, useState } from 'react'
import { SettingOutlined } from '@ant-design/icons'
import { App as AntApp, Flex, Layout, Menu, Typography } from 'antd'
import { BrowserRouter, Link, Route, Routes, useLocation } from 'react-router-dom'
import './App.css'
import { listEndpoints, type Endpoint } from './api/endpoints'
import { CreateEndpointDrawer } from './components/CreateEndpointDrawer'
import { EndpointTable } from './components/EndpointTable'
import { GlobalFallbackSettings } from './components/GlobalFallbackSettings'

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
  return (
    <>
      <Flex justify="space-between" align="center" style={{ marginBottom: 24 }}>
        <Typography.Title level={4} style={{ margin: 0 }}>
          Mock 接口管理
        </Typography.Title>
        <CreateEndpointDrawer onCreated={refetch} existingEndpoints={data} />
      </Flex>
      <EndpointTable data={data} loading={loading} />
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

  const selectedKey = location.pathname === '/settings' ? '/settings' : '/'

  return (
    <Layout style={{ minHeight: '100vh', background: '#f5f5f5' }}>
      <Header style={{ background: '#fff', padding: '0 32px', borderBottom: '1px solid #f0f0f0' }}>
        <Menu
          mode="horizontal"
          selectedKeys={[selectedKey]}
          items={[
            { key: '/', label: <Link to="/">接口管理</Link> },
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
