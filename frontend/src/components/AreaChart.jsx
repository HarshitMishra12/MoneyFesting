import { useEffect, useId, useMemo, useRef, useState } from 'react'
import { inr } from '../format'

/** Responsive SVG price chart with a hover crosshair. points = [{ t, p }] */
export default function AreaChart({ points, height = 300, formatT = (t) => String(t) }) {
  const id = useId()
  const wrap = useRef(null)
  const [width, setWidth] = useState(640)
  const [hover, setHover] = useState(null)

  useEffect(() => {
    if (!wrap.current) return
    const ro = new ResizeObserver(([e]) => setWidth(Math.max(280, Math.floor(e.contentRect.width))))
    ro.observe(wrap.current)
    return () => ro.disconnect()
  }, [])

  const geo = useMemo(() => {
    if (!points || points.length < 2) return null
    const padL = 8, padR = 62, padT = 14, padB = 22
    const ps = points.map((d) => d.p)
    let min = Math.min(...ps), max = Math.max(...ps)
    const pad = (max - min) * 0.12 || max * 0.002 || 1
    min -= pad; max += pad
    const x = (i) => padL + (i / (points.length - 1)) * (width - padL - padR)
    const y = (v) => padT + (1 - (v - min) / (max - min)) * (height - padT - padB)
    const xy = points.map((d, i) => [x(i), y(d.p)])
    const line = xy.map((p, i) => `${i ? 'L' : 'M'}${p[0].toFixed(1)} ${p[1].toFixed(1)}`).join(' ')
    const ticks = [0, 0.25, 0.5, 0.75, 1].map((f) => ({ v: min + (max - min) * f, y: y(min + (max - min) * f) }))
    return { xy, line, ticks, padL, padR, padT, padB }
  }, [points, width, height])

  if (!geo) return <div ref={wrap} className="chart-empty" style={{ height }}>Collecting price data…</div>

  const up = points[points.length - 1].p >= points[0].p
  const color = up ? 'var(--up)' : 'var(--down)'
  const last = geo.xy[geo.xy.length - 1]

  const onMove = (e) => {
    const rect = e.currentTarget.getBoundingClientRect()
    const px = ((e.clientX - rect.left) / rect.width) * width
    const f = (px - geo.padL) / (width - geo.padL - geo.padR)
    setHover(Math.max(0, Math.min(points.length - 1, Math.round(f * (points.length - 1)))))
  }
  const h = hover != null ? { pt: points[hover], xy: geo.xy[hover] } : null

  return (
    <div ref={wrap} className="chart-wrap" style={{ height }}>
      <svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} onMouseMove={onMove} onMouseLeave={() => setHover(null)} role="img" aria-label="Price chart">
        <defs>
          <linearGradient id={id} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" stopColor={color} stopOpacity="0.32" />
            <stop offset="1" stopColor={color} stopOpacity="0" />
          </linearGradient>
        </defs>
        {geo.ticks.map((t, i) => (
          <g key={i}>
            <line x1={geo.padL} x2={width - geo.padR + 6} y1={t.y} y2={t.y} className="grid-line" />
            <text x={width - geo.padR + 10} y={t.y + 4} className="axis-text">{t.v.toFixed(t.v > 1000 ? 0 : 1)}</text>
          </g>
        ))}
        <path d={`${geo.line} L${last[0]} ${height - geo.padB} L${geo.xy[0][0]} ${height - geo.padB} Z`} fill={`url(#${id})`} />
        <path d={geo.line} fill="none" stroke={color} strokeWidth="2" strokeLinejoin="round" strokeLinecap="round" className="chart-line" />
        <circle cx={last[0]} cy={last[1]} r="4" fill={color} />
        <circle cx={last[0]} cy={last[1]} r="4" fill={color} className="pulse-ring" />
        {h && (
          <g>
            <line x1={h.xy[0]} x2={h.xy[0]} y1={geo.padT} y2={height - geo.padB} className="crosshair" />
            <circle cx={h.xy[0]} cy={h.xy[1]} r="4.5" fill="var(--bg)" stroke={color} strokeWidth="2" />
          </g>
        )}
      </svg>
      {h && (
        <div className="chart-tip" style={{ left: Math.min(width - 130, Math.max(4, h.xy[0] + 12)), top: 6 }}>
          <b>{inr(h.pt.p)}</b>
          <span>{formatT(h.pt.t)}</span>
        </div>
      )}
    </div>
  )
}
