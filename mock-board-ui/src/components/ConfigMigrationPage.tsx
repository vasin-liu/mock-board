import { Card, Flex, Typography } from 'antd'

/**
 * Minimal shell for 配置迁移 (D-13). Full export/import UI lands in 11-08.
 */
export function ConfigMigrationPage() {
  return (
    <>
      <Typography.Title level={4} style={{ marginTop: 0, marginBottom: 8 }}>
        配置迁移
      </Typography.Title>
      <Typography.Paragraph type="secondary" style={{ marginBottom: 24 }}>
        备份、迁移或合并 Mock 配置 JSON。导入成功后立即生效；完成后可自行返回接口列表查看。
      </Typography.Paragraph>
      <Flex vertical gap={24}>
        <Card title="导出" />
        <Card title="导入" />
      </Flex>
    </>
  )
}
