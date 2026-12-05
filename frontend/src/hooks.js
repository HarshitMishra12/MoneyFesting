import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from './api'

/** GET a path; optionally poll. Returns { data, error, loading, reload }. */
export function useApi(path, { interval = 0, enabled = true } = {}) {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(enabled)
  const alive = useRef(true)

  const load = useCallback(async (silent = false) => {
    if (!enabled) return
    if (!silent) setLoading(true)
    try {
      const d = await api(path)
      if (alive.current) { setData(d); setError('') }
    } catch (e) {
      if (alive.current) setError(e.message)
    } finally {
      if (alive.current) setLoading(false)
    }
  }, [path, enabled])

  useEffect(() => {
    alive.current = true
    load()
    let t
    if (interval > 0) t = setInterval(() => load(true), interval)
    return () => { alive.current = false; clearInterval(t) }
  }, [load, interval])

  return { data, error, loading, reload: () => load(true) }
}

export const usePrefersReducedMotion = () =>
  typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
