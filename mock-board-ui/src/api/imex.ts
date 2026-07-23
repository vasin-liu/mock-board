import type { EndpointConfig } from './endpoints'

/** Package endpoint row — omits pathType/version/timestamps (IMEX package shape). */
export type PackageEndpoint = {
  id?: string | null
  method: string
  path: string
  priority?: number | null
  enabled?: boolean | null
  config?: EndpointConfig | null
}

/** Global settings subset in a portable package (no updatedAt). */
export type PackageSettings = {
  fallbackStatus?: number | null
  fallbackBody?: string | null
  fallbackContentType?: string | null
}

export type ConfigPackageDocument = {
  schemaVersion: number
  exportedAt?: string | null
  endpoints: PackageEndpoint[]
  settings?: PackageSettings | null
}

export type ExportRequest = {
  endpointIds?: string[] | null
  includeSettings?: boolean | null
  anonymize?: boolean | null
}

export type ImportStrategy = 'MERGE' | 'REPLACE'

export type ConflictAction = 'OVERWRITE' | 'SKIP' | 'CREATE'

export type ConflictType = 'ID' | 'PATH_METHOD'

export type PreviewRequest = {
  document: ConfigPackageDocument
  strategy: ImportStrategy
}

export type ConflictItem = {
  type: ConflictType
  method: string
  path: string
  localId?: string | null
  incomingId?: string | null
  defaultAction: ConflictAction
  conflictKey: string
}

export type PreviewResponse = {
  conflicts: ConflictItem[]
  localEndpointCount: number
  conflictCount?: number
  wouldCreate?: number
  wouldOverwrite?: number
  wouldSkip?: number
}

export type Resolution = {
  conflictKey: string
  action: ConflictAction
}

export type ImportRequest = {
  document: ConfigPackageDocument
  strategy: ImportStrategy
  importSettings: boolean
  resolutions?: Resolution[] | null
}

export type ImportResult = {
  created: number
  overwritten: number
  skipped: number
  createdFromConflict: number
  settingsImported: boolean
}

export type ImexProblemError = {
  path?: string
  message?: string
}

type ProblemDetail = {
  detail?: string
  title?: string
  code?: string
  errors?: ImexProblemError[]
}

export type ImexApiError = {
  ok: false
  status: number
  detail?: string
  code?: string
  errors?: ImexProblemError[]
}

export type ExportConfigResult =
  | { ok: true; document: ConfigPackageDocument }
  | ImexApiError

export type PreviewImportResult =
  | { ok: true; preview: PreviewResponse }
  | ImexApiError

export type CommitImportResult =
  | { ok: true; result: ImportResult }
  | ImexApiError

async function parseProblemDetail(
  res: Response,
): Promise<{ detail?: string; code?: string; errors?: ImexProblemError[] }> {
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

export async function exportConfig(body: ExportRequest): Promise<ExportConfigResult> {
  const res = await fetch('/api/import-export/export', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (res.ok) {
    const document = (await res.json()) as ConfigPackageDocument
    return { ok: true, document }
  }
  const problem = await parseProblemDetail(res)
  return { ok: false, status: res.status, ...problem }
}

export async function previewImport(body: PreviewRequest): Promise<PreviewImportResult> {
  const res = await fetch('/api/import-export/preview', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (res.ok) {
    const preview = (await res.json()) as PreviewResponse
    return { ok: true, preview }
  }
  const problem = await parseProblemDetail(res)
  return { ok: false, status: res.status, ...problem }
}

export async function commitImport(body: ImportRequest): Promise<CommitImportResult> {
  const res = await fetch('/api/import-export/import', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (res.ok) {
    const result = (await res.json()) as ImportResult
    return { ok: true, result }
  }
  const problem = await parseProblemDetail(res)
  return { ok: false, status: res.status, ...problem }
}

/** Pretty-print JSON Blob download via temporary object URL (no extra deps). */
export function downloadJson(filename: string, data: unknown): void {
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}

function pad2(n: number): string {
  return String(n).padStart(2, '0')
}

/** Local-clock timestamp `YYYYMMDD-HHmmss` for download filenames (UI-SPEC). */
export function formatImexTimestamp(date: Date = new Date()): string {
  const y = date.getFullYear()
  const mo = pad2(date.getMonth() + 1)
  const d = pad2(date.getDate())
  const h = pad2(date.getHours())
  const mi = pad2(date.getMinutes())
  const s = pad2(date.getSeconds())
  return `${y}${mo}${d}-${h}${mi}${s}`
}

export function buildExportFilename(date?: Date): string {
  return `mock-board-export-${formatImexTimestamp(date)}.json`
}

export function buildBackupFilename(date?: Date): string {
  return `mock-board-backup-${formatImexTimestamp(date)}.json`
}
