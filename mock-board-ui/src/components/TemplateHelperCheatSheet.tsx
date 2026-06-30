import { Collapse, Typography } from 'antd'

const { Text, Paragraph } = Typography

export function TemplateHelperCheatSheet() {
  return (
    <Collapse
      ghost
      size="small"
      style={{ marginBottom: 8 }}
      items={[
        {
          key: 'helpers',
          label: '模板 helper 速查',
          children: (
            <div style={{ fontSize: 13 }}>
              <Paragraph strong style={{ marginBottom: 4 }}>
                请求变量
              </Paragraph>
              <Text code>{`{{queryParam 'id'}}`}</Text>
              <br />
              <Text code>{`{{header 'Authorization'}}`}</Text>
              <br />
              <Text code>{`{{body '$.user.id'}}`}</Text>
              <br />
              <Text code>{`{{urlParam 'id'}}`}</Text>
              <Text type="secondary">（仅 PARAM 路径）</Text>
              <Paragraph strong style={{ marginTop: 12, marginBottom: 4 }}>
                时间与 ID
              </Paragraph>
              <Text code>{'{{now}}'}</Text>
              <br />
              <Text code>{'{{date}}'}</Text>
              <br />
              <Text code>{'{{uuid}}'}</Text>
              <Paragraph strong style={{ marginTop: 12, marginBottom: 4 }}>
                假数据（zh_CN）
              </Paragraph>
              <Text code>{`{{faker 'name.fullName'}}`}</Text>
              <Paragraph type="secondary" style={{ marginTop: 12, marginBottom: 0, fontSize: 12 }}>
                JSON 中输出原始字符可用三花括号：{'{{{queryParam id}}}'}
              </Paragraph>
            </div>
          ),
        },
      ]}
    />
  )
}
