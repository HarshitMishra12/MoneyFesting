package com.moneyfesting.backend.market;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Live state of one simulated stock. Prices are mutated by the market thread only. */
public class Quote {

    public record Point(long t, double p) {}

    private final String symbol;
    private final String name;
    private final String sector;
    private final double[] dailyCloses;      // last ~90 sessions, oldest first (ends at prevClose)
    private final Deque<Point> ticks = new ArrayDeque<>();

    private volatile double ltp;
    private volatile double open;
    private volatile double high;
    private volatile double low;
    private volatile double prevClose;
    private volatile long volume;

    Quote(String symbol, String name, String sector, double[] dailyCloses, double open) {
        this.symbol = symbol;
        this.name = name;
        this.sector = sector;
        this.dailyCloses = dailyCloses;
        this.prevClose = dailyCloses[dailyCloses.length - 1];
        this.open = open;
        this.ltp = open;
        this.high = open;
        this.low = open;
    }

    public String symbol() { return symbol; }
    public String name() { return name; }
    public String sector() { return sector; }
    public double ltp() { return ltp; }
    public double open() { return open; }
    public double high() { return high; }
    public double low() { return low; }
    public double prevClose() { return prevClose; }
    public long volume() { return volume; }
    public double[] dailyCloses() { return dailyCloses; }

    public double change() { return round2(ltp - prevClose); }
    public double changePct() { return prevClose == 0 ? 0 : round2((ltp - prevClose) / prevClose * 100); }

    void update(double price, long ts, long addedVolume) {
        this.ltp = price;
        if (price > high) high = price;
        if (price < low) low = price;
        this.volume += addedVolume;
        synchronized (ticks) {
            ticks.addLast(new Point(ts, price));
            while (ticks.size() > 900) ticks.removeFirst();
        }
    }

    public List<Point> tickHistory() {
        synchronized (ticks) {
            return List.copyOf(ticks);
        }
    }

    static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}
