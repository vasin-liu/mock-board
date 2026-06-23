import { useCallback, useEffect, useState } from 'react'
import { App as AntApp, Flex, Layout, Typography } from 'antd'
import './App.css'
import { listEndpoints, type Endpoint } from './api/endpoints'
import { CreateEndpointModal } from './components/CreateEndpointModal'
import { EndpointTable } from './components/EndpointTable'

const { Content } = Layout

function App() {
  const { message } = AntApp.useApp()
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

  return (
    <Layout style={{ minHeight: '100vh', background: '#f5f5f5' }}>
      <Content style={{ padding: 32, maxWidth: 1200, margin: '0 auto', width: '100%' }}>
        <Flex justify="space-between" align="center" style={{ marginBottom: 24 }}>
          <Typography.Title level={4} style={{ margin: 0 }}>
            Mock 接口管理
          </Typography.Title>
          <CreateEndpointModal onCreated={refetch} />
        </Flex>
        <EndpointTable data={data} loading={loading} />
      </Content>
    </Layout>
  )
}

export default App
