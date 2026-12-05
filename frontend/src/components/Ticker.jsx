import { Link } from 'react-router-dom'
import { useMarket } from '../market'
import { inr, pct, tone } from '../format'

/** Scrolling ticker tape of every stock's live price. */
export default function Ticker() {
  const { quotes } = useMarket()
  const list = Object.values(quotes).filter((q) => q.ltp != null)
  if (!list.length) return <div className="ticker" />
  const items = [...list, ...list]
  return (
    <div className="ticker" aria-label="Live prices">
      <div className="ticker-track">
        {items.map((q, i) => (
          <Link to={`/stock/${q.symbol}`} key={q.symbol + i} className="ticker-item" tabIndex={i >= list.length ? -1 : 0}>
            <b>{q.symbol}</b>
            <span className="mono">{inr(q.ltp)}</span>
            <span className={`mono ${tone(q.changePct)}`}>{pct(q.changePct)}</span>
          </Link>
        ))}
      </div>
    </div>
  )
}
