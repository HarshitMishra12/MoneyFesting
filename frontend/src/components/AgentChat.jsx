import { useEffect, useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { useAgent } from '../agent'
import { inr } from '../format'
import AiOrb from './AiOrb'
import Icon from './Icon'

const SUGGESTIONS = [
  'How is my portfolio doing?',
  'How risky is my portfolio?',
  "What are today's top movers?",
  'Analyse RELIANCE',
  'Buy 10 INFY',
  'Show my realized profit and loss',
]

function Typewriter({ text, animate, onTick, onDone }) {
  const [n, setN] = useState(animate ? 0 : text.length)
  useEffect(() => {
    if (!animate) { setN(text.length); return }
    let i = 0
    const t = setInterval(() => {
      i = Math.min(text.length, i + 3)
      setN(i)
      onTick?.()
      if (i >= text.length) { clearInterval(t); onDone?.() }
    }, 16)
    return () => clearInterval(t)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [text, animate])
  return <p className="agent-text">{text.slice(0, n)}{n < text.length && <span className="caret" />}</p>
}

function Step({ item }) {
  const running = item.status === 'running'
  return (
    <motion.li className={`trace-step ${running ? 'running' : 'done'}`} initial={{ opacity: 0, x: -10 }} animate={{ opacity: 1, x: 0 }} transition={{ duration: 0.25 }}>
      <span className="trace-dot">{running ? <i className="spinner" /> : <Icon name="check" size={12} strokeWidth={3} />}</span>
      <div>
        <b>{item.label}{running ? '…' : ''}</b>
        <AnimatePresence>
          {item.summary && <motion.span className="trace-sum" initial={{ opacity: 0, y: 4 }} animate={{ opacity: 1, y: 0 }}>{item.summary}</motion.span>}
        </AnimatePresence>
      </div>
    </motion.li>
  )
}

function Proposal({ turnId, item }) {
  const { confirmProposal, dismissProposal } = useAgent()
  const p = item.data
  const buy = p.side === 'BUY'
  return (
    <motion.div className={`proposal ${buy ? 'buy' : 'sell'} ${item.state}`} initial={{ opacity: 0, scale: 0.95, y: 8 }} animate={{ opacity: 1, scale: 1, y: 0 }} transition={{ type: 'spring', stiffness: 320, damping: 24 }}>
      <div className="proposal-head">
        <span className="proposal-tag"><Icon name="ai" size={12} /> Proposed order</span>
        <span className={`chip ${buy ? 'up' : 'down'}`}>{p.side}</span>
      </div>
      <div className="proposal-main">
        <b>{p.quantity} × {p.symbol}</b>
        <span className="muted">{p.name}</span>
      </div>
      <div className="proposal-meta mono">
        <span>{p.orderType === 'LIMIT' ? `Limit ${inr(p.limitPrice)}` : `Market ≈ ${inr(p.estPrice)}`}</span>
        <span>{p.product === 'MIS' ? 'Intraday' : 'Delivery'}</span>
        <span>{inr(p.estValue)}</span>
      </div>
      {p.rationale && <p className="proposal-why">{p.rationale}</p>}
      {p.warnings?.map((w) => <p key={w} className="form-warn">⚠ {w}</p>)}
      {item.state === 'idle' && (
        <div className="proposal-actions">
          <button className={`btn ${buy ? 'buy' : 'sell'}`} onClick={() => confirmProposal(turnId, item)}>Confirm {p.side.toLowerCase()}</button>
          <button className="btn ghost" onClick={() => dismissProposal(turnId, item)}>Dismiss</button>
        </div>
      )}
      {item.state === 'placing' && <p className="proposal-state">Placing order…</p>}
      {item.state === 'done' && <p className="proposal-state ok"><Icon name="check" size={14} strokeWidth={3} /> {item.result}</p>}
      {item.state === 'error' && <p className="form-error">{item.result}</p>}
      {item.state === 'dismissed' && <p className="proposal-state muted">Dismissed</p>}
    </motion.div>
  )
}

function Turn({ turn, onTick }) {
  const { doneTyping } = useAgent()
  if (turn.role === 'user') {
    return <motion.div className="bubble user" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }}>{turn.text}</motion.div>
  }
  const steps = turn.items.filter((i) => i.kind !== 'proposal')
  const proposals = turn.items.filter((i) => i.kind === 'proposal')
  const thinking = turn.status === 'running' && !turn.text
  return (
    <div className="turn">
      <AiOrb size={26} active={turn.status === 'running'} />
      <div className="turn-body">
        {steps.length > 0 && (
          <ul className="trace">
            {steps.map((i) => i.kind === 'thought'
              ? <motion.li key={i.id} className="trace-thought" initial={{ opacity: 0 }} animate={{ opacity: 1 }}><Icon name="ai" size={12} /> {i.text}</motion.li>
              : <Step key={i.id} item={i} />)}
          </ul>
        )}
        {thinking && <div className="thinking"><i /><i /><i /> {steps.length ? 'working it out' : 'thinking'}</div>}
        {turn.text && <Typewriter text={turn.text} animate={!!turn.animate} onTick={onTick} onDone={() => doneTyping(turn.id)} />}
        {proposals.map((i) => <Proposal key={i.id} turnId={turn.id} item={i} />)}
        {turn.error && <p className="form-error">{turn.error}</p>}
      </div>
    </div>
  )
}

export default function AgentChat({ full = false }) {
  const { messages, running, mode, send, stop, clear } = useAgent()
  const [text, setText] = useState('')
  const end = useRef(null)
  const scroll = () => end.current?.scrollIntoView({ block: 'end', behavior: 'smooth' })
  useEffect(() => { scroll() }, [messages]) // eslint-disable-line react-hooks/exhaustive-deps

  const submit = (e) => {
    e.preventDefault()
    if (!text.trim() || running) return
    send(text)
    setText('')
  }

  return (
    <div className={`agent ${full ? 'full' : ''}`}>
      <div className="agent-head">
        <AiOrb active={running} size={40} />
        <div>
          <h3>MoneyFesting AI</h3>
          <span className={`mode ${mode?.mode || ''}`}>
            <i /> {mode ? (mode.mode === 'claude' ? `Claude · ${mode.model}` : 'Offline analyst') : 'Agentic trading copilot'}
          </span>
        </div>
        {messages.length > 0 && <button className="icon-btn" onClick={clear} disabled={running} title="New chat" aria-label="New chat"><Icon name="refresh" size={16} /></button>}
      </div>

      <div className="agent-scroll">
        {messages.length === 0 ? (
          <div className="agent-empty">
            <motion.div initial={{ scale: 0.8, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} transition={{ type: 'spring', stiffness: 200, damping: 16 }}>
              <AiOrb size={84} active />
            </motion.div>
            <h4>Ask me anything about your money</h4>
            <p className="muted">I read your live portfolio and the market, show my steps, and draft orders — you always confirm before anything is placed.</p>
            <div className="chips">
              {SUGGESTIONS.map((s, i) => (
                <motion.button key={s} className="chip-btn" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.15 + i * 0.06 }} onClick={() => send(s)}>{s}</motion.button>
              ))}
            </div>
          </div>
        ) : (
          messages.map((m) => <Turn key={m.id} turn={m} onTick={scroll} />)
        )}
        <div ref={end} />
      </div>

      <form className="agent-input" onSubmit={submit}>
        <input value={text} onChange={(e) => setText(e.target.value)} placeholder="Ask about your portfolio, a stock, or say “buy 5 TCS”…" maxLength={500} aria-label="Message the AI" />
        {running
          ? <button type="button" className="send stop" onClick={stop} aria-label="Stop"><Icon name="stop" size={16} /></button>
          : <button className="send" disabled={!text.trim()} aria-label="Send"><Icon name="send" size={16} /></button>}
      </form>
      <p className="fine agent-fine">Simulated market · AI can make mistakes · not financial advice</p>
    </div>
  )
}
