import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import { api } from './api'
import { useAuth } from './auth'
import { useMarket } from './market'

const PortfolioContext = createContext(null)
export const usePortfolio = () => useContext(PortfolioContext)

/**
 * Loads cash, holdings and positions once (and again after every order) and then re-prices them
 * with the live WebSocket quotes, so net worth and P&L move every second without extra requests.
 */
export function PortfolioProvider({ children }) {
  const { user } = useAuth()
  const { quotes } = useMarket()
  const [raw, setRaw] = useState({ summary: null, holdings: [], positions: [] })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [trail, setTrail] = useState([])           // recent net-worth samples for the sparkline
  const lastSample = useRef(0)

  const refresh = useCallback(async () => {
    try {
      const [summary, holdings, positions] = await Promise.all([
        api('/api/portfolio'), api('/api/holdings'), api('/api/positions'),
      ])
      setRaw({ summary, holdings, positions })
      setError('')
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { if (user) refresh(); else { setRaw({ summary: null, holdings: [], positions: [] }); setTrail([]) } }, [user, refresh])

  const live = useMemo(() => {
    const { summary, holdings, positions } = raw
    const px = (s, fallback) => quotes[s]?.ltp ?? fallback

    const hs = holdings.map((h) => {
      const q = quotes[h.symbol]
      const ltp = px(h.symbol, h.ltp)
      const invested = h.avgPrice * h.quantity
      const current = ltp * h.quantity
      const prev = q?.prevClose ?? h.ltp - h.dayChange / Math.max(1, h.quantity)
      return { ...h, ltp, invested, currentValue: current, pnl: current - invested,
        pnlPct: invested ? ((current - invested) / invested) * 100 : 0,
        dayChange: (ltp - prev) * h.quantity, dayChangePct: prev ? ((ltp - prev) / prev) * 100 : 0 }
    })
    const ps = positions.map((p) => {
      const ltp = px(p.symbol, p.ltp)
      const unrealized = p.quantity ? (ltp - p.avgPrice) * p.quantity : 0
      return { ...p, ltp, unrealizedPnl: unrealized, totalPnl: unrealized + p.realizedPnl, value: ltp * p.quantity }
    })

    const cash = summary?.cash ?? 0
    const holdingsValue = hs.reduce((a, h) => a + h.currentValue, 0)
    const positionsValue = ps.reduce((a, p) => a + p.value, 0)
    const total = cash + holdingsValue + positionsValue
    const invested = hs.reduce((a, h) => a + h.invested, 0) + ps.reduce((a, p) => a + p.avgPrice * p.quantity, 0)
    const unrealized = hs.reduce((a, h) => a + h.pnl, 0) + ps.reduce((a, p) => a + p.unrealizedPnl, 0)
    const dayPnl = hs.reduce((a, h) => a + h.dayChange, 0) + ps.reduce((a, p) => a + p.totalPnl, 0)
    const netDeposits = summary?.netDeposits ?? 0
    return {
      holdings: hs, positions: ps, cash, holdingsValue, positionsValue, total, invested, unrealized,
      unrealizedPct: invested ? (unrealized / invested) * 100 : 0,
      dayPnl, dayPct: total - dayPnl ? (dayPnl / (total - dayPnl)) * 100 : 0,
      realized: summary?.realizedPnl ?? 0, netDeposits,
      overall: total - netDeposits, overallPct: netDeposits ? ((total - netDeposits) / netDeposits) * 100 : 0,
      byStock: summary?.byStock ?? [], bySector: summary?.bySector ?? [],
    }
  }, [raw, quotes])

  useEffect(() => {
    const now = Date.now()
    if (!raw.summary || now - lastSample.current < 1500) return
    lastSample.current = now
    setTrail((t) => [...t.slice(-89), live.total])
  }, [live.total, raw.summary])

  const value = useMemo(() => ({ ...live, loaded: !!raw.summary, loading, error, trail, refresh }), [live, raw.summary, loading, error, trail, refresh])
  return <PortfolioContext.Provider value={value}>{children}</PortfolioContext.Provider>
}
