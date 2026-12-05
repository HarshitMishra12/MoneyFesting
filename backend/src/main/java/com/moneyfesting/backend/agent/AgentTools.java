package com.moneyfesting.backend.agent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.moneyfesting.backend.dto.TradingDtos.HoldingDto;
import com.moneyfesting.backend.dto.TradingDtos.PositionDto;
import com.moneyfesting.backend.market.MarketService;
import com.moneyfesting.backend.market.Quote;
import com.moneyfesting.backend.service.PortfolioService;
import com.moneyfesting.backend.service.TradingService;
import com.moneyfesting.backend.util.Num;

import static com.moneyfesting.backend.util.Num.r2;

/**
 * The agent's hands. Every tool only READS data - the one action tool, propose_order, merely drafts
 * an order for the user to confirm, so the AI can never move money on its own.
 */
@Component
public class AgentTools {

    private final PortfolioService portfolio;
    private final MarketService market;
    private final TradingService trading;

    public AgentTools(PortfolioService portfolio, MarketService market, TradingService trading) {
        this.portfolio = portfolio;
        this.market = market;
        this.trading = trading;
    }

    // ------------------------------------------------------------------ schemas (sent to Claude)

    public List<Map<String, Object>> schemas() {
        String symbolHelp = "NSE symbol such as RELIANCE or TCS";
        return List.of(
                tool("get_portfolio_summary",
                        "Net worth, cash, invested amount, unrealized/realized P&L, day P&L and allocation by stock and sector.",
                        Map.of(), List.of()),
                tool("get_holdings", "The user's delivery (CNC) holdings with average price, LTP and P&L.",
                        Map.of(), List.of()),
                tool("get_positions", "The user's intraday (MIS) positions for today with P&L.",
                        Map.of(), List.of()),
                tool("get_market_overview",
                        "Top gainers, top losers and average move per sector across all simulated stocks right now.",
                        Map.of(), List.of()),
                tool("get_quote",
                        "Live quote plus 3-month trend stats (volatility, high/low, trend) for one stock, and how much of it the user owns.",
                        Map.of("symbol", prop("string", symbolHelp)), List.of("symbol")),
                tool("analyze_portfolio_risk",
                        "Risk score (0-100), concentration by stock and sector, volatility estimate and plain-language findings.",
                        Map.of(), List.of()),
                tool("get_pnl_summary", "Realized profit & loss: total, today, win rate, best/worst trade and per-stock P&L.",
                        Map.of(), List.of()),
                tool("get_recent_orders", "The user's most recent orders and their status.",
                        Map.of("limit", prop("integer", "How many orders (default 8, max 20)")), List.of()),
                tool("propose_order",
                        "Draft a BUY or SELL order for the user to review and confirm in the UI. This does NOT place the order.",
                        Map.of("symbol", prop("string", symbolHelp),
                                "side", enumProp("BUY", "SELL"),
                                "quantity", prop("integer", "Number of shares"),
                                "product", enumProp("CNC", "MIS"),
                                "order_type", enumProp("MARKET", "LIMIT"),
                                "limit_price", prop("number", "Only for LIMIT orders"),
                                "rationale", prop("string", "One or two sentences explaining why")),
                        List.of("symbol", "side", "quantity", "rationale")));
    }

    private static Map<String, Object> tool(String name, String desc, Map<String, Object> props, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", props);
        schema.put("required", required);
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("name", name);
        t.put("description", desc);
        t.put("input_schema", schema);
        return t;
    }

    private static Map<String, Object> prop(String type, String desc) {
        return Map.of("type", type, "description", desc);
    }

    private static Map<String, Object> enumProp(String... values) {
        return Map.of("type", "string", "enum", List.of(values));
    }

    // ------------------------------------------------------------------ UI labels

    public String label(String tool, JsonNode in) {
        String sym = in == null ? "" : in.path("symbol").asText("").toUpperCase(Locale.ROOT);
        return switch (tool) {
            case "get_portfolio_summary" -> "Reading your portfolio";
            case "get_holdings" -> "Checking your holdings";
            case "get_positions" -> "Checking intraday positions";
            case "get_market_overview" -> "Scanning the market";
            case "get_quote" -> "Analysing " + (sym.isEmpty() ? "stock" : sym);
            case "analyze_portfolio_risk" -> "Measuring portfolio risk";
            case "get_pnl_summary" -> "Reviewing profit & loss";
            case "get_recent_orders" -> "Reading recent orders";
            case "propose_order" -> "Drafting an order for you";
            default -> tool;
        };
    }

    // ------------------------------------------------------------------ execution

    public ToolResult execute(Long userId, String tool, JsonNode in) {
        try {
            return switch (tool) {
                case "get_portfolio_summary" -> summary(userId);
                case "get_holdings" -> holdings(userId);
                case "get_positions" -> positions(userId);
                case "get_market_overview" -> overview();
                case "get_quote" -> quote(userId, in.path("symbol").asText(""));
                case "analyze_portfolio_risk" -> risk(userId);
                case "get_pnl_summary" -> pnl(userId);
                case "get_recent_orders" -> recentOrders(userId, in.path("limit").asInt(8));
                case "propose_order" -> propose(userId, in);
                default -> ToolResult.of(Map.of("error", "Unknown tool " + tool), "Unknown tool");
            };
        } catch (RuntimeException e) {
            return ToolResult.of(Map.of("error", String.valueOf(e.getMessage())), "Failed: " + e.getMessage());
        }
    }

    private ToolResult summary(Long userId) {
        var s = portfolio.summary(userId);
        return ToolResult.of(s, "Net worth " + Num.inr(s.totalValue()) + " · cash " + Num.inr(s.cash())
                + " · day " + signed(s.dayPnl()));
    }

    private ToolResult holdings(Long userId) {
        List<HoldingDto> hs = portfolio.holdings(userId);
        return ToolResult.of(hs, hs.isEmpty() ? "No holdings yet" : hs.size() + " holdings");
    }

    private ToolResult positions(Long userId) {
        List<PositionDto> ps = portfolio.positions(userId);
        long open = ps.stream().filter(p -> p.quantity() > 0).count();
        return ToolResult.of(ps, open + " open intraday position" + (open == 1 ? "" : "s"));
    }

    private ToolResult overview() {
        List<Quote> sorted = new ArrayList<>(market.all());
        sorted.sort(Comparator.comparingDouble(Quote::changePct).reversed());
        List<Map<String, Object>> gainers = sorted.stream().limit(5).map(this::row).toList();
        List<Map<String, Object>> losers = sorted.reversed().stream().limit(5).map(this::row).toList();
        Map<String, double[]> sectors = new LinkedHashMap<>();
        for (Quote q : sorted) {
            double[] a = sectors.computeIfAbsent(q.sector(), k -> new double[2]);
            a[0] += q.changePct();
            a[1]++;
        }
        List<Map<String, Object>> sectorMoves = sectors.entrySet().stream()
                .map(e -> Map.<String, Object>of("sector", e.getKey(), "avgChangePct", r2(e.getValue()[0] / e.getValue()[1])))
                .sorted(Comparator.comparingDouble((Map<String, Object> m) -> (double) m.get("avgChangePct")).reversed())
                .toList();
        long up = sorted.stream().filter(q -> q.changePct() > 0).count();
        Map<String, Object> data = Map.of("gainers", gainers, "losers", losers, "sectors", sectorMoves,
                "advancing", up, "declining", sorted.size() - up);
        Quote top = sorted.get(0);
        return ToolResult.of(data, up + " advancing / " + (sorted.size() - up) + " declining · top " + top.symbol()
                + " " + signedPct(top.changePct()));
    }

    private ToolResult quote(Long userId, String symbol) {
        Quote q = market.require(symbol);
        double[] c = q.dailyCloses();
        int n = c.length;
        double sma20 = 0;
        for (int i = n - 20; i < n; i++) sma20 += c[i];
        sma20 /= 20;
        double hi = 0, lo = Double.MAX_VALUE;
        for (double v : c) { hi = Math.max(hi, v); lo = Math.min(lo, v); }
        double chg30 = (q.ltp() - c[n - 22]) / c[n - 22] * 100;
        String trend = q.ltp() > sma20 * 1.01 ? "uptrend" : q.ltp() < sma20 * 0.99 ? "downtrend" : "sideways";
        int held = portfolio.holdings(userId).stream().filter(h -> h.symbol().equals(q.symbol()))
                .mapToInt(HoldingDto::quantity).sum();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("symbol", q.symbol());
        data.put("name", q.name());
        data.put("sector", q.sector());
        data.put("ltp", q.ltp());
        data.put("changePct", q.changePct());
        data.put("dayHigh", q.high());
        data.put("dayLow", q.low());
        data.put("prevClose", q.prevClose());
        data.put("high3m", r2(hi));
        data.put("low3m", r2(lo));
        data.put("sma20", r2(sma20));
        data.put("change1mPct", r2(chg30));
        data.put("dailyVolatilityPct", r2(market.dailyVolatility(q.symbol()) * 100));
        data.put("trend", trend);
        data.put("sharesOwned", held);
        return ToolResult.of(data, q.symbol() + " ₹" + q.ltp() + " (" + signedPct(q.changePct()) + ") · " + trend);
    }

    private ToolResult risk(Long userId) {
        var s = portfolio.summary(userId);
        double investedTotal = s.holdingsValue() + s.positionsValue();
        Map<String, Object> data = new LinkedHashMap<>();
        List<String> findings = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        if (investedTotal < 1) {
            data.put("riskScore", 0);
            data.put("riskLevel", "None");
            findings.add("Nothing is invested yet - 100% of net worth is cash.");
            suggestions.add("Start small with 2-3 stocks from different sectors.");
            data.put("findings", findings);
            data.put("suggestions", suggestions);
            return ToolResult.of(data, "No invested positions yet");
        }

        double topStockW = 0, topSectorW = 0, wVol = 0;
        String topStock = "", topSector = "";
        int stocks = 0;
        for (var a : s.byStock()) {
            if (a.label().equals("Cash")) continue;
            stocks++;
            double w = a.value() / investedTotal;
            if (w > topStockW) { topStockW = w; topStock = a.label(); }
            wVol += w * market.dailyVolatility(a.label());
        }
        int sectors = 0;
        for (var a : s.bySector()) {
            if (a.label().equals("Cash")) continue;
            sectors++;
            double w = a.value() / investedTotal;
            if (w > topSectorW) { topSectorW = w; topSector = a.label(); }
        }
        int score = (int) Math.round(40 * topStockW + 30 * topSectorW + 30 * Math.min(1, wVol / 0.025));
        String level = score < 35 ? "Low" : score < 65 ? "Moderate" : "High";
        double cashPct = s.totalValue() == 0 ? 0 : s.cash() / s.totalValue() * 100;

        if (topStockW > 0.4) {
            findings.add(topStock + " is " + pct(topStockW) + " of your invested value - heavy single-stock exposure.");
            suggestions.add("Trim " + topStock + " or add other holdings to bring any one stock under ~30%.");
        }
        if (topSectorW > 0.5 && sectors > 0) {
            findings.add(topSector + " makes up " + pct(topSectorW) + " of invested value.");
            suggestions.add("Spread across more sectors to reduce " + topSector + " exposure.");
        }
        if (stocks < 4) {
            findings.add("Only " + stocks + " stock" + (stocks == 1 ? "" : "s") + " held - limited diversification.");
            suggestions.add("Aim for 5-8 stocks across at least 3 sectors.");
        }
        if (cashPct > 80) {
            findings.add("About " + pct(cashPct / 100) + " of your net worth is idle cash.");
        } else if (cashPct < 5) {
            findings.add("Very little cash left (" + pct(cashPct / 100) + ") - limited room to buy dips.");
        }
        if (findings.isEmpty()) {
            findings.add("Reasonably balanced across " + stocks + " stocks and " + sectors + " sectors.");
        }

        data.put("riskScore", score);
        data.put("riskLevel", level);
        data.put("stocksHeld", stocks);
        data.put("sectorsHeld", sectors);
        data.put("largestStock", topStock + " " + pct(topStockW));
        data.put("largestSector", topSector + " " + pct(topSectorW));
        data.put("weightedDailyVolatilityPct", r2(wVol * 100));
        data.put("cashPct", r2(cashPct));
        data.put("findings", findings);
        data.put("suggestions", suggestions);
        return ToolResult.of(data, "Risk " + score + "/100 (" + level + ") · top: " + topStock + " " + pct(topStockW));
    }

    private ToolResult pnl(Long userId) {
        var p = portfolio.pnl(userId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalRealized", p.totalRealized());
        data.put("todayRealized", p.todayRealized());
        data.put("trades", p.trades());
        data.put("winRatePct", p.winRate());
        data.put("bestTrade", p.bestTrade());
        data.put("worstTrade", p.worstTrade());
        data.put("bySymbol", p.bySymbol());
        return ToolResult.of(data, "Realized " + signed(p.totalRealized()) + " over " + p.trades() + " trades");
    }

    private ToolResult recentOrders(Long userId, int limit) {
        var list = trading.listOrders(userId).stream().limit(Math.max(1, Math.min(limit, 20))).toList();
        return ToolResult.of(list, list.size() + " recent order" + (list.size() == 1 ? "" : "s"));
    }

    private ToolResult propose(Long userId, JsonNode in) {
        Quote q = market.require(in.path("symbol").asText(""));
        String side = in.path("side").asText("BUY").toUpperCase(Locale.ROOT);
        if (!side.equals("BUY") && !side.equals("SELL")) throw new IllegalArgumentException("side must be BUY or SELL");
        int qty = in.path("quantity").asInt(0);
        if (qty < 1 || qty > 100000) throw new IllegalArgumentException("quantity must be between 1 and 100000");
        String product = in.path("product").asText("CNC").toUpperCase(Locale.ROOT);
        if (!product.equals("CNC") && !product.equals("MIS")) product = "CNC";
        String type = in.path("order_type").asText("MARKET").toUpperCase(Locale.ROOT);
        if (!type.equals("MARKET") && !type.equals("LIMIT")) type = "MARKET";
        Double limit = type.equals("LIMIT") && in.hasNonNull("limit_price") ? in.get("limit_price").asDouble() : null;
        if (type.equals("LIMIT") && (limit == null || limit <= 0)) { type = "MARKET"; limit = null; }

        double est = limit != null ? limit : q.ltp();
        double value = est * qty;
        List<String> warnings = new ArrayList<>();
        var s = portfolio.summary(userId);
        if (side.equals("BUY") && value > s.cash()) {
            warnings.add("Needs " + Num.inr(r2(value)) + " but only " + Num.inr(s.cash()) + " cash is available.");
        }
        if (side.equals("SELL")) {
            int owned = product.equals("MIS")
                    ? portfolio.positions(userId).stream().filter(p -> p.symbol().equals(q.symbol())).mapToInt(PositionDto::quantity).sum()
                    : portfolio.holdings(userId).stream().filter(h -> h.symbol().equals(q.symbol())).mapToInt(HoldingDto::quantity).sum();
            if (owned < qty) warnings.add("You only hold " + owned + " share(s) of " + q.symbol() + ".");
        }

        Map<String, Object> p = new LinkedHashMap<>();
        p.put("symbol", q.symbol());
        p.put("name", q.name());
        p.put("side", side);
        p.put("quantity", qty);
        p.put("product", product);
        p.put("orderType", type);
        p.put("limitPrice", limit);
        p.put("estPrice", est);
        p.put("estValue", r2(value));
        p.put("rationale", in.path("rationale").asText(""));
        p.put("warnings", warnings);

        Map<String, Object> forModel = new LinkedHashMap<>(p);
        forModel.put("status", "PROPOSED_AWAITING_USER_CONFIRMATION");
        forModel.put("note", "Shown to the user as a card with a Confirm button. It has NOT been placed.");
        return new ToolResult(forModel, side + " " + qty + " " + q.symbol() + " @ ~₹" + est, p);
    }

    /** Runs a tool while streaming 'running' then 'done' step events (the UI animates these). */
    public ToolResult run(Long userId, String id, String tool, JsonNode in, AgentEmitter out, long delayMs) {
        String label = label(tool, in);
        out.event("step", Map.of("id", id, "tool", tool, "label", label, "status", "running"));
        if (delayMs > 0) {
            try { Thread.sleep(delayMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        ToolResult r = execute(userId, tool, in);
        out.event("step", Map.of("id", id, "tool", tool, "label", label, "status", "done", "summary", r.summary()));
        if (r.proposal() != null) out.event("proposal", r.proposal());
        return r;
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> row(Quote q) {
        return Map.of("symbol", q.symbol(), "name", q.name(), "ltp", q.ltp(), "changePct", q.changePct());
    }

    static String pct(double fraction) { return Math.round(fraction * 100) + "%"; }

    static String signed(double v) { return (v >= 0 ? "+" : "-") + Num.inr(Math.abs(v)); }

    static String signedPct(double v) { return (v >= 0 ? "+" : "") + String.format("%.2f", v) + "%"; }
}
