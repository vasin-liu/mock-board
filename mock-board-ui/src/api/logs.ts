export type LogOutcome =
  | 'matched'
  | 'catchall'
  | 'global_fallback'
  | 'no_match'
  | 'delay_saturated'

export type AttributionPayload = {
  explanation?: string | null
  scoringNarrative?: string | null
  pathMatchType?: string | null
  matchedQueryRules?: string[]
  matchedHeaderRules?: string[]
  matchedBodyRule?: string | null
  defaultBranch?: boolean
  endpointVersion?: number | null
}

export type RenderFailureKind = 'template' | 'script'

export type RequestLogEntry = {
  id: string
  timestamp: string
  method: string
  normalizedPath: string
  statusCode: number
  outcome: LogOutcome
  durationMs: number
  clientIp?: string
  endpointId?: string | null
  branchId?: string | null
  endpointVersion?: number | null
  requestBodySizeBytes?: number
  requestBodyTruncated?: boolean
  responseContentType?: string
  responseBodySizeBytes?: number
  delayMs?: number | null
  delaySaturated?: boolean
  dynamicRenderFailed?: boolean
  renderFailureKind?: RenderFailureKind | null
  renderFailureMessage?: string | null
  renderFailureStack?: string | null
  attributionSummary?: string
  attribution?: AttributionPayload | null
}

export type RequestLogPage = {
  content: RequestLogEntry[]
  totalElements: number
  page: number
  size: number
  retentionLimit: number
}

export type ListLogsParams = {
  page?: number
  size?: number
  endpointId?: string
  method?: string
  status?: number
  from?: string
  to?: string
}

function buildQuery(params: ListLogsParams): string {
  const search = new URLSearchParams()
  if (params.page != null) {
    search.set('page', String(Math.max(0, params.page - 1)))
  }
  if (params.size != null) {
    search.set('size', String(params.size))
  }
  if (params.endpointId) {
    search.set('endpointId', params.endpointId)
  }
  if (params.method) {
    search.set('method', params.method)
  }
  if (params.status != null) {
    search.set('status', String(params.status))
  }
  if (params.from) {
    search.set('from', params.from)
  }
  if (params.to) {
    search.set('to', params.to)
  }
  const qs = search.toString()
  return qs ? `?${qs}` : ''
}

export async function listLogs(params: ListLogsParams = {}): Promise<RequestLogPage> {
  const res = await fetch(`/api/logs${buildQuery(params)}`)
  if (!res.ok) {
    throw new Error(`listLogs failed: ${res.status}`)
  }
  return res.json() as Promise<RequestLogPage>
}

export async function clearLogs(): Promise<void> {
  const res = await fetch('/api/logs', { method: 'DELETE' })
  if (!res.ok && res.status !== 204) {
    throw new Error(`clearLogs failed: ${res.status}`)
  }
}
