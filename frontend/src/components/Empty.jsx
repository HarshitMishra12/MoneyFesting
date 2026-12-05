export default function Empty({ title, children, action }) {
  return (
    <div className="empty">
      <svg width="64" height="64" viewBox="0 0 64 64" fill="none" aria-hidden="true">
        <rect x="8" y="14" width="48" height="36" rx="8" stroke="currentColor" strokeWidth="2" opacity=".35" />
        <path d="M16 40l9-9 7 6 14-14" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" className="empty-line" />
      </svg>
      <h4>{title}</h4>
      <p className="muted">{children}</p>
      {action}
    </div>
  )
}
