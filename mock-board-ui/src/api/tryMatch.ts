import type { AttributionPayload } from './logs'
import type { EndpointConfig } from './endpoints'

export type TryMatchScope = 'draft' | 'endpoint' | 'live'

/** Structured multipart sample part — wire key `parts` (D-06); mirrors MultipartPartView. */
export type TryMatchSamplePart = {
  name: string
  file: boolean
  submittedFilename?: string | null
  textValue?: string | null
}

export type TryMatchSample = {
  method: string
  path: string
  query?: Record<string, string[]>
  headers?: Record<string, string>
  body?: string | null
  /** Additive multipart parts; omit for non-multipart samples (D-06). */
  parts?: TryMatchSamplePart[]
}

export type TryMatchDraft = {
  method: string
  path: string
  priority: number
  config: EndpointConfig
}

export type TryMatchRequestBody = {
  sample: TryMatchSample
  scope: TryMatchScope
  draft?: TryMatchDraft
  endpointId?: string
}

/** Structured failed body-assert / body-rule detail (mirrors FailedAssertDetail, D-08). */
export type FailedAssertDetail = {
  groupIndex?: number
  path?: string | null
  op?: string | null
  expected?: string | null
  actual?: string | null
  summary?: string | null
  type?: string | null
}

/** Panel near-miss candidate from evaluate (D-08). distance is sort-only — hide in UI. */
export type NearMissCandidate = {
  endpointId: string
  branchId: string
  branchName?: string | null
  branchListIndex: number
  distance: number
  failedQuery: string[]
  failedHeader: string[]
  failedBody: FailedAssertDetail[]
}

export type TryMatchResponse = {
  matched: boolean
  scopeUsed: string
  endpointId?: string | null
  branchId?: string | null
  branchListIndex?: number | null
  branchName?: string | null
  defaultBranch?: boolean | null
  statusCode?: number | null
  attribution?: AttributionPayload | null
  warnings?: string[]
  /** Capped runner-up branches (K≤5); omit or empty → panel hides section (D-09). */
  nearMisses?: NearMissCandidate[]
}

/** POST /api/endpoints/try-match/live body — confirm must be true (D-12). */
export type TryMatchLiveRequestBody = {
  confirm: true | boolean
  sample: TryMatchSample
  timeoutMs?: number
}

/** Live send response from admin plane (D-07/D-08). */
export type TryMatchLiveResponse = {
  status: number
  contentType?: string | null
  bodyPreview?: string | null
  durationMs?: number | null
  warnings?: string[]
  requestLogId?: string | null
}

type ProblemDetail = {
  detail?: string
  title?: string
}

export class TryMatchApiError extends Error {
  readonly status: number
  readonly detail?: string

  constructor(status: number, detail?: string) {
    const message =
      detail ??
      (status >= 500
        ? '试匹配请求失败，请稍后重试'
        : '试匹配失败：样本或草稿配置无效，请检查方法、路径与分支后重试')
    super(message)
    this.name = 'TryMatchApiError'
    this.status = status
    this.detail = detail
  }
}

async function parseProblemDetail(res: Response): Promise<string | undefined> {
  try {
    const body = (await res.json()) as ProblemDetail
    return body.detail ?? body.title
  } catch {
    return undefined
  }
}

/** POST /api/endpoints/try-match — evaluate-only dry-run (TRY-01). */
export async function postTryMatch(body: TryMatchRequestBody): Promise<TryMatchResponse> {
  let res: Response
  try {
    res = await fetch('/api/endpoints/try-match', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
  } catch {
    throw new TryMatchApiError(0, '试匹配请求失败，请稍后重试')
  }

  if (!res.ok) {
    const detail = await parseProblemDetail(res)
    throw new TryMatchApiError(res.status, detail)
  }

  return res.json() as Promise<TryMatchResponse>
}

/**
 * POST /api/endpoints/try-match/live — confirmed live send via admin plane (D-07/D-12).
 * Never browser-fetches mock.port; admin server does the loopback.
 */
export async function postTryMatchLive(
  body: TryMatchLiveRequestBody,
): Promise<TryMatchLiveResponse> {
  let res: Response
  try {
    res = await fetch('/api/endpoints/try-match/live', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
  } catch {
    throw new TryMatchApiError(0, '真发失败，请稍后重试')
  }

  if (!res.ok) {
    const detail = await parseProblemDetail(res)
    throw new TryMatchApiError(res.status, detail)
  }

  return res.json() as Promise<TryMatchLiveResponse>
}
