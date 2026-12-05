import { createContext, useContext, useEffect, useMemo, useRef, useState } from 'react'
import { api, wsUrl } from './api'

const MarketContext = createContext(null)
export const useMarket = () => useContext(MarketContext)

const HISTORY = 60

/**
 * Keeps one WebSocket open to /ws/market and exposes every stock's live price.
 * quotes[symbol] = { symbol, name, sector, ltp, change, changePct, high, low, open, prevClose, volume, dir, tick }
 * `dir` is 'up' | 'down' for the last move; `tick` changes on every update (used to re-trigger flash animations).
 */
export function MarketProvider({ children }) {
  const [quotes, setQuotes] = useState({})
  const [status, setStatus] = useState('connecting')
  const history = useRef({})          // symbol -> recent prices for sparklines
  const meta = useRef({})             // static info from REST

  useEffect(() => {
    let ws, retry, closed = false, attempts = 0

    api('/api/market/stocks').then((list) => {
      const base = {}
      list.forEach((q) => { meta.current[q.symbol] = q; base[q.symbol] = { ...q, dir: null, tick: 0 }; history.current[q.symbol] = [q.ltp] })
      setQuotes((prev) => ({ ...base, ...prev }))
    }).catch(() => {})

    const connect = () => {
      setStatus('connecting')
      ws = new WebSocket(wsUrl())
      ws.onopen = () => { attempts = 0; setStatus('live') }
      ws.onmessage = (ev) => {
        let msg
        try { msg = JSON.parse(ev.data) } catch { return }
        if (msg.type !== 'tick') return
        setQuotes((prev) => {
          const next = { ...prev }
          for (const r of msg.quotes) {
            const old = prev[r.s]
            const m = meta.current[r.s] || old || {}
            const dir = old && r.p !== old.ltp ? (r.p > old.ltp ? 'up' : 'down') : old?.dir ?? null
            const h = history.current[r.s] || (history.current[r.s] = [])
            h.push(r.p)
            if (h.length > HISTORY) h.shift()
            next[r.s] = {
              ...m, symbol: r.s, ltp: r.p, change: r.c, changePct: r.cp, high: r.h, low: r.l, volume: r.v,
              dir, tick: (old?.tick ?? 0) + (old && r.p !== old.ltp ? 1 : 0),
            }
          }
          return next
        })
      }
      ws.onclose = () => {
        if (closed) return
        setStatus('offline')
        retry = setTimeout(connect, Math.min(10000, 1000 * 2 ** attempts++))
      }
      ws.onerror = () => ws.close()
    }
    connect()

    return () => { closed = true; clearTimeout(retry); ws?.close() }
  }, [])

  const value = useMemo(() => ({ quotes, status, history: history.current }), [quotes, status])
  return <MarketContext.Provider value={value}>{children}</MarketContext.Provider>
}
