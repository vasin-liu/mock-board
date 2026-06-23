export type Endpoint = {
  id: string
  method: string
  path: string
  config: {
    contentType?: string
    body?: string
    description?: string
  }
}

export type CreateEndpointInput = {
  method: string
  path: string
  contentType: string
  body: string
}

export type CreateEndpointResult =
  | { ok: true }
  | { ok: false; status: number }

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
  const res = await fetch('/api/endpoints', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      method: input.method,
      path: input.path,
      config: { contentType: input.contentType, body: input.body },
    }),
  })

  if (res.status === 201) {
    return { ok: true }
  }
  return { ok: false, status: res.status }
}
