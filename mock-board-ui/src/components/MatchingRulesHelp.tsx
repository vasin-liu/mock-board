import { Collapse } from 'antd'
import type { ReactNode } from 'react'

export type MatchingHelpTab = 'query' | 'header' | 'body'

/** Per-tab Collapse「匹配规则说明」— ghost/small, collapsed by default (D-10 / HELP-01). */
export function MatchingRulesHelp({
  tab,
  children,
}: {
  tab: MatchingHelpTab
  children: ReactNode
}) {
  return (
    <div data-testid={`matching-rules-help-${tab}`}>
      <Collapse
        ghost
        size="small"
        style={{ marginBottom: 8 }}
        items={[
          {
            key: 'matching-rules-help',
            label: '匹配规则说明',
            children,
          },
        ]}
      />
    </div>
  )
}
