const f2 = new Intl.NumberFormat('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const f0 = new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 })

export const inr = (n) => (n < 0 ? '-₹' : '₹') + f2.format(Math.abs(n ?? 0))
export const inr0 = (n) => (n < 0 ? '-₹' : '₹') + f0.format(Math.abs(n ?? 0))
export const num2 = (n) => f2.format(n ?? 0)
export const int = (n) => f0.format(n ?? 0)
export const signed = (n) => (n >= 0 ? '+' : '-') + '₹' + f2.format(Math.abs(n ?? 0))
export const pct = (n) => `${n >= 0 ? '+' : ''}${(n ?? 0).toFixed(2)}%`
export const tone = (n) => (n > 0 ? 'up' : n < 0 ? 'down' : 'flat')

export const compact = (n) => {
  const a = Math.abs(n)
  if (a >= 1e7) return (n / 1e7).toFixed(2) + ' Cr'
  if (a >= 1e5) return (n / 1e5).toFixed(2) + ' L'
  if (a >= 1e3) return (n / 1e3).toFixed(1) + 'K'
  return String(Math.round(n))
}

export const dateTime = (iso) =>
  iso
    ? new Date(iso).toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit', hour12: true })
    : '—'

export const timeOnly = (iso) =>
  iso ? new Date(iso).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: true }) : '—'
