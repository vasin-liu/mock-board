import { Collapse, Typography } from 'antd'

const { Text, Paragraph } = Typography

export function ScriptApiCheatSheet() {
  return (
    <div data-testid="script-api-cheat-sheet">
      <Collapse
        ghost
        size="small"
        style={{ marginBottom: 8 }}
        items={[
          {
            key: 'script-api',
            label: '脚本 API 速查',
            children: (
              <div style={{ fontSize: 13, padding: '0 4px' }}>
                <Paragraph type="secondary" style={{ marginBottom: 12 }}>
                  脚本须同步 return；可用 return {'{ status, headers, body }'} 或 return
                  原始值（仅作 body）
                </Paragraph>

                <Paragraph strong style={{ marginBottom: 4 }}>
                  request 对象
                </Paragraph>
                <Text code>request.method</Text>
                <br />
                <Text code>request.path</Text>
                <br />
                <Text code>request.query.userId</Text>
                <br />
                <Text code>{`request.header('Authorization')`}</Text>
                <br />
                <Text code>request.body.user.id</Text>
                <br />
                <Text code>request.bodyRaw</Text>
                <br />
                <Text code>request.bodyTruncated</Text>
                <br />
                <Text code>request.urlParams.id</Text>
                <br />
                <Text code>request.match.branchId</Text>

                <Paragraph strong style={{ marginTop: 12, marginBottom: 4 }}>
                  return 示例
                </Paragraph>
                <Text code>
                  {`return { status: 201, headers: { 'X-Id': '1' }, body: { ok: true } };`}
                </Text>
                <br />
                <Text code>{`return 'hello';`}</Text>

                <Paragraph strong style={{ marginTop: 12, marginBottom: 4 }}>
                  假数据（zh_CN）
                </Paragraph>
                <Text code>faker.name.fullName()</Text>
                <br />
                <Text code>{`faker('name.fullName')`}</Text>
                <Paragraph type="secondary" style={{ marginTop: 4, marginBottom: 0, fontSize: 12 }}>
                  可用 provider：name · internet · phone · address · date · number · lorem · uuid
                </Paragraph>

                <Paragraph strong style={{ marginTop: 12, marginBottom: 4 }}>
                  快捷函数
                </Paragraph>
                <Text code>uuid()</Text>
                <br />
                <Text code>now()</Text>

                <Paragraph type="warning" style={{ marginTop: 12, marginBottom: 4, fontSize: 12 }}>
                  不支持 async / Promise（v2.0）
                </Paragraph>
                <Paragraph type="secondary" style={{ marginBottom: 4, fontSize: 12 }}>
                  console.log 已禁用
                </Paragraph>
                <Paragraph type="secondary" style={{ marginBottom: 4, fontSize: 12 }}>
                  脚本执行超时 1 秒（服务端全局配置，本界面不可调）
                </Paragraph>
                <Paragraph type="secondary" style={{ marginBottom: 0, fontSize: 12 }}>
                  路径参数仅对 /users/&#123;id&#125; 形式生效；正则/通配 path 不支持 urlParams
                </Paragraph>
              </div>
            ),
          },
        ]}
      />
    </div>
  )
}
