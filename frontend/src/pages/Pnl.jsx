import { motion } from 'framer-motion'
import { useApi } from '../hooks'
import { dateTime, inr, pct, signed, tone } from '../format'
import Stat from '../components/Stat'
import Empty from '../components/Empty'

export default function Pnl() {
  const { data, loading, error } = useApi('/api/pnl', { interval: 5000 })
  const entries = data?.entries || []
  const max = Math.max(1, ...(data?.bySymbol || []).map((s) => Math.abs(s.pnl)))

  return (
    <div className="page">
      <div className="page-head"><div><h1>Profit &amp; Loss</h1><p className="muted">Realized results from the shares you've sold.</p></div></div>
      {error && <p className="form-error">{error}</p>}
      <div className="grid-4">
        <Stat label="Total realized" value={signed(data?.totalRealized ?? 0)} tone={tone(data?.totalRealized)} />
        <Stat label="Today" value={signed(data?.todayRealized ?? 0)} tone={tone(data?.todayRealized)} />
        <Stat label="Win rate" value={`${(data?.winRate ?? 0).toFixed(0)}%`} sub={`${data?.wins ?? 0}W · ${data?.losses ?? 0}L`} />
        <Stat label="Best / worst" value={signed(data?.bestTrade ?? 0)} sub={signed(data?.worstTrade ?? 0)} tone="up" />
      </div>
      {!loading && entries.length === 0 ? (
        <section className="card"><Empty title="No closed trades yet">Sell something you own and the profit or loss will appear here.</Empty></section>
      ) : (
        <>
          <section className="card">
            <div className="card-head"><h3>By stock</h3></div>
            <ul className="bars">
              {(data?.bySymbol || []).map((s, i) => (
                <li key={s.symbol}><b>{s.symbol}</b>
                  <span className="bar-track"><motion.em className={tone(s.pnl)} initial={{ width: 0 }} animate={{ width: `${(Math.abs(s.pnl) / max) * 100}%` }} transition={{ duration: 0.7, delay: i * 0.05 }} /></span>
                  <span className={`mono ${tone(s.pnl)}`}>{signed(s.pnl)}</span><small className="muted">{s.trades} trade{s.trades > 1 ? 's' : ''}</small></li>
              ))}
            </ul>
          </section>
          <section className="card table-card">
            <div className="table-scroll"><table className="table">
              <thead><tr><th>Time</th><th>Stock</th><th className="r">Qty</th><th className="r">Buy avg</th><th className="r">Sell</th><th className="r">P&L</th></tr></thead>
              <tbody>{entries.map((e) => (
                <tr key={e.id}><td className="muted mono">{dateTime(e.createdAt)}</td><td><b>{e.symbol}</b> <small className="muted">{e.product === 'MIS' ? 'Intraday' : 'Delivery'}</small></td>
                  <td className="r mono">{e.quantity}</td><td className="r mono">{inr(e.buyAvg)}</td><td className="r mono">{inr(e.sellPrice)}</td>
                  <td className={`r mono ${tone(e.pnl)}`}>{signed(e.pnl)}<small>{pct(e.pnlPct)}</small></td></tr>))}</tbody>
            </table></div>
          </section>
        </>
      )}
    </div>
  )
}
