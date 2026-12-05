const BASE = import.meta.env.VITE_API_URL || ''
const TOKEN_KEY = 'mf_token'
const USER_KEY = 'mf_user'

export const session = {
  token: () => localStorage.getItem(TOKEN_KEY),
  user: () => {
    try { return JSON.parse(localStorage.getItem(USER_KEY)) } catch { return null }
  },
  save: (token, user) => {
    localStorage.setItem(TOKEN_KEY, token)
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  },
  clear: () => {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  },
}

let onUnauthorized = () => {}
export const setUnauthorizedHandler = (fn) => { onUnauthorized = fn }

async function errorMessage(res) {
  try {
    const body = await res.json()
    if (body?.error) return body.error
  } catch { /* not json */ }
  if (res.status === 401) return 'Please log in again'
  if (res.status === 403) return 'You are not allowed to do that'
  return `Request failed (${res.status})`
}

export async function api(path, { method = 'GET', body, signal } = {}) {
  const headers = { Accept: 'application/json' }
  const token = session.token()
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  let res
  try {
    res = await fetch(BASE + path, { method, headers, signal, body: body === undefined ? undefined : JSON.stringify(body) })
  } catch (e) {
    if (e.name === 'AbortError') throw e
    throw new Error('Cannot reach the server. Is the backend running on port 8080?')
  }
  if (!res.ok) {
    if ((res.status === 401 || res.status === 403) && token && !path.startsWith('/api/auth/')) onUnauthorized()
    throw new Error(await errorMessage(res))
  }
  if (res.status === 204) return null
  return res.json()
}

/**
 * Streams the AI agent's answer (Server-Sent Events over fetch, so the JWT header can be sent).
 * Calls onEvent(name, data) for: mode, thought, step, proposal, message, error, done.
 */
export async function streamAgent(messages, onEvent, signal) {
  const token = session.token()
  let res
  try {
    res = await fetch(BASE + '/api/agent/chat', {
      method: 'POST',
      signal,
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream', Authorization: `Bearer ${token}` },
      body: JSON.stringify({ messages }),
    })
  } catch (e) {
    if (e.name === 'AbortError') throw e
    throw new Error('Cannot reach the server. Is the backend running?')
  }
  if (!res.ok) {
    if (res.status === 401 || res.status === 403) onUnauthorized()
    throw new Error(await errorMessage(res))
  }

  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let idx
    while ((idx = buffer.indexOf('\n\n')) >= 0) {
      const raw = buffer.slice(0, idx)
      buffer = buffer.slice(idx + 2)
      let name = 'message'
      const dataLines = []
      for (const line of raw.split('\n')) {
        if (line.startsWith('event:')) name = line.slice(6).trim()
        else if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart())
      }
      if (!dataLines.length) continue
      try { onEvent(name, JSON.parse(dataLines.join('\n'))) } catch { /* ignore malformed frame */ }
    }
  }
}

export const wsUrl = () => {
  if (import.meta.env.VITE_WS_URL) return import.meta.env.VITE_WS_URL
  const proto = window.location.protocol === 'https:' ? 'wss' : 'ws'
  return `${proto}://${window.location.host}/ws/market`
}
