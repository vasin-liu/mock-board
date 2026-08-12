import { List, Space, Typography } from 'antd'
import type { FailedAssertDetail, NearMissCandidate } from '../api/tryMatch'

function failedBodyLine(entry: FailedAssertDetail, index: number): string {
  if (entry.summary?.trim()) return entry.summary
  const parts = [entry.path, entry.op, entry.expected, entry.actual].filter(
    (p): p is string => Boolean(p?.trim()),
  )
  return parts.length > 0 ? parts.join(' ') : `body-${index}`
}

export type NearMissSectionProps = {
  nearMisses: NearMissCandidate[]
  /** Root testid — default keeps Phase 21 try-match contract; CallLogs passes `log-near-misses`. */
  'data-testid'?: string
}

/** Tertiary near-miss List — server summaries only; hide distance (D-07/D-09 / LOGN-01). */
export function NearMissSection({
  nearMisses,
  'data-testid': dataTestId = 'try-match-near-misses',
}: NearMissSectionProps) {
  if (nearMisses.length === 0) return null

  return (
    <div data-testid={dataTestId} style={{ marginTop: 16 }}>
      <Typography.Text strong style={{ display: 'block', marginBottom: 8 }}>
        接近命中的分支
      </Typography.Text>
      <List
        size="small"
        split
        dataSource={nearMisses}
        renderItem={(item) => {
          const branchLabel = item.branchName || item.branchId
          return (
            <List.Item>
              <Space direction="vertical" size={4} style={{ width: '100%' }}>
                <div>
                  <Typography.Text strong>{branchLabel}</Typography.Text>
                  <Typography.Text type="secondary" style={{ marginLeft: 8 }}>
                    #{item.branchListIndex}
                  </Typography.Text>
                </div>
                {item.failedQuery?.length > 0 ? (
                  <div>
                    <Typography.Text type="secondary">Query</Typography.Text>
                    <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
                      {item.failedQuery.map((line) => (
                        <li key={`q-${line}`}>
                          <span style={{ fontFamily: 'monospace' }}>{line}</span>
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}
                {item.failedHeader?.length > 0 ? (
                  <div>
                    <Typography.Text type="secondary">Header</Typography.Text>
                    <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
                      {item.failedHeader.map((line) => (
                        <li key={`h-${line}`}>
                          <span style={{ fontFamily: 'monospace' }}>{line}</span>
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}
                {item.failedBody?.length > 0 ? (
                  <div>
                    <Typography.Text type="secondary">Body</Typography.Text>
                    <ul style={{ margin: '4px 0 0', paddingLeft: 20 }}>
                      {item.failedBody.map((entry, idx) => (
                        <li key={`b-${idx}-${entry.summary ?? entry.path ?? idx}`}>
                          <span style={{ fontFamily: 'monospace' }}>
                            {failedBodyLine(entry, idx)}
                          </span>
                        </li>
                      ))}
                    </ul>
                  </div>
                ) : null}
              </Space>
            </List.Item>
          )
        }}
      />
    </div>
  )
}
