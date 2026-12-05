import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { motion } from 'framer-motion'
import { useAuth } from '../auth'
import AnimatedBackground from '../components/AnimatedBackground'
import AiOrb from '../components/AiOrb'

const FEATURES = [
  ['Live simulated market', 'Prices tick every second over WebSocket'],
  ['₹10,00,000 virtual cash', 'Practice buying, selling and intraday trading'],
  ['Agentic AI copilot', 'Watch it plan, call tools and draft orders for you'],
]

export default function Auth({ mode }) {
  const signup = mode === 'signup'
  const { login, signup: doSignup } = useAuth()
  const nav = useNavigate()
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }))

  const submit = async (e) => {
    e.preventDefault()
    setError('')
    setBusy(true)
    try {
      if (signup) await doSignup(form.name.trim(), form.email.trim(), form.password)
      else await login(form.email.trim(), form.password)
      nav('/', { replace: true })
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="auth">
      <AnimatedBackground />
      <section className="auth-hero">
        <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.6 }}>
          <span className="brand big"><span className="logo-mark"><svg viewBox="0 0 64 64" width="30" height="30"><path d="M10 46 L23 29 L33 38 L54 14" fill="none" stroke="currentColor" strokeWidth="7" strokeLinecap="round" strokeLinejoin="round" /></svg></span><span>Money<b>Festing</b></span></span>
          <h1>Trade the market.<br /><span className="grad">Risk nothing.</span></h1>
          <p className="lead">A paper-trading platform with a live market and an AI copilot that analyses your portfolio and drafts trades — you stay in control.</p>
          <svg className="hero-chart" viewBox="0 0 420 110" aria-hidden="true">
            <defs><linearGradient id="hg" x1="0" x2="1"><stop offset="0" stopColor="#6c7bff" /><stop offset="1" stopColor="#22e3a0" /></linearGradient></defs>
            <path className="draw" d="M2 92 L38 70 L70 82 L108 48 L146 60 L186 30 L222 44 L262 22 L300 38 L338 14 L378 26 L418 6" fill="none" stroke="url(#hg)" strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round" />
          </svg>
          <ul className="features">
            {FEATURES.map(([t, d], i) => (
              <motion.li key={t} initial={{ opacity: 0, x: -16 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: 0.4 + i * 0.15 }}>
                <b>{t}</b><span>{d}</span>
              </motion.li>
            ))}
          </ul>
        </motion.div>
      </section>

      <section className="auth-panel">
        <motion.form className="auth-card" onSubmit={submit} initial={{ opacity: 0, y: 24, scale: 0.98 }} animate={{ opacity: 1, y: 0, scale: 1 }} transition={{ type: 'spring', stiffness: 220, damping: 22 }}>
          <div className="auth-card-head"><AiOrb size={34} active /><h2>{signup ? 'Create your account' : 'Welcome back'}</h2></div>
          <p className="muted">{signup ? 'Get ₹10,00,000 of virtual cash instantly.' : 'Log in to your trading desk.'}</p>

          {signup && (
            <div className="field"><label htmlFor="name">Name</label>
              <input id="name" value={form.name} onChange={set('name')} autoComplete="name" required /></div>
          )}
          <div className="field"><label htmlFor="email">Email</label>
            <input id="email" type="email" value={form.email} onChange={set('email')} autoComplete="email" required /></div>
          <div className="field"><label htmlFor="pw">Password</label>
            <input id="pw" type="password" value={form.password} onChange={set('password')} autoComplete={signup ? 'new-password' : 'current-password'} minLength={signup ? 6 : undefined} required />
            {signup && <small className="muted">At least 6 characters</small>}</div>

          {error && <p className="form-error" role="alert">{error}</p>}
          <button className="btn big primary" disabled={busy}>{busy ? 'Please wait…' : signup ? 'Create account' : 'Log in'}</button>
          <p className="switch">{signup ? <>Already trading? <Link to="/login">Log in</Link></> : <>New here? <Link to="/signup">Create an account</Link></>}</p>
        </motion.form>
      </section>
    </div>
  )
}
