import { Button, Empty, Flex, Typography } from 'antd'

/** Presentational try-match shell for Phase 17 — Phase 18 wires paste/log/run. */
export function TryMatchPanel() {
  return (
    <div data-testid="try-match-panel" style={{ minHeight: 160, paddingTop: 8 }}>
      <Typography.Title level={5} style={{ marginTop: 0 }}>
        试匹配（不发真实请求）
      </Typography.Title>
      <Empty
        description={
          <Flex vertical gap={8} align="center">
            <Typography.Text type="secondary">
              即将提供：粘贴请求、从调用日志填充、运行试匹配（不调用 Mock 面）。
            </Typography.Text>
            <Button type="primary" disabled>
              运行试匹配
            </Button>
          </Flex>
        }
      />
    </div>
  )
}
