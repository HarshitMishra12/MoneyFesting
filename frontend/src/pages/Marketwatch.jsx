import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { api } from '../api'
import { useApi } from '../hooks'
import { useMarket } from '../market'
import { useToast } from '../toast'
import { compact, inr, pct, tone } from '../format'
import Icon from '../components/Icon'
import Sparkline from '../components/Sparkline'
import OrderModal from '../components/OrderModal'
import Empty from '../components/Empty'

export default function Marketwatch() {
  const { quotes, history } = useMarket()
  const toast = useToast()
  const wl = useApi('/api/watchlist')
  const [tab, setTab] = useState('watch')
  const [q, setQ] = useState('')
  const [ticket, setTicket] = useState(null)

  const watched = useMemo(() => new Set((wl.data || []).map((s) => s.symbol)), [wl.data])

  const rows = useMemo(() => {
    const needle = q.trim().toLowerCase()
    const all = Object.values(quotes).filter((s) => s.ltp != null)
    const base = tab === 'watch' ? all.filter((s) => watched.has(s.symbol)) : all
    return base
      .filter((s) => !needle || [s.symbol, s.name, s.sector].some((x) => x?.toLowerCase().includes(needle)))
      .sort((a, b) => a.symbol.localeCompare(b.symbol))
  }, [quotes, tab, q, watched])

  const toggle = async (symbol) => {
    try {
      await api(watched.has(symbol) ? `/api/watchlist/${symbol}` : '/api/watchlist', { method: watched.has(symbol) ? 'DELETE' : 'POST', body: watched.has(symbol) ? undefined : { symbol } })
      wl.reload()
    } catch (e) { toast(e.message, 'error') }
  }

  return (
    <div className="page">
      <div className="page-head">
        <div><h1>Marketwatch</h1><p className="muted">{Object.keys(quotes).length} simulated NSE stocks · prices update every second</p></div>
        <div className="search"><Icon name="search" size={16} /><input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Search symbol, company or sector" aria-label="Search stocks" /></div>
      </div>

      <div className="tabs">
        <button className={tab === 'watch' ? 'on' : ''} onClick={() => setTab('watch')}>Watchlist <em>{watched.size}</em></button>
        <button className={tab === 'all' ? 'on' : ''} onClick={() => setTab('all')}>All stocks</button>
      </div>

      <div className="card table-card">
        {rows.length === 0 ? (
          <Empty title={tab === 'watch' && !q ? 'Your watchlist is empty' : 'No stocks match'}>{tab === 'watch' && !q ? 'Open “All stocks” and tap the star to add some.' : 'Try a different search.'}</Empty>
        ) : (
          <div className="table-scroll">
            <table className="table">
              <thead><tr><th>Stock</th><th className="hide-sm">Trend</th><th className="r">Price</th><th className="r">Change</th><th className="r hide-sm">Volume</th><th className="r">Trade</th></tr></thead>
              <tbody>
                <AnimatePresence initial={false}>
                  {rows.map((s) => (
                    <motion.tr key={s.symbol} layout initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
                      <td>
                        <div className="stock-cell">
                          <button className={`star ${watched.has(s.symbol) ? 'on' : ''}`} onClick={() => toggle(s.symbol)} aria-label={watched.has(s.symbol) ? `Remove ${s.symbol} from watchlist` : `Add ${s.symbol} to watchlist`}><Icon name="star" size={16} /></button>
                          <Link to={`/stock/${s.symbol}`}><b>{s.symbol}</b><small className="muted">{s.name}</small></Link>
                        </div>
                      </td>
                      <td className="hide-sm"><Sparkline data={history[s.symbol]} /></td>
                      <td className="r mono"><span key={s.tick} className={`flash-${s.dir}`}>{inr(s.ltp)}</span></td>
                      <td className={`r mono ${tone(s.changePct)}`}>{pct(s.changePct)}<small>{s.change >= 0 ? '+' : ''}{s.change?.toFixed(2)}</small></td>
                      <td className="r mono muted hide-sm">{compact(s.volume || 0)}</td>
                      <td className="r"><div className="row-actions">
                        <button className="mini buy" onClick={() => setTicket({ symbol: s.symbol, side: 'BUY' })}>B</button>
                        <button className="mini sell" onClick={() => setTicket({ symbol: s.symbol, side: 'SELL' })}>S</button>
                      </div></td>
                    </motion.tr>
                  ))}
                </AnimatePresence>
              </tbody>
            </table>
          </div>
        )}
      </div>
      <AnimatePresence>{ticket && <OrderModal key={ticket.symbol + ticket.side} {...ticket} onClose={() => setTicket(null)} />}</AnimatePresence>
    </div>
  )
}
