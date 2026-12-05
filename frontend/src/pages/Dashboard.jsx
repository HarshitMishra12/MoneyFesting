import { useMemo } from 'react'
import { Link } from 'react-router-dom'
import { motion } from 'framer-motion'
import { useAuth } from '../auth'
import { useMarket } from '../market'
import { usePortfolio } from '../portfolio'
import { useAgent } from '../agent'
import { inr, inr0, pct, signed, tone } from '../format'
import CountUp from '../components/CountUp'
import Sparkline from '../components/Sparkline'
import Stat from '../components/Stat'
import Icon from '../components/Icon'
import AiOrb from '../components/AiOrb'
import Empty from '../components/Empty'

const container = { hidden: {}, show: { transition: { staggerChildren: 0.07 } } }
const item = { hidden: { opacity: 0, y: 14 }, show: { opacity: 1, y: 0 } }

function greeting() {
  const h = new Date().getHours()
  return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening'
}

export default function Dashboard() {
  const { user } = useAuth()
  const { quotes } = useMarket()
  const pf = usePortfolio()
  const { ask } = useAgent()

  const movers = useMemo(() => {
    const all = Object.values(quotes).filter((q) => q.ltp != null)
    const sorted = [...all].sort((a, b) => b.changePct - a.changePct)
    return { up: sorted.slice(0, 4), down: sorted.slice(-4).reverse() }
  }, [quotes])

  const top = [...pf.holdings].sort((a, b) => b.currentValue - a.currentValue).slice(0, 5)

  return (
    <motion.div variants={container} initial="hidden" animate="show" className="page">
      <motion.div variants={item} className="page-head">
        <div><h1>{greeting()}, {user?.name?.split(' ')[0]}</h1><p className="muted">Here is how your paper portfolio is doing right now.</p></div>
      </motion.div>

      <motion.section variants={item} className="card hero-card">
        <div>
          <span className="stat-label">Net worth</span>
          <h2 className="big-number mono"><CountUp value={pf.total} format={inr} /></h2>
          <p className={`mono ${tone(pf.dayPnl)}`}>{signed(pf.dayPnl)} <span>({pct(pf.dayPct)}) today</span></p>
        </div>
        <div className="hero-spark"><Sparkline data={pf.trail.length > 1 ? pf.trail : [pf.total, pf.total]} width={340} height={96} /><small className="muted">live net worth</small></div>
      </motion.section>

      <motion.div variants={item} className="grid-4">
        <Stat label="Available cash" value={inr0(pf.cash)} />
        <Stat label="Invested" value={inr0(pf.invested)} sub={`${pf.holdings.length} holdings`} />
        <Stat label="Unrealized P&L" value={signed(pf.unrealized)} sub={pct(pf.unrealizedPct)} tone={tone(pf.unrealized)} />
        <Stat label="Overall return" value={signed(pf.overall)} sub={pct(pf.overallPct)} tone={tone(pf.overall)} />
      </motion.div>

      <div className="grid-2">
        <motion.section variants={item} className="card ai-card">
          <div className="ai-card-head"><AiOrb size={40} active /><div><h3>AI Copilot</h3><p className="muted">Agentic analysis of your live data</p></div></div>
          <div className="ai-actions">
            <button className="chip-btn" onClick={() => ask('How is my portfolio doing?')}>Portfolio check-up</button>
            <button className="chip-btn" onClick={() => ask('How risky is my portfolio?')}>Risk analysis</button>
            <button className="chip-btn" onClick={() => ask("What are today's top movers?")}>Market scan</button>
            <button className="chip-btn" onClick={() => ask('Show my realized profit and loss')}>P&L review</button>
          </div>
        </motion.section>

        <motion.section variants={item} className="card">
          <div className="card-head"><h3>Top holdings</h3><Link to="/holdings">View all</Link></div>
          {top.length === 0 ? (
            <Empty title="No holdings yet" action={<Link className="btn primary" to="/market">Browse the market</Link>}>Buy your first stock from Marketwatch.</Empty>
          ) : (
            <ul className="mini-list">
              {top.map((h) => (
                <li key={h.symbol}><Link to={`/stock/${h.symbol}`}><b>{h.symbol}</b><span className="muted">{h.quantity} sh</span></Link>
                  <span className="mono">{inr0(h.currentValue)}</span><span className={`mono ${tone(h.pnl)}`}>{pct(h.pnlPct)}</span></li>
              ))}
            </ul>
          )}
        </motion.section>
      </div>

      <motion.div variants={item} className="grid-2">
        {[['Top gainers', movers.up, 'arrowUp'], ['Top losers', movers.down, 'arrowDown']].map(([title, list, icon]) => (
          <section className="card" key={title}>
            <div className="card-head"><h3><Icon name={icon} size={16} /> {title}</h3><Link to="/market">Marketwatch</Link></div>
            <ul className="mini-list">
              {list.map((q) => (
                <li key={q.symbol}><Link to={`/stock/${q.symbol}`}><b>{q.symbol}</b><span className="muted">{q.name}</span></Link>
                  <span key={q.tick} className={`mono flash-${q.dir}`}>{inr(q.ltp)}</span><span className={`mono ${tone(q.changePct)}`}>{pct(q.changePct)}</span></li>
              ))}
            </ul>
          </section>
        ))}
      </motion.div>
    </motion.div>
  )
}
