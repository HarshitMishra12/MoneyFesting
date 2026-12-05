import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { AnimatePresence } from 'framer-motion'
import { api } from '../api'
import { useMarket } from '../market'
import { usePortfolio } from '../portfolio'
import { useAgent } from '../agent'
import { compact, inr, int, pct, signed, timeOnly, tone } from '../format'
import AreaChart from '../components/AreaChart'
import OrderModal from '../components/OrderModal'
import Stat from '../components/Stat'
import AiOrb from '../components/AiOrb'
import Empty from '../components/Empty'

const RANGES = [['live', 'Live'], ['1m', '1M'], ['3m', '3M']]

export default function StockDetail() {
  const symbol = (useParams().symbol || '').toUpperCase()
  const { quotes } = useMarket()
  const pf = usePortfolio()
  const { ask } = useAgent()
  const q = quotes[symbol]
  const [range, setRange] = useState('live')
  const [points, setPoints] = useState([])
  const [ticket, setTicket] = useState(null)

  useEffect(() => {
    let alive = true
    setPoints([])
    api(`/api/market/stocks/${symbol}/history?range=${range}`).then((d) => alive && setPoints(d)).catch(() => {})
    return () => { alive = false }
  }, [symbol, range])

  // In "Live" mode every WebSocket tick extends the chart.
  useEffect(() => {
    if (range !== 'live' || !q?.ltp) return
    setPoints((p) => (p.length ? [...p.slice(-599), { t: Date.now(), p: q.ltp }] : p))
  }, [q?.tick, range]) // eslint-disable-line react-hooks/exhaustive-deps

  if (!q) {
    const loaded = Object.keys(quotes).length > 0
    return <div className="page"><Empty title={loaded ? `“${symbol}” not found` : 'Loading…'} action={<Link className="btn primary" to="/market">Back to Marketwatch</Link>}>{loaded ? 'That symbol is not in the simulated market.' : 'Connecting to the market.'}</Empty></div>
  }

  const holding = pf.holdings.find((h) => h.symbol === symbol)
  const lo = points.length ? Math.min(...points.map((x) => x.p)) : q.low
  const hi = points.length ? Math.max(...points.map((x) => x.p)) : q.high

  return (
    <div className="page">
      <div className="page-head">
        <div>
          <Link to="/market" className="back">← Marketwatch</Link>
          <h1>{symbol} <small className="muted">{q.name}</small></h1>
          <span className="chip">{q.sector}</span>
        </div>
        <div className="price-block">
          <b key={q.tick} className={`big-number mono flash-${q.dir}`}>{inr(q.ltp)}</b>
          <span className={`mono ${tone(q.change)}`}>{q.change >= 0 ? '+' : ''}{q.change?.toFixed(2)} ({pct(q.changePct)})</span>
        </div>
      </div>

      <div className="grid-detail">
        <section className="card">
          <div className="card-head">
            <div className="tabs compact">{RANGES.map(([k, l]) => <button key={k} className={range === k ? 'on' : ''} onClick={() => setRange(k)}>{l}</button>)}</div>
            <span className="muted mono">{range === 'live' ? 'streaming' : `${points.length} sessions`} · {inr(lo)} – {inr(hi)}</span>
          </div>
          <AreaChart points={points} height={320} formatT={(t) => (typeof t === 'number' ? timeOnly(new Date(t).toISOString()) : t)} />
        </section>

        <aside className="stack">
          <section className="card trade-card">
            <div className="trade-buttons">
              <button className="btn big buy" onClick={() => setTicket('BUY')}>Buy</button>
              <button className="btn big sell" onClick={() => setTicket('SELL')}>Sell</button>
            </div>
            {holding && <p className="mono muted">You hold <b>{holding.quantity}</b> @ {inr(holding.avgPrice)} · <span className={tone(holding.pnl)}>{signed(holding.pnl)}</span></p>}
            <button className="btn ghost ai-ask" onClick={() => ask(`Analyse ${symbol}`)}><AiOrb size={20} /> Ask AI about {symbol}</button>
          </section>
          <section className="card">
            <dl className="kv">
              <div><dt>Open</dt><dd className="mono">{inr(q.open)}</dd></div>
              <div><dt>Prev. close</dt><dd className="mono">{inr(q.prevClose)}</dd></div>
              <div><dt>Day high</dt><dd className="mono up">{inr(q.high)}</dd></div>
              <div><dt>Day low</dt><dd className="mono down">{inr(q.low)}</dd></div>
              <div><dt>Volume</dt><dd className="mono">{compact(q.volume || 0)}</dd></div>
            </dl>
          </section>
        </aside>
      </div>

      <AnimatePresence>{ticket && <OrderModal symbol={symbol} side={ticket} onClose={() => setTicket(null)} />}</AnimatePresence>
    </div>
  )
}
