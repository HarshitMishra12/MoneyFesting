# MoneyFesting

MoneyFesting is a full-stack **paper trading platform** inspired by modern stock trading apps — a live simulated market, virtual money, and an **agentic AI copilot** that analyses your portfolio and drafts trades for you to confirm.

## Features

| Area | What you get |
|---|---|
| Authentication | Signup / login with BCrypt + JWT, protected API |
| Marketwatch | 20 simulated NSE stocks, per-user watchlist, search, live sparklines |
| Stock details | Live streaming chart + 1M / 3M history, day stats, buy / sell ticket |
| Orders | Market and **limit** orders (limit orders fill automatically when price is hit), cancel, rejection reasons |
| Holdings | Delivery (CNC) shares with average cost, live P&L, day change |
| Positions | Intraday (MIS) trades, square-off button, auto square-off at 3:20 PM IST |
| Funds | ₹10,00,000 starting balance, add / withdraw, transaction history |
| Portfolio | Net worth, allocation donut by stock / sector, overall return |
| Profit & Loss | Realized P&L, win rate, best / worst trade, per-stock bars |
| Real-time prices | Spring WebSocket (`/ws/market`) pushes every tick to the browser |
| **AI copilot** | Tool-calling agent (see below) with a live, animated reasoning trace |

Simulation rules: zero brokerage, no short selling, 24×7 market. Everything is virtual — no real data or money.

## The AI agent

The agent runs a real **plan → act → observe → answer** loop on the backend (`backend/.../agent`):

1. Claude (Anthropic API) receives the question plus 9 tools: portfolio summary, holdings, positions, market overview, stock quote + trend stats, portfolio risk score, P&L summary, recent orders, and `propose_order`.
2. It decides which tools to call; each call streams to the UI over Server-Sent Events, where you watch it work step by step (animated orb, trace timeline, typewriter answer).
3. **It can never move money.** `propose_order` only drafts an order; it shows as a card, and nothing happens until *you* click **Confirm**, which goes through the normal order API.

No API key? A built-in **offline analyst** answers the same questions with the same tools, so the app always works. With a key the badge in the panel shows `Claude · <model>`; if the API is unreachable it falls back automatically.

## Run it

**Backend** (Java 21, Maven)

```bash
cd backend
# Option A - zero setup, in-memory H2 database:
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Option B - MySQL: copy src/main/resources/application.properties.example
# to application.properties, fill in your DB + JWT secret, then:
mvn spring-boot:run
```

Optional AI key: `export ANTHROPIC_API_KEY=sk-ant-...` (or `ai.anthropic.api-key` in `application.properties`).

**Frontend** (Node 20+)

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173 - proxies /api and /ws to localhost:8080
```

## Tech stack

React 19 · Vite · React Router · Framer Motion · Java 21 · Spring Boot 3.5 (Web, Security, Data JPA, Validation, WebSocket) · MySQL (H2 for dev) · JWT · REST · WebSocket · SSE · Anthropic API

## API overview

`POST /api/auth/signup|login` · `GET /api/market/stocks[/{symbol}[/history]]` · `GET|POST|DELETE /api/watchlist` · `GET|POST /api/orders`, `DELETE /api/orders/{id}` · `GET /api/holdings|positions|portfolio|pnl` · `GET /api/funds`, `POST /api/funds/add|withdraw` · `POST /api/agent/chat` (SSE) · `WS /ws/market`
