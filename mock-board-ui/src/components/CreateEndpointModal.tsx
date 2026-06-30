import { useState } from 'react'
import { PlusOutlined } from '@ant-design/icons'
import { App, Button, Form, Input, Modal, Select } from 'antd'
import { createEndpoint } from '../api/endpoints'

type CreateEndpointModalProps = {
  onCreated: () => void
}

type FormValues = {
  method: string
  path: string
  contentType: string
  body: string
}

export function CreateEndpointModal({ onCreated }: CreateEndpointModalProps) {
  const { message } = App.useApp()
  const [form] = Form.useForm<FormValues>()
  const [open, setOpen] = useState(false)
  const [submitting, setSubmitting] = useState(false)

  const handleFinish = async (values: FormValues) => {
    if (submitting) {
      return
    }
    setSubmitting(true)
    try {
      const result = await createEndpoint({
        method: values.method,
        path: values.path,
        priority: 5,
        enabled: true,
        config: {
          contentType: values.contentType,
          body: values.body,
        },
      })
      if (result.ok) {
        setOpen(false)
        form.resetFields()
        message.success('接口已创建，已即时生效')
        onCreated()
        return
      }
      if (result.status === 409) {
        message.error('该「方法 + 路径」已存在，请修改后重试')
        return
      }
      message.error('保存失败，请稍后重试')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <Button type="primary" icon={<PlusOutlined />} onClick={() => setOpen(true)}>
        新建接口
      </Button>
      <Modal
        open={open}
        title="新建接口"
        okText="保存"
        cancelText="取消"
        destroyOnHidden
        confirmLoading={submitting}
        onCancel={() => setOpen(false)}
        onOk={() => form.submit()}
        okButtonProps={{ autoFocus: true, htmlType: 'button' }}
        modalRender={(dom) => (
          <Form
            layout="vertical"
            form={form}
            clearOnDestroy
            initialValues={{ method: 'GET', contentType: 'application/json' }}
            onFinish={handleFinish}
          >
            {dom}
          </Form>
        )}
      >
        <Form.Item
          name="method"
          label="方法"
          rules={[{ required: true, message: '请选择 HTTP 方法' }]}
        >
          <Select
            options={['GET', 'POST', 'PUT', 'DELETE', 'PATCH'].map((m) => ({
              value: m,
              label: m,
            }))}
          />
        </Form.Item>
        <Form.Item
          name="path"
          label="路径"
          rules={[
            { required: true, message: '请输入路径' },
            { pattern: /^\//, message: '路径需以 / 开头' },
          ]}
        >
          <Input placeholder="/users" />
        </Form.Item>
        <Form.Item
          name="contentType"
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
          name="body"
          label="响应体"
          rules={[{ required: true, message: '请输入响应体' }]}
        >
          <Input.TextArea rows={6} placeholder='{"ok": true}' />
        </Form.Item>
      </Modal>
    </>
  )
}
