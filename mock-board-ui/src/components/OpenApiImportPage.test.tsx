/**
 * OpenApiImportPage Vitest — OAS-01..05 / D-01 / D-03–D-06 / D-13–D-14 / D-17 UI contract.
 * Wave 0: describe.skip until page ships (12-07); keeps UI suite green.
 */
import { describe, it } from 'vitest'

describe.skip('OpenApiImportPage', () => {
  it.todo('renders Tabs 上传 / 粘贴 and accepts yaml (D-03)')

  it.todo('defaults all operations selected (D-05)')

  it.todo('groups by tags with 未分组 for untagged ops (D-06)')

  it.todo('group checkbox toggles children and shows indeterminate (D-06)')

  it.todo('invalidates preview on document change — UI-SPEC Rule 4')

  it.todo('shows 已存在 with default 跳过 conflict action (D-13/D-14)')

  it.todo('success Alert shows three counts and stays on /openapi (D-04)')

  it.todo('ProblemDetail Alert on parse/validation failure (D-18)')

  it.todo('unsupported Alert expandable for callbacks/webhooks (D-17 / OAS-05)')
})
