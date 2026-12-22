const BASE = 'http://localhost:8080'

export async function api(path, method = 'GET', body) {
  let res
  try {
    res = await fetch(BASE + path, {
      method,
      headers: body && { 'Content-Type': 'application/json' },
      body: body && JSON.stringify(body),
      // Writes may wait on the AI, so they get longer than polls.
      signal: AbortSignal.timeout(method === 'GET' ? 8000 : 30000),
    })
  } catch (e) {
    throw new Error(e.name === 'TimeoutError' ? 'The server took too long to answer' : `Cannot reach the server at ${BASE}`)
  }
  const data = await res.json().catch(() => null)
  if (!res.ok) {
    throw Object.assign(new Error(data?.error ?? `Server error ${res.status}`), { status: res.status })
  }
  return data
}
