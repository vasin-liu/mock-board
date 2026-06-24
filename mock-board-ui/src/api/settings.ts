export type GlobalSettings = {
  fallbackStatus: number | null
  fallbackBody: string | null
  fallbackContentType: string | null
  updatedAt: string | null
}

export type UpdateGlobalSettingsInput = {
  fallbackStatus: number
  fallbackBody: string
  fallbackContentType: string
}

export async function getSettings(): Promise<GlobalSettings> {
  const res = await fetch('/api/settings')
  if (!res.ok) {
    throw new Error(`getSettings failed: ${res.status}`)
  }
  return res.json() as Promise<GlobalSettings>
}

export async function updateSettings(
  input: UpdateGlobalSettingsInput,
): Promise<GlobalSettings> {
  const res = await fetch('/api/settings', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input),
  })
  if (!res.ok) {
    throw new Error(`updateSettings failed: ${res.status}`)
  }
  return res.json() as Promise<GlobalSettings>
}
