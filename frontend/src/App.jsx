import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth'
import { MarketProvider } from './market'
import { PortfolioProvider } from './portfolio'
import { AgentProvider } from './agent'
import Layout from './components/Layout'
import Auth from './pages/Auth'
import Dashboard from './pages/Dashboard'
import Marketwatch from './pages/Marketwatch'
import StockDetail from './pages/StockDetail'
import Orders from './pages/Orders'
import Holdings from './pages/Holdings'
import Positions from './pages/Positions'
import Funds from './pages/Funds'
import Portfolio from './pages/Portfolio'
import Pnl from './pages/Pnl'
import AgentPage from './pages/AgentPage'

export default function App() {
  const { user } = useAuth()
  if (!user) {
    return (
      <Routes>
        <Route path="/login" element={<Auth mode="login" />} />
        <Route path="/signup" element={<Auth mode="signup" />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    )
  }
  return (
    <MarketProvider>
      <PortfolioProvider>
        <AgentProvider>
          <Routes>
            <Route element={<Layout />}>
              <Route index element={<Dashboard />} />
              <Route path="market" element={<Marketwatch />} />
              <Route path="stock/:symbol" element={<StockDetail />} />
              <Route path="orders" element={<Orders />} />
              <Route path="holdings" element={<Holdings />} />
              <Route path="positions" element={<Positions />} />
              <Route path="funds" element={<Funds />} />
              <Route path="portfolio" element={<Portfolio />} />
              <Route path="pnl" element={<Pnl />} />
              <Route path="agent" element={<AgentPage />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Route>
            <Route path="/login" element={<Navigate to="/" replace />} />
            <Route path="/signup" element={<Navigate to="/" replace />} />
          </Routes>
        </AgentProvider>
      </PortfolioProvider>
    </MarketProvider>
  )
}
