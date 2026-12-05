import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { useAuth } from '../auth'
import { useMarket } from '../market'
import { usePortfolio } from '../portfolio'
import { useAgent } from '../agent'
import { inr0, signed, tone } from '../format'
import CountUp from './CountUp'
import Icon from './Icon'
import AiOrb from './AiOrb'
import AgentChat from './AgentChat'
import Ticker from './Ticker'

const NAV = [
  ['/', 'Dashboard', 'dashboard'],
  ['/market', 'Marketwatch', 'market'],
  ['/orders', 'Orders', 'orders'],
  ['/holdings', 'Holdings', 'holdings'],
  ['/positions', 'Positions', 'positions'],
  ['/funds', 'Funds', 'funds'],
  ['/portfolio', 'Portfolio', 'portfolio'],
  ['/pnl', 'Profit & Loss', 'pnl'],
  ['/agent', 'AI Copilot', 'ai'],
]

export default function Layout() {
  const { user, logout } = useAuth()
  const { status } = useMarket()
  const pf = usePortfolio()
  const { open, setOpen, running } = useAgent()
  const loc = useLocation()

  return (
    <div className="app">
      <aside className="sidebar">
        <NavLink to="/" className="brand" aria-label="MoneyFesting home">
          <span className="logo-mark"><svg viewBox="0 0 64 64" width="26" height="26"><path d="M10 46 L23 29 L33 38 L54 14" fill="none" stroke="currentColor" strokeWidth="7" strokeLinecap="round" strokeLinejoin="round" /></svg></span>
          <span>Money<b>Festing</b></span>
        </NavLink>
        <nav>
          {NAV.map(([to, label, icon]) => (
            <NavLink key={to} to={to} end={to === '/'} className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}>
              <Icon name={icon} /> <span>{label}</span>
              {icon === 'ai' && <em className="nav-new">AI</em>}
            </NavLink>
          ))}
        </nav>
        <div className="side-foot">
          <div className="user-card">
            <span className="avatar">{user?.name?.[0]?.toUpperCase() || '?'}</span>
            <div><b>{user?.name}</b><small>{user?.email}</small></div>
          </div>
          <button className="nav-link" onClick={logout}><Icon name="logout" /> <span>Log out</span></button>
        </div>
      </aside>

      <div className="main">
        <Ticker />
        <header className="topbar">
          <span className={`live-pill ${status}`}><i /> {status === 'live' ? 'LIVE' : status === 'connecting' ? 'CONNECTING' : 'OFFLINE'}</span>
          <div className="topbar-worth">
            <small>Net worth</small>
            <b className="mono"><CountUp value={pf.total} format={inr0} duration={500} /></b>
            <span className={`mono ${tone(pf.dayPnl)}`}>{signed(pf.dayPnl)} today</span>
          </div>
          <button className={`ai-btn ${running ? 'busy' : ''}`} onClick={() => setOpen(true)}><AiOrb size={22} active={running} /> Ask AI</button>
        </header>

        <main className="content">
          <AnimatePresence mode="wait">
            <motion.div key={loc.pathname.split('/')[1]} initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0 }} transition={{ duration: 0.22 }}>
              <Outlet />
            </motion.div>
          </AnimatePresence>
        </main>
      </div>

      {loc.pathname !== '/agent' && !open && (
        <motion.button className={`fab ${running ? 'busy' : ''}`} onClick={() => setOpen(true)} aria-label="Open AI copilot"
          initial={{ scale: 0 }} animate={{ scale: 1 }} whileHover={{ scale: 1.08 }} whileTap={{ scale: 0.94 }}>
          <AiOrb size={46} active={running} />
        </motion.button>
      )}

      <AnimatePresence>
        {open && loc.pathname !== '/agent' && (
          <>
            <motion.div className="scrim" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onClick={() => setOpen(false)} />
            <motion.aside className="drawer" initial={{ x: '100%' }} animate={{ x: 0 }} exit={{ x: '100%' }} transition={{ type: 'spring', stiffness: 300, damping: 34 }} aria-label="AI copilot">
              <button className="icon-btn drawer-close" onClick={() => setOpen(false)} aria-label="Close"><Icon name="x" /></button>
              <AgentChat />
            </motion.aside>
          </>
        )}
      </AnimatePresence>
    </div>
  )
}
