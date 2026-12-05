package com.moneyfesting.backend.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.market.Quote;
import com.moneyfesting.backend.util.Num;

/**
 * Offline fallback "analyst". It reads the question, decides which tools to run (the same tools
 * Claude would use) and writes the answer from the results. Used when no ANTHROPIC_API_KEY is set
 * or the Claude API is unreachable, so the app always works.
 */
@Component
public class LocalAgent {

    private static final long STEP_DELAY_MS = 550;
    private static final Pattern NUMBER = Pattern.compile("\\b(\\d{1,6})\\b");

    private final AgentTools tools;
    private final MarketService market;
    private final ObjectMapper mapper;

    public LocalAgent(AgentTools tools, MarketService market, ObjectMapper mapper) {
        this.tools = tools;
        this.market = market;
        this.mapper = mapper;
    }

    public void run(Long userId, String question, AgentEmitter out) {
        String text = question.toLowerCase(Locale.ROOT);
        Quote symbol = findSymbol(text);

        out.event("thought", Map.of("text", "Let me look at the data first."));

        if ((has(text, "buy", "purchase") || has(text, "sell", "exit")) && symbol != null) {
            trade(userId, text, symbol, out);
        } else if (has(text, "risk", "diversif", "concentrat", "safe", "exposure")) {
            risk(userId, out);
        } else if (has(text, "p&l", "pnl", "profit", "loss", "realized", "realised", "win rate")) {
            pnl(userId, out);
        } else if (has(text, "market", "mover", "gainer", "loser", "sector", "trending", "today") && symbol == null) {
            market(userId, out);
        } else if (symbol != null) {
            stock(userId, symbol, out);
        } else if (has(text, "portfolio", "holding", "net worth", "how am i", "performance", "balance", "funds", "cash")) {
            portfolio(userId, out);
        } else {
            out.event("message", Map.of("text",
                    "I'm your trading copilot. I can read your live portfolio and the market, and draft orders for you to confirm. Try:\n"
                            + "• \"How is my portfolio doing?\"\n"
                            + "• \"How risky is my portfolio?\"\n"
                            + "• \"What are today's top movers?\"\n"
                            + "• \"Analyse TCS\" or \"Buy 10 INFY\""));
        }
    }

    // ------------------------------------------------------------------ playbooks

    @SuppressWarnings("unchecked")
    private void portfolio(Long userId, AgentEmitter out) {
        var s = (com.moneyfesting.backend.dto.TradingDtos.PortfolioSummary)
                step(userId, "get_portfolio_summary", mapper.createObjectNode(), out).data();
        var holdings = (List<com.moneyfesting.backend.dto.TradingDtos.HoldingDto>)
                step(userId, "get_holdings", mapper.createObjectNode(), out).data();

        StringBuilder sb = new StringBuilder();
        sb.append("Your net worth is ").append(Num.inr(s.totalValue())).append(" — ")
                .append(Num.inr(s.cash())).append(" cash and ")
                .append(Num.inr(s.holdingsValue() + s.positionsValue())).append(" invested.\n");
        sb.append("• Today: ").append(AgentTools.signed(s.dayPnl())).append("\n");
        sb.append("• Unrealized P&L: ").append(AgentTools.signed(s.unrealizedPnl()))
                .append(" (").append(AgentTools.signedPct(s.unrealizedPct())).append(")\n");
        sb.append("• Overall return vs funds added: ").append(AgentTools.signed(s.overallReturn()))
                .append(" (").append(AgentTools.signedPct(s.overallReturnPct())).append(")");
        if (holdings.isEmpty()) {
            sb.append("\nYou have no holdings yet — ask me to analyse a stock and I'll draft a first order.");
        } else {
            var best = holdings.stream().max(java.util.Comparator.comparingDouble(h -> h.pnlPct())).get();
            var worst = holdings.stream().min(java.util.Comparator.comparingDouble(h -> h.pnlPct())).get();
            sb.append("\n• Best holding: ").append(best.symbol()).append(" ").append(AgentTools.signedPct(best.pnlPct()));
            if (!worst.symbol().equals(best.symbol())) {
                sb.append("\n• Weakest: ").append(worst.symbol()).append(" ").append(AgentTools.signedPct(worst.pnlPct()));
            }
        }
        out.event("message", Map.of("text", sb.toString()));
    }

    @SuppressWarnings("unchecked")
    private void risk(Long userId, AgentEmitter out) {
        step(userId, "get_portfolio_summary", mapper.createObjectNode(), out);
        Map<String, Object> r = (Map<String, Object>) step(userId, "analyze_portfolio_risk", mapper.createObjectNode(), out).data();

        StringBuilder sb = new StringBuilder();
        sb.append("Risk score: ").append(r.get("riskScore")).append("/100 (").append(r.get("riskLevel")).append(").\n");
        for (Object f : (List<Object>) r.get("findings")) sb.append("• ").append(f).append("\n");
        List<Object> sug = (List<Object>) r.get("suggestions");
        if (!sug.isEmpty()) {
            sb.append("What I'd do:\n");
            for (Object x : sug) sb.append("• ").append(x).append("\n");
        }
        sb.append("(Simulated money — educational, not financial advice.)");
        out.event("message", Map.of("text", sb.toString()));
    }

    @SuppressWarnings("unchecked")
    private void pnl(Long userId, AgentEmitter out) {
        Map<String, Object> p = (Map<String, Object>) step(userId, "get_pnl_summary", mapper.createObjectNode(), out).data();
        int trades = ((Number) p.get("trades")).intValue();
        if (trades == 0) {
            out.event("message", Map.of("text", "No closed trades yet, so there's no realized P&L. Sell something and it shows up here."));
            return;
        }
        out.event("message", Map.of("text", "Realized P&L: " + AgentTools.signed(((Number) p.get("totalRealized")).doubleValue())
                + " across " + trades + " closed trades.\n"
                + "• Today: " + AgentTools.signed(((Number) p.get("todayRealized")).doubleValue()) + "\n"
                + "• Win rate: " + p.get("winRatePct") + "%\n"
                + "• Best trade: " + AgentTools.signed(((Number) p.get("bestTrade")).doubleValue())
                + " · worst: " + AgentTools.signed(((Number) p.get("worstTrade")).doubleValue())));
    }

    @SuppressWarnings("unchecked")
    private void market(Long userId, AgentEmitter out) {
        Map<String, Object> m = (Map<String, Object>) step(userId, "get_market_overview", mapper.createObjectNode(), out).data();
        List<Map<String, Object>> g = (List<Map<String, Object>>) m.get("gainers");
        List<Map<String, Object>> l = (List<Map<String, Object>>) m.get("losers");
        List<Map<String, Object>> sec = (List<Map<String, Object>>) m.get("sectors");
        StringBuilder sb = new StringBuilder("Breadth: ").append(m.get("advancing")).append(" advancing, ")
                .append(m.get("declining")).append(" declining.\nTop gainers: ");
        for (int i = 0; i < Math.min(3, g.size()); i++) {
            sb.append(i > 0 ? ", " : "").append(g.get(i).get("symbol")).append(" ")
                    .append(AgentTools.signedPct(((Number) g.get(i).get("changePct")).doubleValue()));
        }
        sb.append("\nTop losers: ");
        for (int i = 0; i < Math.min(3, l.size()); i++) {
            sb.append(i > 0 ? ", " : "").append(l.get(i).get("symbol")).append(" ")
                    .append(AgentTools.signedPct(((Number) l.get(i).get("changePct")).doubleValue()));
        }
        sb.append("\nStrongest sector: ").append(sec.get(0).get("sector")).append(" · weakest: ")
                .append(sec.get(sec.size() - 1).get("sector"));
        out.event("message", Map.of("text", sb.toString()));
    }

    @SuppressWarnings("unchecked")
    private void stock(Long userId, Quote q, AgentEmitter out) {
        ObjectNode in = mapper.createObjectNode().put("symbol", q.symbol());
        Map<String, Object> d = (Map<String, Object>) step(userId, "get_quote", in, out).data();
        StringBuilder sb = new StringBuilder();
        sb.append(d.get("name")).append(" (").append(d.get("symbol")).append(") trades at ₹").append(d.get("ltp"))
                .append(", ").append(AgentTools.signedPct(((Number) d.get("changePct")).doubleValue())).append(" today.\n");
        sb.append("• Trend: ").append(d.get("trend")).append(" (20-day avg ₹").append(d.get("sma20")).append(")\n");
        sb.append("• 1-month move: ").append(AgentTools.signedPct(((Number) d.get("change1mPct")).doubleValue())).append("\n");
        sb.append("• 3-month range: ₹").append(d.get("low3m")).append(" – ₹").append(d.get("high3m")).append("\n");
        sb.append("• Typical daily swing: ±").append(d.get("dailyVolatilityPct")).append("%");
        int owned = ((Number) d.get("sharesOwned")).intValue();
        if (owned > 0) sb.append("\n• You own ").append(owned).append(" share").append(owned == 1 ? "" : "s");
        sb.append("\nWant me to draft an order? Say e.g. \"buy 10 ").append(q.symbol()).append("\".");
        out.event("message", Map.of("text", sb.toString()));
    }

    @SuppressWarnings("unchecked")
    private void trade(Long userId, String text, Quote q, AgentEmitter out) {
        boolean buy = has(text, "buy", "purchase");
        step(userId, "get_quote", mapper.createObjectNode().put("symbol", q.symbol()), out);
        var s = (com.moneyfesting.backend.dto.TradingDtos.PortfolioSummary)
                step(userId, "get_portfolio_summary", mapper.createObjectNode(), out).data();

        int qty = quantity(text, q.symbol());
        boolean defaulted = qty == 0;
        if (defaulted) qty = Math.max(1, (int) Math.floor(10000 / q.ltp()));   // roughly ₹10,000 worth

        ObjectNode in = mapper.createObjectNode()
                .put("symbol", q.symbol())
                .put("side", buy ? "BUY" : "SELL")
                .put("quantity", qty)
                .put("product", has(text, "intraday", "mis") ? "MIS" : "CNC")
                .put("order_type", "MARKET")
                .put("rationale", (buy ? "You asked to buy " : "You asked to sell ") + q.symbol()
                        + (defaulted ? "; I sized it at about ₹10,000." : "."));
        ToolResult r = step(userId, "propose_order", in, out);
        Map<String, Object> p = r.proposal();

        StringBuilder sb = new StringBuilder();
        sb.append("I've drafted this order — nothing is placed until you confirm it:\n");
        sb.append("• ").append(p.get("side")).append(" ").append(qty).append(" × ").append(q.symbol())
                .append(" at market (~₹").append(p.get("estPrice")).append(", ").append(Num.inr((double) p.get("estValue"))).append(")\n");
        if (buy) {
            double share = s.totalValue() == 0 ? 0 : (double) p.get("estValue") / s.totalValue() * 100;
            sb.append("• That's about ").append(Math.round(share)).append("% of your net worth\n");
        }
        for (Object w : (List<Object>) p.get("warnings")) sb.append("⚠ ").append(w).append("\n");
        sb.append("Tap Confirm on the card to execute it.");
        out.event("message", Map.of("text", sb.toString()));
    }

    // ------------------------------------------------------------------ helpers

    private ToolResult step(Long userId, String tool, com.fasterxml.jackson.databind.JsonNode in, AgentEmitter out) {
        return tools.run(userId, UUID.randomUUID().toString().substring(0, 8), tool, in, out, STEP_DELAY_MS);
    }

    private Quote findSymbol(String text) {
        for (Quote q : market.all()) {
            if (Pattern.compile("\\b" + Pattern.quote(q.symbol().toLowerCase(Locale.ROOT)) + "\\b").matcher(text).find()) return q;
        }
        for (Quote q : market.all()) {
            String first = q.name().toLowerCase(Locale.ROOT).split("[ &]")[0];
            if (first.length() >= 4 && Pattern.compile("\\b" + Pattern.quote(first) + "\\b").matcher(text).find()) return q;
        }
        return null;
    }

    private int quantity(String text, String symbol) {
        Matcher m = NUMBER.matcher(text);
        List<Integer> nums = new ArrayList<>();
        while (m.find()) nums.add(Integer.parseInt(m.group(1)));
        return nums.isEmpty() ? 0 : Math.min(nums.get(0), 100000);
    }

    private static boolean has(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }
}
