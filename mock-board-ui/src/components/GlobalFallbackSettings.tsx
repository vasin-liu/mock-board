import { useEffect, useState } from 'react'
import { App, Button, Card, Form, Input, InputNumber, Typography } from 'antd'
import { getSettings, updateSettings, type UpdateGlobalSettingsInput } from '../api/settings'

type FormValues = UpdateGlobalSettingsInput

export function GlobalFallbackSettings() {
  const { message } = App.useApp()
  const [form] = Form.useForm<FormValues>()
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    let cancelled = false
    ;(async () => {
      try {
        const data = await getSettings()
        if (!cancelled) {
          form.setFieldsValue({
            fallbackStatus: data.fallbackStatus ?? undefined,
            fallbackBody: data.fallbackBody ?? '',
            fallbackContentType: data.fallbackContentType ?? 'application/json',
          })
        }
      } catch {
        if (!cancelled) {
          message.error('全局设置加载失败')
        }
      } finally {
        if (!cancelled) {
          setLoading(false)
        }
      }
    })()
    return () => {
      cancelled = true
    }
  }, [form, message])

  const handleFinish = async (values: FormValues) => {
    setSubmitting(true)
    try {
      await updateSettings(values)
      message.success('全局兜底已保存，已即时生效')
    } catch {
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <Typography.Title level={4} style={{ marginTop: 0, marginBottom: 8 }}>
        全局设置
      </Typography.Title>
      <Typography.Paragraph type="secondary" style={{ marginBottom: 24 }}>
        当没有任何 Mock 规则命中时使用的兜底响应。优先级低于任意已配置的 catchall 接口（如 ANY /**）。
      </Typography.Paragraph>
      <Card loading={loading}>
        <Form form={form} layout="vertical" onFinish={handleFinish}>
          <Form.Item
            name="fallbackStatus"
            label="状态码"
            rules={[
              { required: true, message: '请输入状态码' },
              { type: 'number', min: 100, max: 599, message: '请输入有效的 HTTP 状态码（100–599）' },
            ]}
          >
            <InputNumber min={100} max={599} placeholder="404" style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item
            name="fallbackContentType"
            label="Content-Type"
            rules={[
              { required: true, message: '请输入 Content-Type' },
              {
                pattern: /^[\w.+-]+\/[\w.+-]+$/,
                message: 'Content-Type 格式无效（应为 type/subtype）',
              },
            ]}
          >
            <Input placeholder="application/json" />
          </Form.Item>
          <Form.Item
            name="fallbackBody"
            label="响应体"
            rules={[{ required: true, message: '请输入响应体' }]}
          >
            <Input.TextArea rows={6} placeholder='{"error":"no matching stub"}' />
          </Form.Item>
          <Button type="primary" htmlType="submit" loading={submitting}>
            保存
          </Button>
        </Form>
      </Card>
    </>
  )
}
