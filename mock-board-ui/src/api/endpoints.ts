export type PathType = 'EXACT' | 'PARAM' | 'WILDCARD' | 'REGEX'

export type QueryMatchType = 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
export type HeaderMatchType = 'EXACT' | 'REGEX' | 'PRESENT' | 'ABSENT'
export type BodyMatchType = 'JSON_EQUAL' | 'JSON_SUBSET' | 'JSON_PATH' | 'CONTAINS' | 'REGEX'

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
}

export type EndpointConfig = {
  contentType?: string
  body?: string
  description?: string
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
  updatedAt?: string
}

export type CreateEndpointInput = {
  method: string
  path: string
  priority: number
  contentType: string
  body: string
  queryRules?: QueryRule[]
  headerRules?: HeaderRule[]
  bodyRule?: BodyRule
}

export type CreateEndpointResult =
  | { ok: true; duplicateWarning?: boolean }
  | { ok: false; status: number }

type CreateEndpointResponse = {
  endpoint: Endpoint
  warnings: { duplicateMethodPath: boolean }
}

export async function listEndpoints(): Promise<Endpoint[]> {
  const res = await fetch('/api/endpoints')
  if (!res.ok) {
    throw new Error(`listEndpoints failed: ${res.status}`)
  }
  return res.json() as Promise<Endpoint[]>
}

export async function createEndpoint(
  input: CreateEndpointInput,
): Promise<CreateEndpointResult> {
  const config: EndpointConfig = {
    contentType: input.contentType,
    body: input.body,
  }
  if (input.queryRules && input.queryRules.length > 0) {
    config.queryRules = input.queryRules
  }
  if (input.headerRules && input.headerRules.length > 0) {
    config.headerRules = input.headerRules
  }
  if (input.bodyRule) {
    config.bodyRule = input.bodyRule
  }

  const res = await fetch('/api/endpoints', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      method: input.method,
      path: input.path,
      priority: input.priority,
      config,
    }),
  })

  if (res.status === 201) {
    const payload = (await res.json()) as CreateEndpointResponse
    return { ok: true, duplicateWarning: payload.warnings?.duplicateMethodPath }
  }
  return { ok: false, status: res.status }
}
