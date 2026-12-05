/** The agent's "face": a glowing orb with orbiting rings that speed up while the agent works. */
export default function AiOrb({ active = false, size = 44 }) {
  return (
    <span className={`orb ${active ? 'active' : ''}`} style={{ width: size, height: size }} aria-hidden="true">
      <span className="orb-ring r1" />
      <span className="orb-ring r2" />
      <span className="orb-core" />
      <span className="orb-spark s1" />
      <span className="orb-spark s2" />
      <span className="orb-spark s3" />
    </span>
  )
}
