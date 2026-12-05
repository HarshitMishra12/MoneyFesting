import { useState } from 'react'
import { Link } from 'react-router-dom'
import { AnimatePresence } from 'framer-motion'
import { usePortfolio } from '../portfolio'
import { inr, inr0, pct, signed, tone } from '../format'
import OrderModal from '../components/OrderModal'
import Stat from '../components/Stat'
import Empty from '../components/Empty'

export default function Holdings() {
  const pf = usePortfolio()
  const [ticket, setTicket] = useState(null)
  const dayChange = pf.holdings.reduce((a, h) => a + h.dayChange, 0)
  const invested = pf.holdings.reduce((a, h) => a + h.invested, 0)
  const current = pf.holdings.reduce((a, h) => a + h.currentValue, 0)
  const pnl = current - invested

  return (
    <div className="page">
      <div className="page-head"><div><h1>Holdings</h1><p className="muted">Delivery shares you own, repriced live.</p></div></div>
      <div className="grid-4">
        <Stat label="Invested" value={inr0(invested)} />
        <Stat label="Current value" value={inr0(current)} />
        <Stat label="Total P&L" value={signed(pnl)} sub={pct(invested ? (pnl / invested) * 100 : 0)} tone={tone(pnl)} />
        <Stat label="Day's change" value={signed(dayChange)} tone={tone(dayChange)} />
      </div>
      <div className="card table-card">
        {pf.holdings.length === 0 ? (
          <Empty title="No holdings yet" action={<Link className="btn primary" to="/market">Go to Marketwatch</Link>}>Buy shares with the Delivery product and they will appear here.</Empty>
        ) : (
          <div className="table-scroll"><table className="table">
            <thead><tr><th>Stock</th><th className="r">Qty</th><th className="r">Avg cost</th><th className="r">LTP</th><th className="r hide-sm">Invested</th><th className="r">Current</th><th className="r">P&L</th><th className="r hide-sm">Day</th><th /></tr></thead>
            <tbody>{pf.holdings.map((h) => (
              <tr key={h.symbol}>
                <td><Link to={`/stock/${h.symbol}`}><b>{h.symbol}</b><small className="muted">{h.name}</small></Link></td>
                <td className="r mono">{h.quantity}</td>
                <td className="r mono">{inr(h.avgPrice)}</td>
                <td className="r mono">{inr(h.ltp)}</td>
                <td className="r mono hide-sm">{inr(h.invested)}</td>
                <td className="r mono">{inr(h.currentValue)}</td>
                <td className={`r mono ${tone(h.pnl)}`}>{signed(h.pnl)}<small>{pct(h.pnlPct)}</small></td>
                <td className={`r mono hide-sm ${tone(h.dayChange)}`}>{pct(h.dayChangePct)}</td>
                <td className="r"><div className="row-actions"><button className="mini buy" onClick={() => setTicket({ symbol: h.symbol, side: 'BUY' })}>B</button><button className="mini sell" onClick={() => setTicket({ symbol: h.symbol, side: 'SELL' })}>S</button></div></td>
              </tr>))}</tbody>
          </table></div>
        )}
      </div>
      <AnimatePresence>{ticket && <OrderModal key={ticket.symbol + ticket.side} {...ticket} onClose={() => setTicket(null)} />}</AnimatePresence>
    </div>
  )
}
