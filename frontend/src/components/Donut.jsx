import { motion } from 'framer-motion'
import { inr0 } from '../format'

export const PALETTE = ['#22e3a0', '#6c7bff', '#ffb84d', '#ff6b8b', '#38bdf8', '#c084fc', '#f97316', '#84cc16', '#14b8a6', '#e879f9', '#64748b']

/** Animated donut. data = [{ label, value, pct }] */
export default function Donut({ data, size = 220, centerLabel = 'Total', centerValue }) {
  const total = data.reduce((a, d) => a + d.value, 0)
  const r = size / 2 - 18
  const c = 2 * Math.PI * r
  let offset = 0
  return (
    <div className="donut" style={{ width: size, height: size }}>
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`} role="img" aria-label="Allocation chart">
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="var(--line)" strokeWidth="22" />
        {total > 0 && data.map((d, i) => {
          const len = (d.value / total) * c
          const seg = (
            <motion.circle
              key={d.label}
              cx={size / 2} cy={size / 2} r={r} fill="none"
              stroke={PALETTE[i % PALETTE.length]} strokeWidth="22" strokeLinecap="butt"
              transform={`rotate(-90 ${size / 2} ${size / 2})`}
              strokeDasharray={`${Math.max(0, len - 2)} ${c}`}
              initial={{ strokeDashoffset: c }}
              animate={{ strokeDashoffset: -offset }}
              transition={{ duration: 0.9, delay: i * 0.08, ease: 'easeOut' }}
            />
          )
          offset += len
          return seg
        })}
      </svg>
      <div className="donut-center">
        <span>{centerLabel}</span>
        <b>{centerValue ?? inr0(total)}</b>
      </div>
    </div>
  )
}
