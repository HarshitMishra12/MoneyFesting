package com.moneyfesting.backend.market;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.moneyfesting.backend.exception.ApiException;

import jakarta.annotation.PostConstruct;

/**
 * Simulated stock exchange. Prices follow a mean-reverting random walk and tick once per second.
 * No real market data is used - this is a paper-trading playground.
 */
@Service
public class MarketService {

    public static final ZoneId MARKET_ZONE = ZoneId.of("Asia/Kolkata");

    private record Stock(String symbol, String name, String sector, double base, double vol) {}

    private static final List<Stock> UNIVERSE = List.of(
            new Stock("RELIANCE", "Reliance Industries", "Energy", 2900, 0.00055),
            new Stock("TCS", "Tata Consultancy Services", "IT", 3900, 0.00050),
            new Stock("HDFCBANK", "HDFC Bank", "Banking", 1650, 0.00050),
            new Stock("INFY", "Infosys", "IT", 1550, 0.00060),
            new Stock("ICICIBANK", "ICICI Bank", "Banking", 1100, 0.00060),
            new Stock("HINDUNILVR", "Hindustan Unilever", "FMCG", 2450, 0.00040),
            new Stock("ITC", "ITC", "FMCG", 430, 0.00045),
            new Stock("SBIN", "State Bank of India", "Banking", 780, 0.00075),
            new Stock("BHARTIARTL", "Bharti Airtel", "Telecom", 1450, 0.00055),
            new Stock("KOTAKBANK", "Kotak Mahindra Bank", "Banking", 1800, 0.00050),
            new Stock("LT", "Larsen & Toubro", "Infrastructure", 3500, 0.00065),
            new Stock("AXISBANK", "Axis Bank", "Banking", 1150, 0.00070),
            new Stock("ASIANPAINT", "Asian Paints", "Consumer", 2300, 0.00055),
            new Stock("MARUTI", "Maruti Suzuki", "Auto", 11500, 0.00060),
            new Stock("SUNPHARMA", "Sun Pharmaceutical", "Pharma", 1750, 0.00060),
            new Stock("TATAMOTORS", "Tata Motors", "Auto", 950, 0.00090),
            new Stock("WIPRO", "Wipro", "IT", 480, 0.00065),
            new Stock("ADANIENT", "Adani Enterprises", "Conglomerate", 2400, 0.00110),
            new Stock("TITAN", "Titan Company", "Consumer", 3400, 0.00065),
            new Stock("ZOMATO", "Zomato", "Internet", 260, 0.00120));

    public static final List<String> DEFAULT_WATCHLIST = List.of(
            "RELIANCE", "TCS", "HDFCBANK", "INFY", "ICICIBANK", "TATAMOTORS", "ITC", "ZOMATO");

    private final Map<String, Quote> quotes = new LinkedHashMap<>();
    private final Map<String, Stock> meta = new LinkedHashMap<>();
    private final Random random = new Random();
    private final ApplicationEventPublisher publisher;

    public MarketService(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @PostConstruct
    void init() {
        for (Stock s : UNIVERSE) {
            Random seeded = new Random(s.symbol().hashCode());
            double[] closes = new double[90];
            closes[89] = s.base();
            for (int i = 89; i > 0; i--) {
                closes[i - 1] = Math.max(1, closes[i] / (1 + seeded.nextGaussian() * 0.012));
            }
            for (int i = 0; i < closes.length; i++) closes[i] = round05(closes[i]);

            double open = round05(closes[89] * (1 + seeded.nextGaussian() * 0.003));
            Quote q = new Quote(s.symbol(), s.name(), s.sector(), closes, open);
            quotes.put(s.symbol(), q);
            meta.put(s.symbol(), s);
        }
        // Pre-fill ~3 minutes of intraday ticks so charts are never empty on first load.
        long now = System.currentTimeMillis();
        for (int i = 180; i > 0; i--) {
            step(now - i * 1000L);
        }
    }

    @Scheduled(fixedRate = 1000)
    void tick() {
        long ts = System.currentTimeMillis();
        step(ts);
        publisher.publishEvent(new MarketTickEvent(ts));
    }

    private void step(long ts) {
        for (Quote q : quotes.values()) {
            Stock s = meta.get(q.symbol());
            double drift = (s.base() - q.ltp()) / s.base() * 0.0015;    // gentle pull toward fair value
            double shock = random.nextGaussian() * s.vol();
            double next = q.ltp() * (1 + drift + shock);
            // 10% daily circuit limit around previous close
            next = Math.min(q.prevClose() * 1.10, Math.max(q.prevClose() * 0.90, next));
            next = Math.max(0.05, round05(next));
            long vol = (long) (Math.abs(random.nextGaussian()) * 400 + 50);
            q.update(next, ts, vol);
        }
    }

    // ---------- lookups ----------

    public Collection<Quote> all() { return quotes.values(); }

    public Quote get(String symbol) {
        return symbol == null ? null : quotes.get(symbol.trim().toUpperCase());
    }

    public Quote require(String symbol) {
        Quote q = get(symbol);
        if (q == null) throw ApiException.notFound("Unknown stock symbol: " + symbol);
        return q;
    }

    /** Daily closes with ISO dates, newest last. */
    public List<Map<String, Object>> daily(String symbol, int days) {
        Quote q = require(symbol);
        double[] c = q.dailyCloses();
        int n = Math.min(days, c.length);
        List<Map<String, Object>> out = new ArrayList<>();
        LocalDate today = LocalDate.now(MARKET_ZONE);
        for (int i = c.length - n; i < c.length; i++) {
            LocalDate d = today.minusDays(c.length - i);
            out.add(Map.of("t", d.toString(), "p", c[i]));
        }
        return out;
    }

    /** Standard deviation of daily returns over the stored history (e.g. 0.012 = 1.2%). */
    public double dailyVolatility(String symbol) {
        double[] c = require(symbol).dailyCloses();
        double mean = 0;
        double[] r = new double[c.length - 1];
        for (int i = 1; i < c.length; i++) { r[i - 1] = Math.log(c[i] / c[i - 1]); mean += r[i - 1]; }
        mean /= r.length;
        double var = 0;
        for (double x : r) var += (x - mean) * (x - mean);
        return Math.sqrt(var / r.length);
    }

    static double round05(double v) { return Math.round(v * 20.0) / 20.0; }
}
