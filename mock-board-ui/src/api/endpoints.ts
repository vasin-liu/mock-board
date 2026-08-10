export type PathType = 'EXACT' | 'PARAM' | 'WILDCARD' | 'REGEX'

export type QueryMatchType = 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
export type HeaderMatchType = 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
export type BodyMatchType =
  | 'JSON_EQUAL'
  | 'JSON_SUBSET'
  | 'JSON_PATH'
  | 'JSON_ASSERT'
  | 'CONTAINS'
  | 'REGEX'
  | 'MULTIPART_FIELDS'

/** Mirrors engine MultipartFieldOp — no FILENAME_CONTAINS (D-01, D-11). */
export type MultipartFieldOp = 'PRESENT' | 'EQUALS' | 'CONTAINS' | 'FILENAME_EQUALS'

export type JsonAssertOp =
  | 'EXISTS'
  | 'NOT_EXISTS'
  | 'EMPTY'
  | 'NOT_EMPTY'
  | 'EQ'
  | 'CONTAINS'
  | 'REGEX'

export type BodyAssert = {
  path: string
  op: JsonAssertOp
  value?: string
}

export type MultipartFieldRule = {
  name: string
  op: MultipartFieldOp
  value?: string
}

export type QueryRule = {
  name: string
  type: QueryMatchType
  value?: string
}

export type HeaderRule = {
  name: string
  type: HeaderMatchType
  value?: string
}

export type BodyRule = {
  type: BodyMatchType
  value?: string | null
  semanticMode?: 'EQUAL' | 'SUBSET' | null
  asserts?: BodyAssert[]
  assertGroups?: BodyAssert[][]
  multipartFields?: MultipartFieldRule[]
}

export type ResponseHeader = {
  name: string
  value: string
}

export type ResponseBodyMode = 'static' | 'template' | 'script'

export type FaultMode = 'timeout' | 'connection_reset' | 'malformed'
export type TimeoutStyle = 'close' | 'gateway'
export type MalformedPreset = 'truncated_body' | 'wrong_content_length' | 'invalid_json'

export type ResponseBranch = {
  id: string
  name?: string
  enabled: boolean
  description?: string
  isDefault: boolean
  queryRules?: QueryRule[]
  headerRules?: HeaderRule[]
  bodyRule?: BodyRule
  statusCode?: number
  contentType?: string
  headers?: ResponseHeader[]
  bodyMode?: ResponseBodyMode
  body?: string
  delayMs?: number | null
  faultMode?: FaultMode | null
  timeoutStyle?: TimeoutStyle | null
  malformedPreset?: MalformedPreset | null
}

export type EndpointConfig = {
  description?: string
  responses?: ResponseBranch[]
  /** @deprecated legacy Phase 3 fields — present on migrated rows until normalized */
  contentType?: string
  body?: string
  queryRules?: QueryRule[] | null
  headerRules?: HeaderRule[] | null
  bodyRule?: BodyRule | null
}

export type Endpoint = {
  id: string
  method: string
  path: string
  pathType: PathType
  priority: number
  enabled: boolean
  config: EndpointConfig
  version?: number
  updatedAt?: string
}

export type SaveEndpointInput = {
  method: string
  path: string
  priority: number
  enabled?: boolean
  config: EndpointConfig
}

export type CreateEndpointResult =
  | { ok: true; duplicateWarning?: boolean }
  | { ok: false; status: number; detail?: string; branchId?: string }

export type UpdateEndpointResult =
  | { ok: true; endpoint: Endpoint }
  | { ok: false; status: number; conflict?: boolean; detail?: string; branchId?: string }

type CreateEndpointResponse = {
  endpoint: Endpoint
  warnings: { duplicateMethodPath: boolean }
}

type ProblemDetail = {
  detail?: string
  title?: string
  code?: string
  branchId?: string
}

async function parseProblemDetail(
  res: Response,
): Promise<{ detail?: string; branchId?: string }> {
  try {
    const body = (await res.json()) as ProblemDetail
    return { detail: body.detail ?? body.title, branchId: body.branchId }
  } catch {
    return {}
  }
}

export async function listEndpoints(): Promise<Endpoint[]> {
  const res = await fetch('/api/endpoints')
  if (!res.ok) {
    throw new Error(`listEndpoints failed: ${res.status}`)
  }
  return res.json() as Promise<Endpoint[]>
}

export async function getEndpoint(id: string): Promise<Endpoint> {
  const res = await fetch(`/api/endpoints/${id}`)
  if (!res.ok) {
    throw new Error(`getEndpoint failed: ${res.status}`)
  }
  return res.json() as Promise<Endpoint>
}

export async function createEndpoint(input: SaveEndpointInput): Promise<CreateEndpointResult> {
  const res = await fetch('/api/endpoints', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      method: input.method,
      path: input.path,
      priority: input.priority,
      enabled: input.enabled ?? true,
      config: input.config,
    }),
  })

  if (res.status === 201) {
    const payload = (await res.json()) as CreateEndpointResponse
    return { ok: true, duplicateWarning: payload.warnings?.duplicateMethodPath }
  }
  const detail = await parseProblemDetail(res)
  return { ok: false, status: res.status, ...detail }
}

export async function updateEndpoint(
  id: string,
  payload: SaveEndpointInput & { version: number },
): Promise<UpdateEndpointResult> {
  const res = await fetch(`/api/endpoints/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })

  if (res.status === 409) {
    return { ok: false, status: 409, conflict: true }
  }
  if (res.ok) {
    const endpoint = (await res.json()) as Endpoint
    return { ok: true, endpoint }
  }
  const detail = await parseProblemDetail(res)
  return { ok: false, status: res.status, ...detail }
}

export async function deleteEndpoint(id: string): Promise<void> {
  const res = await fetch(`/api/endpoints/${id}`, { method: 'DELETE' })
  if (res.status !== 204) {
    const { detail } = await parseProblemDetail(res)
    throw new Error(detail ?? `deleteEndpoint failed: ${res.status}`)
  }
}

export async function patchEndpointEnabled(id: string, enabled: boolean): Promise<void> {
  const res = await fetch(`/api/endpoints/${id}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ enabled }),
  })
  if (!res.ok) {
    const { detail } = await parseProblemDetail(res)
    throw new Error(detail ?? `patchEndpointEnabled failed: ${res.status}`)
  }
}

/** @deprecated use SaveEndpointInput — kept for transitional imports */
export type CreateEndpointInput = SaveEndpointInput & {
  contentType: string
  body: string
  queryRules?: QueryRule[]
  headerRules?: HeaderRule[]
  bodyRule?: BodyRule
}
