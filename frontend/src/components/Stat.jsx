export default function Stat({ label, value, sub, tone = '', className = '' }) {
  return (
    <div className={`card stat ${className}`}>
      <span className="stat-label">{label}</span>
      <b className={`stat-value mono ${tone}`}>{value}</b>
      {sub != null && <span className={`stat-sub mono ${tone}`}>{sub}</span>}
    </div>
  )
}
