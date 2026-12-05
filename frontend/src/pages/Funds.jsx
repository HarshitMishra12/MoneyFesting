import { useState } from 'react'
import { api } from '../api'
import { useApi } from '../hooks'
import { usePortfolio } from '../portfolio'
import { useToast } from '../toast'
import { dateTime, inr, inr0 } from '../format'
import CountUp from '../components/CountUp'
import Stat from '../components/Stat'

const QUICK = [10000, 50000, 100000, 500000]
const LABEL = { INITIAL: 'Starting balance', DEPOSIT: 'Funds added', WITHDRAW: 'Withdrawn' }

export default function Funds() {
  const { data, reload } = useApi('/api/funds')
  const pf = usePortfolio()
  const toast = useToast()
  const [amount, setAmount] = useState('')
  const [busy, setBusy] = useState(false)

  const act = async (kind) => {
    const v = parseFloat(amount)
    if (!(v > 0)) return toast('Enter an amount greater than 0', 'error')
    setBusy(true)
    try {
      await api(`/api/funds/${kind}`, { method: 'POST', body: { amount: v } })
      toast(kind === 'add' ? `Added ${inr(v)}` : `Withdrew ${inr(v)}`, 'success')
      setAmount('')
      reload(); pf.refresh()
    } catch (e) { toast(e.message, 'error') } finally { setBusy(false) }
  }

  return (
    <div className="page">
      <div className="page-head"><div><h1>Funds</h1><p className="muted">Virtual money only — add or withdraw anytime.</p></div></div>
      <div className="grid-2">
        <section className="card hero-card col">
          <span className="stat-label">Available to trade</span>
          <h2 className="big-number mono"><CountUp value={data?.balance ?? pf.cash} format={inr} /></h2>
          <div className="grid-2 tight">
            <Stat className="inner" label="Invested value" value={inr0(data?.investedValue ?? 0)} />
            <Stat className="inner" label="Net funds added" value={inr0(data?.netDeposits ?? 0)} />
          </div>
        </section>
        <section className="card">
          <h3>Add or withdraw</h3>
          <div className="field"><label htmlFor="amt">Amount (₹)</label>
            <input id="amt" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value.replace(/[^\d.]/g, '').slice(0, 10))} placeholder="e.g. 50000" /></div>
          <div className="chips">{QUICK.map((v) => <button key={v} type="button" className="chip-btn" onClick={() => setAmount(String(v))}>+{inr0(v)}</button>)}</div>
          <div className="trade-buttons"><button className="btn big buy" disabled={busy} onClick={() => act('add')}>Add funds</button><button className="btn big ghost" disabled={busy} onClick={() => act('withdraw')}>Withdraw</button></div>
        </section>
      </div>
      <section className="card table-card">
        <div className="card-head pad"><h3>Transactions</h3></div>
        <div className="table-scroll"><table className="table">
          <thead><tr><th>Time</th><th>Type</th><th className="r">Amount</th><th className="r">Balance after</th></tr></thead>
          <tbody>{(data?.transactions || []).map((t) => (
            <tr key={t.id}><td className="muted mono">{dateTime(t.createdAt)}</td><td>{LABEL[t.type] || t.type}</td>
              <td className={`r mono ${t.type === 'WITHDRAW' ? 'down' : 'up'}`}>{t.type === 'WITHDRAW' ? '-' : '+'}{inr(t.amount)}</td><td className="r mono">{inr(t.balanceAfter)}</td></tr>))}</tbody>
        </table></div>
      </section>
    </div>
  )
}
