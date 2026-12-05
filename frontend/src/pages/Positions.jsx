import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { usePortfolio } from '../portfolio'
import { useToast } from '../toast'
import { inr, signed, tone } from '../format'
import Stat from '../components/Stat'
import Empty from '../components/Empty'

export default function Positions() {
  const pf = usePortfolio()
  const toast = useToast()
  const [busy, setBusy] = useState('')
  const total = pf.positions.reduce((a, p) => a + p.totalPnl, 0)
  const open = pf.positions.filter((p) => p.quantity > 0).length

  const squareOff = async (p) => {
    setBusy(p.symbol)
    try {
      const o = await api('/api/orders', { method: 'POST', body: { symbol: p.symbol, side: 'SELL', product: 'MIS', orderType: 'MARKET', quantity: p.quantity } })
      await pf.refresh()
      if (o.status === 'REJECTED') toast(o.rejectReason, 'error')
      else toast(`Squared off ${p.quantity} ${p.symbol} @ ${inr(o.executedPrice)}`, 'success')
    } catch (e) { toast(e.message, 'error') } finally { setBusy('') }
  }

  return (
    <div className="page">
      <div className="page-head"><div><h1>Positions</h1><p className="muted">Today's intraday trades. Open positions auto square-off at 3:20 PM IST.</p></div></div>
      <div className="grid-4">
        <Stat label="Open positions" value={open} />
        <Stat label="Day P&L" value={signed(total)} tone={tone(total)} />
        <Stat label="Unrealized" value={signed(pf.positions.reduce((a, p) => a + p.unrealizedPnl, 0))} tone={tone(total)} />
        <Stat label="Booked today" value={signed(pf.positions.reduce((a, p) => a + p.realizedPnl, 0))} />
      </div>
      <div className="card table-card">
        {pf.positions.length === 0 ? (
          <Empty title="No positions today" action={<Link className="btn primary" to="/market">Trade intraday</Link>}>Choose the Intraday product on an order ticket to open a position.</Empty>
        ) : (
          <div className="table-scroll"><table className="table">
            <thead><tr><th>Stock</th><th className="r">Qty</th><th className="r">Avg</th><th className="r">LTP</th><th className="r hide-sm">Booked</th><th className="r">P&L</th><th /></tr></thead>
            <tbody>{pf.positions.map((p) => (
              <tr key={p.symbol} className={p.quantity === 0 ? 'closed' : ''}>
                <td><Link to={`/stock/${p.symbol}`}><b>{p.symbol}</b><small className="muted">{p.quantity === 0 ? 'Closed' : 'MIS'}</small></Link></td>
                <td className="r mono">{p.quantity}</td>
                <td className="r mono">{p.quantity ? inr(p.avgPrice) : '—'}</td>
                <td className="r mono">{inr(p.ltp)}</td>
                <td className={`r mono hide-sm ${tone(p.realizedPnl)}`}>{signed(p.realizedPnl)}</td>
                <td className={`r mono ${tone(p.totalPnl)}`}>{signed(p.totalPnl)}</td>
                <td className="r">{p.quantity > 0 && <button className="btn ghost small" disabled={busy === p.symbol} onClick={() => squareOff(p)}>{busy === p.symbol ? '…' : 'Square off'}</button>}</td>
              </tr>))}</tbody>
          </table></div>
        )}
      </div>
    </div>
  )
}
