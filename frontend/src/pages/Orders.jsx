import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { useApi } from '../hooks'
import { usePortfolio } from '../portfolio'
import { useToast } from '../toast'
import { dateTime, inr } from '../format'
import Empty from '../components/Empty'

const FILTERS = [['all', 'All'], ['PENDING', 'Open'], ['EXECUTED', 'Executed'], ['REJECTED', 'Rejected'], ['CANCELLED', 'Cancelled']]

export default function Orders() {
  const { data, loading, error, reload } = useApi('/api/orders', { interval: 3000 })
  const pf = usePortfolio()
  const toast = useToast()
  const [f, setF] = useState('all')

  const list = (data || []).filter((o) => f === 'all' || o.status === f)

  const cancel = async (id) => {
    try { await api(`/api/orders/${id}`, { method: 'DELETE' }); toast('Order cancelled', 'info'); reload(); pf.refresh() }
    catch (e) { toast(e.message, 'error') }
  }

  return (
    <div className="page">
      <div className="page-head"><div><h1>Orders</h1><p className="muted">Limit orders fill automatically when the price reaches them.</p></div></div>
      <div className="tabs">{FILTERS.map(([k, l]) => <button key={k} className={f === k ? 'on' : ''} onClick={() => setF(k)}>{l}</button>)}</div>
      <div className="card table-card">
        {error && <p className="form-error pad">{error}</p>}
        {!loading && list.length === 0 ? (
          <Empty title="No orders here" action={<Link className="btn primary" to="/market">Place an order</Link>}>Orders you place will be listed here.</Empty>
        ) : (
          <div className="table-scroll"><table className="table">
            <thead><tr><th>Time</th><th>Type</th><th>Stock</th><th>Product</th><th className="r">Qty</th><th className="r">Price</th><th>Status</th><th /></tr></thead>
            <tbody>{list.map((o) => (
              <tr key={o.id}>
                <td className="muted mono">{dateTime(o.createdAt)}</td>
                <td><span className={`chip ${o.side === 'BUY' ? 'up' : 'down'}`}>{o.side}</span></td>
                <td><Link to={`/stock/${o.symbol}`}><b>{o.symbol}</b></Link></td>
                <td className="muted">{o.product === 'MIS' ? 'Intraday' : 'Delivery'} · {o.orderType === 'LIMIT' ? 'Limit' : 'Market'}</td>
                <td className="r mono">{o.quantity}</td>
                <td className="r mono">{o.executedPrice ? inr(o.executedPrice) : o.limitPrice ? inr(o.limitPrice) : 'Market'}</td>
                <td><span className={`chip status ${o.status.toLowerCase()}`}>{o.status === 'PENDING' ? 'OPEN' : o.status}</span>{o.rejectReason && <small className="reason">{o.rejectReason}</small>}</td>
                <td className="r">{o.status === 'PENDING' && <button className="btn ghost small" onClick={() => cancel(o.id)}>Cancel</button>}</td>
              </tr>))}</tbody>
          </table></div>
        )}
      </div>
    </div>
  )
}
