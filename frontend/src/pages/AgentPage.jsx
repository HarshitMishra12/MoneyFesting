import AgentChat from '../components/AgentChat'

export default function AgentPage() {
  return (
    <div className="page agent-page">
      <div className="page-head"><div><h1>AI Copilot</h1><p className="muted">An agent that plans, calls tools on your live data and drafts orders — you confirm every trade.</p></div></div>
      <div className="card agent-card"><AgentChat full /></div>
    </div>
  )
}
