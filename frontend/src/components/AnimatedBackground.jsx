import { useEffect, useRef } from 'react'

/**
 * Canvas backdrop: drifting glowing price lines over a faint grid.
 * Pure decoration - it pauses when the tab is hidden and draws a still frame for reduced motion.
 */
export default function AnimatedBackground({ density = 7 }) {
  const ref = useRef(null)

  useEffect(() => {
    const canvas = ref.current
    const ctx = canvas.getContext('2d')
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
    let w = 0, h = 0, raf = 0, last = performance.now()
    const dpr = Math.min(2, window.devicePixelRatio || 1)

    const colors = ['34,227,160', '108,123,255', '56,189,248', '255,107,139']
    const lines = []

    const makeLine = (i) => {
      const pts = []
      let v = 0
      for (let k = 0; k < 140; k++) { v += (Math.random() - 0.48) * 14; pts.push(v) }
      return { pts, off: Math.random() * 100, speed: 14 + Math.random() * 22, y: 0.18 + (i / density) * 0.7, amp: 0.8 + Math.random() * 1.2, c: colors[i % colors.length], offset: 0 }
    }

    const resize = () => {
      w = canvas.clientWidth; h = canvas.clientHeight
      canvas.width = w * dpr; canvas.height = h * dpr
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    }

    const draw = (dt) => {
      ctx.clearRect(0, 0, w, h)
      ctx.strokeStyle = 'rgba(120,140,200,0.055)'
      ctx.lineWidth = 1
      for (let x = 0; x < w; x += 64) { ctx.beginPath(); ctx.moveTo(x + 0.5, 0); ctx.lineTo(x + 0.5, h); ctx.stroke() }
      for (let y = 0; y < h; y += 64) { ctx.beginPath(); ctx.moveTo(0, y + 0.5); ctx.lineTo(w, y + 0.5); ctx.stroke() }

      const step = w / 70
      for (const L of lines) {
        L.offset = (L.offset + L.speed * dt) % (step * 140)
        const base = h * L.y
        ctx.beginPath()
        for (let k = 0; k < 140; k++) {
          const x = k * step - L.offset + (k * step - L.offset < -step ? step * 140 : 0)
          const y = base + L.pts[k] * L.amp
          if (k === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y)
        }
        ctx.lineWidth = 1.6
        ctx.strokeStyle = `rgba(${L.c},0.34)`
        ctx.shadowColor = `rgba(${L.c},0.55)`
        ctx.shadowBlur = 14
        ctx.stroke()
        ctx.shadowBlur = 0
      }
    }

    const loop = (now) => {
      const dt = Math.min(0.05, (now - last) / 1000)
      last = now
      draw(dt)
      raf = requestAnimationFrame(loop)
    }

    for (let i = 0; i < density; i++) lines.push(makeLine(i))
    resize()
    window.addEventListener('resize', resize)
    if (reduced) draw(0)
    else raf = requestAnimationFrame(loop)

    const onVis = () => {
      if (reduced) return
      cancelAnimationFrame(raf)
      if (!document.hidden) { last = performance.now(); raf = requestAnimationFrame(loop) }
    }
    document.addEventListener('visibilitychange', onVis)
    return () => { cancelAnimationFrame(raf); window.removeEventListener('resize', resize); document.removeEventListener('visibilitychange', onVis) }
  }, [density])

  return <canvas ref={ref} className="bg-canvas" aria-hidden="true" />
}
