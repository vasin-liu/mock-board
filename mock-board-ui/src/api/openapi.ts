/** Conflict resolution for existing method+path rows (D-13). No CREATE. */
export type OpenApiConflictAction = 'SKIP' | 'OVERWRITE'

/** POST /api/openapi/preview body — raw document pass-through. */
export type OpenApiPreviewRequest = {
  content: string
  filename?: string | null
}

/** One skipped / unsupported construct in the preview Alert (OAS-05). */
export type OpenApiWarningItem = {
  kind?: string | null
  location?: string | null
  message?: string | null
}

/** One HTTP operation row in the preview table. */
export type OpenApiOperationPreview = {
  key: string
  method: string
  path: string
  operationId?: string | null
  tags?: string[] | null
  statusCodes?: string[] | null
  exists: boolean
  defaultAction?: OpenApiConflictAction | null
}

export type OpenApiPreviewResponse = {
  operations: OpenApiOperationPreview[]
  warnings?: OpenApiWarningItem[] | null
}

/** One operation selection for import (unselected keys ignored). */
export type OpenApiSelection = {
  key: string
  selected: boolean
  action?: OpenApiConflictAction | null
}

/** POST /api/openapi/import body. */
export type OpenApiImportRequest = {
  content: string
  selections: OpenApiSelection[]
}

/** Import commit summary counts (no settings / createdFromConflict). */
export type OpenApiImportResult = {
  created: number
  overwritten: number
  skipped: number
}

export type OpenApiProblemError = {
  path?: string
  message?: string
}

type ProblemDetail = {
  detail?: string
  title?: string
  code?: string
  errors?: OpenApiProblemError[]
}

export type OpenApiApiError = {
  ok: false
  status: number
  detail?: string
  code?: string
  errors?: OpenApiProblemError[]
}

export type PreviewOpenApiResult =
  | { ok: true; preview: OpenApiPreviewResponse }
  | OpenApiApiError

export type ImportOpenApiResult =
  | { ok: true; result: OpenApiImportResult }
  | OpenApiApiError

async function parseProblemDetail(
  res: Response,
): Promise<{ detail?: string; code?: string; errors?: OpenApiProblemError[] }> {
  try {
    const body = (await res.json()) as ProblemDetail
    return {
      detail: body.detail ?? body.title,
      code: body.code,
      errors: body.errors,
    }
  } catch {
    return {}
  }
}

/** Parse preview — maps 400 ProblemDetail codes such as PAYLOAD_TOO_LARGE / OAS_VALIDATION. */
export async function previewOpenApi(
  body: OpenApiPreviewRequest,
): Promise<PreviewOpenApiResult> {
  const res = await fetch('/api/openapi/preview', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (res.ok) {
    const preview = (await res.json()) as OpenApiPreviewResponse
    return { ok: true, preview }
  }
  const problem = await parseProblemDetail(res)
  return { ok: false, status: res.status, ...problem }
}

/** Commit selected operations — re-sends content (no server session). */
export async function importOpenApi(
  body: OpenApiImportRequest,
): Promise<ImportOpenApiResult> {
  const res = await fetch('/api/openapi/import', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (res.ok) {
    const result = (await res.json()) as OpenApiImportResult
    return { ok: true, result }
  }
  const problem = await parseProblemDetail(res)
  return { ok: false, status: res.status, ...problem }
}
