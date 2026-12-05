import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react'
import { api, streamAgent } from './api'
import { usePortfolio } from './portfolio'
import { useToast } from './toast'
import { inr } from './format'

const AgentContext = createContext(null)
export const useAgent = () => useContext(AgentContext)

const uid = () => Math.random().toString(36).slice(2, 10)

/**
 * Owns the AI conversation so it survives opening/closing the drawer and page changes.
 * An assistant turn is an ordered timeline `items` of thoughts, tool steps and order proposals,
 * followed by the final `text` - all filled in live from the server's event stream.
 */
export function AgentProvider({ children }) {
  const pf = usePortfolio()
  const toast = useToast()
  const [open, setOpen] = useState(false)
  const [messages, setMessages] = useState([])
  const [running, setRunning] = useState(false)
  const [mode, setMode] = useState(null)
  const abort = useRef(null)
  const messagesRef = useRef([])
  messagesRef.current = messages

  const patchLast = (fn) => setMessages((m) => {
    if (!m.length) return m
    const copy = m.slice()
    copy[copy.length - 1] = fn(copy[copy.length - 1])
    return copy
  })

  const onEvent = useCallback((name, data) => {
    if (name === 'mode') setMode(data)
    else if (name === 'thought') patchLast((t) => ({ ...t, items: [...t.items, { kind: 'thought', id: uid(), text: data.text }] }))
    else if (name === 'step') patchLast((t) => {
      const i = t.items.findIndex((x) => x.kind === 'step' && x.id === data.id)
      const item = { kind: 'step', id: data.id, tool: data.tool, label: data.label, status: data.status, summary: data.summary }
      const items = i >= 0 ? t.items.map((x, k) => (k === i ? { ...x, ...item } : x)) : [...t.items, item]
      return { ...t, items }
    })
    else if (name === 'proposal') patchLast((t) => ({ ...t, items: [...t.items, { kind: 'proposal', id: uid(), data, state: 'idle' }] }))
    else if (name === 'message') patchLast((t) => ({ ...t, text: data.text, animate: true }))
    else if (name === 'error') patchLast((t) => ({ ...t, error: data.message }))
  }, [])

  const send = useCallback(async (text) => {
    const q = text.trim()
    if (!q || running) return
    const history = [...messagesRef.current.filter((m) => (m.role === 'user' ? m.text : m.text)).map((m) => ({ role: m.role, content: m.text })), { role: 'user', content: q }]
    setMessages((m) => [...m, { id: uid(), role: 'user', text: q }, { id: uid(), role: 'assistant', items: [], text: '', status: 'running' }])
    setRunning(true)
    const ctl = new AbortController()
    abort.current = ctl
    try {
      await streamAgent(history, onEvent, ctl.signal)
      patchLast((t) => ({ ...t, status: 'done', text: t.text || (t.error ? '' : 'I could not produce an answer. Please try again.') }))
    } catch (e) {
      patchLast((t) => ({ ...t, status: 'done', error: e.name === 'AbortError' ? 'Stopped.' : e.message }))
    } finally {
      setRunning(false)
      abort.current = null
    }
  }, [running, onEvent])

  const stop = useCallback(() => abort.current?.abort(), [])
  const clear = useCallback(() => { if (!running) setMessages([]) }, [running])
  const ask = useCallback((text) => { setOpen(true); setTimeout(() => send(text), 250) }, [send])
  const doneTyping = useCallback((id) => setMessages((m) => m.map((x) => (x.id === id ? { ...x, animate: false } : x))), [])

  const setProposal = (turnId, itemId, patch) =>
    setMessages((m) => m.map((t) => (t.id !== turnId ? t : { ...t, items: t.items.map((i) => (i.id === itemId ? { ...i, ...patch } : i)) })))

  /** The ONLY place an AI-suggested order becomes a real order - and only after the user clicks Confirm. */
  const confirmProposal = useCallback(async (turnId, item) => {
    const p = item.data
    setProposal(turnId, item.id, { state: 'placing' })
    try {
      const o = await api('/api/orders', {
        method: 'POST',
        body: { symbol: p.symbol, side: p.side, product: p.product, orderType: p.orderType, quantity: p.quantity, limitPrice: p.limitPrice },
      })
      await pf.refresh()
      if (o.status === 'REJECTED') setProposal(turnId, item.id, { state: 'error', result: o.rejectReason || 'Order rejected' })
      else {
        const msg = o.status === 'PENDING' ? 'Limit order placed - waiting for your price' : `${p.side === 'BUY' ? 'Bought' : 'Sold'} at ${inr(o.executedPrice)}`
        setProposal(turnId, item.id, { state: 'done', result: msg })
        toast(`${msg}: ${p.quantity} ${p.symbol}`, 'success')
      }
    } catch (e) {
      setProposal(turnId, item.id, { state: 'error', result: e.message })
    }
  }, [pf, toast])

  const dismissProposal = useCallback((turnId, item) => setProposal(turnId, item.id, { state: 'dismissed' }), [])

  const value = useMemo(() => ({
    open, setOpen, messages, running, mode, send, stop, clear, ask, doneTyping, confirmProposal, dismissProposal,
  }), [open, messages, running, mode, send, stop, clear, ask, doneTyping, confirmProposal, dismissProposal])

  return <AgentContext.Provider value={value}>{children}</AgentContext.Provider>
}
