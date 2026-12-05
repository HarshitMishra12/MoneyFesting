import { useEffect, useMemo, useState } from 'react'
import { motion } from 'framer-motion'
import { api } from '../api'
import { useMarket } from '../market'
import { usePortfolio } from '../portfolio'
import { useToast } from '../toast'
import { inr, pct, tone } from '../format'
import Icon from './Icon'

/** Buy / sell ticket. Market orders fill instantly at the live price; limit orders wait for it. */
export default function OrderModal({ symbol, side: initialSide = 'BUY', defaults = {}, onClose }) {
  const { quotes } = useMarket()
  const pf = usePortfolio()
  const toast = useToast()
  const q = quotes[symbol]

  const [side, setSide] = useState(initialSide)
  const [product, setProduct] = useState(defaults.product || 'CNC')
  const [orderType, setOrderType] = useState(defaults.orderType || 'MARKET')
  const [qty, setQty] = useState(String(defaults.quantity || 1))
  const [limit, setLimit] = useState(defaults.limitPrice ? String(defaults.limitPrice) : '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  const owned = useMemo(() => {
    if (product === 'MIS') return pf.positions.find((p) => p.symbol === symbol)?.quantity ?? 0
    return pf.holdings.find((h) => h.symbol === symbol)?.quantity ?? 0
  }, [pf.holdings, pf.positions, product, symbol])

  if (!q) return null
  const quantity = parseInt(qty, 10) || 0
  const price = orderType === 'LIMIT' ? parseFloat(limit) || 0 : q.ltp
  const value = price * quantity
  const insufficient = side === 'BUY' && value > pf.cash
  const tooMany = side === 'SELL' && quantity > owned

  const submit = async (e) => {
    e.preventDefault()
    setError('')
    if (quantity < 1) return setError('Enter a quantity of at least 1')
    if (orderType === 'LIMIT' && !(parseFloat(limit) > 0)) return setError('Enter a limit price')
    setBusy(true)
    try {
      const o = await api('/api/orders', {
        method: 'POST',
        body: { symbol, side, product, orderType, quantity, limitPrice: orderType === 'LIMIT' ? parseFloat(limit) : null },
      })
      await pf.refresh()
      if (o.status === 'REJECTED') {
        setError(o.rejectReason || 'Order rejected')
      } else if (o.status === 'PENDING') {
        toast(`Limit order placed: ${side} ${quantity} ${symbol} @ ${inr(o.limitPrice)}`, 'info')
        onClose()
      } else {
        toast(`${side === 'BUY' ? 'Bought' : 'Sold'} ${quantity} ${symbol} @ ${inr(o.executedPrice)}`, 'success')
        onClose()
      }
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <motion.div className="overlay" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <motion.form
        className={`ticket ${side === 'BUY' ? 'buy' : 'sell'}`}
        onSubmit={submit}
        initial={{ y: 40, opacity: 0, scale: 0.97 }}
        animate={{ y: 0, opacity: 1, scale: 1 }}
        exit={{ y: 30, opacity: 0 }}
        transition={{ type: 'spring', stiffness: 360, damping: 30 }}
        role="dialog"
        aria-label={`${side} ${symbol}`}
      >
        <header>
          <div>
            <h3>{symbol}</h3>
            <p className="muted">{q.name}</p>
          </div>
          <div className="ticket-price">
            <b className={`mono ${tone(q.change)}`}>{inr(q.ltp)}</b>
            <span className={`mono ${tone(q.changePct)}`}>{pct(q.changePct)}</span>
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close"><Icon name="x" /></button>
        </header>

        <div className="segmented wide">
          <button type="button" className={side === 'BUY' ? 'on buy' : ''} onClick={() => setSide('BUY')}>Buy</button>
          <button type="button" className={side === 'SELL' ? 'on sell' : ''} onClick={() => setSide('SELL')}>Sell</button>
        </div>

        <div className="field-row">
          <div className="field">
            <label>Product</label>
            <div className="segmented">
              <button type="button" className={product === 'CNC' ? 'on' : ''} onClick={() => setProduct('CNC')}>Delivery</button>
              <button type="button" className={product === 'MIS' ? 'on' : ''} onClick={() => setProduct('MIS')}>Intraday</button>
            </div>
          </div>
          <div className="field">
            <label>Order type</label>
            <div className="segmented">
              <button type="button" className={orderType === 'MARKET' ? 'on' : ''} onClick={() => setOrderType('MARKET')}>Market</button>
              <button type="button" className={orderType === 'LIMIT' ? 'on' : ''} onClick={() => { setOrderType('LIMIT'); if (!limit) setLimit(String(q.ltp)) }}>Limit</button>
            </div>
          </div>
        </div>

        <div className="field-row">
          <div className="field">
            <label htmlFor="qty">Quantity</label>
            <input id="qty" inputMode="numeric" value={qty} onChange={(e) => setQty(e.target.value.replace(/\D/g, '').slice(0, 6))} autoFocus />
          </div>
          <div className="field">
            <label htmlFor="px">{orderType === 'LIMIT' ? 'Limit price' : 'Price'}</label>
            <input id="px" inputMode="decimal" disabled={orderType === 'MARKET'} value={orderType === 'MARKET' ? 'At market' : limit}
              onChange={(e) => setLimit(e.target.value.replace(/[^\d.]/g, '').slice(0, 10))} />
          </div>
        </div>

        <dl className="ticket-sum">
          <div><dt>{orderType === 'LIMIT' ? 'Order value' : 'Approx. value'}</dt><dd className="mono">{inr(value)}</dd></div>
          <div><dt>Available funds</dt><dd className="mono">{inr(pf.cash)}</dd></div>
          {side === 'SELL' && <div><dt>You hold ({product === 'MIS' ? 'intraday' : 'delivery'})</dt><dd className="mono">{owned}</dd></div>}
        </dl>

        {(insufficient || tooMany) && !error && (
          <p className="form-warn">{insufficient ? 'Not enough funds for this order.' : `You only hold ${owned} share(s).`}</p>
        )}
        {error && <p className="form-error" role="alert">{error}</p>}

        <button className={`btn big ${side === 'BUY' ? 'buy' : 'sell'}`} disabled={busy}>
          {busy ? 'Placing…' : `${side === 'BUY' ? 'Buy' : 'Sell'} ${quantity || ''} ${symbol}`}
        </button>
        <p className="fine">Simulated market · virtual money · zero brokerage</p>
      </motion.form>
    </motion.div>
  )
}
