import { useMemo, useState } from 'react'
import { usePortfolio } from '../portfolio'
import { useMarket } from '../market'
import { useAgent } from '../agent'
import { inr, inr0, pct, signed, tone } from '../format'
import Donut, { PALETTE } from '../components/Donut'
import Stat from '../components/Stat'
import AiOrb from '../components/AiOrb'

export default function Portfolio() {
  const pf = usePortfolio()
  const { quotes } = useMarket()
  const { ask } = useAgent()
  const [by, setBy] = useState('stock')

  // Rebuild allocation from live values so the chart breathes with the market.
  const data = useMemo(() => {
    const m = new Map([['Cash', pf.cash]])
    pf.holdings.forEach((h) => { const k = by === 'stock' ? h.symbol : h.sector; m.set(k, (m.get(k) || 0) + h.currentValue) })
    pf.positions.filter((p) => p.quantity > 0).forEach((p) => {
      const k = by === 'stock' ? p.symbol : quotes[p.symbol]?.sector || 'Other'
      m.set(k, (m.get(k) || 0) + p.value)
    })
    const total = [...m.values()].reduce((a, b) => a + b, 0)
    return [...m.entries()].filter(([, v]) => v > 0.005).map(([label, value]) => ({ label, value, pct: total ? (value / total) * 100 : 0 })).sort((a, b) => b.value - a.value)
  }, [pf, by, quotes])

  return (
    <div className="page">
      <div className="page-head">
        <div><h1>Portfolio</h1><p className="muted">Everything you own, in one view.</p></div>
        <button className="btn ghost" onClick={() => ask('How risky is my portfolio?')}><AiOrb size={20} active /> AI risk review</button>
      </div>
      <div className="grid-4">
        <Stat label="Net worth" value={inr0(pf.total)} sub={`${signed(pf.dayPnl)} today`} tone={tone(pf.dayPnl)} />
        <Stat label="Unrealized P&L" value={signed(pf.unrealized)} sub={pct(pf.unrealizedPct)} tone={tone(pf.unrealized)} />
        <Stat label="Realized P&L" value={signed(pf.realized)} tone={tone(pf.realized)} />
        <Stat label="Overall return" value={signed(pf.overall)} sub={pct(pf.overallPct)} tone={tone(pf.overall)} />
      </div>
      <section className="card">
        <div className="card-head"><h3>Allocation</h3>
          <div className="tabs compact"><button className={by === 'stock' ? 'on' : ''} onClick={() => setBy('stock')}>By stock</button><button className={by === 'sector' ? 'on' : ''} onClick={() => setBy('sector')}>By sector</button></div></div>
        <div className="alloc">
          <Donut data={data} centerLabel="Net worth" centerValue={inr0(pf.total)} />
          <ul className="legend">
            {data.map((d, i) => (
              <li key={d.label}><i style={{ background: PALETTE[i % PALETTE.length] }} /><b>{d.label}</b>
                <span className="bar"><em style={{ width: `${Math.min(100, d.pct)}%`, background: PALETTE[i % PALETTE.length] }} /></span>
                <span className="mono">{d.pct.toFixed(1)}%</span><span className="mono muted hide-sm">{inr(d.value)}</span></li>
            ))}
          </ul>
        </div>
      </section>
    </div>
  )
}
