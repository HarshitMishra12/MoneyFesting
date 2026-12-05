import { useEffect, useRef, useState } from 'react'
import { usePrefersReducedMotion } from '../hooks'

/** Smoothly animates a number from its previous value to the new one. */
export default function CountUp({ value, format = (v) => v.toFixed(2), duration = 700, className = '' }) {
  const reduced = usePrefersReducedMotion()
  const [shown, setShown] = useState(value)
  const from = useRef(value)
  const raf = useRef(0)

  useEffect(() => {
    if (reduced || !Number.isFinite(value)) { setShown(value); from.current = value; return }
    const start = performance.now()
    const a = from.current
    const tick = (now) => {
      const t = Math.min(1, (now - start) / duration)
      const eased = 1 - Math.pow(1 - t, 3)
      const v = a + (value - a) * eased
      setShown(v)
      from.current = v
      if (t < 1) raf.current = requestAnimationFrame(tick)
    }
    raf.current = requestAnimationFrame(tick)
    return () => cancelAnimationFrame(raf.current)
  }, [value, duration, reduced])

  return <span className={className}>{format(shown)}</span>
}
